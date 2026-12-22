package com.wheezyturbo.evenly

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.wheezyturbo.kit.CardShape
import com.wheezyturbo.kit.Empty
import com.wheezyturbo.kit.Money
import com.wheezyturbo.kit.Pill
import com.wheezyturbo.kit.RoundIcon
import com.wheezyturbo.kit.Snack
import com.wheezyturbo.kit.T
import com.wheezyturbo.kit.palette
import com.wheezyturbo.kit.press
import java.time.LocalDate

@Composable
fun MovesScreen(budget: Budget, update: Update, snack: Snack) {
    var editing by remember { mutableStateOf<Move?>(null) }
    val days = budget.moves.sortedWith(compareByDescending<Move> { it.day }.thenByDescending { it.at }).groupBy { it.day }
    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 130.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item { T("Activity", Modifier.padding(start = 4.dp, top = 6.dp, bottom = 6.dp), size = 28, weight = 800) }
        if (days.isEmpty()) {
            item { Empty(Icons.Rounded.SwapVert, "Nothing recorded yet", "Money you earn and spend will show up here by day.") }
        }
        days.forEach { (day, moves) ->
            item(key = day) {
                val date = LocalDate.ofEpochDay(day)
                T(
                    if (date == LocalDate.now()) "Today" else shortDate(date),
                    Modifier.padding(start = 4.dp, top = 12.dp), size = 15, weight = 600, color = palette.muted,
                )
            }
            items(moves, key = { it.id }) { move ->
                val income = move.kind == Kind.INCOME
                Row(
                    Modifier.animateItem().press { editing = move }.fillMaxWidth().clip(CardShape)
                        .background(palette.surface).padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        T(
                            move.note.ifBlank {
                                when (move.kind) {
                                    Kind.INCOME -> "Pay"
                                    Kind.SPEND -> "Spending"
                                    Kind.BILL -> "Bill"
                                    Kind.TAX -> "Tax payment"
                                }
                            },
                            weight = 600, maxLines = 1,
                        )
                        if (move.tax > 0) {
                            T("${Money.format(move.tax, budget.symbol)} kept for tax", size = 14, color = palette.muted)
                        } else if (move.kind == Kind.BILL) {
                            T("Bill paid", size = 14, color = palette.muted)
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    T(
                        (if (income) "+" else "") + Money.format(if (income) move.amount else -move.amount, budget.symbol),
                        size = 18, weight = 700, tabular = true, color = if (income) palette.good else palette.ink,
                    )
                }
            }
        }
    }
    editing?.let { move ->
        MoveSheet(
            budget, move.kind, move,
            onDismiss = { editing = null },
            onDelete = {
                update { b -> b.copy(moves = b.moves.filter { it.id != move.id }) }
                snack.show("Deleted", "Undo") { update { it.copy(moves = it.moves + move) } }
            },
        ) { m, pay -> save(update, m, pay) }
    }
}

@Composable
fun BillsScreen(budget: Budget, update: Update, snack: Snack) {
    var editing by remember { mutableStateOf<Bill?>(null) }
    var adding by remember { mutableStateOf(false) }
    var payingTax by remember { mutableStateOf(false) }
    val today = LocalDate.now()
    val dues = budget.dues(today.plusDays(31))
    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 130.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Row(Modifier.padding(start = 4.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                T("Bills", Modifier.weight(1f), size = 28, weight = 800)
                RoundIcon(Icons.Rounded.Add, "Add bill", fill = palette.accent, tint = palette.onAccent) { adding = true }
            }
        }
        if (budget.taxPot > 0) {
            item {
                Row(
                    Modifier.fillMaxWidth().clip(CardShape).background(palette.hero).padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        T("Set aside for tax", color = palette.onHero.copy(alpha = 0.8f))
                        T(Money.format(budget.taxPot, budget.symbol), size = 28, weight = 800, color = palette.onHero, tabular = true)
                    }
                    Pill("Pay tax", fill = palette.accent, tint = palette.onAccent, height = 48) { payingTax = true }
                }
            }
        }
        if (budget.bills.isEmpty()) {
            item {
                Empty(Icons.AutoMirrored.Rounded.ReceiptLong, "No bills yet", "Add rent, phone or anything monthly. Evenly keeps that money out of your weekly number.") {
                    Pill("Add a bill") { adding = true }
                }
            }
        } else if (dues.isNotEmpty()) {
            item { T("Coming up", Modifier.padding(start = 4.dp, top = 12.dp), size = 15, weight = 600, color = palette.muted) }
        }
        items(dues, key = { it.bill.id + it.date }) { due ->
            val late = due.date < today
            Row(
                Modifier.animateItem().fillMaxWidth().clip(CardShape).background(palette.surface).padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(54.dp).clip(RoundedCornerShape(18.dp)).background(if (late) palette.bad else palette.raised),
                    contentAlignment = Alignment.Center,
                ) { T("${due.date.dayOfMonth}", size = 22, weight = 800, color = if (late) palette.surface else palette.ink) }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    T(due.bill.name, weight = 600, maxLines = 1)
                    val away = due.date.toEpochDay() - today.toEpochDay()
                    T(
                        Money.format(due.bill.amount, budget.symbol) + when {
                            late -> ", overdue"
                            away == 0L -> ", today"
                            away == 1L -> ", tomorrow"
                            else -> ", in $away days"
                        },
                        size = 14, color = if (late) palette.bad else palette.muted, maxLines = 1,
                    )
                }
                Pill("Paid", fill = palette.raised, tint = palette.ink, height = 46) {
                    val move = Move(
                        kind = Kind.BILL, amount = due.bill.amount, note = due.bill.name, day = today.toEpochDay(),
                        billId = due.bill.id, billDue = due.date.toEpochDay(),
                    )
                    update { it.copy(moves = it.moves + move) }
                    snack.show("${due.bill.name} paid", "Undo") { update { b -> b.copy(moves = b.moves.filter { it.id != move.id }) } }
                }
            }
        }
        if (budget.bills.isNotEmpty()) {
            item { T("Every month", Modifier.padding(start = 4.dp, top = 16.dp), size = 15, weight = 600, color = palette.muted) }
            items(budget.bills.sortedBy { it.dueDay }, key = { "bill" + it.id }) { bill ->
                Row(
                    Modifier.animateItem().press { editing = bill }.fillMaxWidth().clip(CardShape)
                        .background(palette.surface).padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        T(bill.name, weight = 600, maxLines = 1)
                        T("Due on day ${bill.dueDay}", size = 14, color = palette.muted)
                    }
                    T(Money.format(bill.amount, budget.symbol), size = 18, weight = 700, tabular = true)
                }
            }
        }
    }
    if (adding) BillSheet(null, budget.symbol, { adding = false }, {}) { bill -> update { it.copy(bills = it.bills + bill) } }
    if (payingTax) MoveSheet(budget, Kind.TAX, null, { payingTax = false }, {}) { m, pay -> save(update, m, pay) }
    editing?.let { bill ->
        BillSheet(
            bill, budget.symbol,
            onDismiss = { editing = null },
            onDelete = {
                update { b -> b.copy(bills = b.bills.filter { it.id != bill.id }) }
                snack.show("${bill.name} deleted", "Undo") { update { it.copy(bills = it.bills + bill) } }
            },
        ) { saved -> update { b -> b.copy(bills = b.bills.map { if (it.id == saved.id) saved else it }) } }
    }
}
