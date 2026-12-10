package dev.foldbar.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.foldbar.core.text.tr
import dev.foldbar.update.UpdateState
import dev.foldbar.update.Updater
import kotlinx.coroutines.launch

/** The settings card for updates: the version, a check button, and installing a newer release. */
@Composable
internal fun UpdateSection(autoCheck: Boolean, onAutoCheck: (Boolean) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by Updater.state.collectAsState()
    // opening settings (also from the update notification) looks again, when automatic checks are on
    LaunchedEffect(Unit) {
        if (autoCheck && (state is UpdateState.Idle || state is UpdateState.Failed)) Updater.check(context)
    }
    Section(tr("Cập nhật", "Updates")) {
        val current = Updater.currentVersion(context)
        val busy = state is UpdateState.Checking || state is UpdateState.Downloading || state is UpdateState.Installing
        Column(
            Modifier.fillMaxWidth()
                .clickable(enabled = !busy && state !is UpdateState.Available) { scope.launch { Updater.check(context) } }
                .padding(horizontal = 20.dp, vertical = 14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(tr("Phiên bản $current", "Version $current"), style = MaterialTheme.typography.bodyLarge)
                    Text(
                        statusText(state),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (state is UpdateState.Failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                val release = when (val s = state) {
                    is UpdateState.Available -> s.release
                    is UpdateState.Failed -> s.release
                    else -> null
                }
                if (release != null) {
                    Button(onClick = { scope.launch { Updater.install(context, release) } }) {
                        Text(tr("Cập nhật", "Update"))
                    }
                }
            }
            (state as? UpdateState.Downloading)?.let { d ->
                if (d.percent >= 0) {
                    LinearProgressIndicator(progress = { d.percent / 100f }, Modifier.fillMaxWidth().padding(top = 10.dp))
                } else {
                    LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 10.dp))
                }
            }
            (state as? UpdateState.Available)?.release?.notes?.takeIf { it.isNotBlank() }?.let {
                Text(it.take(600), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodySmall)
            }
        }
        RowDivider()
        SwitchRow(
            tr("Tự động kiểm tra cập nhật", "Check for updates automatically"),
            tr("Mỗi ngày một lần, Foldbar xem có bản mới trên GitHub không và báo bằng thông báo", "Once a day Foldbar looks for a new release on GitHub and tells you with a notification"),
            autoCheck,
            onChange = onAutoCheck,
        )
    }
}

private fun statusText(state: UpdateState): String = when (state) {
    UpdateState.Idle -> tr("Chạm để kiểm tra cập nhật", "Tap to check for updates")
    UpdateState.Checking -> tr("Đang kiểm tra…", "Checking…")
    UpdateState.UpToDate -> tr("Bạn đang dùng bản mới nhất", "You have the latest version")
    is UpdateState.Available -> tr("Có bản mới: ${state.release.version}", "New version: ${state.release.version}")
    is UpdateState.Downloading -> tr("Đang tải ${state.release.version}…", "Downloading ${state.release.version}…") +
        if (state.percent >= 0) " ${state.percent} %" else ""
    is UpdateState.Installing -> tr("Đang cài đặt…", "Installing…")
    is UpdateState.Failed -> state.message
}
