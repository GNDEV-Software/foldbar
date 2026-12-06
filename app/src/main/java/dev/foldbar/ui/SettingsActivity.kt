package dev.foldbar.ui

import dev.foldbar.core.text.tr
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
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import dev.foldbar.R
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
import dev.foldbar.config.Language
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
                SettingsScreen(config, onBack = ::finish, onSetup = { startActivity(android.content.Intent(this, dev.foldbar.setup.SetupActivity::class.java)) }, onIconChanged = { dev.foldbar.setup.IconRefresh.poke(this) }) {
                    store.save(it)
                    config = store.load() // also switches the language shown
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(config: Config, onBack: () -> Unit, onSetup: () -> Unit = {}, onIconChanged: () -> Unit = {}, onChange: (Config) -> Unit) {
    var picking by remember { mutableStateOf<String?>(null) }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surfaceContainer) {
        Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 640.dp).verticalScroll(rememberScrollState()).padding(bottom = 32.dp)) {
                Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 16.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        painterResource(R.drawable.ic_back),
                        contentDescription = tr("Quay lại", "Back"),
                        modifier = Modifier.clip(CircleShape).clickable(onClick = onBack).padding(12.dp).size(24.dp),
                    )
                    Text(tr("Cài đặt Foldbar", "Foldbar settings"), Modifier.padding(start = 4.dp), style = MaterialTheme.typography.titleLarge)
                }

                Section(tr("Cử chỉ", "Gestures")) {
                    SwitchRow(
                        tr("Vuốt xuống để mở Foldbar", "Swipe down to open Foldbar"),
                        tr("Vuốt xuống trên Màn hình chờ. Khi tắt, thao tác này mở bảng thông báo.", "Swipe down on the Home screen. When off, this gesture opens the notification panel."),
                        config.swipeEnabled,
                    ) { onChange(config.copy(swipeEnabled = it)) }
                    RowDivider()
                    Column(Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
                        Row {
                            Text(tr("Khoảng cách vuốt", "Swipe distance"), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                            Text("${config.swipeDistanceDp} dp", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary)
                        }
                        Text(
                            tr("Quãng đường tối thiểu cần vuốt để mở Foldbar", "How far you need to swipe before Foldbar opens"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Slider(
                            value = config.swipeDistanceDp.toFloat(),
                            onValueChange = { onChange(config.copy(swipeDistanceDp = (it / 10).roundToInt() * 10)) },
                            valueRange = Config.MIN_SWIPE_DP.toFloat()..Config.MAX_SWIPE_DP.toFloat(),
                            enabled = config.swipeEnabled,
                        )
                        Row {
                            Text(tr("Ngắn", "Short"), Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(tr("Dài", "Long"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                Section(tr("Thiết lập", "Setup")) {
                    ValueRow(tr("Thiết lập và quyền", "Setup and permissions"), tr("Cách mở Foldbar, quyền truy cập", "How Foldbar opens, access permissions")) { onSetup() }
                    RowDivider()
                    SwitchRow(
                        tr("Ẩn biểu tượng khi có module", "Hide the icon with the module"),
                        tr("Khi module chạy trong One UI Home, Foldbar không hiện ở màn hình Ứng dụng", "While the module runs in One UI Home, Foldbar is left out of the Apps screen"),
                        config.hideIconWithModule,
                    ) { onChange(config.copy(hideIconWithModule = it)); onIconChanged() }
                }

                Section(tr("Chọn kết quả", "Result selection")) {
                    SwitchRow(
                        tr("Vuốt trên phím cách", "Swipe on the space bar"),
                        tr("Vuốt sang phải để chọn kết quả bên dưới, sang trái để chọn kết quả bên trên", "Swipe right to select the next result, left to select the previous one"),
                        config.spaceSwipeMoves,
                    ) { onChange(config.copy(spaceSwipeMoves = it)) }
                    RowDivider()
                    SwitchRow(
                        tr("Phím âm lượng", "Volume keys"),
                        tr("Dùng phím tăng, giảm âm lượng để chọn kết quả khi Foldbar đang mở", "Use the volume up and down keys to select a result while Foldbar is open"),
                        config.volumeKeysMove,
                    ) { onChange(config.copy(volumeKeysMove = it)) }
                }

                Section(tr("Hiển thị", "Display")) {
                    ValueRow(tr("Ngôn ngữ", "Language"), config.language.label) { picking = "language" }
                    RowDivider()
                    ValueRow(tr("Kiểu phông chữ", "Font style"), config.font.label) { picking = "font" }
                    RowDivider()
                    ValueRow(tr("Kích thước phông chữ", "Font size"), config.textSize.label) { picking = "size" }
                }

                Section(tr("Nguồn tìm kiếm", "Search sources")) {
                    SwitchRow(tr("Ứng dụng", "Apps"), tr("Luôn bật", "Always on"), checked = true, enabled = false) {}
                    for (source in Source.entries.filter { it != Source.APP }) {
                        RowDivider()
                        SwitchRow(source.label(), null, source !in config.hiddenSources) { on ->
                            onChange(config.copy(hiddenSources = if (on) config.hiddenSources - source else config.hiddenSources + source))
                        }
                    }
                }
            }
        }
    }
    when (picking) {
        "language" -> ChoiceDialog(tr("Ngôn ngữ", "Language"), Language.entries, config.language, { it.label }, { picking = null }) {
            onChange(config.copy(language = it))
        }
        "font" -> ChoiceDialog(tr("Kiểu phông chữ", "Font style"), FontChoice.entries, config.font, { it.label }, { picking = null }) {
            onChange(config.copy(font = it))
        }
        "size" -> ChoiceDialog(tr("Kích thước phông chữ", "Font size"), TextSize.entries, config.textSize, { it.label }, { picking = null }) {
            onChange(config.copy(textSize = it))
        }
    }
}

/** A titled group of rows on one rounded card, as in the system settings. */
@Composable
internal fun Section(title: String, rows: @Composable () -> Unit) {
    Text(
        title,
        Modifier.padding(start = 36.dp, top = 24.dp, bottom = 8.dp),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Column(
        Modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(MaterialTheme.colorScheme.surfaceBright),
    ) { rows() }
}

@Composable
internal fun RowDivider() {
    HorizontalDivider(Modifier.padding(horizontal = 20.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
}

@Composable
internal fun SwitchRow(title: String, subtitle: String?, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(enabled = enabled) { onChange(!checked) }.padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            subtitle?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        Switch(checked = checked, onCheckedChange = onChange, enabled = enabled)
    }
}

/** A row that shows the current value and opens a list to pick another. */
@Composable
internal fun ValueRow(title: String, value: String, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 14.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        Text(value, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun <T> ChoiceDialog(title: String, options: List<T>, current: T, label: (T) -> String, onClose: () -> Unit, onPick: (T) -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(title) },
        text = {
            Column {
                for (option in options) {
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onPick(option); onClose() },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = option == current, onClick = { onPick(option); onClose() })
                        Text(label(option), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text(tr("Huỷ", "Cancel")) } },
    )
}
