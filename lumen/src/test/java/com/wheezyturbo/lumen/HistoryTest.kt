package com.wheezyturbo.lumen

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HistoryTest {
    private val history = History(listOf(Sit("a", 100, 300, 1), Sit("b", 99, 120, 0), Sit("c", 92, 210, 1)))

    @Test fun `week sums each day and compares with the one before`() {
        assertEquals(listOf(0, 0, 0, 0, 0, 120, 300), history.week(100))
        assertEquals(100, history.change(100))
        assertNull(history.change(90))
    }

    @Test fun `streak holds until a whole day is missed`() {
        assertEquals(2, history.streak(100))
        assertEquals(2, history.streak(101))
        assertEquals(0, history.streak(102))
    }

    @Test fun `updating a running session does not count it twice`() {
        assertEquals(360, history.put(Sit("a", 100, 360, 1)).secondsOn(100))
        assertEquals(1, history.favourite)
    }

    @Test fun `history survives saving and loading`() = assertEquals(history, History.fromJson(history.toJson()))
}
