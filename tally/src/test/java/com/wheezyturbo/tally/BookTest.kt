package com.wheezyturbo.tally

import com.wheezyturbo.kit.Money
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Locale

class BookTest {
    private val ana = Person(
        id = "a", name = "Ana",
        entries = listOf(
            Entry("2", -4_000, "part paid", day = 11, at = 1),
            Entry("1", 10_050, "rice", day = 10, at = 2),
        ),
    )
    private val ben = Person(id = "b", name = "Ben", entries = listOf(Entry("3", -2_500, "advance", 12, 3)))
    private val book = Book(listOf(ana, ben), "Corner Shop", "$")

    @Test fun `totals keep what you are owed apart from what you owe`() {
        assertEquals(6_050, book.toCollect)
        assertEquals(2_500, book.toPay)
    }

    @Test fun `running balance follows entry dates, not the order they were typed`() {
        assertEquals(listOf(10_050L, 6_050L), ana.running().map { it.second })
    }

    @Test fun `book survives saving and loading`() {
        assertEquals(book, Book.fromJson(book.toJson(), "x"))
    }

    @Test fun `money parses exactly and rejects nonsense`() {
        assertEquals(1_999L, Money.parse("19.99"))
        assertEquals(1_200L, Money.parse("12."))
        assertNull(Money.parse("1.999"))
        assertNull(Money.parse(""))
    }

    @Test fun `money hides empty decimals and groups thousands`() {
        assertEquals("$1,250", Money.format(125_000, "$", Locale.US))
        assertEquals("\u2212$12.50", Money.format(-1_250, "$", Locale.US))
    }
}
