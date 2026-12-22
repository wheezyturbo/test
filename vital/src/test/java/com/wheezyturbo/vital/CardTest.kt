package com.wheezyturbo.vital

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class CardTest {
    private val card = Card(
        name = "Sam Doe", birth = LocalDate.of(1990, 6, 15).toEpochDay(), blood = "O+",
        allergies = "Penicillin\nPeanuts", contacts = listOf(Contact("1", "Alex", "+1 555 0100", "Partner")),
        documents = listOf(Document("d", "Passport")), onLockScreen = true,
    )

    @Test fun `summary lists only what is filled in and never documents`() {
        assertEquals("Blood group O+\nAllergies: Penicillin, Peanuts\nCall Alex: +1 555 0100", card.summary())
    }

    @Test fun `age turns over on the birthday`() {
        assertEquals(35, card.age(LocalDate.of(2026, 6, 14)))
        assertEquals(36, card.age(LocalDate.of(2026, 6, 15)))
        assertNull(Card().age())
    }

    @Test fun `card survives saving and loading`() {
        assertEquals(card, Card.fromJson(card.toJson()))
        assertEquals(Card(), Card.fromJson(Card().toJson()))
    }
}
