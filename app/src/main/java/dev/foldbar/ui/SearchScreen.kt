package dev.foldbar.ui

import dev.foldbar.core.text.tr
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import kotlinx.coroutines.delay
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.DeviceFontFamilyName
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import dev.foldbar.R
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import dev.foldbar.config.Config
import dev.foldbar.core.text.CursorPad
import dev.foldbar.config.FontChoice
import dev.foldbar.config.TextSize
import dev.foldbar.command.Command
import dev.foldbar.command.RemindCommand
import dev.foldbar.core.search.SearchResult
import dev.foldbar.core.search.closesOnKeyboardHide
import dev.foldbar.remind.Reminder
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import dev.foldbar.core.search.Source
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned

fun Source.label(): String = when (this) {
    Source.APP -> tr("Ứng dụng", "Apps")
    Source.SETTING -> tr("Cài đặt", "Settings")
    Source.CONTACT -> tr("Danh bạ", "Contacts")
    Source.MESSAGE -> tr("Tin nhắn", "Messages")
    Source.FILE -> tr("Tệp", "Files")
    Source.WEB -> "Web"
    Source.CALC -> tr("Máy tính", "Calculator")
    Source.TRANSLATE -> tr("Dịch", "Translate")
}

@Composable
fun FoldbarTheme(config: Config = Config(), content: @Composable () -> Unit) {
    val context = LocalContext.current
    val dark = isSystemInDarkTheme()
    val colors = remember(dark) { if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context) }
    val typography = remember(config.font, config.textSize) { typographyFor(config.font, config.textSize) }
    // Material 3 Expressive: the wallpaper's colours, springy motion, and the expressive component shapes
    androidx.compose.material3.MaterialExpressiveTheme(
        colorScheme = colors,
        motionScheme = androidx.compose.material3.MotionScheme.expressive(),
        typography = typography,
        content = content,
    )
}

private fun familyFor(font: FontChoice): FontFamily = when (font) {
    // Samsung's own UI font; apps get Roboto unless they ask for this family by name.
    // On a device without it every weight falls through to the default font.
    FontChoice.ONE_UI -> FontFamily(
        listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold)
            .map { Font(DeviceFontFamilyName("sec"), weight = it) },
    )
    FontChoice.ROBOTO -> FontFamily.SansSerif
    FontChoice.SERIF -> FontFamily.Serif
    FontChoice.MONO -> FontFamily.Monospace
}

private fun typographyFor(font: FontChoice, size: TextSize): Typography {
    val family = familyFor(font)
    fun TextStyle.fit(weight: FontWeight? = null) = copy(
        fontFamily = family,
        fontSize = fontSize * size.scale,
        lineHeight = lineHeight * size.scale,
        fontWeight = weight ?: fontWeight,
        letterSpacing = 0.sp,
    )
    val base = Typography()
    return Typography(
        titleLarge = base.titleLarge.fit(FontWeight.SemiBold),
        titleMedium = base.titleMedium.copy(fontSize = 19.sp, lineHeight = 26.sp).fit(FontWeight.Normal),
        titleSmall = base.titleSmall.fit(),
        bodyLarge = base.bodyLarge.fit(FontWeight.Medium),
        bodyMedium = base.bodyMedium.fit(),
        bodySmall = base.bodySmall.copy(fontSize = 13.sp).fit(),
        labelLarge = base.labelLarge.fit(),
        labelMedium = base.labelMedium.fit(),
        labelSmall = base.labelSmall.fit(),
    )
}

/**
 * Text colours for a panel that is [fill] solid. Over glass the backdrop is a mid-tone, so text moves
 * towards black (light theme) or white (dark theme) as the panel gets clearer, as ColorOS and One UI
 * do on their frosted panels; secondary text joins the main colour. Measured on the phone at 100 %.
 */
fun glassText(scheme: androidx.compose.material3.ColorScheme, fill: Float): androidx.compose.material3.ColorScheme {
    if (fill >= 1f) return scheme
    val ink = if (scheme.surface.luminance() > 0.5f) Color.Black else Color.White
    val k = 1f - fill
    val main = androidx.compose.ui.graphics.lerp(scheme.onSurface, ink, k)
    return scheme.copy(
        onSurface = main,
        onSurfaceVariant = androidx.compose.ui.graphics.lerp(main, scheme.onSurfaceVariant, fill),
        onPrimaryContainer = androidx.compose.ui.graphics.lerp(scheme.onPrimaryContainer, ink, k),
    )
}

