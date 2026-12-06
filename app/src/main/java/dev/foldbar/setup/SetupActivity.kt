package dev.foldbar.setup

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.lifecycle.lifecycleScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import dev.foldbar.R
import dev.foldbar.config.Config
import dev.foldbar.config.ConfigStore
import dev.foldbar.config.HookStatus
import dev.foldbar.core.setup.DeviceFacts
import dev.foldbar.core.setup.Mode
import dev.foldbar.core.setup.detectMode
import dev.foldbar.core.text.tr
import dev.foldbar.remind.ClockApp
import dev.foldbar.remind.SamsungReminder
import dev.foldbar.remind.isInstalled
import dev.foldbar.remind.storeIntent
import dev.foldbar.root.RootShell
import dev.foldbar.ui.FoldbarTheme
import dev.foldbar.ui.Graph
import dev.foldbar.ui.RowDivider
import dev.foldbar.ui.SearchActivity
import dev.foldbar.ui.Section
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** What the setup screen shows; read again whenever the screen comes back to the front. */
data class SetupState(
    val facts: DeviceFacts = DeviceFacts(),
    /** Null on a rooted phone until the owner picks root or One Hand Operation+. */
    val mode: Mode? = Mode.NO_ROOT,
    val rootManager: String? = null,
    val goodLock: Boolean = false,
    val oneHand: Boolean = false,
    val contacts: Boolean = false,
    val sms: Boolean = false,
    val files: Boolean = false,
    val notifications: Boolean = false,
    val samsungReminder: Boolean = false,
    val clock: Boolean = false,
    val note: String? = null,
)

/**
 * First-run setup, and the place to come back to: how Foldbar is opened on this phone (module with
 * root, One Hand Operation+ without), and every permission with a button to the exact switch.
 */
