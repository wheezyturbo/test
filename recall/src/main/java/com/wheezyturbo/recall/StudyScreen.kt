package com.wheezyturbo.recall

import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.wheezyturbo.kit.Gap
import com.wheezyturbo.kit.Pill
import com.wheezyturbo.kit.Rolling
import com.wheezyturbo.kit.RoundIcon
import com.wheezyturbo.kit.T
import com.wheezyturbo.kit.palette
import com.wheezyturbo.kit.press
import com.wheezyturbo.kit.rise
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.abs

@Composable
fun StudyScreen(deck: Deck, update: Update, onDone: () -> Unit) {
    val today = remember { LocalDate.now().toEpochDay() }
    // The session is fixed when it starts; a missed card goes to the back of the line.
    val line = remember { mutableStateListOf<String>().apply { addAll(deck.queue(today).map { it.id }) } }
    val total = remember { line.size }
    var answered by remember { mutableIntStateOf(0) }
    var firstTry by remember { mutableIntStateOf(0) }
    val missed = remember { mutableSetOf<String>() }
    val card = line.firstOrNull()?.let { id -> deck.cards.find { it.id == id } }

    if (card == null) {
        Finished(total, firstTry, onDone)
        return
    }

    fun grade(g: Grade) {
        update { it.answer(deck.id, card.id, g, today) }
        answered++
        line.removeAt(0)
        if (g == Grade.AGAIN) {
            missed += card.id
            line.add(card.id)
        } else if (card.id !in missed) {
            firstTry++
        }
    }

    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 18.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RoundIcon(Icons.Rounded.Close, "Stop studying", onClick = onDone)
            Spacer(Modifier.size(16.dp))
            Progress((total - line.size).toFloat() / total.coerceAtLeast(1), palette.accent, Modifier.weight(1f))
            Spacer(Modifier.size(16.dp))
            T("${line.size} left", weight = 600, color = palette.muted, tabular = true)
        }
        Gap(18)
        key(card.id, answered) { FlipCard(deck, card, today, Modifier.weight(1f), ::grade) }
    }
}

@Composable
private fun FlipCard(deck: Deck, card: Flash, today: Long, modifier: Modifier, onGrade: (Grade) -> Unit) {
    val (bg, fg) = DeckColors[deck.color % DeckColors.size]
    var open by remember { mutableStateOf(false) }
    val turn by animateFloatAsState(if (open) 180f else 0f, spring(0.65f, 160f), label = "turn")
    val drag = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    val enter = remember { Animatable(0.9f) }
    val scope = rememberCoroutineScope()
    val send by rememberUpdatedState(onGrade)
    var leaving by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { enter.animateTo(1f, spring(0.6f, 300f)) }

    fun leave(grade: Grade) {
        if (leaving) return
        leaving = true
        scope.launch {
            val side = if (grade == Grade.AGAIN) -1f else 1f
            drag.animateTo(Offset(side * 1600f, drag.value.y + 60f), tween(220))
            send(grade)
        }
    }

    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .pointerInput(open) {
                    if (!open) return@pointerInput
                    detectDragGestures(
                        onDragEnd = {
                            val x = drag.value.x
                            if (abs(x) > size.width * 0.28f) leave(if (x < 0) Grade.AGAIN else Grade.GOOD)
                            else scope.launch { drag.animateTo(Offset.Zero, spring(0.55f, 350f)) }
                        },
                        onDragCancel = { scope.launch { drag.animateTo(Offset.Zero) } },
                    ) { change, by ->
                        change.consume()
                        scope.launch { drag.snapTo(drag.value + by) }
                    }
                }
                .graphicsLayer {
                    translationX = drag.value.x
                    translationY = drag.value.y * 0.4f
                    rotationZ = drag.value.x / size.width.coerceAtLeast(1f) * 10f
                    scaleX = enter.value
                    scaleY = enter.value
                    rotationY = turn
                    cameraDistance = 16f * density
                }
                .press(label = "Turn card") { open = !open }
                .clip(RoundedCornerShape(44.dp))
                .background(if (turn < 90f) bg else palette.surface),
        ) {
            if (turn < 90f) {
                Face("Question", card.front, fg, "Tap to see the answer")
            } else {
                Box(Modifier.fillMaxSize().graphicsLayer { rotationY = 180f }) {
                    Face("Answer", card.back, palette.ink, "Swipe left if you missed it, right if you knew it", small = card.front)
                }
            }
        }
        Gap(16)
        Box(Modifier.height(84.dp).fillMaxWidth(), contentAlignment = Alignment.Center) {
            androidx.compose.animation.AnimatedVisibility(!open, enter = fadeIn(), exit = fadeOut(tween(80))) {
                Pill("Show answer", Modifier.fillMaxWidth(), height = 66) { open = true }
            }
            androidx.compose.animation.AnimatedVisibility(open, enter = fadeIn() + slideInVertically(spring(0.7f, 400f)) { it / 2 }, exit = fadeOut(tween(80))) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        Triple(Grade.AGAIN, "Missed", palette.bad),
                        Triple(Grade.HARD, "Hard", palette.ink),
                        Triple(Grade.GOOD, "Knew it", palette.good),
                        Triple(Grade.EASY, "Easy", palette.ink),
                    ).forEach { (g, label, tone) ->
                        val days = card.graded(g, today).interval
                        Column(
                            Modifier.weight(1f).press { leave(g) }.height(76.dp).clip(RoundedCornerShape(26.dp)).background(palette.surface),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            T(label, weight = 700, color = tone, maxLines = 1)
                            T(if (days == 0) "soon" else if (days == 1) "1 day" else "$days days", size = 13, color = palette.muted, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Face(label: String, text: String, color: Color, hint: String, small: String? = null) {
    Column(Modifier.fillMaxSize().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        T(label, weight = 600, color = color.copy(alpha = 0.75f))
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (small != null) {
                T(small, size = 18, weight = 500, color = color.copy(alpha = 0.7f), align = TextAlign.Center)
                Gap(10)
            }
            T(text, size = if (text.length < 24) 44 else if (text.length < 90) 30 else 21, weight = 800, color = color, align = TextAlign.Center)
        }
        T(hint, size = 14, color = color.copy(alpha = 0.75f), align = TextAlign.Center)
    }
}

@Composable
private fun Finished(total: Int, firstTry: Int, onDone: () -> Unit) {
    var shown by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { shown = if (total == 0) 100 else firstTry * 100 / total }
    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(28.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        T("Done for now.", Modifier.rise(), size = 48, weight = 800)
        Gap(28)
        Rolling("$shown%", size = 120, weight = 800, color = palette.accent)
        T("right on the first try, out of $total ${if (total == 1) "card" else "cards"}", Modifier.rise(3), size = 19, color = palette.muted)
        Gap(40)
        Pill("Back to deck", Modifier.rise(5).fillMaxWidth(), height = 66, onClick = onDone)
    }
}
