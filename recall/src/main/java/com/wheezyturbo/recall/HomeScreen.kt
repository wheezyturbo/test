package com.wheezyturbo.recall

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.wheezyturbo.kit.BackupRow
import com.wheezyturbo.kit.CardShape
import com.wheezyturbo.kit.Empty
import com.wheezyturbo.kit.Field
import com.wheezyturbo.kit.Gap
import com.wheezyturbo.kit.Pill
import com.wheezyturbo.kit.Rolling
import com.wheezyturbo.kit.RoundIcon
import com.wheezyturbo.kit.Sheet
import com.wheezyturbo.kit.Snack
import com.wheezyturbo.kit.T
import com.wheezyturbo.kit.palette
import com.wheezyturbo.kit.press
import com.wheezyturbo.kit.rise
import java.time.LocalDate

@Composable
fun HomeScreen(library: Library, update: Update, snack: Snack, onOpen: (String) -> Unit) {
    val today = LocalDate.now().toEpochDay()
    var adding by remember { mutableStateOf(false) }
    var settings by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize().statusBarsPadding(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 130.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(Modifier.padding(start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    T("Recall", Modifier.weight(1f), size = 30, weight = 800)
                    RoundIcon(Icons.Rounded.Tune, "Settings") { settings = true }
                }
            }
            if (library.decks.isEmpty()) {
                item {
                    Empty(
                        Icons.Rounded.Style, "Make your first deck",
                        "Study a little each day. Recall brings each card back just before you would forget it.",
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Pill("New deck", icon = Icons.Rounded.Add) { adding = true }
                            Pill("Try world capitals", fill = palette.surface, tint = palette.ink) { update { it.save(starterDeck()) } }
                        }
                    }
                }
            } else {
                item { Today(library, today) }
                items(library.decks.sortedByDescending { it.queue(today).size }, key = { it.id }) { deck ->
                    DeckCover(deck, today, Modifier.animateItem()) { onOpen(deck.id) }
                }
            }
        }
        if (library.decks.isNotEmpty()) {
            Pill("New deck", Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 18.dp), Icons.Rounded.Add, height = 62) {
                adding = true
            }
        }
    }
    if (adding) {
        DeckSheet(null, library.decks.size % DeckColors.size, { adding = false }) { deck ->
            update { it.save(deck) }
            onOpen(deck.id)
        }
    }
    if (settings) {
        Sheet({ settings = false }) { close ->
            T("Backup", size = 26, weight = 800)
            T("Decks and progress live only on this phone. Restoring a backup replaces what is here.", color = palette.muted)
            BackupRow("Recall", { library.toJson() }, { json ->
                val restored = Library.fromJson(json)
                update { restored }
                close()
            }) { snack.show(it) }
        }
    }
}

/** Cards waiting, plus the last twelve weeks as a grid. */
@Composable
private fun Today(library: Library, today: Long) {
    val due = library.decks.sumOf { it.queue(today).size }
    val streak = library.streak(today)
    Column(Modifier.rise().fillMaxWidth().clip(RoundedCornerShape(36.dp)).background(palette.surface).padding(24.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f)) {
                Rolling("$due", size = 76, weight = 800)
                T(if (due == 1) "card to study" else if (due == 0) "cards left, all done today" else "cards to study", weight = 500, color = palette.muted)
            }
            Column(horizontalAlignment = Alignment.End) {
                Rolling("$streak", size = 40, weight = 800, color = palette.accent)
                T("day streak", weight = 500, color = palette.muted)
            }
        }
        Gap(20)
        val weeks = 14
        // Columns are weeks starting on Monday; the last one holds today.
        val monday = today - Math.floorMod(today + 3, 7L)
        val first = monday - (weeks - 1) * 7L
        Row(
            Modifier.fillMaxWidth().semantics { contentDescription = "Study history for the last $weeks weeks" },
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            repeat(weeks) { w ->
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    repeat(7) { d ->
                        val day = first + w * 7 + d
                        val n = library.log[day] ?: 0
                        val shape = RoundedCornerShape(5.dp)
                        val fill = when {
                            day > today -> palette.surface
                            n == 0 -> palette.raised
                            else -> palette.accent.copy(alpha = (0.35f + n / 40f).coerceAtMost(1f))
                        }
                        Box(
                            Modifier.fillMaxWidth().aspectRatio(1f).clip(shape).background(fill)
                                .then(if (day == today) Modifier.border(1.5.dp, palette.ink, shape) else Modifier),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DeckCover(deck: Deck, today: Long, modifier: Modifier, onClick: () -> Unit) {
    val (bg, fg) = DeckColors[deck.color % DeckColors.size]
    val due = deck.queue(today).size
    // Two offset sheets behind the cover make it read as a stack of cards.
    Box(modifier.press(onClick = onClick).padding(top = 14.dp)) {
        Box(Modifier.align(Alignment.TopCenter).padding(horizontal = 32.dp).offset(y = (-14).dp).fillMaxWidth().height(60.dp).clip(CardShape).background(bg.copy(alpha = 0.35f)))
        Box(Modifier.align(Alignment.TopCenter).padding(horizontal = 16.dp).offset(y = (-7).dp).fillMaxWidth().height(60.dp).clip(CardShape).background(bg.copy(alpha = 0.6f)))
        Column(Modifier.fillMaxWidth().height(148.dp).clip(RoundedCornerShape(32.dp)).background(bg).padding(24.dp)) {
            T(deck.name, size = 26, weight = 800, color = fg, maxLines = 1)
            T(if (deck.cards.size == 1) "1 card" else "${deck.cards.size} cards", color = fg, weight = 500)
            Spacer(Modifier.weight(1f))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Progress(deck.started, fg, Modifier.weight(1f))
                Spacer(Modifier.size(18.dp))
                T(if (deck.cards.isEmpty()) "Empty" else if (due == 0) "Done today" else "$due to study", weight = 700, color = fg)
            }
        }
    }
}

@Composable
fun Progress(value: Float, color: androidx.compose.ui.graphics.Color, modifier: Modifier = Modifier) {
    val v by animateFloatAsState(value.coerceIn(0f, 1f), spring(0.8f, 120f), label = "progress")
    Box(modifier.height(10.dp).clip(CircleShape).background(color.copy(alpha = 0.18f))) {
        if (v > 0f) Box(Modifier.fillMaxWidth(v.coerceAtLeast(0.03f)).fillMaxHeight().clip(CircleShape).background(color))
    }
}

@Composable
fun DeckSheet(old: Deck?, suggested: Int, onDismiss: () -> Unit, onSave: (Deck) -> Unit) {
    var name by rememberSaveable { mutableStateOf(old?.name.orEmpty()) }
    var color by rememberSaveable { mutableIntStateOf(old?.color ?: suggested) }
    Sheet(onDismiss) { close ->
        T(if (old == null) "New deck" else "Edit deck", size = 26, weight = 800)
        Field(name, { name = it }, "Deck name")
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            DeckColors.forEachIndexed { i, (bg, _) ->
                Box(
                    Modifier.press { color = i }.size(48.dp).clip(CircleShape).background(bg)
                        .then(if (i == color) Modifier.border(4.dp, palette.ink, CircleShape) else Modifier)
                        .semantics { contentDescription = "Colour ${i + 1}" },
                )
            }
        }
        Pill("Save deck", Modifier.fillMaxWidth(), enabled = name.isNotBlank()) {
            onSave((old ?: Deck(name = "", color = 0)).copy(name = name.trim(), color = color))
            close()
        }
    }
}
