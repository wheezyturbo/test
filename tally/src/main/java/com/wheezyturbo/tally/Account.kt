package com.wheezyturbo.tally

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.NorthEast
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.SouthWest
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.wheezyturbo.kit.CardShape
import com.wheezyturbo.kit.Empty
import com.wheezyturbo.kit.Field
import com.wheezyturbo.kit.Gap
import com.wheezyturbo.kit.Keypad
import com.wheezyturbo.kit.Money
import com.wheezyturbo.kit.PickDate
import com.wheezyturbo.kit.Pill
import com.wheezyturbo.kit.Rolling
import com.wheezyturbo.kit.RoundIcon
import com.wheezyturbo.kit.Sheet
import com.wheezyturbo.kit.Snack
import com.wheezyturbo.kit.T
import com.wheezyturbo.kit.dial
import com.wheezyturbo.kit.fit
import com.wheezyturbo.kit.open
import com.wheezyturbo.kit.palette
import com.wheezyturbo.kit.press
import com.wheezyturbo.kit.rise
import java.time.LocalDate
import kotlin.math.abs

/** What the entry sheet is doing: adding in one direction, or editing an entry. */
private data class Draft(val gave: Boolean, val entry: Entry? = null)

@Composable
fun Account(book: Book, person: Person, update: Update, snack: Snack, onBack: () -> Unit) {
    val context = LocalContext.current
    var draft by remember { mutableStateOf<Draft?>(null) }
    var editing by remember { mutableStateOf(false) }
    var reminding by remember { mutableStateOf(false) }
    val balance = person.balance

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize().statusBarsPadding(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 140.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RoundIcon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onClick = onBack)
                    Spacer(Modifier.weight(1f))
                    if (person.phone.isNotBlank()) {
                        RoundIcon(Icons.Rounded.Call, "Call ${person.name}") { context.dial(person.phone) }
                    }
                    RoundIcon(Icons.Rounded.Edit, "Edit customer") { editing = true }
                }
            }
            item {
                val text = Money.format(abs(balance), book.symbol)
                Column(Modifier.rise().padding(start = 4.dp, top = 14.dp, bottom = 12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Avatar(person.name, 40)
                        Spacer(Modifier.width(12.dp))
                        T(person.name, size = 22, weight = 700, maxLines = 1)
                    }
                    Gap(14)
                    T(
                        if (balance > 0) "Owes you" else if (balance < 0) "You owe" else "All settled",
                        color = palette.muted, weight = 500,
                    )
                    Rolling(
                        text, size = fit(text, 64, 8), weight = 800,
                        color = if (balance > 0) palette.good else if (balance < 0) palette.bad else palette.ink,
                    )
                }
            }
            if (person.entries.isEmpty()) {
                item {
                    Empty(
                        Icons.AutoMirrored.Rounded.ReceiptLong,
                        "No entries yet",
                        "Use the buttons below to record the first one.",
                    )
                }
            } else {
                item {
                    Row(Modifier.padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (balance > 0) {
                            Pill("Remind", Modifier.weight(1f), Icons.Rounded.NotificationsActive, palette.accent, palette.onAccent, height = 52) {
                                reminding = true
                            }
                        }
                        Pill("Statement", Modifier.weight(1f), Icons.Rounded.PictureAsPdf, palette.surface, palette.ink, height = 52) {
                            runCatching { shareStatement(context, book, person) }
                                .onFailure { snack.show("The statement could not be made") }
                        }
                    }
                }
                items(person.running().asReversed(), key = { it.first.id }) { (entry, after) ->
                    EntryRow(entry, after, book.symbol, Modifier.animateItem()) { draft = Draft(entry.amount > 0, entry) }
                }
            }
        }
        Row(
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(horizontal = 18.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Pill("You gave", Modifier.weight(1f), Icons.Rounded.NorthEast, palette.bad, palette.surface, height = 62) { draft = Draft(true) }
            Pill("You got", Modifier.weight(1f), Icons.Rounded.SouthWest, palette.good, palette.surface, height = 62) { draft = Draft(false) }
        }
    }

    draft?.let { d ->
        EntrySheet(
            draft = d,
            symbol = book.symbol,
            onDismiss = { draft = null },
            onDelete = {
                val gone = d.entry ?: return@EntrySheet
                update { b -> b.edit(person.id) { p -> p.copy(entries = p.entries.filter { it.id != gone.id }) } }
                snack.show("Entry deleted", "Undo") {
                    update { b -> b.edit(person.id) { it.copy(entries = it.entries + gone) } }
                }
            },
        ) { saved ->
            update { b -> b.edit(person.id) { p -> p.copy(entries = p.entries.filter { it.id != saved.id } + saved) } }
        }
    }
    if (reminding) ReminderSheet(book, person) { reminding = false }
    if (editing) {
        EditSheet(
            person,
            onDismiss = { editing = false },
            onDelete = {
                onBack()
                update { it.without(person.id) }
                snack.show("${person.name} deleted", "Undo") { update { it.with(person) } }
            },
        ) { edited -> update { b -> b.edit(edited.id) { it.copy(name = edited.name, phone = edited.phone) } } }
    }
}

