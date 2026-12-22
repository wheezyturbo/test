package com.wheezyturbo.kit

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate

val CardShape = RoundedCornerShape(28.dp)

@Composable
fun Gap(h: Int) = Spacer(Modifier.height(h.dp))

private val LocalOnSurface = compositionLocalOf { false }

/** Marks content that sits on a sheet or card, so controls inside pick a fill that shows up there. */
@Composable
fun OnSurface(content: @Composable () -> Unit) = CompositionLocalProvider(LocalOnSurface provides true, content = content)

/** The quiet fill for fields and secondary buttons: white on the page, tinted on a white sheet. */
val softFill: Color
    @Composable get() = if (LocalOnSurface.current) palette.raised else palette.surface

/** Solid pill button. */
@Composable
fun Pill(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    fill: Color = palette.hero,
    tint: Color = palette.onHero,
    enabled: Boolean = true,
    height: Int = 58,
    onClick: () -> Unit,
) {
    val bg by animateColorAsState(if (enabled) fill else softFill, label = "fill")
    val fg by animateColorAsState(if (enabled) tint else palette.muted, label = "tint")
    Row(
        modifier
            .press(enabled, onClick = onClick)
            .clip(CircleShape)
            .background(bg)
            .heightIn(min = height.dp)
            .padding(horizontal = 22.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(22.dp), tint = fg)
            Spacer(Modifier.width(10.dp))
        }
        T(text, size = 17, weight = 600, color = fg, maxLines = 1)
    }
}

@Composable
fun RoundIcon(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    fill: Color = palette.surface,
    tint: Color = palette.ink,
    onClick: () -> Unit,
) {
    Box(
        modifier.press(onClick = onClick).size(48.dp).clip(CircleShape).background(fill),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, label, Modifier.size(22.dp), tint = tint) }
}

@Composable
fun Choice(text: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val bg by animateColorAsState(if (selected) palette.ink else softFill, label = "chip")
    val fg by animateColorAsState(if (selected) palette.bg else palette.muted, label = "chipText")
    Box(
        modifier
            .press(onClick = onClick)
            .semantics { this.selected = selected }
            .clip(CircleShape)
            .background(bg)
            .heightIn(min = 44.dp)
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center,
    ) { T(text, size = 15, weight = 600, color = fg, maxLines = 1) }
}

@Composable
fun Field(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    keyboard: KeyboardType = KeyboardType.Text,
    lines: Int = 1,
    size: Int = 17,
) {
    val touch = remember { MutableInteractionSource() }
    val focused by touch.collectIsFocusedAsState()
    // The label rests in the field like a hint, then moves up once there is something to label.
    val resting = value.isEmpty() && !focused
    BasicTextField(
        value = value,
        onValueChange = onChange,
        modifier = modifier.fillMaxWidth().semantics { contentDescription = label },
        singleLine = lines == 1,
        minLines = lines,
        maxLines = if (lines == 1) 1 else 8,
        textStyle = LocalTextStyle.current.merge(kitStyle(size, 500, palette.ink)),
        interactionSource = touch,
        cursorBrush = SolidColor(palette.ink),
        keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences, keyboardType = keyboard),
        decorationBox = { inner ->
            Box(
                Modifier
                    .clip(RoundedCornerShape(22.dp))
                    .background(softFill)
                    .padding(horizontal = 20.dp, vertical = 11.dp),
                contentAlignment = if (lines == 1) Alignment.CenterStart else Alignment.TopStart,
            ) {
                Column(Modifier.alpha(if (resting) 0f else 1f)) {
                    T(label, size = 13, weight = 500, color = palette.muted, maxLines = 1)
                    Box(Modifier.fillMaxWidth()) { inner() }
                }
                if (resting) T(label, Modifier.padding(top = if (lines == 1) 0.dp else 4.dp), weight = 500, color = palette.muted, maxLines = 1)
            }
        },
    )
}

/** Bottom sheet that animates closed when its content calls close(). */
@Composable
fun Sheet(onDismiss: () -> Unit, content: @Composable ColumnScope.(close: () -> Unit) -> Unit) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = state,
        containerColor = palette.surface,
        contentColor = palette.ink,
        shape = RoundedCornerShape(topStart = 36.dp, topEnd = 36.dp),
    ) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 22.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val column = this
            OnSurface { column.content { scope.launch { state.hide() }.invokeOnCompletion { onDismiss() } } }
        }
    }
}

