package com.wheezyturbo.evenly

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.wheezyturbo.kit.BackupRow
import com.wheezyturbo.kit.Choice
import com.wheezyturbo.kit.Field
import com.wheezyturbo.kit.Gap
import com.wheezyturbo.kit.Keypad
import com.wheezyturbo.kit.Money
import com.wheezyturbo.kit.PickDate
import com.wheezyturbo.kit.Pill
import com.wheezyturbo.kit.Rolling
import com.wheezyturbo.kit.Sheet
import com.wheezyturbo.kit.Snack
import com.wheezyturbo.kit.T
import com.wheezyturbo.kit.fit
import com.wheezyturbo.kit.palette
import com.wheezyturbo.kit.softFill
import java.time.LocalDate

/** Stores a move. [nextPay] replaces the planned payday when an income says when the next one is. */
fun save(update: Update, move: Move, nextPay: Long?) = update { b ->
    b.copy(moves = b.moves.filter { it.id != move.id } + move, nextPay = nextPay ?: b.nextPay)
}

@Composable
fun MoveSheet(
    budget: Budget,
    kind: Kind,
    old: Move?,
    onDismiss: () -> Unit,
    onDelete: () -> Unit,
    onSave: (Move, Long?) -> Unit,
) {
    val today = LocalDate.now()
    var amount by rememberSaveable { mutableStateOf(old?.let { Money.edit(it.amount) }.orEmpty()) }
    var note by rememberSaveable { mutableStateOf(old?.note.orEmpty()) }
    var day by rememberSaveable { mutableLongStateOf(old?.day ?: today.toEpochDay()) }
    var next by rememberSaveable { mutableStateOf<Long?>(null) }
    var picking by remember { mutableIntStateOf(0) }
    val parsed = Money.parse(amount) ?: 0L
    val income = kind == Kind.INCOME

    Sheet(onDismiss) { close ->
        T(
            when (kind) {
                Kind.INCOME -> "You got paid"
                Kind.SPEND -> "You spent"
                Kind.BILL -> "Bill payment"
                Kind.TAX -> "Tax payment"
            },
            size = 18, weight = 700, color = if (income) palette.good else palette.muted,
        )
        val text = budget.symbol + amount.ifEmpty { "0" }
        Rolling(text, size = fit(text, 60, 9), weight = 800, color = if (parsed == 0L) palette.muted else palette.ink)
        Field(note, { note = it }, if (income) "Who paid you? (optional)" else "What for? (optional)")
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Pill(
                if (day == today.toEpochDay()) "Today" else shortDate(LocalDate.ofEpochDay(day)),
                Modifier.weight(1f), Icons.Rounded.CalendarMonth, softFill, palette.ink, height = 50,
            ) { picking = 1 }
            if (old != null) {
                Pill("Delete", Modifier.weight(1f), Icons.Rounded.Delete, softFill, palette.bad, height = 50) { onDelete(); close() }
            }
        }
        if (income && old == null) {
            Pill(
                next?.let { "Next pay ${shortDate(LocalDate.ofEpochDay(it))}" } ?: "When is the next pay?",
                Modifier.fillMaxWidth(), Icons.Rounded.CalendarMonth, softFill, palette.ink, height = 50,
            ) { picking = 2 }
            if (budget.taxPercent > 0 && parsed > 0) {
                T("${Money.format(parsed * budget.taxPercent / 100, budget.symbol)} goes to your tax pot.", size = 14, color = palette.muted)
            }
        }
        Keypad(amount, { amount = it })
        Pill("Save", Modifier.fillMaxWidth(), enabled = parsed > 0) {
            // Editing keeps the tax rate that applied when the income was recorded.
            val tax = when {
                !income -> 0L
                old != null && old.amount > 0 -> parsed * old.tax / old.amount
                else -> parsed * budget.taxPercent / 100
            }
            val base = old ?: Move(kind = kind, amount = 0, note = "", day = day)
            onSave(base.copy(amount = parsed, note = note.trim(), day = day, tax = tax), next)
            close()
        }
    }
    if (picking == 1) PickDate(LocalDate.ofEpochDay(day), { picking = 0 }) { day = it.toEpochDay() }
    if (picking == 2) PickDate(today.plusDays(14), { picking = 0 }) { next = it.toEpochDay() }
}