/** How solid the search panel is (1 solid, 0 only the blur), for the rows drawn inside it. */
val LocalPanelFill = androidx.compose.runtime.compositionLocalOf { 1f }

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    state: SearchState,
    onQuery: (String) -> Unit,
    onSubmit: () -> Unit,
    onTap: (SearchResult) -> Unit,
    onLongPress: (SearchResult) -> Unit,
    onDismiss: () -> Unit,
    onGrant: (Source) -> Unit = {},
    onDeleteReminder: (Reminder) -> Unit = {},
    onMove: (Int) -> Unit = {},
    onSettings: () -> Unit = {},
    /** Sliding along the keyboard's space bar moves the selection instead of the text cursor. */
    cursorMoves: Boolean = true,
    /** False while a sheet, dialog or permission prompt of ours has taken the keyboard away. */
    closeWhenKeyboardHides: Boolean = true,
    /** The screen right behind the panel is blurred, so the panel may let it show through. */
    blur: Boolean = false,
    /** The panel's opacity from the owner's blur setting: 1 solid, 0 nothing but the blur. */
    panelAlpha: Float = 1f,
    /** Where the panel is on screen, in window pixels, for the blur that sits under it. */
    onPanelBounds: (androidx.compose.ui.geometry.Rect) -> Unit = {},
    /** The owner's size for the whole panel, 0.5 to 1.3. */
    zoom: Float = 1f,
    /** Window pixels to keep the panel out of on each side: a half-open fold (see core.fold). */
    keepOut: dev.foldbar.core.fold.Area = dev.foldbar.core.fold.Area(0, 0, 0, 0),
    extraRows: @Composable () -> Unit = {},
) {
    // Zoom scales everything the panel draws, text and spacing alike, by scaling its density.
    val base = androidx.compose.ui.platform.LocalDensity.current
    androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(base.density * zoom, base.fontScale),
    ) {
        SearchPanel(state, onQuery, onSubmit, onTap, onLongPress, onDismiss, onGrant, onDeleteReminder, onMove, onSettings, cursorMoves, closeWhenKeyboardHides, blur, panelAlpha, onPanelBounds, keepOut, extraRows)
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun SearchPanel(
    state: SearchState,
    onQuery: (String) -> Unit,
    onSubmit: () -> Unit,
    onTap: (SearchResult) -> Unit,
    onLongPress: (SearchResult) -> Unit,
    onDismiss: () -> Unit,
    onGrant: (Source) -> Unit,
    onDeleteReminder: (Reminder) -> Unit,
    onMove: (Int) -> Unit,
    onSettings: () -> Unit,
    cursorMoves: Boolean,
    closeWhenKeyboardHides: Boolean,
    blur: Boolean,
    panelAlpha: Float,
    onPanelBounds: (androidx.compose.ui.geometry.Rect) -> Unit,
    keepOut: dev.foldbar.core.fold.Area,
    extraRows: @Composable () -> Unit,
) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    // With the keyboard up, Back only hides the keyboard and never reaches the app. So a keyboard that
    // goes away (and stays away) while nothing of ours took it is read as "close the panel".
    val imeVisible = WindowInsets.isImeVisible
    var imeSeen by remember { mutableStateOf(false) }
    if (imeVisible) imeSeen = true
    val windowFocused = LocalWindowInfo.current.isWindowFocused
    // ...unless a search has results showing: then the owner hides the keyboard to see them all, and
    // Back (which now reaches the app) closes the panel.
    // results, a command's preview or its suggestions all count as something on screen
    val closeOnHide = closesOnKeyboardHide(
        state.query,
        hasResults = state.results.isNotEmpty() || state.commandPreview != null || state.commandSuggestions.isNotEmpty(),
    )
    LaunchedEffect(imeVisible, closeWhenKeyboardHides, windowFocused, closeOnHide) {
        if (imeSeen && !imeVisible && closeWhenKeyboardHides && windowFocused && closeOnHide) {
            delay(250)
            onDismiss()
        }
    }
    // TextFieldValue rather than a String, so text set from outside (a tapped command) puts the cursor at its end.
    val shown = if (cursorMoves) CursorPad.wrap(state.query) else state.query
    val end = if (cursorMoves) CursorPad.cursorAfter(state.query, 0, moved = true) else state.query.length
    var field by remember { mutableStateOf(TextFieldValue(shown, TextRange(end))) }
    if (field.text != shown) field = TextFieldValue(shown, TextRange(end))

    // The panel drops in from just above while the scrim fades up behind it.
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }
    val enter by animateFloatAsState(
        if (entered) 1f else 0f,
        spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
        label = "enter",
    )

    // Without blur behind it a see-through panel would be hard to read, so it stays nearly solid.
    val fill = if (blur) panelAlpha else panelAlpha.coerceAtLeast(0.92f)

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = (if (blur) 0.3f else 0.45f) * enter.coerceIn(0f, 1f)))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss)
            // the larger of the bars, the keyboard and a half-open fold, side by side
            .windowInsetsPadding(
                WindowInsets.statusBars.union(WindowInsets.ime)
                    .union(WindowInsets(keepOut.left, keepOut.top, keepOut.right, keepOut.bottom)),
            )
            .padding(horizontal = 12.dp, vertical = 20.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxWidth()
                .graphicsLayer {
                    alpha = enter.coerceIn(0f, 1f)
                    translationY = (1f - enter) * -48.dp.toPx()
                    val s = 0.94f + 0.06f * enter
                    scaleX = s
                    scaleY = s
                    transformOrigin = TransformOrigin(0.5f, 0f)
                }
                .onGloballyPositioned { onPanelBounds(it.boundsInWindow()) }
                // results coming and going grow and shrink the panel instead of snapping it
                .animateContentSize(spring(stiffness = Spring.StiffnessMediumLow))
                // swallow taps so only the scrim dismisses
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
            shape = RoundedCornerShape(32.dp),
            color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = fill),
            tonalElevation = if (blur) 0.dp else 6.dp,
            shadowElevation = if (blur) 0.dp else 8.dp,
        ) {
            // rows inside the panel take the same see-through level as the panel itself
            androidx.compose.runtime.CompositionLocalProvider(LocalPanelFill provides fill) {
            // The more see-through the panel, the closer secondary text moves to the main text colour,
            // so hints, labels and subtitles keep their contrast over the glass.
            MaterialTheme(colorScheme = glassText(MaterialTheme.colorScheme, fill)) {
            Column(Modifier.padding(top = 8.dp)) {
                // The search field: a pill inside the panel, outlined in the accent colour while typing.
                val typingNow = state.query.isNotEmpty()
                val outline by animateColorAsState(
                    if (typingNow) MaterialTheme.colorScheme.primary else Color.Transparent,
                    MaterialTheme.motionScheme.defaultEffectsSpec(),
                    label = "outline",
                )
                Row(
                    Modifier
                        .padding(horizontal = 8.dp)
                        .fillMaxWidth()
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = (fill + 0.15f).coerceAtMost(1f)))
                        .border(2.dp, outline, CircleShape),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                // The magnifier takes the brand colour once there is something to search for.
                val typing = state.query.isNotEmpty()
                val glass by animateColorAsState(
                    if (typing) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    label = "glass",
                )
                val glassScale by animateFloatAsState(if (typing) 1.12f else 1f, spring(dampingRatio = 0.45f), label = "glassScale")
                Icon(
                    painterResource(R.drawable.ic_tile),
                    contentDescription = null,
                    tint = glass,
                    modifier = Modifier.padding(start = 18.dp).size(22.dp).scale(glassScale),
                )
                Box(Modifier.weight(1f).padding(start = 12.dp, top = 15.dp, bottom = 15.dp)) {
                    androidx.compose.animation.AnimatedVisibility(
                        visible = state.query.isEmpty(),
                        enter = fadeIn(tween(180)) + slideInHorizontally(tween(220)) { it / 12 },
                        exit = fadeOut(tween(120)),
                    ) {
                        Text(
                            tr("Tìm ứng dụng, cài đặt, danh bạ, tin nhắn, tệp… hoặc gõ /", "Search apps, settings, contacts, messages, files… or type /"),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = field,
                        onValueChange = { new ->
                            if (!cursorMoves) {
                                field = new
                                if (new.text != state.query) onQuery(new.text)
                            } else if (!new.selection.collapsed) {
                                field = new // a selection being dragged out: leave it alone
                            } else {
                                val change = CursorPad.read(state.query, new.text, new.selection.start)
                                if (change.move != 0) onMove(change.move)
                                val text = CursorPad.wrap(change.query)
                                val cursor = TextRange(CursorPad.cursorAfter(change.query, new.selection.start, moved = change.move != 0))
                                // keep the keyboard's own value (and its composing word) whenever the text is intact
                                field = if (new.text == text) new.copy(selection = cursor) else TextFieldValue(text, cursor)
                                if (change.query != state.query) onQuery(change.query)
                            }
                        },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.titleMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(onGo = { onSubmit() }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focus)
                            .onPreviewKeyEvent { e ->
                                when (e.key) {
                                    Key.Enter, Key.NumPadEnter -> {
                                        if (e.type == KeyEventType.KeyUp) onSubmit()
                                        true
                                    }
                                    // arrow keys, and keyboards whose cursor pad sends arrows, move the selection
                                    Key.DirectionDown, Key.Tab -> {
                                        if (e.type == KeyEventType.KeyDown) onMove(1)
                                        true
                                    }
                                    Key.DirectionUp -> {
                                        if (e.type == KeyEventType.KeyDown) onMove(-1)
                                        true
                                    }
                                    else -> false
                                }
                            },
                    )
                }
                Icon(
                    painterResource(R.drawable.ic_settings),
                    contentDescription = tr("Cài đặt Foldbar", "Foldbar settings"),
                    modifier = Modifier
                        .padding(end = 8.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onSettings)
                        .padding(10.dp)
                        .size(22.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                }
                androidx.compose.foundation.layout.Spacer(Modifier.height(4.dp))
                state.message?.let {
                    Text(
                        it,
                        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                extraRows()
                if (state.commandSuggestions.isNotEmpty()) {
                    Column(Modifier.heightIn(max = 300.dp).verticalScroll(rememberScrollState())) {
                        for (command in state.commandSuggestions) {
                            PanelRow("/${command.name}", command.hint.substringAfter(' ', command.hint), null, onClick = { onQuery("/${command.name} ") })
                        }
                    }
                }
                state.commandPreview?.let { p ->
                    PanelRow(p.label ?: if (p.canRun) tr("Nhắc", "Remind") else tr("Thiếu", "Missing"), p.title, p.subtitle, onClick = onSubmit, dim = !p.canRun)
                }
                if (state.query.trim().equals("/remind", ignoreCase = true)) {
                    Text(
                        if (state.reminders.isEmpty()) tr("Chưa có lời nhắc nào. Ví dụ: /remind họp team mai 9h", "No reminders yet. Example: /remind team meeting tomorrow 9am") else tr("Lời nhắc sắp tới", "Upcoming reminders"),
                        Modifier.padding(start = 20.dp, top = 10.dp, bottom = 2.dp, end = 20.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    val now = LocalDateTime.now()
                    for (r in state.reminders) {
                        val at = LocalDateTime.ofInstant(Instant.ofEpochMilli(r.atEpochMillis), ZoneId.systemDefault())
                        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                                Text(RemindCommand.title(r.text), style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    RemindCommand.describe(at, now),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            TextButton(onClick = { onDeleteReminder(r) }) { Text(tr("Xoá", "Delete")) }
                        }
                    }
                }
                if (state.query.isBlank() && state.results.isNotEmpty()) {
                    Text(
                        tr("Gần đây", "Recent"),
                        Modifier.padding(start = 20.dp, top = 10.dp, bottom = 2.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                val list = rememberLazyListState()
                LaunchedEffect(state.selected, state.results.size) {
                    if (state.selected in state.results.indices) list.animateScrollToItem(state.selected)
                }
                // Nothing found: say so, after a moment, so slower sources get to answer before it shows.
                val nothing = state.query.isNotBlank() && state.results.isEmpty() &&
                    state.commandPreview == null && state.commandSuggestions.isEmpty() && !state.query.trimStart().startsWith("/")
                var showNothing by remember { mutableStateOf(false) }
                LaunchedEffect(nothing, state.query) {
                    showNothing = false
                    if (nothing) { delay(350); showNothing = true }
                }
                androidx.compose.animation.AnimatedVisibility(showNothing, enter = fadeIn(tween(200)), exit = fadeOut(tween(100))) {
                    Text(
                        tr("Không tìm thấy “${state.query.trim()}”", "Nothing found for “${state.query.trim()}”"),
                        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                }
                val hasRows = state.results.isNotEmpty() || state.permissionRows.isNotEmpty()
                LazyColumn(Modifier.fillMaxWidth(), state = list, contentPadding = PaddingValues(vertical = if (hasRows) 6.dp else 0.dp)) {
                    itemsIndexed(state.results, key = { _, r -> r.key }) { index, r ->
                        ResultRow(
                            r,
                            selected = index == state.selected,
                            onClick = { onTap(r) },
                            onLongClick = { onLongPress(r) },
                            // new results fade in, and ones that change place glide there
                            modifier = Modifier.animateItem(
                                fadeInSpec = tween(200),
                                placementSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                // No fade-out: in a list that sizes to its content, rows still fading out
                                // kept the panel at its old height after fast typing (seen on the phone).
                                fadeOutSpec = null,
                            ),
                        )
                    }
                    items(state.permissionRows) { source ->
                        Text(
                            tr("Cấp quyền để tìm ${source.label()}", "Allow access to search ${source.label()}"),
                            Modifier.fillMaxWidth().clickable { onGrant(source) }.padding(horizontal = 20.dp, vertical = 10.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.tertiary,
                        )
                    }
                }
            }
            }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ResultRow(r: SearchResult, selected: Boolean, onClick: () -> Unit, onLongClick: () -> Unit, modifier: Modifier = Modifier) {
    // The selected row is a filled pill with bold text and an Enter hint, so it reads at a glance.
    val colors = MaterialTheme.colorScheme
    // as see-through as the panel, never fully clear, so the selection reads at every blur level
    val glass = 0.45f + 0.55f * LocalPanelFill.current
    val fill by animateColorAsState(if (selected) colors.primaryContainer.copy(alpha = glass) else Color.Transparent, tween(160), label = "fill")
    val ink by animateColorAsState(if (selected) colors.onPrimaryContainer else colors.onSurface, tween(160), label = "ink")
    val bar by animateFloatAsState(if (selected) 1f else 0f, spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium), label = "bar")
    // Expressive shape morph: the selected row rounds out into a full pill
    val corner by androidx.compose.animation.core.animateDpAsState(
        if (selected) 28.dp else 12.dp,
        MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "corner",
    )
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 1.dp)
            .clip(RoundedCornerShape(corner))
            .background(fill)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .alpha(if (r.disabled) 0.5f else 1f)
            .padding(end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier.weight(1f).padding(start = 12.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
        Box(Modifier.scale(1f + 0.06f * bar)) { ResultIcon(r) }
        Column(Modifier.weight(1f)) {
            Text(
                r.title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = if (selected) FontWeight.SemiBold else null),
                color = ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            r.subtitle?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Text(
            r.source.label(),
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant,
            maxLines = 1,
        )
        }
        androidx.compose.animation.AnimatedVisibility(
            visible = selected,
            enter = fadeIn(tween(150)) + scaleIn(tween(150), initialScale = 0.6f),
            exit = fadeOut(tween(100)),
        ) {
            Text(
                "↵",
                Modifier
                    .padding(start = 8.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.primary.copy(alpha = 0.7f + 0.3f * LocalPanelFill.current))
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                color = colors.onPrimary,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            )
        }
    }
}

/** A row that is not a search result: a command suggestion or its preview. */
@Composable
fun PanelRow(label: String, title: String, subtitle: String?, onClick: () -> Unit, dim: Boolean = false) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .alpha(if (dim) 0.6f else 1f)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(label, Modifier.width(72.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, maxLines = 1)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            subtitle?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