/** Calculator-style amount entry. Keeps at most two decimals. */
@Composable
fun Keypad(value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    fun type(k: String) {
        val next = when {
            k == "." && "." in value -> return
            k == "." && value.isEmpty() -> "0."
            value == "0" && k != "." -> k
            else -> value + k
        }
        val whole = next.substringBefore('.')
        if (whole.length > 9 || next.substringAfter('.', "").length > 2) return
        onChange(next)
    }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("123", "456", "789", ".0<").forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { k ->
                    Box(
                        Modifier
                            .weight(1f)
                            .press { if (k == '<') onChange(value.dropLast(1)) else type(k.toString()) }
                            .height(56.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(palette.raised),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (k == '<') {
                            Icon(Icons.AutoMirrored.Rounded.Backspace, "Delete digit", tint = palette.ink)
                        } else {
                            T(k.toString(), size = 24, weight = 600)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PickDate(initial: LocalDate, onDismiss: () -> Unit, onPick: (LocalDate) -> Unit) {
    val state = rememberDatePickerState(initialSelectedDateMillis = initial.toEpochDay() * 86_400_000L)
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                state.selectedDateMillis?.let { onPick(LocalDate.ofEpochDay(Math.floorDiv(it, 86_400_000L))) }
                onDismiss()
            }) { T("Choose date", weight = 600) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { T("Cancel", weight = 600) } },
    ) { DatePicker(state, showModeToggle = false) }
}

class Tab(val icon: ImageVector, val label: String)

/** Floating navigation with a pill that springs to the selected tab. */
@Composable
fun FloatingTabs(tabs: List<Tab>, index: Int, modifier: Modifier = Modifier, onSelect: (Int) -> Unit) {
    val w = 88.dp
    val x by animateDpAsState(w * index, spring(0.7f, 340f), label = "tab")
    Box(
        modifier
            .navigationBarsPadding()
            .padding(bottom = 14.dp)
            .clip(CircleShape)
            .background(palette.ink)
            .padding(6.dp)
            .height(54.dp),
    ) {
        Box(
            Modifier
                .offset { IntOffset(x.roundToPx(), 0) }
                .width(w)
                .fillMaxHeight()
                .clip(CircleShape)
                .background(palette.accent),
        )
        Row {
            tabs.forEachIndexed { i, tab ->
                val tint by animateColorAsState(if (i == index) palette.onAccent else palette.bg.copy(alpha = 0.72f), label = "t")
                Column(
                    Modifier
                        .width(w)
                        .fillMaxHeight()
                        .press { onSelect(i) }
                        .semantics { selected = i == index },
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(tab.icon, null, Modifier.size(22.dp), tint = tint)
                    T(tab.label, size = 12, weight = 600, color = tint, maxLines = 1)
                }
            }
        }
    }
}

@Composable
fun Empty(icon: ImageVector, title: String, body: String, modifier: Modifier = Modifier, action: @Composable () -> Unit = {}) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 36.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(84.dp).clip(RoundedCornerShape(30.dp)).background(palette.accent),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, null, Modifier.size(38.dp), tint = palette.onAccent) }
        Gap(20)
        T(title, size = 22, weight = 700, align = TextAlign.Center)
        Gap(6)
        T(body, color = palette.muted, align = TextAlign.Center)
        Gap(20)
        action()
    }
}

/** One message at a time, with an optional action such as Undo. */
@Stable
class Snack {
    internal var text by mutableStateOf<String?>(null)
    internal var action by mutableStateOf<String?>(null)
    internal var run: () -> Unit = {}
    internal var tick by mutableIntStateOf(0)

    fun show(text: String, action: String? = null, run: () -> Unit = {}) {
        this.text = text
        this.action = action
        this.run = run
        tick++
    }

    internal fun clear() {
        text = null
    }
}

@Composable
fun BoxScope.SnackHost(snack: Snack, bottom: Int = 90) {
    LaunchedEffect(snack.tick) {
        if (snack.text != null) {
            delay(if (snack.action != null) 6000 else 3200)
            snack.clear()
        }
    }
    val last = remember { arrayOf("") }
    snack.text?.let { last[0] = it }
    AnimatedVisibility(
        visible = snack.text != null,
        modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = bottom.dp),
        enter = slideInVertically(spring(0.7f, 400f)) { it } + fadeIn(),
        exit = slideOutVertically { it } + fadeOut(),
    ) {
        Row(
            Modifier
                .padding(horizontal = 20.dp)
                .clip(CircleShape)
                .background(palette.ink)
                .heightIn(min = 52.dp)
                .padding(horizontal = 22.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            T(last[0], Modifier.weight(1f, fill = false), size = 15, weight = 500, color = palette.bg)
            snack.action?.let {
                T(
                    it,
                    Modifier.press { snack.run(); snack.clear() }.padding(start = 18.dp, top = 8.dp, bottom = 8.dp),
                    size = 15,
                    weight = 700,
                    color = palette.accent,
                )
            }
        }
    }
}

/** App frame: background, content and the message host. */
@Composable
fun Frame(snack: Snack, content: @Composable BoxScope.() -> Unit) {
    Box(Modifier.fillMaxSize().background(palette.bg)) {
        content()
        SnackHost(snack)
    }
}
