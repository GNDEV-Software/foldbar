package dev.foldbar.ui

import android.content.Intent
import android.Manifest
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.content.ClipData
import android.content.ClipboardManager
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CameraCharacteristics
import android.os.Handler
import android.os.Looper
import android.provider.AlarmClock
import dev.foldbar.command.ActionCommand
import dev.foldbar.command.AlarmCommand
import dev.foldbar.command.CalcCommand
import dev.foldbar.command.Commands
import dev.foldbar.command.TimerCommand
import dev.foldbar.core.text.tr
import dev.foldbar.setup.SetupActivity
import dev.foldbar.remind.ClockApp
import dev.foldbar.remind.SamsungReminder
import dev.foldbar.remind.storeIntent
import kotlinx.coroutines.launch
import android.view.KeyEvent
import android.view.View
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.ui.graphics.toArgb
import android.view.ViewGroup
import android.widget.FrameLayout
import dev.foldbar.config.Config
import dev.foldbar.config.ConfigStore
import androidx.activity.result.contract.ActivityResultContracts
import dev.foldbar.core.search.Source
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import dev.foldbar.core.search.SearchResult
import dev.foldbar.command.CommandRegistry
import dev.foldbar.command.RemindCommand
import dev.foldbar.remind.Reminder
import dev.foldbar.remind.Reminders
import dev.foldbar.search.Opener
import android.content.pm.PackageManager
import java.time.LocalDateTime
import java.time.ZoneId

class SearchActivity : ComponentActivity() {
    private lateinit var vm: SearchViewModel
    private var config = Config()
    /** True while the notification permission dialog is up after a reminder was saved; closing waits for it. */
    private var closeAfterPermission = false
    private var askingPermission by mutableStateOf(false)
    private val askPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        askingPermission = false
        if (closeAfterPermission) close() else vm.refresh()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val graph = Graph.get(this)
        config = ConfigStore(this).load()
        if (!config.setupDone) {
            startActivity(Intent(this, SetupActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            finish()
            return
        }
        graph.scope.launch { graph.rootAvailable() } // learn early whether root can reach Samsung Reminder
        graph.apps.hideDisabled = config.hideDisabledApps
        dev.foldbar.update.Updater.checkNowAndThen(this, config.autoUpdateCheck)
        watchFold()
        if (config.blurPercent > 0) {
            // Only the panel is blurred, never the whole screen: a bare view sits right under the
            // panel, kept to its size and corners, and One UI blurs whatever lies behind that view.
            window.decorView.post {
                if (isFinishing || isDestroyed) return@post
                val content = findViewById<ViewGroup>(android.R.id.content)
                val view = newBlurView()
                content.addView(view, 0, FrameLayout.LayoutParams(0, 0))
                val corner = PANEL_CORNER_DP * resources.displayMetrics.density * config.searchZoom / 100f
                // extras only for tuning the look from adb; normal launches use the defaults
                val preset = intent.getStringExtra("blur_preset")?.takeIf { it != "NONE" }
                val tint = intent.getFloatExtra("glass_tint", GLASS_TINT)
                blurOn = SamsungBlur.apply(view, intent.getIntExtra("blur_radius", SAMSUNG_BLUR_RADIUS), glassTint(tint), corner, preset)
                if (blurOn) {
                    blurView = view
                    // the panel may have reported where it is before this view existed
                    lastBounds?.let(::placeBlur)
                } else {
                    content.removeView(view)
                }
            }
        }
        vm = SearchViewModel(
            graph.sources.filter { it.source !in config.hiddenSources } + listOfNotNull(graph.translate.takeIf { config.translateEnabled }),
            graph.usage,
            { Opener.open(this, it) },
            autoLaunchSingle = config.launchLoneApp,
            autoLaunchDelayMs = config.launchLoneAppDelayMs.toLong(),
            commands = CommandRegistry(
                listOf(
                    RemindCommand({ if (useSamsungReminder()) "Samsung Reminder" else null }, ::remind),
                    TimerCommand(
                        clockTimer = { sec, label -> ClockApp.canSetTimer(this) && start(ClockApp.timerIntent(sec, label)) },
                        hasClock = { ClockApp.canSetTimer(this) },
                        addReminder = ::addReminder,
                    ),
                    AlarmCommand(
                        { h, m, msg -> start(ClockApp.alarmIntent(h, m, msg)) },
                        clockMissing = { !ClockApp.canSetAlarm(this) },
                        installClock = { start(storeIntent(ClockApp.SAMSUNG_CLOCK)) },
                    ),
                    CalcCommand(::copy),
                    Commands.web(::openLink),
                    Commands.map(::openLink),
                    Commands.youtube(::openLink),
                    Commands.translate(::openLink),
                    ActionCommand("flash", { tr("Bật / tắt đèn pin", "Flashlight on / off") }, { "" }, ::toggleTorch),
                    ActionCommand("settings", { tr("Cài đặt Foldbar", "Foldbar settings") }, { "" }) { openSettings(); false },
                ),
            ),
            reminders = { Reminders.store(this).all() },
        )

        setContent {
            FoldbarTheme(config) {
                val state by vm.state.collectAsState()
                LaunchedEffect(state.finished) { if (state.finished && !closeAfterPermission) close() }
                val scope = rememberCoroutineScope()
                val actions = remember { AppActionsController(this, graph, vm, scope) }
                val tap: (SearchResult) -> Unit = { if (it.disabled) actions.tapDisabled(it) else vm.onTap(it) }
                SearchScreen(
                    state = state,
                    onQuery = vm::onQuery,
                    onSubmit = {
                        val first = state.results.getOrNull(state.selected)
                        if (first?.disabled == true) actions.tapDisabled(first) else vm.onSubmit()
                    },
                    onTap = tap,
                    onLongPress = actions::longPress,
                    onDismiss = ::close,
                    onGrant = ::grant,
                    onMove = vm::onMove,
                    onSettings = ::openSettings,
                    cursorMoves = config.spaceSwipeMoves,
                    blur = blurOn,
                    panelAlpha = config.panelAlpha,
                    onPanelBounds = ::placeBlur,
                    zoom = config.searchZoom / 100f,
                    keepOut = keepOut,
                    closeWhenKeyboardHides = actions.sheet == null && actions.confirm == null && !askingPermission,
                    onDeleteReminder = ::deleteReminder,
                    extraRows = { UndoRow(actions) },
                )
                AppActionsSheet(actions)
            }
        }
    }

    /** Opened again while still alive: a fresh launch starts empty. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // Settings changed since this panel was built (font, sources, keys): build it again.
        if (ConfigStore(this).load() != config) return recreate()
        vm.onQuery("")
    }

    /** Volume keys move the selection: reachable with a thumb while the keyboard is up. */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val delta = when (event.keyCode) {
            KeyEvent.KEYCODE_VOLUME_DOWN -> 1
            KeyEvent.KEYCODE_VOLUME_UP -> -1
            else -> 0
        }
        if (delta == 0 || !config.volumeKeysMove) return super.dispatchKeyEvent(event)
        if (event.action == KeyEvent.ACTION_DOWN) vm.onMove(delta)
        return true
    }

