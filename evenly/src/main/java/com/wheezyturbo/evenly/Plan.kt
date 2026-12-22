package com.wheezyturbo.evenly

import com.wheezyturbo.kit.mapObjects
import com.wheezyturbo.kit.newId
import com.wheezyturbo.kit.toJsonArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters

enum class Kind { INCOME, SPEND, BILL, TAX }

/** One movement of money. [amount] is always positive; [kind] says which way it went. */
data class Move(
    val id: String = newId(),
    val kind: Kind,
    val amount: Long,
    val note: String,
    val day: Long,
    /** Part of an income set aside for tax. */
    val tax: Long = 0,
    /** For a bill payment: which bill, and which due date it settles. */
    val billId: String = "",
    val billDue: Long = 0,
    val at: Long = System.currentTimeMillis(),
)

data class Bill(
    val id: String = newId(),
    val name: String,
    val amount: Long,
    val dueDay: Int,
    val since: Long,
)

data class Due(val bill: Bill, val date: LocalDate)

/** The numbers behind the main screen. */
data class Week(
    val allowance: Long,
    val spent: Long,
    val perDay: Long,
    val inHand: Long,
    val bills: Long,
    val taxPot: Long,
    val cushion: Long,
    val free: Long,
    val until: LocalDate,
) {
    val left: Long get() = allowance - spent
    val short: Boolean get() = free < 0
}

data class Budget(
    val ready: Boolean = false,
    val opening: Long = 0,
    val cushion: Long = 0,
    val taxPercent: Int = 0,
    val nextPay: Long? = null,
    val symbol: String,
    val moves: List<Move> = emptyList(),
    val bills: List<Bill> = emptyList(),
) {
    val inHand: Long
        get() = opening + moves.sumOf { if (it.kind == Kind.INCOME) it.amount else -it.amount }
    val taxPot: Long
        get() = moves.sumOf { if (it.kind == Kind.INCOME) it.tax else if (it.kind == Kind.TAX) -it.amount else 0L }
            .coerceAtLeast(0)

    /** The day the current money has to last until. Without a known payday, plan for 30 days. */
    fun horizon(today: LocalDate): LocalDate =
        nextPay?.let(LocalDate::ofEpochDay)?.takeIf { it > today } ?: today.plusDays(30)

    /** Unpaid bills due before [end], including overdue ones. */
    fun dues(end: LocalDate): List<Due> {
        val paid = moves.filter { it.kind == Kind.BILL }.map { it.billId to it.billDue }.toSet()
        return bills.flatMap { bill ->
            val since = LocalDate.ofEpochDay(bill.since)
            generateSequence(YearMonth.from(since)) { it.plusMonths(1) }
                .takeWhile { it <= YearMonth.from(end) }
                .map { it.atDay(bill.dueDay.coerceAtMost(it.lengthOfMonth())) }
                .filter { it >= since && it < end && (bill.id to it.toEpochDay()) !in paid }
                .map { Due(bill, it) }
                .toList()
        }.sortedBy { it.date }
    }

    /**
     * Spreads the money that is really free evenly over the time it must last. The allowance is
     * fixed from the start of the week, so spending lowers what is left without moving the target.
     */
    fun week(today: LocalDate): Week {
        val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val end = horizon(today)
        val bills = dues(end).sumOf { it.bill.amount }
        val free = inHand - taxPot - cushion - bills
        val spent = moves.filter { it.kind == Kind.SPEND && it.day in monday.toEpochDay()..today.toEpochDay() }.sumOf { it.amount }
        val days = (end.toEpochDay() - monday.toEpochDay()).coerceAtLeast(7)
        val allowance = (free + spent).coerceAtLeast(0) * 7 / days
        val daysLeft = minOf(monday.toEpochDay() + 7, end.toEpochDay()) - today.toEpochDay()
        val perDay = (allowance - spent).coerceAtLeast(0) / daysLeft.coerceAtLeast(1)
        return Week(allowance, spent, perDay, inHand, bills, taxPot, cushion, free, end)
    }

    /** Income per month, oldest first, ending with the month of [today]. */
    fun incomeByMonth(today: LocalDate, months: Int = 6): List<Pair<YearMonth, Long>> {
        val sums = moves.filter { it.kind == Kind.INCOME }
            .groupBy { YearMonth.from(LocalDate.ofEpochDay(it.day)) }
            .mapValues { (_, list) -> list.sumOf { it.amount } }
        val now = YearMonth.from(today)
        return (months - 1 downTo 0).map { now.minusMonths(it.toLong()) }.map { it to (sums[it] ?: 0L) }
    }

    fun toJson(): JSONObject = JSONObject()
        .put("ready", ready).put("opening", opening).put("cushion", cushion).put("taxPercent", taxPercent)
        .put("symbol", symbol)
        .also { if (nextPay != null) it.put("nextPay", nextPay) }
        .put("moves", moves.toJsonArray {
            JSONObject().put("id", it.id).put("kind", it.kind.name).put("amount", it.amount).put("note", it.note)
                .put("day", it.day).put("tax", it.tax).put("billId", it.billId).put("billDue", it.billDue).put("at", it.at)
        })
        .put("bills", bills.toJsonArray {
            JSONObject().put("id", it.id).put("name", it.name).put("amount", it.amount)
                .put("dueDay", it.dueDay).put("since", it.since)
        })

    companion object {
        fun fromJson(j: JSONObject, symbol: String) = Budget(
            ready = j.getBoolean("ready"),
            opening = j.getLong("opening"),
            cushion = j.getLong("cushion"),
            taxPercent = j.getInt("taxPercent"),
            nextPay = if (j.has("nextPay")) j.getLong("nextPay") else null,
            symbol = j.optString("symbol", symbol),
            moves = j.getJSONArray("moves").mapObjects {
                Move(
                    it.getString("id"), Kind.valueOf(it.getString("kind")), it.getLong("amount"), it.optString("note"),
                    it.getLong("day"), it.optLong("tax"), it.optString("billId"), it.optLong("billDue"), it.optLong("at"),
                )
            },
            bills = j.getJSONArray("bills").mapObjects {
                Bill(it.getString("id"), it.getString("name"), it.getLong("amount"), it.getInt("dueDay"), it.getLong("since"))
            },
        )
    }
}

typealias Update = ((Budget) -> Budget) -> Unit
