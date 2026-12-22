package com.wheezyturbo.recall

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Style
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import com.wheezyturbo.kit.CardShape
import com.wheezyturbo.kit.Empty
import com.wheezyturbo.kit.Field
import com.wheezyturbo.kit.Gap
import com.wheezyturbo.kit.Pill
import com.wheezyturbo.kit.RoundIcon
import com.wheezyturbo.kit.Sheet
import com.wheezyturbo.kit.Snack
import com.wheezyturbo.kit.T
import com.wheezyturbo.kit.palette
import com.wheezyturbo.kit.press
import com.wheezyturbo.kit.rise
import java.time.LocalDate

@Composable
fun DeckScreen(deck: Deck, update: Update, snack: Snack, onStudy: () -> Unit, onBack: () -> Unit) {
    val today = LocalDate.now().toEpochDay()
    val due = deck.queue(today).size
    val (bg, fg) = DeckColors[deck.color % DeckColors.size]
    var card by remember { mutableStateOf<Flash?>(null) }
    var adding by remember { mutableStateOf(false) }
    var pasting by remember { mutableStateOf(false) }
    var options by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize().statusBarsPadding(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 150.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RoundIcon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onClick = onBack)
                    Spacer(Modifier.weight(1f))
                    RoundIcon(Icons.AutoMirrored.Rounded.PlaylistAdd, "Paste a list") { pasting = true }
                    RoundIcon(Icons.Rounded.Edit, "Deck options") { options = true }
                }
            }
            item {
                Column(Modifier.rise().padding(vertical = 6.dp).fillMaxWidth().clip(RoundedCornerShape(36.dp)).background(bg).padding(26.dp)) {
                    T(deck.name, size = 36, weight = 800, color = fg)
                    Gap(20)
                    Row {
                        Stat("${deck.cards.size}", "cards", fg, Modifier.weight(1f))
                        Stat("$due", "to study", fg, Modifier.weight(1f))
                        Stat("${(deck.mastery * 100).toInt()}%", "mastered", fg, Modifier.weight(1f))
                    }
                }
            }
            if (deck.cards.isEmpty()) {
                item {
                    Empty(Icons.Rounded.Style, "No cards yet", "Add them one by one, or paste a list with a question and answer on each line.") {
                        Pill("Paste a list", fill = palette.surface, tint = palette.ink) { pasting = true }
                    }
                }
            }
            items(deck.cards.asReversed(), key = { it.id }) { c ->
                Row(
                    Modifier.animateItem().press { card = c }.fillMaxWidth().clip(CardShape).background(palette.surface)
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        T(c.front, size = 17, weight = 600, maxLines = 2)
                        T(c.back, size = 15, color = palette.muted, maxLines = 2)
                    }
                    T(
                        when {
                            c.firstSeen == null -> "New"
                            c.due <= today -> "Due"
                            c.due == today + 1 -> "Tomorrow"
                            else -> "${c.due - today} days"
                        },
                        Modifier.padding(start = 12.dp), size = 14, weight = 600, color = palette.muted,
                    )
                }
            }
        }
        Row(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .background(Brush.verticalGradient(0f to palette.bg.copy(alpha = 0f), 0.35f to palette.bg))
                .navigationBarsPadding().padding(start = 18.dp, end = 18.dp, top = 40.dp, bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Pill("Add card", Modifier.weight(1f), Icons.Rounded.Add, palette.surface, palette.ink, height = 62) { adding = true }
            if (due > 0) Pill("Study $due", Modifier.weight(1f), Icons.Rounded.PlayArrow, height = 62, onClick = onStudy)
        }
    }

    if (adding) CardSheet(null, { adding = false }, {}) { c -> update { l -> l.edit(deck.id) { it.copy(cards = it.cards + c) } } }
    card?.let { old ->
        CardSheet(
            old, { card = null },
            onDelete = {
                update { l -> l.edit(deck.id) { d -> d.copy(cards = d.cards.filter { it.id != old.id }) } }
                snack.show("Card deleted", "Undo") { update { l -> l.edit(deck.id) { it.copy(cards = it.cards + old) } } }
            },
        ) { c -> update { l -> l.edit(deck.id) { d -> d.copy(cards = d.cards.map { if (it.id == c.id) c else it }) } } }
    }
    if (pasting) {
        var text by rememberSaveable { mutableStateOf("") }
        val found = parseCards(text)
        Sheet({ pasting = false }) { close ->
            T("Paste a list", size = 26, weight = 800)
            T("One card per line, with a dash, comma or tab between the two sides.", color = palette.muted)
            Field(text, { text = it }, "hola - hello", lines = 6)
            Pill(
                if (found.size == 1) "Add 1 card" else "Add ${found.size} cards",
                Modifier.fillMaxWidth(), enabled = found.isNotEmpty(),
            ) {
                update { l -> l.edit(deck.id) { it.copy(cards = it.cards + found) } }
                close()
            }
        }
    }
    if (options) {
        Sheet({ options = false }) { close ->
            T(deck.name, size = 26, weight = 800)
            Pill("Edit name or colour", Modifier.fillMaxWidth(), Icons.Rounded.Edit, palette.raised, palette.ink) { renaming = true; close() }
            Pill("Delete deck", Modifier.fillMaxWidth(), Icons.Rounded.Delete, palette.raised, palette.bad) {
                onBack()
                update { l -> l.copy(decks = l.decks.filter { it.id != deck.id }) }
                snack.show("${deck.name} deleted", "Undo") { update { it.save(deck) } }
            }
        }
    }
    if (renaming) {
        DeckSheet(deck, deck.color, { renaming = false }) { d -> update { l -> l.edit(deck.id) { it.copy(name = d.name, color = d.color) } } }
    }
}

@Composable
private fun Stat(value: String, label: String, color: androidx.compose.ui.graphics.Color, modifier: Modifier) {
    Column(modifier) {
        T(value, size = 30, weight = 800, color = color, tabular = true)
        T(label, size = 15, weight = 500, color = color)
    }
}

/** Adding keeps the sheet open, so several cards can go in one after another. */
@Composable
private fun CardSheet(old: Flash?, onDismiss: () -> Unit, onDelete: () -> Unit, onSave: (Flash) -> Unit) {
    var front by rememberSaveable { mutableStateOf(old?.front.orEmpty()) }
    var back by rememberSaveable { mutableStateOf(old?.back.orEmpty()) }
    var added by rememberSaveable { mutableStateOf(0) }
    Sheet(onDismiss) { close ->
        T(if (old != null) "Edit card" else if (added == 0) "New card" else "$added added, add another?", size = 26, weight = 800)
        Field(front, { front = it }, "Question", lines = 2)
        Field(back, { back = it }, "Answer", lines = 2)
        Pill(if (old == null) "Add card" else "Save card", Modifier.fillMaxWidth(), enabled = front.isNotBlank() && back.isNotBlank()) {
            onSave(old?.copy(front = front.trim(), back = back.trim()) ?: Flash(front = front.trim(), back = back.trim()))
            if (old == null) { front = ""; back = ""; added++ } else close()
        }
        if (old != null) {
            Pill("Delete card", Modifier.fillMaxWidth(), Icons.Rounded.Delete, palette.raised, palette.bad) { onDelete(); close() }
        } else if (added > 0) {
            Pill("Finish", Modifier.fillMaxWidth(), fill = palette.raised, tint = palette.ink) { close() }
        }
    }
}