    private fun openSettings() {
        startActivity(Intent(this, SettingsActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        close()
    }

    private var blurOn by mutableStateOf(false)

    /** Pixels to keep clear on each side of the window, so the panel stays off a half-open fold. */
    private var keepOut by mutableStateOf(dev.foldbar.core.fold.Area(0, 0, 0, 0))

    /** Follows the fold through Jetpack WindowManager for as long as the panel is on screen. */
    private fun watchFold() {
        lifecycleScope.launch {
            repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
                androidx.window.layout.WindowInfoTracker.getOrCreate(this@SearchActivity)
                    .windowLayoutInfo(this@SearchActivity)
                    .collect { info ->
                        val w = androidx.window.layout.WindowMetricsCalculator.getOrCreate()
                            .computeCurrentWindowMetrics(this@SearchActivity).bounds
                        val window = dev.foldbar.core.fold.Area(w.left, w.top, w.right, w.bottom)
                        val fold = info.displayFeatures.filterIsInstance<androidx.window.layout.FoldingFeature>().firstOrNull()?.let { f ->
                            dev.foldbar.core.fold.Fold(
                                dev.foldbar.core.fold.Area(f.bounds.left, f.bounds.top, f.bounds.right, f.bounds.bottom),
                                vertical = f.orientation == androidx.window.layout.FoldingFeature.Orientation.VERTICAL,
                                halfOpen = f.state == androidx.window.layout.FoldingFeature.State.HALF_OPENED,
                            )
                        }
                        val area = dev.foldbar.core.fold.panelArea(window, fold)
                        keepOut = dev.foldbar.core.fold.Area(area.left - window.left, area.top - window.top, window.right - area.right, window.bottom - area.bottom)
                    }
            }
        }
    }
    private var blurView: View? = null
    private var lastBounds: androidx.compose.ui.geometry.Rect? = null

    /**
     * The blur is tinted with the theme's panel colour, so at 100 % the panel is frosted glass in the
     * phone's colours rather than raw wallpaper, and text on it keeps its contrast.
     */
    private fun glassTint(alpha: Float): Int {
        val scheme = if (isDark()) androidx.compose.material3.dynamicDarkColorScheme(this) else androidx.compose.material3.dynamicLightColorScheme(this)
        return scheme.surfaceContainer.copy(alpha = alpha).toArgb()
    }

    private fun isDark() = resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK ==
        android.content.res.Configuration.UI_MODE_NIGHT_YES

    /** Keeps the blur view exactly under the panel as it animates in and grows with the results. */
    private fun placeBlur(bounds: androidx.compose.ui.geometry.Rect) {
        lastBounds = bounds
        val view = blurView ?: return
        // Compose reports this in the middle of a layout pass, when a resize request can be dropped -
        // and on the last frame of the shrink there is no later frame to catch up. So the move is
        // posted, and the newest bounds win.
        if (blurMovePending) return
        blurMovePending = true
        view.post {
            blurMovePending = false
            val b = lastBounds ?: return@post
            val lp = view.layoutParams as FrameLayout.LayoutParams
            val w = b.width.toInt()
            val h = b.height.toInt()
            val x = b.left.toInt()
            val y = b.top.toInt()
            if (lp.width == w && lp.height == h && lp.leftMargin == x && lp.topMargin == y) return@post
            lp.width = w
            lp.height = h
            lp.leftMargin = x
            lp.topMargin = y
            view.layoutParams = lp
            // One UI redraws the blur only when the view itself is drawn again
            view.invalidate()
        }
    }


    /** Drawn like any view, so One UI refreshes the blurred area whenever it moves or resizes. */
    private fun newBlurView() = View(this).apply { setWillNotDraw(false) }



    private var blurMovePending = false

    override fun onDestroy() {
        if (::vm.isInitialized) vm.cancel()
        super.onDestroy()
    }

    override fun onResume() {
        super.onResume()
        if (::vm.isInitialized) vm.refresh() // a permission may have been granted or revoked while we were away
    }

    private fun grant(source: Source) {
        val permission = Graph.get(this).sources.firstOrNull { it.source == source }?.missingPermission() ?: return vm.refresh()
        if (permission == Manifest.permission.MANAGE_EXTERNAL_STORAGE) {
            startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:$packageName")))
        } else {
            launchPermission(permission)
        }
    }

    private fun addReminder(text: String, at: LocalDateTime) {
        val reminder = Reminders.store(this).add(text, at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli())
        Reminders.scheduler(this).schedule(reminder)
        if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            closeAfterPermission = true
            launchPermission(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun copy(text: String) {
        getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Foldbar", text))
    }

    /** Hands a link to whichever app opens it. False (and a message) when none does. */
    private fun openLink(link: String): Boolean = start(Intent(Intent.ACTION_VIEW, Uri.parse(link)))

    /** Samsung Reminder takes the reminder when root can reach it; otherwise Foldbar keeps it. */
    private fun useSamsungReminder() = Graph.get(this).rootKnown && SamsungReminder.installed(this)

    private fun remind(text: String, at: LocalDateTime) {
        val graph = Graph.get(this)
        // Root not confirmed yet (the panel just opened) still waits for the answer when Samsung Reminder is there.
        if (!SamsungReminder.installed(this) || (!graph.rootKnown && !graph.rootMayExist(this))) return addReminder(text, at)
        val app = applicationContext
        // the panel closes at once; if Samsung Reminder refuses, Foldbar keeps the reminder instead
        graph.scope.launch {
            if (!(graph.rootAvailable() && SamsungReminder.create(app, text, at))) {
                val r = Reminders.store(app).add(text, at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli())
                Reminders.scheduler(app).schedule(r)
            }
        }
    }

    private fun start(intent: Intent): Boolean = try {
        startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (e: Exception) {
        vm.showMessage(tr("Không có ứng dụng nào mở được mục này", "No app can open this"))
        false
    }

    /** Flips the torch: asks the camera service for its current state, then sets the opposite. */
    private fun toggleTorch(): Boolean = try {
        val cameras = applicationContext.getSystemService(CameraManager::class.java)
        // the back camera's flash; Android reports a torch's state only to a registered callback
        val id = cameras.cameraIdList.first { id ->
            val c = cameras.getCameraCharacteristics(id)
            c.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true &&
                c.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
        }
        val main = Handler(Looper.getMainLooper())
        val callback = object : CameraManager.TorchCallback() {
            override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                if (cameraId != id) return
                cameras.unregisterTorchCallback(this)
                runCatching { cameras.setTorchMode(cameraId, !enabled) }
            }
        }
        cameras.registerTorchCallback(callback, main)
        // registration answers at once; if it never does (camera busy), don't keep the callback forever
        main.postDelayed({ cameras.unregisterTorchCallback(callback) }, 1_000)
        true
    } catch (e: Exception) {
        vm.showMessage(tr("Không bật được đèn pin", "Couldn't switch the flashlight"))
        false
    }

    private fun deleteReminder(reminder: Reminder) {
        Reminders.scheduler(this).cancel(reminder.id)
        Reminders.store(this).remove(reminder.id)
        vm.refresh()
    }

    private fun launchPermission(permission: String) {
        askingPermission = true
        askPermission.launch(permission)
    }

    private fun close() {
        finish()
        overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
    }

    private companion object {
        /** In pixels; strong enough that the screen behind reads as colour, not content. */
        /** The panel's corner radius, which the blur under it follows. */
        const val PANEL_CORNER_DP = 32f
        /**
         * Strength of the theme tint inside the glass. Measured on the phone over the app drawer at
         * 100 %: with glassText this keeps every line of text at 4.8:1 or better while icons behind
         * stay visible as soft shapes.
         */
        const val GLASS_TINT = 0.45f
        /**
         * Light enough that shapes behind the panel still read through it, as on ColorOS. One UI's
         * frosted-glass presets were tried and dropped: they force a heavy blur whatever the radius.
         */
        const val SAMSUNG_BLUR_RADIUS = 50
    }
}
