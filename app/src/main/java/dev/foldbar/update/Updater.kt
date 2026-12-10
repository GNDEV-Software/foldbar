package dev.foldbar.update

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.util.Log
import dev.foldbar.core.text.tr
import dev.foldbar.core.update.Release
import dev.foldbar.core.update.Releases
import dev.foldbar.root.RootShell
import dev.foldbar.ui.Graph
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val release: Release) : UpdateState
    /** [percent] is -1 while the size is unknown. */
    data class Downloading(val release: Release, val percent: Int) : UpdateState
    data class Installing(val release: Release) : UpdateState
    data class Failed(val message: String, val release: Release? = null) : UpdateState
}

/**
 * Updates Foldbar from the APK attached to the latest GitHub release: rooted phones install it
 * quietly through `pm`, others through Android's installer, which asks the owner to confirm.
 */
object Updater {
    const val REPO = "GNDEV-Software/foldbar"
    private const val LATEST = "https://api.github.com/repos/$REPO/releases/latest"
    private const val PREFS = "updates"
    private const val LAST_CHECK = "last_check"
    private const val NOTIFIED = "notified_version"
    private const val CHANNEL = "updates"
    private const val NOTIFICATION_ID = 7001
    private const val CHECK_EVERY_MS = 24 * 60 * 60 * 1000L
    private const val TIMEOUT_MS = 10_000

    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    fun currentVersion(context: Context): String =
        context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()

    /** Asks GitHub for the latest release and publishes what it found in [state]. */
    suspend fun check(context: Context): Release? {
        if (_state.value is UpdateState.Downloading || _state.value is UpdateState.Installing) return null
        _state.value = UpdateState.Checking
        val release = try {
            fetchLatest()
        } catch (e: Exception) {
            Log.w("Foldbar", "update check failed", e)
            _state.value = UpdateState.Failed(tr("Không kiểm tra được bản cập nhật", "Couldn't check for updates"))
            return null
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putLong(LAST_CHECK, System.currentTimeMillis()).apply()
        val newer = release?.takeIf { Releases.isNewer(it.version, currentVersion(context)) }
        _state.value = if (newer != null) UpdateState.Available(newer) else UpdateState.UpToDate
        return newer
    }

    /**
     * At most once a day, when the owner left automatic checks on: a newer release shows a
     * notification (once per version) that leads to the settings screen, where it is installed.
     */
    fun checkNowAndThen(context: Context, enabled: Boolean) {
        if (!enabled) return
        val app = context.applicationContext
        val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (System.currentTimeMillis() - prefs.getLong(LAST_CHECK, 0) < CHECK_EVERY_MS) return
        Graph.get(app).scope.launch {
            val release = check(app) ?: return@launch
            if (prefs.getString(NOTIFIED, null) == release.version) return@launch
            prefs.edit().putString(NOTIFIED, release.version).apply()
            notify(app, release)
        }
    }

    /** Downloads the release's APK and installs it. */
    suspend fun install(context: Context, release: Release) {
        val app = context.applicationContext
        try {
            _state.value = UpdateState.Downloading(release, if (release.apkSize > 0) 0 else -1)
            val apk = download(app, release)
            _state.value = UpdateState.Installing(release)
            val graph = Graph.get(app)
            if (graph.rootMayExist(app) && graph.rootAvailable()) {
                // replaces this very app: the process is killed once pm is done, so success never returns
                val result = RootShell.run("pm install -r -S ${apk.length()} < '${apk.absolutePath}'", 120_000)
                if (result.ok) return
                Log.w("Foldbar", "root install failed: ${result.output}")
            }
            if (!app.packageManager.canRequestPackageInstalls()) {
                _state.value = UpdateState.Available(release)
                app.startActivity(
                    Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, android.net.Uri.parse("package:${app.packageName}"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
                return
            }
            withContext(Dispatchers.IO) { sessionInstall(app, apk) }
        } catch (e: Exception) {
            Log.w("Foldbar", "update failed", e)
            _state.value = UpdateState.Failed(tr("Không tải được bản cập nhật", "Couldn't download the update"), release)
        }
    }

    /** Called by [UpdateReceiver] with the installer's verdict. */
    internal fun installFinished(ok: Boolean, message: String?) {
        val release = (_state.value as? UpdateState.Installing)?.release
        _state.value = if (ok) UpdateState.UpToDate
        else UpdateState.Failed(tr("Cài đặt không thành công", "The update wasn't installed") + (message?.let { ": $it" } ?: ""), release)
    }

    private suspend fun fetchLatest(): Release? = withContext(Dispatchers.IO) {
        val connection = URL(LATEST).openConnection() as HttpURLConnection
        connection.connectTimeout = TIMEOUT_MS
        connection.readTimeout = TIMEOUT_MS
        connection.setRequestProperty("Accept", "application/vnd.github+json")
        try {
            when (connection.responseCode) {
                200 -> Releases.parse(connection.inputStream.bufferedReader().use { it.readText() })
                404 -> null // no release published (yet), or the repository is not public
                else -> error("GitHub answered ${connection.responseCode}")
            }
        } finally {
            connection.disconnect()
        }
    }

    private suspend fun download(context: Context, release: Release): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val file = File(dir, "foldbar-${release.version}.apk")
        val connection = URL(release.apkUrl).openConnection() as HttpURLConnection
        connection.connectTimeout = TIMEOUT_MS
        connection.readTimeout = TIMEOUT_MS * 3
        try {
            if (connection.responseCode != 200) error("download answered ${connection.responseCode}")
            val total = connection.contentLengthLong.takeIf { it > 0 } ?: release.apkSize
            connection.inputStream.use { input ->
                file.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var done = 0L
                    var shown = -1
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        output.write(buffer, 0, n)
                        done += n
                        val percent = if (total > 0) (done * 100 / total).toInt().coerceIn(0, 100) else -1
                        if (percent != shown) {
                            shown = percent
                            _state.value = UpdateState.Downloading(release, percent)
                        }
                    }
                }
            }
        } finally {
            connection.disconnect()
        }
        file
    }

    private fun sessionInstall(context: Context, apk: File) {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(context.packageName)
            // Android skips the confirmation when Foldbar installed the version being replaced
            setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val id = installer.createSession(params)
        installer.openSession(id).use { session ->
            session.openWrite("foldbar.apk", 0, apk.length()).use { out ->
                apk.inputStream().use { it.copyTo(out) }
                session.fsync(out)
            }
            val callback = PendingIntent.getBroadcast(
                context,
                id,
                Intent(context, UpdateReceiver::class.java).setPackage(context.packageName),
                PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            session.commit(callback.intentSender)
        }
    }

    private fun notify(context: Context, release: Release) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, tr("Cập nhật", "Updates"), NotificationManager.IMPORTANCE_DEFAULT),
        )
        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, dev.foldbar.ui.SettingsActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = Notification.Builder(context, CHANNEL)
            .setSmallIcon(dev.foldbar.R.drawable.ic_tile)
            .setContentTitle(tr("Có Foldbar ${release.version}", "Foldbar ${release.version} is available"))
            .setContentText(tr("Chạm để cập nhật", "Tap to update"))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        try {
            manager.notify(NOTIFICATION_ID, notification)
        } catch (e: SecurityException) {
            Log.w("Foldbar", "notification refused", e)
        }
    }
}
