package com.wheezyturbo.tally

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Storefront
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.wheezyturbo.kit.BackupRow
import com.wheezyturbo.kit.CardShape
import com.wheezyturbo.kit.Choice
import com.wheezyturbo.kit.Empty
import com.wheezyturbo.kit.Field
import com.wheezyturbo.kit.Gap
import com.wheezyturbo.kit.Money
import com.wheezyturbo.kit.Pill
import com.wheezyturbo.kit.Rolling
import com.wheezyturbo.kit.RoundIcon
import com.wheezyturbo.kit.Sheet
import com.wheezyturbo.kit.Snack
import com.wheezyturbo.kit.T
import com.wheezyturbo.kit.fit
import com.wheezyturbo.kit.palette
import com.wheezyturbo.kit.press
import com.wheezyturbo.kit.rememberContactPicker
import com.wheezyturbo.kit.rise
import kotlin.math.abs

@Composable
fun Home(book: Book, update: Update, snack: Snack, onOpen: (String) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableIntStateOf(0) }
    var adding by remember { mutableStateOf(false) }
    var settings by remember { mutableStateOf(false) }

    val shown = book.people
        .filter { it.name.contains(query.trim(), ignoreCase = true) }
        .filter {
            when (filter) {
                1 -> it.balance > 0
                2 -> it.balance < 0
                3 -> it.balance == 0L
                else -> true
            }
        }
        .sortedByDescending { it.lastTouched }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize().statusBarsPadding(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 140.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Row(Modifier.padding(start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    T(book.business.ifBlank { "Tally" }, Modifier.weight(1f), size = 28, weight = 800, maxLines = 1)
                    RoundIcon(Icons.Rounded.Tune, "Settings") { settings = true }
                }
            }
            item { Totals(book) }
            if (book.people.isEmpty()) {
                item {
                    Empty(
                        Icons.Rounded.Storefront,
                        "Who owes you?",
                        "Add a customer, then record what you give and what you get back.",
                    )
                }
            } else {
                item { Field(query, { query = it }, "Search names", Modifier.padding(top = 6.dp)) }
                item {
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf("Everyone", "Owes you", "You owe", "Settled").forEachIndexed { i, label ->
                            Choice(label, filter == i) { filter = i }
                        }
                    }
                }
                items(shown, key = { it.id }) { person ->
                    PersonRow(person, book.symbol, Modifier.animateItem()) { onOpen(person.id) }
                }
                if (shown.isEmpty()) {
                    item { T("Nobody matches that.", Modifier.padding(20.dp), color = palette.muted) }
                }
            }
        }
        Pill(
            "Add customer",
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 18.dp),
            Icons.Rounded.PersonAdd,
            fill = palette.accent,
            tint = palette.onAccent,
            height = 62,
        ) { adding = true }
    }

    if (adding) {
        PersonSheet(null, onDismiss = { adding = false }) {
            update { b -> b.with(it) }
            onOpen(it.id)
        }
    }
    if (settings) SettingsSheet(book, update, snack) { settings = false }
}

