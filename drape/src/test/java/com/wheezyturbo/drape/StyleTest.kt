package com.wheezyturbo.drape

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StyleTest {
    private val everyone = SkinTones.indices.flatMap { skin ->
        Undertone.entries.flatMap { tone -> Cut.entries.map { cut -> Profile(skin = skin, undertone = tone, cut = cut) } }
    }

    @Test fun `everyone gets at least two complete looks for every occasion and weather`() {
        for (p in everyone) for (o in Occasion.entries) for (w in Weather.entries) {
            val found = looks(p, o, w, 1)
            assertTrue("$p $o $w has ${found.size}", found.size >= 2)
            for (look in found) {
                val slots = look.pieces.map { it.shape.slot }
                val whole = look.pieces.any { it.shape == Shape.DRESS || it.shape == Shape.GOWN }
                assertTrue(look.name, Slot.TOP in slots && Slot.SHOES in slots && (whole || Slot.BOTTOM in slots))
            }
        }
    }

    @Test fun `suggested colours never blend into the skin`() {
        for (p in everyone) for (s in p.bestColours(6)) assertTrue("$p ${s.name}", kotlin.math.abs(s.light - p.skinLight) >= 0.12f)
    }

    @Test fun `undertone steers the palette`() {
        assertTrue(Profile(undertone = Undertone.WARM).bestColours(3).all { it.warmth > 0 })
        assertTrue(Profile(undertone = Undertone.COOL).bestColours(3).all { it.warmth < 0 })
    }

    @Test fun `menswear never includes a dress`() {
        for (o in Occasion.entries) for (w in Weather.entries) {
            val shapes = looks(Profile(cut = Cut.MEN), o, w, 3).flatMap { it.pieces }.map { it.shape }
            assertFalse(shapes.any { it == Shape.DRESS || it == Shape.GOWN || it == Shape.SKIRT })
        }
    }

    @Test fun `search words carry colour, garment, cut and size`() {
        val piece = Piece("straight jeans", Shape.STRAIGHT, Shades.first { it.name == "navy" })
        assertEquals("affordable navy straight jeans women petite", query(piece, Profile(heightCm = 152, cut = Cut.WOMEN), Budget.LOW))
        assertEquals("navy straight jeans men tall", query(piece, Profile(heightCm = 193, cut = Cut.MEN), Budget.ANY))
    }

    @Test fun `same seed gives the same looks and the closet survives saving`() {
        val p = Profile()
        assertEquals(looks(p, Occasion.WORK, Weather.MILD, 5), looks(p, Occasion.WORK, Weather.MILD, 5))
        val closet = Closet(true, p, Budget.HIGH, looks(p, Occasion.DATE, Weather.COLD, 2))
        assertEquals(closet, Closet.fromJson(closet.toJson()))
    }
}