class SetupActivity : ComponentActivity() {
    private val store by lazy { ConfigStore(this) }
    private var state by mutableStateOf(SetupState())
    private val askPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { refreshSoon() }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            val scope = rememberCoroutineScope()
            // onResume does the first refresh; the theme's settings are read once, not on every recomposition
            val theme = remember { store.load() }
            FoldbarTheme(theme) {
                SetupScreen(
                    state,
                    onMode = { mode ->
                        store.save(store.load().copy(modeOverride = mode))
                        scope.launch { refresh() }
                    },
                    onRoot = { scope.launch { requestRoot() } },
                    onRestartHome = { scope.launch { restartHome() } },
                    onGrantAll = { scope.launch { grantAllWithRoot() } },
                    onPermission = ::askFor,
                    onOpen = ::open,
                    onDone = ::finishSetup,
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshSoon()
    }

    // Tied to this screen: leaving it while su is still answering drops the work instead of keeping the screen alive.
    private fun refreshSoon() {
        lifecycleScope.launch { refresh() }
    }

    private suspend fun refresh() {
        val config = store.load()
        val rootManager = ROOT_MANAGERS.firstOrNull { isInstalled(this, it) }
        // On a rooted phone this is also the root request: KernelSU answers at once, Magisk shows its prompt.
        // Root is asked for in both modes: disabling apps and Samsung Reminder use it either way.
        val wantsRoot = rootManager != null || HookStatus.seenSinceBoot(this)
        val root = wantsRoot && Graph.get(this).rootAvailable()
        val facts = DeviceFacts(rootManager != null, root, HookStatus.seenSinceBoot(this))
        state = SetupState(
            facts = facts,
            mode = detectMode(facts, config.modeOverride),
            rootManager = rootManager,
            goodLock = isInstalled(this, GOOD_LOCK),
            oneHand = isInstalled(this, ONE_HAND),
            contacts = granted(Manifest.permission.READ_CONTACTS),
            sms = granted(Manifest.permission.READ_SMS),
            files = Environment.isExternalStorageManager(),
            notifications = granted(Manifest.permission.POST_NOTIFICATIONS),
            samsungReminder = SamsungReminder.installed(this),
            clock = ClockApp.canSetAlarm(this),
            note = state.note,
        )
    }

    private fun granted(permission: String) = checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED

    private suspend fun requestRoot() {
        refresh()
        if (!state.facts.rootGranted) {
            state = state.copy(note = tr(
                "Chưa có quyền root. Mở KernelSU → Siêu người dùng → bật Foldbar, rồi quay lại đây.",
                "No root access yet. Open KernelSU → Superuser → turn on Foldbar, then come back.",
            ))
            state.rootManager?.let { packageManager.getLaunchIntentForPackage(it) }?.let(::open)
        }
    }

    private suspend fun restartHome() {
        RootShell.run("am force-stop ${HookStatus.LAUNCHER}")
        // the restarted launcher loads the module and asks Foldbar for its settings within a few seconds
        repeat(10) {
            delay(1_000)
            refresh()
            if (state.facts.hookSeen) return
        }
        state = state.copy(note = tr(
            "One UI Home đã khởi động lại nhưng chưa thấy module. Kiểm tra module Foldbar đã bật trong Vector với phạm vi One UI Home.",
            "One UI Home restarted but the module did not report in. Check that Foldbar is enabled in Vector with One UI Home in its scope.",
        ))
    }

    private suspend fun grantAllWithRoot() {
        RootShell.run(
            listOf(
                "pm grant $packageName ${Manifest.permission.READ_CONTACTS}",
                // a sideloaded app may not ask for SMS until restricted settings are allowed
                "appops set $packageName ACCESS_RESTRICTED_SETTINGS allow",
                "pm grant $packageName ${Manifest.permission.READ_SMS}",
                "pm grant $packageName ${Manifest.permission.POST_NOTIFICATIONS}",
                "appops set $packageName MANAGE_EXTERNAL_STORAGE allow",
            ).joinToString("; "),
        )
        refresh()
    }

    /** Asks in place the first time; once Android stops asking, opens the app's own settings page. */
    private fun askFor(permission: String) {
        when {
            permission == Manifest.permission.MANAGE_EXTERNAL_STORAGE ->
                open(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:$packageName")))
            permission == Manifest.permission.POST_NOTIFICATIONS && asked(permission) && !shouldShowRequestPermissionRationale(permission) ->
                open(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName))
            asked(permission) && !shouldShowRequestPermissionRationale(permission) ->
                open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
            else -> {
                getSharedPreferences("asked", MODE_PRIVATE).edit().putBoolean(permission, true).apply()
                askPermission.launch(permission)
            }
        }
    }

    private fun asked(permission: String) = getSharedPreferences("asked", MODE_PRIVATE).getBoolean(permission, false)

    private fun open(intent: Intent) {
        try {
            startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) {
            state = state.copy(note = tr("Không mở được mục này trên máy.", "Couldn't open this on the phone."))
        }
    }

    /** The first time, Done shows the search panel; coming back from settings it only returns there. */
    private fun finishSetup() {
        val config = store.load()
        store.save(config.copy(setupDone = true))
        if (!config.setupDone) startActivity(Intent(this, SearchActivity::class.java))
        finish()
    }

    companion object {
        const val GOOD_LOCK = "com.samsung.android.goodlock"
        const val ONE_HAND = "com.samsung.android.sidegesturepad"
        val ROOT_MANAGERS = listOf("me.weishu.kernelsu", "com.rifsxd.ksunext", "com.topjohnwu.magisk", "me.bmax.apatch")
    }
}

@Composable
fun SetupScreen(
    s: SetupState,
    onMode: (Mode) -> Unit,
    onRoot: () -> Unit,
    onRestartHome: () -> Unit,
    onGrantAll: () -> Unit,
    onPermission: (String) -> Unit,
    onOpen: (Intent) -> Unit,
    onDone: () -> Unit,
) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surfaceContainer) {
        Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 640.dp).verticalScroll(rememberScrollState()).padding(bottom = 32.dp)) {
                Text(
                    tr("Thiết lập Foldbar", "Set up Foldbar"),
                    Modifier.padding(start = 24.dp, end = 24.dp, top = 24.dp),
                    style = MaterialTheme.typography.titleLarge,
                )
                Row(Modifier.padding(start = 24.dp, end = 12.dp).heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        when {
                            !s.facts.rooted -> tr("Máy không có root · mở bằng One Hand Operation+", "No root on this phone · opens with One Hand Operation+")
                            s.mode == Mode.ROOT -> tr("Cách mở: vuốt xuống (root)", "Opens with: swipe down (root)")
                            s.mode == Mode.NO_ROOT -> tr("Cách mở: One Hand Operation+", "Opens with: One Hand Operation+")
                            else -> tr("Máy có root", "This phone is rooted")
                        },
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (s.facts.rooted && s.mode != null) {
                        TextButton(onClick = { onMode(if (s.mode == Mode.ROOT) Mode.NO_ROOT else Mode.ROOT) }) { Text(tr("Đổi", "Change")) }
                    }
                }

                if (s.mode == null) {
                    Section(tr("Chọn cách mở Foldbar", "Choose how Foldbar opens")) {
                        ModeChoice(
                            tr("Vuốt xuống ở Màn hình chờ", "Swipe down on the Home screen"),
                            tr("Dùng module trong Vector. Nhanh nhất, cần root.", "Uses the module in Vector. Fastest, needs root."),
                        ) { onMode(Mode.ROOT) }
                        RowDivider()
                        ModeChoice(
                            "One Hand Operation+",
                            tr("Cử chỉ ở cạnh màn hình, qua Good Lock. Không cần module.", "An edge gesture through Good Lock. No module needed."),
                        ) { onMode(Mode.NO_ROOT) }
                    }
                }

                s.note?.let {
                    Text(
                        it,
                        Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }

                if (s.mode == Mode.ROOT) {
                    Section(tr("Mở bằng cử chỉ vuốt", "Open with a swipe")) {
                        CheckRow(
                            tr("Quyền root", "Root access"),
                            if (s.facts.rootGranted) tr("Đã cấp", "Granted")
                            else tr("Cấp cho Foldbar trong ứng dụng quản lý root", "Grant it to Foldbar in your root manager"),
                            done = s.facts.rootGranted,
                            action = tr("Cấp quyền", "Grant"),
                            onAction = onRoot,
                        )
                        RowDivider()
                        CheckRow(
                            tr("Module Foldbar", "Foldbar module"),
                            if (s.facts.hookSeen) tr("Đang chạy trong One UI Home", "Running in One UI Home")
                            else tr(
                                "Bật module Foldbar trong Vector (phạm vi: One UI Home), rồi khởi động lại One UI Home",
                                "Enable the Foldbar module in Vector (scope: One UI Home), then restart One UI Home",
                            ),
                            done = s.facts.hookSeen,
                            action = if (s.facts.rootGranted) tr("Khởi động lại", "Restart") else null,
                            onAction = onRestartHome,
                        )
                    }
                    Hint(tr(
                        "Vuốt xuống ở Màn hình chờ để mở ô tìm. Chạm biểu tượng Foldbar để vào Cài đặt.",
                        "Swipe down on the Home screen to open search. Tap the Foldbar icon for settings.",
                    ))
                } else if (s.mode == Mode.NO_ROOT) {
                    Section(tr("Mở bằng One Hand Operation+", "Open with One Hand Operation+")) {
                        CheckRow(
                            "Good Lock", tr("Ứng dụng của Samsung trên Galaxy Store", "Samsung's app on Galaxy Store"),
                            done = s.goodLock, action = tr("Tải về", "Get"), onAction = { onOpen(storeIntent(SetupActivity.GOOD_LOCK)) },
                        )
                        RowDivider()
                        CheckRow(
                            "One Hand Operation+", tr("Cài từ trong Good Lock", "Install it from inside Good Lock"),
                            done = s.oneHand, action = tr("Tải về", "Get"), onAction = { onOpen(storeIntent(SetupActivity.ONE_HAND)) },
                        )
                        RowDivider()
                        Column(Modifier.padding(horizontal = 20.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(tr("Gán cử chỉ mở Foldbar", "Assign a gesture to Foldbar"), style = MaterialTheme.typography.bodyLarge)
                            for ((i, step) in listOf(
                                tr("Mở One Hand Operation+ và bật lên", "Open One Hand Operation+ and turn it on"),
                                tr("Chọn tay cầm Phải (hoặc Trái)", "Choose the Right (or Left) handle"),
                                tr("Chọn một cử chỉ, ví dụ Vuốt chéo lên", "Pick a gesture, e.g. Diagonal up"),
                                tr("Chọn Mở ứng dụng → Foldbar", "Choose Open app → Foldbar"),
                            ).withIndex()) {
                                Text("${i + 1}. $step", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (s.oneHand) {
                                FilledTonalButton(onClick = {
                                    onOpen(Intent(Intent.ACTION_MAIN).setPackage(SetupActivity.ONE_HAND).addCategory(Intent.CATEGORY_LAUNCHER))
                                }) { Text(tr("Mở One Hand Operation+", "Open One Hand Operation+")) }
                            }
                        }
                    }
                    Hint(tr(
                        "Chạm biểu tượng Foldbar mở Cài đặt. Ô tìm mở bằng One Hand Operation+, lối tắt Tìm kiếm (nhấn giữ biểu tượng) hoặc ô Tìm bằng Foldbar trong Cài đặt nhanh.",
                        "Tapping the Foldbar icon opens settings. The search panel opens from One Hand Operation+, the Search shortcut (touch and hold the icon) or the Foldbar search tile in Quick settings.",
                    ))
                    if (!s.facts.rooted) Hint(tr(
                        "Không root thì không đổi được cử chỉ vuốt xuống ở Màn hình chờ, không tắt hay xoá dữ liệu ứng dụng được, và lời nhắc lưu trong Foldbar.",
                        "Without root the Home screen swipe-down can't be changed, apps can't be disabled or cleared, and reminders are kept in Foldbar.",
                    ))
                }

                Section(tr("Quyền", "Permissions")) {
                    if (s.facts.rootGranted && !(s.contacts && s.sms && s.files && s.notifications)) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp)) {
                            FilledTonalButton(onClick = onGrantAll, Modifier.fillMaxWidth()) { Text(tr("Cấp tất cả bằng root", "Grant all with root")) }
                        }
                        RowDivider()
                    }
                    PermissionRow(tr("Danh bạ", "Contacts"), tr("Để tìm danh bạ", "To search contacts"), s.contacts) { onPermission(Manifest.permission.READ_CONTACTS) }
                    RowDivider()
                    PermissionRow(
                        tr("Tin nhắn", "Messages"),
                        if (s.sms) tr("Để tìm tin nhắn SMS", "To search SMS")
                        else tr(
                            "Nếu không bật được: Thông tin ứng dụng → ⋮ → Cho phép cài đặt bị hạn chế",
                            "If it won't turn on: App info → ⋮ → Allow restricted settings",
                        ),
                        s.sms,
                    ) { onPermission(Manifest.permission.READ_SMS) }
                    RowDivider()
                    PermissionRow(tr("Tệp", "Files"), tr("Quyền truy cập mọi tệp, để tìm tệp", "All files access, to search files"), s.files) {
                        onPermission(Manifest.permission.MANAGE_EXTERNAL_STORAGE)
                    }
                    RowDivider()
                    PermissionRow(tr("Thông báo", "Notifications"), tr("Cho lời nhắc và hẹn giờ", "For reminders and timers"), s.notifications) {
                        onPermission(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }

                Section(tr("Ứng dụng Samsung", "Samsung apps")) {
                    CheckRow(
                        "Samsung Reminder",
                        when {
                            !s.samsungReminder -> tr("Chưa cài; lời nhắc lưu trong Foldbar", "Not installed; reminders stay in Foldbar")
                            s.facts.rootGranted -> tr("/remind lưu lời nhắc vào đây", "/remind saves reminders here")
                            else -> tr("Cần root để lưu vào đây; không root thì lời nhắc lưu trong Foldbar", "Needs root to save here; without root reminders stay in Foldbar")
                        },
                        done = s.samsungReminder && s.facts.rootGranted,
                        action = if (!s.samsungReminder) tr("Tải về", "Get") else null,
                        onAction = { onOpen(storeIntent(SamsungReminder.PACKAGE)) },
                    )
                    RowDivider()
                    CheckRow(
                        tr("Đồng hồ", "Clock"),
                        if (s.clock) tr("/timer và /alarm dùng app Đồng hồ", "/timer and /alarm use the Clock app")
                        else tr("Chưa cài; /alarm cần app này, /timer kêu bằng thông báo của Foldbar", "Not installed; /alarm needs it, /timer rings with a Foldbar notification"),
                        done = s.clock,
                        action = if (!s.clock) tr("Tải về", "Get") else null,
                        onAction = { onOpen(storeIntent(ClockApp.SAMSUNG_CLOCK)) },
                    )
                }

                Button(onClick = onDone, Modifier.padding(horizontal = 16.dp, vertical = 24.dp).fillMaxWidth(), enabled = s.mode != null) {
                    Text(tr("Xong", "Done"))
                }
            }
        }
    }
}

@Composable
private fun ModeChoice(title: String, subtitle: String, onPick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onPick).padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        FilledTonalButton(onClick = onPick) { Text(tr("Chọn", "Choose")) }
    }
}

@Composable
private fun Hint(text: String) {
    Text(
        text,
        Modifier.padding(start = 36.dp, end = 24.dp, top = 8.dp),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun PermissionRow(title: String, subtitle: String, done: Boolean, onAction: () -> Unit) =
    CheckRow(title, subtitle, done, tr("Bật", "Turn on"), onAction)

/** A setup item: a green tick when done, otherwise a button that leads to where it is turned on. */
@Composable
private fun CheckRow(title: String, subtitle: String, done: Boolean, action: String?, onAction: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(enabled = !done && action != null, onClick = onAction).padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        when {
            done -> Icon(painterResource(R.drawable.ic_check), contentDescription = tr("Xong", "Done"), Modifier.size(26.dp), tint = MaterialTheme.colorScheme.primary)
            action != null -> FilledTonalButton(onClick = onAction) { Text(action) }
        }
    }
}