@Composable
private fun Totals(book: Book) {
    val total = book.toCollect + book.toPay
    val share by animateFloatAsState(
        if (total == 0L) 0.5f else (book.toCollect.toFloat() / total).coerceIn(0.04f, 0.96f),
        spring(0.75f, 120f),
        label = "share",
    )
    val collect = Money.format(book.toCollect, book.symbol)
    Column(
        Modifier.rise().fillMaxWidth().clip(RoundedCornerShape(36.dp)).background(palette.hero).padding(24.dp),
    ) {
        T("You will get", size = 16, weight = 500, color = palette.onHero.copy(alpha = 0.75f))
        Rolling(collect, size = fit(collect, 60, 8), weight = 800, color = palette.accent)
        Gap(18)
        Row(Modifier.fillMaxWidth().height(14.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(Modifier.weight(share).fillMaxHeight().clip(CircleShape).background(palette.accent))
            Box(Modifier.weight(1f - share).fillMaxHeight().clip(CircleShape).background(Color(0xFFFF9A66)))
        }
        Gap(14)
        Row(verticalAlignment = Alignment.CenterVertically) {
            T("You owe", Modifier.weight(1f), color = palette.onHero.copy(alpha = 0.75f))
            T(Money.format(book.toPay, book.symbol), size = 20, weight = 700, color = Color(0xFFFFB48C), tabular = true)
        }
    }
}

private val AvatarColors = listOf(
    Color(0xFFFFD9C2) to Color(0xFF7A2E0B),
    Color(0xFFD5E8FF) to Color(0xFF0C3F75),
    Color(0xFFE6F7B8) to Color(0xFF38520A),
    Color(0xFFF6D6EC) to Color(0xFF74215A),
    Color(0xFFCDF1E4) to Color(0xFF0B5540),
    Color(0xFFFFEBAA) to Color(0xFF654A00),
)

@Composable
fun Avatar(name: String, size: Int = 50) {
    val (bg, fg) = AvatarColors[Math.floorMod(name.hashCode(), AvatarColors.size)]
    val letters = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.take(2)
        .joinToString("") { it.substring(0, it.offsetByCodePoints(0, 1)).uppercase() }
    Box(
        Modifier.size(size.dp).clip(RoundedCornerShape((size * 0.36f).dp)).background(bg),
        contentAlignment = Alignment.Center,
    ) { T(letters, size = (size * 0.36f).toInt(), weight = 700, color = fg, maxLines = 1) }
}

@Composable
private fun PersonRow(person: Person, symbol: String, modifier: Modifier, onClick: () -> Unit) {
    val balance = person.balance
    Row(
        modifier.press(onClick = onClick).fillMaxWidth().clip(CardShape).background(palette.surface).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(person.name)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            T(person.name, size = 17, weight = 600, maxLines = 1)
            val last = person.sorted.lastOrNull()
            T(
                last?.let { it.note.ifBlank { day(it.day) } } ?: "No entries yet",
                size = 14, color = palette.muted, maxLines = 1,
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(horizontalAlignment = Alignment.End) {
            T(
                Money.format(abs(balance), symbol), size = 18, weight = 700, tabular = true,
                color = if (balance > 0) palette.good else if (balance < 0) palette.bad else palette.muted,
            )
            T(
                if (balance > 0) "owes you" else if (balance < 0) "you owe" else "settled",
                size = 13, color = palette.muted,
            )
        }
    }
}

@Composable
fun PersonSheet(person: Person?, onDismiss: () -> Unit, onSave: (Person) -> Unit) {
    var name by rememberSaveable { mutableStateOf(person?.name.orEmpty()) }
    var phone by rememberSaveable { mutableStateOf(person?.phone.orEmpty()) }
    val pick = rememberContactPicker { n, p -> name = n; phone = p }
    Sheet(onDismiss) { close ->
        T(if (person == null) "New customer" else "Edit customer", size = 26, weight = 800)
        Field(name, { name = it }, "Name")
        Field(phone, { phone = it }, "Phone (optional)", keyboard = KeyboardType.Phone)
        Pill("Choose from contacts", Modifier.fillMaxWidth(), Icons.Rounded.Contacts, palette.raised, palette.ink) { pick() }
        Pill(
            if (person == null) "Add customer" else "Save changes",
            Modifier.fillMaxWidth(), enabled = name.isNotBlank(),
        ) {
            val base = person ?: Person(name = "")
            onSave(base.copy(name = name.trim(), phone = phone.trim()))
            close()
        }
    }
}

@Composable
private fun SettingsSheet(book: Book, update: Update, snack: Snack, onDismiss: () -> Unit) {
    var business by rememberSaveable { mutableStateOf(book.business) }
    var symbol by rememberSaveable { mutableStateOf(book.symbol) }
    Sheet(onDismiss) { close ->
        T("Settings", size = 26, weight = 800)
        Field(business, { business = it }, "Your name or shop name")
        Field(symbol, { symbol = it.take(4) }, "Currency symbol")
        Pill("Save settings", Modifier.fillMaxWidth()) {
            update { it.copy(business = business.trim(), symbol = symbol.trim()) }
            close()
        }
        Gap(6)
        T(
            "Your book lives only on this phone. Save a backup file somewhere safe. Restoring replaces everything here.",
            size = 14, color = palette.muted,
        )
        BackupRow("Tally", { book.toJson() }, { json ->
            val restored = Book.fromJson(json, book.symbol)
            update { restored }
            close()
        }) { snack.show(it) }
    }
}
