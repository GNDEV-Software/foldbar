package dev.foldbar.ui

import android.content.Intent
import android.Manifest
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.KeyEvent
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
        vm = SearchViewModel(
            graph.sources.filter { it.source !in config.hiddenSources }, graph.usage, { Opener.open(this, it) },
            commands = CommandRegistry(listOf(RemindCommand(::addReminder))),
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
        startActivity(Intent(this, SettingsActivity::class.java))
        close()
    }

    override fun onDestroy() {
        vm.cancel()
        super.onDestroy()
    }

    override fun onResume() {
        super.onResume()
        vm.refresh() // a permission may have been granted or revoked while we were away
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
}
