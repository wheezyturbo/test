package com.wheezyturbo.evenly

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class BudgetTest {
    private val monday = LocalDate.of(2026, 6, 1)
    private fun spend(amount: Long, day: LocalDate) = Move(kind = Kind.SPEND, amount = amount, note = "", day = day.toEpochDay())

    private val base = Budget(
        ready = true, opening = 100_000, cushion = 10_000, symbol = "$",
        nextPay = monday.plusDays(28).toEpochDay(),
        bills = listOf(Bill("rent", "Rent", 34_000, 15, monday.minusDays(40).toEpochDay())),
        moves = listOf(
            Move(kind = Kind.BILL, amount = 0, note = "", day = 0, billId = "rent", billDue = LocalDate.of(2026, 5, 15).toEpochDay()),
        ),
    )

    @Test fun `free money is shared evenly across the weeks`() {
        val week = base.week(monday)
        assertEquals(56_000, week.free)
        assertEquals(14_000, week.allowance)
        assertEquals(2_000, week.perDay)
    }

    @Test fun `spending lowers what is left and does not move the allowance`() {
        val week = base.copy(moves = base.moves + spend(5_000, monday)).week(monday.plusDays(2))
        assertEquals(14_000, week.allowance)
        assertEquals(9_000, week.left)
    }

    @Test fun `paying a bill early does not change the allowance`() {
        val paid = Move(
            kind = Kind.BILL, amount = 34_000, note = "Rent", day = monday.toEpochDay(),
            billId = "rent", billDue = LocalDate.of(2026, 6, 15).toEpochDay(),
        )
        assertEquals(base.week(monday).allowance, base.copy(moves = base.moves + paid).week(monday).allowance)
    }

    @Test fun `tax is held back from income`() {
        val income = Move(kind = Kind.INCOME, amount = 50_000, note = "", day = monday.toEpochDay(), tax = 10_000)
        assertEquals(56_000L + 40_000L, base.copy(moves = base.moves + income).week(monday).free)
    }

    @Test fun `unpaid bills from last month still count`() {
        val dues = base.copy(moves = emptyList()).dues(monday)
        assertEquals(listOf(LocalDate.of(2026, 5, 15)), dues.map { it.date })
    }

    @Test fun `a bill due on the 31st falls on the last day of short months`() {
        val bill = Bill("x", "Phone", 1_000, 31, LocalDate.of(2027, 2, 1).toEpochDay())
        val dues = Budget(symbol = "$", bills = listOf(bill)).dues(LocalDate.of(2027, 3, 1))
        assertEquals(LocalDate.of(2027, 2, 28), dues.single().date)
    }

    @Test fun `not enough money is reported as short with nothing to spend`() {
        val week = base.copy(opening = 20_000).week(monday)
        assertTrue(week.short)
        assertEquals(0, week.allowance)
    }

    @Test fun `budget survives saving and loading`() {
        assertEquals(base, Budget.fromJson(base.toJson(), "x"))
    }
}
