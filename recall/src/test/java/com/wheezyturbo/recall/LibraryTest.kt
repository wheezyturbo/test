package com.wheezyturbo.recall

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryTest {
    private val card = Flash("c", "front", "back")

    @Test fun `gaps grow with each success`() {
        var c = card
        var day = 100L
        val gaps = List(5) { c = c.graded(Grade.GOOD, day); day = c.due; c.interval }
        assertEquals(listOf(2, 5, 13, 33, 83), gaps)
    }

    @Test fun `a miss brings the card back today and makes it a little harder`() {
        val c = card.graded(Grade.GOOD, 1).graded(Grade.AGAIN, 3)
        assertEquals(3, c.due)
        assertEquals(0, c.interval)
        assertTrue(c.ease < 2.5)
    }

    @Test fun `better answers always wait longer`() {
        listOf(0, 1, 2, 10, 60).forEach { interval ->
            val gaps = Grade.entries.map { card.copy(interval = interval, ease = 1.3).graded(it, 0).interval }
            assertEquals(gaps.sorted().distinct(), gaps)
        }
    }

    @Test fun `queue holds due reviews first and limits new cards per day`() {
        val deck = Deck("d", "Deck", 0, List(30) { Flash("n$it", "f", "b") } + card.copy(firstSeen = 1, due = 5) + card.copy(id = "later", firstSeen = 1, due = 99))
        val queue = deck.queue(10)
        assertEquals("c", queue.first().id)
        assertEquals(1 + NEW_PER_DAY, queue.size)
    }

    @Test fun `streak survives until the end of the next day`() {
        val library = Library(log = mapOf(8L to 3, 9L to 1))
        assertEquals(2, library.streak(10))
        assertEquals(0, library.streak(11))
    }

    @Test fun `lists parse with common separators`() {
        val cards = parseCards("hola - hello\nuno,one\ntwo\tdos\nbroken\n - half")
        assertEquals(listOf("hola" to "hello", "uno" to "one", "two" to "dos"), cards.map { it.front to it.back })
    }

    @Test fun `library survives saving and loading`() {
        val library = Library(listOf(Deck("d", "Deck", 2, listOf(card, card.copy(id = "x").graded(Grade.EASY, 7)))), mapOf(7L to 4))
        assertEquals(library, Library.fromJson(library.toJson()))
    }
}
