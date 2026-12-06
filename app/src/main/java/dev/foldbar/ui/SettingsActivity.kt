package dev.foldbar.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.foldbar.config.Config
import dev.foldbar.config.ConfigStore
import dev.foldbar.config.FontChoice
import dev.foldbar.config.TextSize
import dev.foldbar.core.search.Source
import kotlin.math.roundToInt

/** The owner's settings. Every change is saved at once; the panel reads them the next time it opens. */
class SettingsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val store = ConfigStore(this)
        setContent {
            var config by remember { mutableStateOf(store.load()) }
            FoldbarTheme(config) {
                SettingsScreen(config, onBack = ::finish) {
                    config = it
                    store.save(it)
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(config: Config, onBack: () -> Unit, onChange: (Config) -> Unit) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Column(
            Modifier
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .widthIn(max = 640.dp)
                .padding(bottom = 32.dp),
        ) {
            Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Cài đặt Foldbar", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                TextButton(onClick = onBack) { Text("Xong") }
            }

            Section("Cử chỉ")
            SwitchRow(
                "Vuốt xuống ở màn hình chính mở Foldbar",
                "Tắt thì vuốt xuống kéo bảng thông báo như cũ",
                config.swipeEnabled,
            ) { onChange(config.copy(swipeEnabled = it)) }
            Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                Text("Vuốt bao xa thì mở: ${config.swipeDistanceDp} dp", style = MaterialTheme.typography.bodyLarge)
                Text(
                    "Càng lớn càng phải kéo dài tay; vuốt ngắn hơn mức này thì không có gì xảy ra",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Slider(
                    value = config.swipeDistanceDp.toFloat(),
                    onValueChange = { onChange(config.copy(swipeDistanceDp = (it / 10).roundToInt() * 10)) },
                    valueRange = Config.MIN_SWIPE_DP.toFloat()..Config.MAX_SWIPE_DP.toFloat(),
                    enabled = config.swipeEnabled,
                )
            }
            SwitchRow(
                "Rê phím cách để chọn dòng",
                "Rê sang phải là xuống, sang trái là lên. Tắt thì rê phím cách dời con trỏ trong ô tìm như thường",
                config.spaceSwipeMoves,
            ) { onChange(config.copy(spaceSwipeMoves = it)) }
            SwitchRow(
                "Phím âm lượng chọn dòng lên/xuống",
                "Khi ô tìm đang mở; tắt thì phím âm lượng chỉnh âm lượng như thường",
                config.volumeKeysMove,
            ) { onChange(config.copy(volumeKeysMove = it)) }

            Section("Chữ")
            for (font in FontChoice.entries) {
                RadioRow(font.label, font == config.font) { onChange(config.copy(font = font)) }
            }
            HorizontalDivider(Modifier.padding(horizontal = 20.dp, vertical = 4.dp))
            for (size in TextSize.entries) {
                RadioRow("Cỡ chữ: ${size.label}", size == config.textSize) { onChange(config.copy(textSize = size)) }
            }

            Section("Tìm trong")
            SwitchRow("App", "Luôn bật", checked = true, enabled = false) {}
            for (source in Source.entries.filter { it != Source.APP }) {
                SwitchRow(source.label(), null, source !in config.hiddenSources) { on ->
                    onChange(config.copy(hiddenSources = if (on) config.hiddenSources - source else config.hiddenSources + source))
                }
            }
        }
    }
}

@Composable
private fun Section(title: String) {
    Text(
        title,
        Modifier.padding(start = 20.dp, top = 24.dp, bottom = 4.dp),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
    )
}

@Composable
private fun SwitchRow(title: String, subtitle: String?, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(enabled = enabled) { onChange(!checked) }.padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            subtitle?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        Switch(checked = checked, onCheckedChange = onChange, enabled = enabled)
    }
}

@Composable
private fun RadioRow(title: String, selected: Boolean, onSelect: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onSelect).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = onSelect)
        Text(title, style = MaterialTheme.typography.bodyLarge)
    }
}
