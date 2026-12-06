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
import dev.foldbar.core.setup.Mode
import dev.foldbar.config.TextSize
import dev.foldbar.core.search.Source
import kotlin.math.roundToInt
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign

/** The owner's settings. Every change is saved at once; the panel reads them the next time it opens. */
class SettingsActivity : ComponentActivity() {
    private val store by lazy { ConfigStore(this) }
    private var config by mutableStateOf(Config())

    /** Read again on return, since the setup screen may have changed the mode. */
    override fun onResume() {
        super.onResume()
        config = store.load()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            FoldbarTheme(config) {
                SettingsScreen(
                    config,
                    version = packageManager.getPackageInfo(packageName, 0).versionName.orEmpty(),
                    onSearch = { startActivity(android.content.Intent(this, SearchActivity::class.java)) },
                    onSetup = { startActivity(android.content.Intent(this, dev.foldbar.setup.SetupActivity::class.java)) },
                ) {
                    store.save(it)
                    config = store.load() // also switches the language shown
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(config: Config, version: String, onSearch: () -> Unit, onSetup: () -> Unit = {}, onChange: (Config) -> Unit) {
    var picking by remember { mutableStateOf<String?>(null) }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surfaceContainer) {
        // A soft brand-coloured glow behind the hero, reaching up under the status bar.
        Box(
            Modifier.fillMaxWidth().height(460.dp).background(
                Brush.radialGradient(
                    listOf(Indigo.copy(alpha = 0.28f), Purple.copy(alpha = 0.12f), Color.Transparent),
                    center = Offset.Unspecified,
                    radius = 900f,
                ),
            ),
        )
        Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 640.dp).verticalScroll(rememberScrollState()).padding(bottom = 32.dp)) {
                Hero(config.modeOverride, version, onSearch)

                Section(tr("Cách mở", "How it opens")) {
                    ValueRow(
                        if (config.modeOverride == Mode.ROOT) tr("Vuốt xuống ở Màn hình chờ", "Swipe down on the Home screen") else "One Hand Operation+",
                        tr("Thiết lập, quyền và cách mở Foldbar", "Setup, permissions and how Foldbar opens"),
                    ) { onSetup() }
                }

                if (config.modeOverride == Mode.ROOT) Section(tr("Cử chỉ", "Gestures")) {
                    SwitchRow(
                        tr("Vuốt xuống để mở Foldbar", "Swipe down to open Foldbar"),
                        tr("Vuốt xuống trên Màn hình chờ. Khi tắt, thao tác này mở bảng thông báo.", "Swipe down on the Home screen. When off, this gesture opens the notification panel."),
                        config.swipeEnabled,
                    ) { onChange(config.copy(swipeEnabled = it)) }
                    RowDivider()
                    Column(Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
                        // dragging only moves the thumb; the setting is saved once, when the finger lifts
                        var distance by remember(config.swipeDistanceDp) { mutableStateOf(config.swipeDistanceDp) }
                        Row {
                            Text(tr("Khoảng cách vuốt", "Swipe distance"), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                            Text("$distance dp", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary)
                        }
                        Text(
                            tr("Quãng đường tối thiểu cần vuốt để mở Foldbar", "How far you need to swipe before Foldbar opens"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Slider(
                            value = distance.toFloat(),
                            onValueChange = { distance = (it / 10).roundToInt() * 10 },
                            onValueChangeFinished = { onChange(config.copy(swipeDistanceDp = distance)) },
                            valueRange = Config.MIN_SWIPE_DP.toFloat()..Config.MAX_SWIPE_DP.toFloat(),
                            enabled = config.swipeEnabled,
                        )
                        Row {
                            Text(tr("Ngắn", "Short"), Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(tr("Dài", "Long"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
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

private val Indigo = Color(0xFF4F46E5)
private val Purple = Color(0xFF9333EA)

/** The top of the app's main screen: the logo, the name, how Foldbar opens, and a way into search. */
@Composable
private fun Hero(mode: Mode?, version: String, onSearch: () -> Unit) {
    // The logo breathes gently, a small sign of life on an otherwise still page.
    val breath by rememberInfiniteTransition(label = "logo").animateFloat(
        initialValue = 1f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(tween(2400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "breath",
    )
    Column(Modifier.fillMaxWidth().padding(top = 48.dp, bottom = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(contentAlignment = Alignment.Center) {
            Box(
                Modifier.size(180.dp).scale(breath).background(
                    Brush.radialGradient(listOf(Purple.copy(alpha = 0.35f), Color.Transparent)),
                    CircleShape,
                ),
            )
            AppLogo(Modifier.size(112.dp).scale(breath))
        }
        Text(
            "Foldbar",
            Modifier.padding(top = 12.dp),
            style = MaterialTheme.typography.displaySmall.copy(
                brush = Brush.linearGradient(listOf(Indigo, Purple)),
                fontWeight = FontWeight.SemiBold,
            ),
        )
        Text(
            tr("Tìm mọi thứ trên máy, chỉ một cú vuốt", "Everything on your phone, one swipe away"),
            Modifier.padding(top = 4.dp, start = 32.dp, end = 32.dp),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        // How Foldbar opens on this phone, as a small status chip.
        Row(
            Modifier.padding(top = 16.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceBright).padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(8.dp).background(if (mode != null) Color(0xFF22C55E) else Color(0xFFF59E0B), CircleShape))
            Text(
                when (mode) {
                    Mode.ROOT -> tr("Vuốt xuống ở Màn hình chờ", "Swipe down on the Home screen")
                    Mode.NO_ROOT -> "One Hand Operation+"
                    null -> tr("Chưa thiết lập", "Not set up")
                },
                Modifier.padding(start = 8.dp),
                style = MaterialTheme.typography.labelLarge,
            )
            Text(" · v$version", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Row(
            Modifier
                .padding(top = 24.dp)
                .clip(CircleShape)
                .background(Brush.horizontalGradient(listOf(Indigo, Purple)))
                .clickable(onClick = onSearch)
                .padding(horizontal = 28.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(painterResource(R.drawable.ic_tile), contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
            Text(tr("Mở tìm kiếm", "Open search"), Modifier.padding(start = 10.dp), color = Color.White, style = MaterialTheme.typography.titleMedium)
        }
    }
}

/** The launcher icon, drawn the way the home screen shows it: the middle two thirds of its layers. */
@Composable
private fun AppLogo(modifier: Modifier) {
    BoxWithConstraints(
        modifier.shadow(16.dp, RoundedCornerShape(30), ambientColor = Purple, spotColor = Purple).clip(RoundedCornerShape(30)),
        contentAlignment = Alignment.Center,
    ) {
        val full = maxWidth * (108f / 72f)
        Image(painterResource(R.drawable.ic_launcher_background), null, Modifier.requiredSize(full))
        Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.requiredSize(full))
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
