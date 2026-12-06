package dev.foldbar.ui

import dev.foldbar.core.text.tr
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.dp
import dev.foldbar.core.search.SearchResult
import dev.foldbar.core.search.Source
import dev.foldbar.core.search.Target
import dev.foldbar.root.AppAction
import dev.foldbar.root.AppActions
import dev.foldbar.root.Availability
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** State and behaviour behind long-press on an app row (spec 5.5). */
class AppActionsController(
    private val context: Context,
    private val graph: Graph.Holder,
    private val vm: SearchViewModel,
    private val scope: CoroutineScope,
) {
    data class App(val result: SearchResult, val packageName: String, val label: String, val isSystem: Boolean)
    data class Sheet(val app: App, val actions: Map<AppAction, Availability>)
    data class Confirm(val app: App, val action: AppAction, val openAfter: Boolean = false)

    var sheet by mutableStateOf<Sheet?>(null)
        private set
    var confirm by mutableStateOf<Confirm?>(null)
        private set
    var undo by mutableStateOf<App?>(null)
        private set

    private fun appOf(result: SearchResult): App? {
        val target = result.target as? Target.App ?: return null
        if (result.source != Source.APP) return null
        return App(result, target.packageName, result.title, graph.apps.entry(target.packageName)?.isSystem ?: false)
    }

    fun longPress(result: SearchResult) {
        val app = appOf(result) ?: return
        scope.launch {
            sheet = Sheet(app, graph.actions.available(app.packageName, result.disabled, graph.rootAvailable()))
        }
    }

    /** Tapping a disabled app offers to turn it back on instead of failing to open it. */
    fun tapDisabled(result: SearchResult) {
        val app = appOf(result) ?: return
        scope.launch {
            if (graph.actions.isProtected(app.packageName) || !graph.rootAvailable()) {
                vm.showMessage(tr("${app.label} đang tắt. ${AppActions.NEEDS_ROOT} để bật lại.", "${app.label} is disabled. ${AppActions.NEEDS_ROOT} to enable it."))
            } else {
                confirm = Confirm(app, AppAction.ENABLE, openAfter = true)
            }
        }
    }

    fun choose(action: AppAction) {
        val current = sheet ?: return
        val availability = current.actions[action]
        sheet = null
        when (availability) {
            Availability.Enabled -> when (action) {
                AppAction.INFO -> start(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri(current.app)))
                AppAction.UNINSTALL, AppAction.CLEAR_DATA -> confirm = Confirm(current.app, action)
                AppAction.DISABLE, AppAction.ENABLE -> run(current.app, action)
            }
            Availability.SystemDialog -> start(Intent(Intent.ACTION_DELETE, packageUri(current.app)))
            else -> Unit
        }
    }

    fun confirmed() {
        val c = confirm ?: return
        confirm = null
        run(c.app, c.action, c.openAfter)
    }

    fun dismiss() {
        sheet = null
        confirm = null
    }

    fun undoDisable() {
        val app = undo ?: return
        undo = null
        run(app, AppAction.ENABLE)
    }

    private fun run(app: App, action: AppAction, openAfter: Boolean = false) {
        scope.launch {
            val result = graph.actions.perform(action, app.packageName, app.isSystem)
            if (!result.ok) {
                // spec 5.7: show what the command said, leave the row as it was
                vm.showMessage(result.output.ifBlank { tr("Lệnh không chạy được", "The command failed") })
                return@launch
            }
            graph.apps.refresh()
            if (action == AppAction.UNINSTALL) graph.usage.forget(app.result.key)
            undo = app.takeIf { action == AppAction.DISABLE }
            vm.refresh()
            if (openAfter) vm.onTap(app.result.copy(disabled = false))
        }
    }

    private fun packageUri(app: App) = Uri.parse("package:${app.packageName}")

    private fun start(intent: Intent) {
        try {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) {
            vm.showMessage(tr("Không mở được", "Couldn't open"))
        }
    }
}

private fun AppAction.label() = when (this) {
    AppAction.INFO -> tr("Thông tin ứng dụng", "App info")
    AppAction.DISABLE -> tr("Tắt ứng dụng", "Disable app")
    AppAction.ENABLE -> tr("Bật lại", "Enable")
    AppAction.UNINSTALL -> tr("Gỡ cài đặt", "Uninstall")
    AppAction.CLEAR_DATA -> tr("Xoá dữ liệu", "Clear data")
}

/** Row shown in the panel right after a disable. */
@Composable
fun UndoRow(c: AppActionsController) {
    val app = c.undo ?: return
    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(tr("Đã tắt ${app.label}", "${app.label} disabled"), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        TextButton(onClick = c::undoDisable) { Text(tr("Hoàn tác", "Undo")) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppActionsSheet(c: AppActionsController) {
    c.sheet?.let { sheet ->
        ModalBottomSheet(onDismissRequest = c::dismiss) {
            Column(Modifier.padding(bottom = 24.dp)) {
                Text(
                    sheet.app.label,
                    Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.titleMedium,
                )
                for ((action, availability) in sheet.actions) {
                    if (availability == Availability.Hidden) continue
                    val greyed = availability as? Availability.Greyed
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clickable(enabled = greyed == null) { c.choose(action) }
                            .alpha(if (greyed != null) 0.4f else 1f)
                            .padding(horizontal = 24.dp, vertical = 14.dp),
                    ) {
                        val destructive = action == AppAction.UNINSTALL || action == AppAction.CLEAR_DATA
                        Text(
                            action.label(),
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                        )
                        greyed?.let { Text(it.reason, style = MaterialTheme.typography.bodySmall) }
                    }
                }
            }
        }
    }

    c.confirm?.let { confirm ->
        val name = confirm.app.label
        val (title, body, button) = when (confirm.action) {
            AppAction.UNINSTALL -> Triple(tr("Gỡ $name?", "Uninstall $name?"), tr("Ứng dụng và toàn bộ dữ liệu của nó sẽ bị xoá. Không thể hoàn tác.", "The app and all of its data will be removed. This can't be undone."), tr("Gỡ", "Uninstall"))
            AppAction.CLEAR_DATA -> Triple(tr("Xoá dữ liệu của $name?", "Clear data for $name?"), tr("Tài khoản, cài đặt và mọi dữ liệu trong ứng dụng sẽ mất. Không thể hoàn tác.", "Accounts, settings and all data in the app will be lost. This can't be undone."), tr("Xoá dữ liệu", "Clear data"))
            else -> Triple(tr("Bật lại $name?", "Enable $name?"), tr("Ứng dụng đang tắt. Bật lại rồi mở.", "This app is disabled. Enable it, then open it."), tr("Bật", "Enable"))
        }
        AlertDialog(
            onDismissRequest = c::dismiss,
            title = { Text(title) },
            text = { Text(body) },
            confirmButton = { TextButton(onClick = c::confirmed) { Text(button) } },
            dismissButton = { TextButton(onClick = c::dismiss) { Text(tr("Huỷ", "Cancel")) } },
        )
    }
}
