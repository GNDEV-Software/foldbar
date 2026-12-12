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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.toShape
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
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
        // A soft glow in the phone's accent colour behind the hero, reaching up under the status bar.
        Box(
            Modifier.fillMaxWidth().height(420.dp).background(
                Brush.radialGradient(
                    listOf(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f), MaterialTheme.colorScheme.tertiary.copy(alpha = 0.06f), Color.Transparent),
                    center = Offset.Unspecified,
                    radius = 900f,
                ),
            ),
        )
        BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            // a phone without root never stores a mode: once set up it simply uses One Hand Operation+
            val mode = config.modeOverride ?: Mode.NO_ROOT.takeIf { config.setupDone }
            val sections: @Composable () -> Unit = {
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
                        StepSlider(
                            value = distance,
                            range = Config.MIN_SWIPE_DP..Config.MAX_SWIPE_DP,
                            step = 10,
                            enabled = config.swipeEnabled,
                            onMove = { distance = it },
                            onDone = { onChange(config.copy(swipeDistanceDp = it)) },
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
                    RowDivider()
                    SwitchRow(
                        tr("Mở ngay khi chỉ có một ứng dụng", "Open a lone app right away"),
                        tr("Khi kết quả chỉ có đúng một ứng dụng, Foldbar mở nó luôn mà không cần nhấn Enter", "When a search finds just one app and nothing else, Foldbar opens it without Enter"),
                        config.launchLoneApp,
                    ) { onChange(config.copy(launchLoneApp = it)) }
                    RowDivider()
                    var delay by remember(config.launchLoneAppDelayMs) { mutableStateOf(config.launchLoneAppDelayMs) }
                    Column(Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
                        Row {
                            Text(tr("Thời gian chờ trước khi mở", "Wait before opening"), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                            Text("$delay ms", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary)
                        }
                        Text(
                            tr("Gõ tiếp trong thời gian này thì Foldbar không mở ứng dụng", "Keep typing during this time and Foldbar won't open the app"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        StepSlider(
                            value = delay,
                            range = 0..Config.MAX_LONE_APP_DELAY_MS,
                            step = 50,
                            enabled = config.launchLoneApp,
                            onMove = { delay = it },
                            onDone = { onChange(config.copy(launchLoneAppDelayMs = it)) },
                        )
                        Row {
                            Text(tr("Ngay lập tức", "Instant"), Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${Config.MAX_LONE_APP_DELAY_MS} ms", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                Section(tr("Hiển thị", "Display")) {
                    ValueRow(tr("Ngôn ngữ", "Language"), config.language.label) { picking = "language" }
                    RowDivider()
                    ValueRow(tr("Kiểu phông chữ", "Font style"), config.font.label) { picking = "font" }
                    RowDivider()
                    ValueRow(tr("Kích thước phông chữ", "Font size"), config.textSize.label) { picking = "size" }
                    RowDivider()
                    var zoom by remember(config.searchZoom) { mutableStateOf(config.searchZoom) }
                    Column(Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
                        Row {
                            Text(tr("Cỡ bảng tìm kiếm", "Search panel size"), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                            Text("$zoom %", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary)
                        }
                        Text(
                            tr("Phóng to hoặc thu nhỏ cả ô tìm kiếm lẫn kết quả", "Makes the search box and its results larger or smaller"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        StepSlider(
                            value = zoom,
                            range = Config.MIN_ZOOM..Config.MAX_ZOOM,
                            step = 10,
                            onMove = { zoom = it },
                            onDone = { onChange(config.copy(searchZoom = it)) },
                        )
                        Row {
                            Text("${Config.MIN_ZOOM} %", Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${Config.MAX_ZOOM} %", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    RowDivider()
                    // dragging only moves the thumb; the setting is saved once, when the finger lifts
                    var blur by remember(config.blurPercent) { mutableStateOf(config.blurPercent) }
                    Column(Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
                        Row {
                            Text(tr("Độ mờ bảng tìm kiếm", "Search panel blur"), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                            Text("$blur %", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary)
                        }
                        Text(
                            tr(
                                "Ô tìm kiếm và kết quả làm mờ phần màn hình ngay sau chúng. 0 % là nền đặc, 100 % chỉ còn lớp mờ.",
                                "The search box and results blur the part of the screen right behind them. 0 % is solid, 100 % leaves only the blur.",
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        StepSlider(
                            value = blur,
                            range = 0..Config.MAX_BLUR_PERCENT,
                            step = 5,
                            onMove = { blur = it },
                            onDone = { onChange(config.copy(blurPercent = it)) },
                        )
                        Row {
                            Text(tr("Đặc", "Solid"), Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(tr("Trong suốt", "Clear"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                Section(tr("Trình kết nối", "Connectors")) {
                    Source.entries.filter { it.searchable }.forEachIndexed { i, source ->
                        if (i > 0) RowDivider()
                        SwitchRow(source.label(), null, source !in config.hiddenSources) { on ->
                            onChange(config.copy(hiddenSources = if (on) config.hiddenSources - source else config.hiddenSources + source))
                        }
                        if (source == Source.APP && Source.APP !in config.hiddenSources) {
                            RowDivider()
                            SwitchRow(
                                tr("Ẩn ứng dụng đã tắt", "Hide disabled apps"),
                                tr("Không hiện các ứng dụng đang bị tắt trong kết quả", "Leave apps that are switched off out of the results"),
                                config.hideDisabledApps,
                            ) { onChange(config.copy(hideDisabledApps = it)) }
                        }
                    }
                    RowDivider()
                    SwitchRow(
                        Source.TRANSLATE.label(),
                        tr(
                            "Dịch ngay điều bạn gõ (Anh ↔ Việt). Nội dung tìm kiếm được gửi tới Google Dịch.",
                            "Translates what you type (English ↔ Vietnamese). Your searches are sent to Google Translate.",
                        ),
                        config.translateEnabled,
                    ) { onChange(config.copy(translateEnabled = it)) }
                }

                UpdateSection(config.autoUpdateCheck) { onChange(config.copy(autoUpdateCheck = it)) }
            }
            // Unfolded, the inner screen is about 930 dp wide: the app splits in two, as large-screen apps
            // do, with the hero standing still on the left and the settings scrolling on the right.
            if (maxWidth >= TWO_PANE_WIDTH) {
                Row(Modifier.fillMaxSize()) {
                    Box(Modifier.weight(0.42f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                        Hero(mode, version, onSearch)
                    }
                    Column(
                        Modifier.weight(0.58f).fillMaxHeight().verticalScroll(rememberScrollState())
                            .padding(end = 24.dp, top = 8.dp, bottom = 32.dp),
                    ) { sections() }
                }
            } else {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                    Column(Modifier.widthIn(max = 640.dp).verticalScroll(rememberScrollState()).padding(bottom = 32.dp)) {
                        Hero(mode, version, onSearch)
                        sections()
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

/** The top of the app's main screen: the logo, the name, how Foldbar opens, and a way into search. */
@Composable
private fun Hero(mode: Mode?, version: String, onSearch: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    // A slowly turning Material "cookie" sits behind the logo, which breathes gently.
    val motion = rememberInfiniteTransition(label = "logo")
    val breath by motion.animateFloat(
        initialValue = 1f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(tween(2400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "breath",
    )
    val turn by motion.animateFloat(0f, 360f, infiniteRepeatable(tween(24_000, easing = androidx.compose.animation.core.LinearEasing)), label = "turn")
    Column(Modifier.fillMaxWidth().padding(top = 40.dp, bottom = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(contentAlignment = Alignment.Center) {
            Box(
                Modifier
                    .size(176.dp)
                    .graphicsLayer { rotationZ = turn }
                    .clip(androidx.compose.material3.MaterialShapes.Cookie12Sided.toShape())
                    .background(colors.primaryContainer),
            )
            AppLogo(Modifier.size(112.dp).scale(breath))
        }
        Text(
            "Foldbar",
            Modifier.padding(top = 16.dp),
            style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.SemiBold),
            color = colors.primary,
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
            Modifier.padding(top = 16.dp).clip(CircleShape).background(colors.secondaryContainer).padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(8.dp).background(if (mode != null) colors.primary else colors.error, CircleShape))
            Text(
                when (mode) {
                    Mode.ROOT -> tr("Vuốt xuống ở Màn hình chờ", "Swipe down on the Home screen")
                    Mode.NO_ROOT -> "One Hand Operation+"
                    null -> tr("Chưa thiết lập", "Not set up")
                },
                Modifier.padding(start = 8.dp),
                style = MaterialTheme.typography.labelLarge,
                color = colors.onSecondaryContainer,
            )
            Text(" · v$version", style = MaterialTheme.typography.labelLarge, color = colors.onSecondaryContainer.copy(alpha = 0.7f))
        }
        // A large filled button whose corners tighten while pressed (the Expressive press morph).
        val press = remember { MutableInteractionSource() }
        val pressed by press.collectIsPressedAsState()
        val corner by androidx.compose.animation.core.animateDpAsState(
            if (pressed) 16.dp else 40.dp,
            MaterialTheme.motionScheme.fastSpatialSpec(),
            label = "press",
        )
        androidx.compose.material3.Button(
            onClick = onSearch,
            modifier = Modifier.padding(top = 24.dp).heightIn(min = 64.dp),
            shape = RoundedCornerShape(corner),
            interactionSource = press,
            contentPadding = PaddingValues(horizontal = 32.dp),
        ) {
            Icon(painterResource(R.drawable.ic_tile), contentDescription = null, modifier = Modifier.size(24.dp))
            Text(tr("Mở tìm kiếm", "Open search"), Modifier.padding(start = 12.dp), style = MaterialTheme.typography.titleLarge)
        }
    }
}

/** The launcher icon, drawn the way the home screen shows it: the middle two thirds of its layers. */
@Composable
private fun AppLogo(modifier: Modifier) {
    BoxWithConstraints(
        modifier.shadow(12.dp, RoundedCornerShape(30)).clip(RoundedCornerShape(30)),
        contentAlignment = Alignment.Center,
    ) {
        val full = maxWidth * (108f / 72f)
        Image(painterResource(R.drawable.ic_launcher_background), null, Modifier.requiredSize(full))
        Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.requiredSize(full))
    }
}

/**
 * A titled group of rows, laid out as Material 3 Expressive lists are: each row its own rounded
 * block, large corners at the ends of the group, small ones where rows meet, a slim gap between.
 */
@Composable
internal fun Section(title: String, rows: @Composable () -> Unit) {
    Text(
        title,
        Modifier.padding(start = 32.dp, top = 28.dp, bottom = 10.dp),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
    )
    Column(
        Modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(SECTION_CORNER))
            .background(MaterialTheme.colorScheme.surfaceBright),
    ) { rows() }
}

/** Window width from which settings show as two panes (the unfolded inner screen). */
private val TWO_PANE_WIDTH = 840.dp

private val SECTION_CORNER = 24.dp
private val ROW_GAP = 3.dp
private val INNER_CORNER = 6.dp

/**
 * The gap between two rows of a [Section], in the page colour. Small concave corners are painted
 * into the rows on either side, so the rows read as separate rounded blocks.
 */
@Composable
internal fun RowDivider() {
    val page = MaterialTheme.colorScheme.surfaceContainer
    Box(
        Modifier.fillMaxWidth().height(ROW_GAP).drawBehind {
            val r = INNER_CORNER.toPx()
            val w = size.width
            val h = size.height
            drawRect(page)
            fun corner(cx: Float, cy: Float, x: Float, y: Float, start: Float) {
                // a square of side r at the corner, less the quarter circle that rounds it
                val path = androidx.compose.ui.graphics.Path().apply {
                    moveTo(x, y)
                    arcTo(androidx.compose.ui.geometry.Rect(Offset(cx, cy), r), start, 90f, false)
                    close()
                }
                drawPath(path, page)
            }
            // above the gap: the bottom corners of the row before
            corner(r, -r, 0f, 0f, 90f)
            corner(w - r, -r, w, 0f, 0f)
            // below the gap: the top corners of the row after
            corner(r, h + r, 0f, h, 180f)
            corner(w - r, h + r, w, h, 270f)
        },
    )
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
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            enabled = enabled,
            // a tick in the thumb when on, as Material You switches show it
            thumbContent = if (checked) {
                { Icon(painterResource(R.drawable.ic_check), contentDescription = null, modifier = Modifier.size(SwitchDefaults.IconSize)) }
            } else null,
        )
    }
}

/**
 * A slider in whole steps. Dragging only reports [onMove]; the value is handed to [onDone] once, when
 * the finger lifts, so a drag does not save the setting on every frame.
 */
@Composable
private fun StepSlider(value: Int, range: IntRange, step: Int, enabled: Boolean = true, onMove: (Int) -> Unit, onDone: (Int) -> Unit) {
    val ticks = (range.last - range.first) / step - 1
    val state = remember(range, step) { androidx.compose.material3.SliderState(value.toFloat(), ticks, range.first.toFloat()..range.last.toFloat()) }
    if (state.value.roundToInt() != value) state.value = value.toFloat()
    Slider(
        state = state,
        onValueChange = { v ->
            val snapped = ((v / step).roundToInt() * step).coerceIn(range)
            state.value = snapped.toFloat()
            onMove(snapped)
        },
        enabled = enabled,
        onValueChangeFinished = { onDone(state.value.roundToInt()) },
    )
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
