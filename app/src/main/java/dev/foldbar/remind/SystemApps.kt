package dev.foldbar.remind

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.AlarmClock
import android.util.Log
import dev.foldbar.core.remind.SamsungReminderJson
import dev.foldbar.root.RootShell
import java.io.File
import java.time.LocalDateTime
import java.time.ZoneId

/** Samsung's own Reminder app, reached through the app function it publishes for assistants. */
object SamsungReminder {
    const val PACKAGE = "com.samsung.android.app.reminder"
    private const val CREATE = "com.samsung.android.app.reminder.data.crossappactions#TaskFunctions_createTask"

    fun installed(context: Context): Boolean = isInstalled(context, PACKAGE)

    /**
     * Saves a reminder in Samsung Reminder. Calling an app function needs a permission only the
     * system and the shell hold, so this goes through root. The text travels in a file, never in
     * the shell command line. False when anything goes wrong.
     */
    suspend fun create(context: Context, text: String, at: LocalDateTime): Boolean {
        // one file per request, so two reminders saved close together never share it
        val file = File.createTempFile("reminder-", ".json", context.cacheDir)
        val result = try {
            file.writeText(SamsungReminderJson.createTask(text, at, ZoneId.systemDefault().id))
            file.setReadable(true, false)
            RootShell.run(
                "cmd app_function execute-app-function --package $PACKAGE --function '$CREATE' " +
                    "--parameters \"\$(cat '${file.absolutePath}')\" --timeout-duration 15",
                timeoutMs = 20_000,
            )
        } finally {
            file.delete()
        }
        val ok = result.ok && result.output.contains("androidAppfunctionsReturnValue")
        if (!ok) Log.w("Foldbar", "Samsung Reminder refused the reminder: ${result.output.take(300)}")
        return ok
    }
}

/** The phone's clock app, through the public alarm intents. Samsung Clock answers them when installed. */
object ClockApp {
    const val SAMSUNG_CLOCK = "com.sec.android.app.clockpackage"

    fun handles(context: Context, action: String): Boolean =
        context.packageManager.queryIntentActivities(Intent(action), PackageManager.ResolveInfoFlags.of(0)).isNotEmpty()

    fun canSetTimer(context: Context) = handles(context, AlarmClock.ACTION_SET_TIMER)
    fun canSetAlarm(context: Context) = handles(context, AlarmClock.ACTION_SET_ALARM)

    fun timerIntent(seconds: Int, label: String): Intent = Intent(AlarmClock.ACTION_SET_TIMER)
        .putExtra(AlarmClock.EXTRA_LENGTH, seconds)
        .putExtra(AlarmClock.EXTRA_MESSAGE, label)
        .putExtra(AlarmClock.EXTRA_SKIP_UI, true)

    fun alarmIntent(hour: Int, minute: Int, message: String): Intent = Intent(AlarmClock.ACTION_SET_ALARM)
        .putExtra(AlarmClock.EXTRA_HOUR, hour)
        .putExtra(AlarmClock.EXTRA_MINUTES, minute)
        .putExtra(AlarmClock.EXTRA_MESSAGE, message)
        .putExtra(AlarmClock.EXTRA_SKIP_UI, true)
}

fun isInstalled(context: Context, packageName: String): Boolean = try {
    context.packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
    true
} catch (e: PackageManager.NameNotFoundException) {
    false
}

/** The Galaxy Store page of an app, or its Play page when Galaxy Store is missing. */
fun storeIntent(packageName: String): Intent =
    Intent(Intent.ACTION_VIEW, android.net.Uri.parse("samsungapps://ProductDetail/$packageName"))
