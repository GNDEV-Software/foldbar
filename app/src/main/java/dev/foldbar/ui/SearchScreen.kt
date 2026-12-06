package dev.foldbar.ui

import dev.foldbar.core.text.tr
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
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
import dev.foldbar.remind.Reminder
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import dev.foldbar.core.search.Source

fun Source.label(): String = when (this) {
    Source.APP -> tr("Ứng dụng", "Apps")
    Source.SETTING -> tr("Cài đặt", "Settings")
    Source.CONTACT -> tr("Danh bạ", "Contacts")
    Source.MESSAGE -> tr("Tin nhắn", "Messages")
    Source.FILE -> tr("Tệp", "Files")
}

@Composable
fun FoldbarTheme(config: Config = Config(), content: @Composable () -> Unit) {
    val context = LocalContext.current
    val colors = if (isSystemInDarkTheme()) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    val typography = remember(config.font, config.textSize) { typographyFor(config.font, config.textSize) }
    MaterialTheme(colorScheme = colors, typography = typography, content = content)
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
    extraRows: @Composable () -> Unit = {},
) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    // With the keyboard up, Back only hides the keyboard and never reaches the app. So a keyboard that
    // goes away (and stays away) while nothing of ours took it is read as "close the panel".
    val imeVisible = WindowInsets.isImeVisible
    var imeSeen by remember { mutableStateOf(false) }
    if (imeVisible) imeSeen = true
    val windowFocused = LocalWindowInfo.current.isWindowFocused
    LaunchedEffect(imeVisible, closeWhenKeyboardHides, windowFocused) {
        if (imeSeen && !imeVisible && closeWhenKeyboardHides && windowFocused) {
            delay(250)
            onDismiss()
        }
    }
    // TextFieldValue rather than a String, so text set from outside (a tapped command) puts the cursor at its end.
    val shown = if (cursorMoves) CursorPad.wrap(state.query) else state.query
    var field by remember { mutableStateOf(TextFieldValue(shown, TextRange(state.query.length))) }
    if (field.text != shown) field = TextFieldValue(shown, TextRange(state.query.length))

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.45f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss)
            .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.ime))
            .padding(horizontal = 12.dp, vertical = 20.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxWidth()
                // swallow taps so only the scrim dismisses
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp,
        ) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f).padding(start = 20.dp, top = 18.dp, bottom = 18.dp)) {
                    if (state.query.isEmpty()) {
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
                                val cursor = TextRange(if (change.move != 0) change.query.length else minOf(new.selection.start, change.query.length))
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
                HorizontalDivider()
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
                LazyColumn(Modifier.fillMaxWidth(), state = list) {
                    itemsIndexed(state.results, key = { _, r -> r.key }) { index, r ->
                        ResultRow(r, selected = index == state.selected, onClick = { onTap(r) }, onLongClick = { onLongPress(r) })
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ResultRow(r: SearchResult, selected: Boolean, onClick: () -> Unit, onLongClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .alpha(if (r.disabled) 0.5f else 1f)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ResultIcon(r)
        Column(Modifier.weight(1f)) {
            Text(r.title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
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