@Composable
fun BillSheet(old: Bill?, symbol: String, onDismiss: () -> Unit, onDelete: () -> Unit, onSave: (Bill) -> Unit) {
    var name by rememberSaveable { mutableStateOf(old?.name.orEmpty()) }
    var amount by rememberSaveable { mutableStateOf(old?.let { Money.edit(it.amount) }.orEmpty()) }
    var due by rememberSaveable { mutableStateOf(old?.dueDay?.toString().orEmpty()) }
    val parsed = Money.parse(amount) ?: 0L
    val day = due.toIntOrNull()?.takeIf { it in 1..31 }
    Sheet(onDismiss) { close ->
        T(if (old == null) "New monthly bill" else "Edit bill", size = 26, weight = 800)
        Field(name, { name = it }, "Name, such as Rent")
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Field(amount, { amount = it }, "Amount ($symbol)", Modifier.weight(1f), KeyboardType.Decimal)
            Field(due, { due = it.filter(Char::isDigit).take(2) }, "Day it is due", Modifier.weight(1f), KeyboardType.Number)
        }
        if (day != null && day > 28) T("In shorter months it falls on the last day.", size = 14, color = palette.muted)
        Pill("Save bill", Modifier.fillMaxWidth(), enabled = name.isNotBlank() && parsed > 0 && day != null) {
            val base = old ?: Bill(name = "", amount = 0, dueDay = 1, since = LocalDate.now().toEpochDay())
            onSave(base.copy(name = name.trim(), amount = parsed, dueDay = day ?: 1))
            close()
        }
        if (old != null) {
            Pill("Delete bill", Modifier.fillMaxWidth(), Icons.Rounded.Delete, softFill, palette.bad) { onDelete(); close() }
        }
    }
}

/** First-run questions, and later the settings sheet. */
@Composable
fun Setup(budget: Budget, first: Boolean, snack: Snack, update: Update, onDone: () -> Unit) {
    var hand by rememberSaveable { mutableStateOf(if (first) "" else Money.edit(budget.inHand)) }
    var cushion by rememberSaveable { mutableStateOf(if (budget.cushion == 0L) "" else Money.edit(budget.cushion)) }
    var tax by rememberSaveable { mutableIntStateOf(budget.taxPercent) }
    var symbol by rememberSaveable { mutableStateOf(budget.symbol) }
    var next by rememberSaveable { mutableStateOf(budget.nextPay) }
    var picking by remember { mutableStateOf(false) }
    val today = LocalDate.now()
    val inHand = Money.parse(hand)
    val spare = if (cushion.isBlank()) 0L else Money.parse(cushion)

    val frame = if (first) {
        Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).navigationBarsPadding().imePadding()
            .padding(horizontal = 22.dp, vertical = 24.dp)
    } else {
        Modifier
    }
    Column(frame, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (first) {
            T("Uneven pay,\neven weeks.", Modifier.padding(top = 24.dp), size = 46, weight = 800)
            T("Tell Evenly what you have now. It works out what is safe to spend each week.", size = 17, color = palette.muted)
            Gap(8)
        } else {
            T("Your plan", size = 26, weight = 800)
        }
        Field(hand, { hand = it }, "Money you have right now", keyboard = KeyboardType.Decimal, size = 24)
        Field(cushion, { cushion = it }, "Safety cushion to never touch (optional)", keyboard = KeyboardType.Decimal)
        Pill(
            next?.takeIf { it > today.toEpochDay() }?.let { "Next pay ${shortDate(LocalDate.ofEpochDay(it))}" } ?: "Set next payday (optional)",
            Modifier.fillMaxWidth(), Icons.Rounded.CalendarMonth, softFill, palette.ink,
        ) { picking = true }
        T("Keep back for tax from each income", Modifier.padding(top = 6.dp), weight = 600)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(0, 5, 10, 15, 20, 25, 30, 40).forEach { p -> Choice(if (p == 0) "None" else "$p%", tax == p) { tax = p } }
        }
        Field(symbol, { symbol = it.take(4) }, "Currency symbol")
        Gap(4)
        Pill(
            if (first) "Show my week" else "Save plan",
            Modifier.fillMaxWidth(), height = 62, enabled = inHand != null && spare != null,
        ) {
            update { b ->
                // Correcting the balance shifts the starting amount, so history stays as recorded.
                b.copy(
                    ready = true, opening = b.opening + (inHand ?: 0) - b.inHand, cushion = spare ?: 0,
                    taxPercent = tax, nextPay = next, symbol = symbol.trim(),
                )
            }
            onDone()
        }
        Gap(4)
        T("Everything stays on this phone. Restoring a backup replaces what is here.", size = 14, color = palette.muted)
        BackupRow("Evenly", { budget.toJson() }, { json ->
            val restored = Budget.fromJson(json, budget.symbol)
            update { restored }
            onDone()
        }) { snack.show(it) }
    }
    if (picking) PickDate(next?.let(LocalDate::ofEpochDay) ?: today.plusDays(14), { picking = false }) { next = it.toEpochDay() }
}
