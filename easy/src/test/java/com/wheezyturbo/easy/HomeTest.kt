package com.wheezyturbo.easy

import org.junit.Assert.assertEquals
import org.junit.Test

class HomeTest {
    private val home = Home(listOf(Person("a", "Mum", "1"), Person("b", "Ben", "2"), Person("c", "Cy", "3", photo = true)))

    @Test fun `raising moves a person one place and stops at the top`() {
        assertEquals(listOf("a", "c", "b"), home.raise("c").people.map { it.id })
        assertEquals(home, home.raise("a"))
    }

    @Test fun `saving an existing person keeps their place`() {
        assertEquals(listOf("Mum", "Benji", "Cy"), home.save(Person("b", "Benji", "2")).people.map { it.name })
    }

    @Test fun `home survives saving and loading`() {
        assertEquals(home, Home.fromJson(home.toJson()))
    }
}