@Composable
private fun EditSheet(person: Person, onDismiss: () -> Unit, onDelete: () -> Unit, onSave: (Person) -> Unit) {
    var editing by remember { mutableStateOf(false) }
    if (editing) {
        PersonSheet(person, onDismiss, onSave)
    } else {
        Sheet(onDismiss) { close ->
            T(person.name, size = 26, weight = 800)
            Pill("Edit name or phone", Modifier.fillMaxWidth(), Icons.Rounded.Edit, palette.raised, palette.ink) { editing = true }
            Pill("Delete customer", Modifier.fillMaxWidth(), Icons.Rounded.Delete, palette.raised, palette.bad) { onDelete(); close() }
        }
    }
}

@Composable
private fun EntryRow(entry: Entry, after: Long, symbol: String, modifier: Modifier, onClick: () -> Unit) {
    val gave = entry.amount > 0
    val tone = if (gave) palette.bad else palette.good
    Row(
        modifier.press(onClick = onClick).fillMaxWidth().clip(CardShape).background(palette.surface).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(44.dp).clip(CircleShape).background(tone.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) { Icon(if (gave) Icons.Rounded.NorthEast else Icons.Rounded.SouthWest, null, Modifier.size(20.dp), tint = tone) }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            T(entry.note.ifBlank { if (gave) "You gave" else "You got" }, weight = 600, maxLines = 2)
            T(day(entry.day), size = 14, color = palette.muted)
        }
        Spacer(Modifier.width(10.dp))
        Column(horizontalAlignment = Alignment.End) {
            T(Money.format(abs(entry.amount), symbol), size = 18, weight = 700, color = tone, tabular = true)
            T("Balance ${Money.format(after, symbol)}", size = 13, color = palette.muted, tabular = true)
        }
    }
}

@Composable
private fun EntrySheet(
    draft: Draft,
    symbol: String,
    onDismiss: () -> Unit,
    onDelete: () -> Unit,
    onSave: (Entry) -> Unit,
) {
    val old = draft.entry
    var amount by rememberSaveable { mutableStateOf(old?.let { Money.edit(abs(it.amount)) }.orEmpty()) }
    var note by rememberSaveable { mutableStateOf(old?.note.orEmpty()) }
    var day by rememberSaveable { mutableLongStateOf(old?.day ?: LocalDate.now().toEpochDay()) }
    var picking by remember { mutableStateOf(false) }
    val parsed = Money.parse(amount) ?: 0L
    val tone = if (draft.gave) palette.bad else palette.good

    Sheet(onDismiss) { close ->
        T(if (draft.gave) "You gave" else "You got", size = 18, weight = 700, color = tone)
        val text = symbol + amount.ifEmpty { "0" }
        Rolling(text, size = fit(text, 60, 9), weight = 800, color = if (parsed == 0L) palette.muted else palette.ink)
        Field(note, { note = it }, "What for? (optional)")
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Pill(
                if (day == LocalDate.now().toEpochDay()) "Today" else day(day),
                Modifier.weight(1f), Icons.Rounded.CalendarMonth, palette.raised, palette.ink, height = 50,
            ) { picking = true }
            if (old != null) {
                Pill("Delete", Modifier.weight(1f), Icons.Rounded.Delete, palette.raised, palette.bad, height = 50) { onDelete(); close() }
            }
        }
        Keypad(amount, { amount = it })
        Pill("Save entry", Modifier.fillMaxWidth(), fill = tone, tint = palette.surface, enabled = parsed > 0) {
            val signed = if (draft.gave) parsed else -parsed
            onSave(old?.copy(amount = signed, note = note.trim(), day = day) ?: Entry(amount = signed, note = note.trim(), day = day))
            close()
        }
    }
    if (picking) PickDate(LocalDate.ofEpochDay(day), { picking = false }) { day = it.toEpochDay() }
}

@Composable
private fun ReminderSheet(book: Book, person: Person, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var text by rememberSaveable {
        val from = if (book.business.isBlank()) "" else " to ${book.business}"
        mutableStateOf(
            "Hi ${person.name}, a friendly reminder that ${Money.format(person.balance, book.symbol)} is due$from. Thank you!",
        )
    }
    Sheet(onDismiss) { close ->
        T("Send a reminder", size = 26, weight = 800)
        Field(text, { text = it }, "Message", lines = 4)
        if (person.phone.isNotBlank()) {
            Pill("Text ${person.phone}", Modifier.fillMaxWidth(), Icons.Rounded.Sms) {
                context.open(Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", person.phone, null)).putExtra("sms_body", text))
                close()
            }
        }
        Pill("Share another way", Modifier.fillMaxWidth(), Icons.Rounded.Share, palette.raised, palette.ink) {
            context.open(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), "Send reminder"))
            close()
        }
    }
}
