package com.wheezyturbo.kinspace

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.net.ServerSocket
import java.net.Socket
import java.time.LocalDate
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit

private class Memory(vararg start: Pair<String, String>) : Pages {
    val map = start.associate { it.first to it.second.encodeToByteArray() }.toMutableMap()
    override fun ids() = map.keys.toSet()
    override fun read(id: String) = map.getValue(id)
    override fun write(id: String, data: ByteArray) { map[id] = data }
}

class VaultTest {
    private val code = "ABCDE-FGHJK-LMNPQ-RSTUV-WXYZ2"
    private val key = Seal.familyKey(code)
    private val mum = Member("m", "Ana Silva", "Mother", changed = 1)
    private val passport = Doc("p", "Passport", Kind.IDENTITY, "m", due = 1_050, pages = listOf("a1"), added = 1, changed = 1)
    private val pills = Doc("r", "Metformin", Kind.MEDICAL, "m", pages = listOf("b1", "b2"), text = "Take one tablet daily", added = 2, changed = 1)
    private val one = Vault("Silva", code, listOf(mum), listOf(passport))

    @Test fun `newest edit wins on both phones whichever way they merge`() {
        val a = one.copy(docs = listOf(passport.copy(title = "Old", changed = 5)))
        val b = one.copy(docs = listOf(passport.copy(title = "New", changed = 9), pills))
        assertEquals("New", a.merge(b).docs.first { it.id == "p" }.title)
        assertEquals(a.merge(b).docs.toSet(), b.merge(a).docs.toSet())
    }

    @Test fun `a tie resolves the same way on both phones`() {
        val a = one.copy(docs = listOf(passport.copy(title = "Left")))
        val b = one.copy(docs = listOf(passport.copy(title = "Right")))
        assertEquals(a.merge(b).docs, b.merge(a).docs)
    }

    @Test fun `deletions spread instead of coming back`() {
        val deleted = one.save(passport.copy(gone = true))
        assertTrue(deleted.merge(one).live.isEmpty())
        assertTrue(one.merge(deleted).live.isEmpty())
    }

    @Test fun `search understands people, dates and words on the page`() {
        val v = one.copy(docs = listOf(passport, pills))
        assertEquals(listOf("r"), v.search("what tablets does Ana have?", 1_000).map { it.id })
        assertEquals(listOf("p"), v.search("which documents are expiring soon", 1_000).map { it.id })
        assertEquals(listOf("p"), v.search("mother passport", 1_000).map { it.id })
        assertTrue(v.search("mortgage", 1_000).isEmpty())
    }

    @Test fun `vault survives saving and loading`() {
        val v = one.save(pills).save(mum.copy(birth = -5_000, blood = "O+"))
        assertEquals(v, Vault.fromJson(v.toJson()))
    }

    @Test fun `a pack carries everything and needs the right code`() {
        val out = ByteArrayOutputStream()
        Pack.write(one, Memory("a1" to "photo", "stray" to "not referenced"), key, out)
        val mine = Memory()
        assertEquals(one, Pack.read(ByteArrayInputStream(out.toByteArray()), mine, key))
        assertEquals(setOf("a1"), mine.ids())
        assertArrayEquals("photo".encodeToByteArray(), mine.read("a1"))

        val empty = Memory()
        assertThrows(Exception::class.java) { Pack.read(ByteArrayInputStream(out.toByteArray()), empty, Seal.familyKey(Seal.newCode())) }
        assertTrue(empty.ids().isEmpty())
        assertFalse(out.toByteArray().decodeToString().contains("Passport"))
    }

    @Test fun `sealed data rejects changes and relabelling`() {
        val sealed = Seal.close(key, "secret".encodeToByteArray(), "x")
        assertEquals("secret", Seal.open(key, sealed, "x").decodeToString())
        assertThrows(Exception::class.java) { Seal.open(key, sealed, "y") }
        sealed[sealed.lastIndex] = (sealed.last() + 1).toByte()
        assertThrows(Exception::class.java) { Seal.open(key, sealed, "x") }
    }

    @Test fun `codes are long, readable and forgiving to type`() {
        val c = Seal.newCode()
        assertTrue(Seal.isCode(c))
        assertEquals(c, Seal.tidy(c.lowercase().replace("-", " ")))
        assertFalse(Seal.isCode("ABCDE"))
    }

    private fun swap(a: Vault, pa: Pages, ka: javax.crypto.SecretKey, b: Vault, pb: Pages, kb: javax.crypto.SecretKey): Pair<Result<Vault>, Result<Vault>> =
        ServerSocket(0).use { server ->
            val listener = CompletableFuture.supplyAsync {
                runCatching { server.accept().use { Swap.run(it.getInputStream(), it.getOutputStream(), false, b, pb, kb) } }
            }
            val caller = runCatching {
                Socket("localhost", server.localPort).use { it.soTimeout = 5_000; Swap.run(it.getInputStream(), it.getOutputStream(), true, a, pa, ka) }
            }
            caller to listener.get(10, TimeUnit.SECONDS)
        }

    @Test fun `two phones end up with the same vault and pages over a real connection`() {
        val big = "x".repeat(3_000_000)
        val pa = Memory("a1" to big)
        // b2 is missing on both phones, which must not break the rest.
        val pb = Memory("b1" to big + "b")
        val b = one.copy(docs = listOf(pills))
        val (left, right) = swap(one, pa, key, b, pb, key)
        assertEquals(left.getOrThrow().docs.toSet(), right.getOrThrow().docs.toSet())
        assertEquals(setOf("a1", "b1"), pa.ids())
        assertEquals(setOf("a1", "b1"), pb.ids())
        assertArrayEquals(pb.read("b1"), pa.read("b1"))
    }

    @Test fun `a phone from another family learns nothing`() {
        val stranger = Memory()
        val (left, right) = swap(one, Memory("a1" to "photo"), key, Vault("X", "x"), stranger, Seal.familyKey(Seal.newCode()))
        assertTrue(left.isFailure && right.isFailure)
        assertTrue(stranger.ids().isEmpty())
    }
}

class ReaderTest {
    private val today = LocalDate.of(2026, 6, 1)
    private val people = listOf(Member("m", "Ana Silva"), Member("b", "Ben Silva"))

    @Test fun `reads a passport`() {
        val g = guess("REPUBLIC PASSPORT\nSILVA\nBEN\nDate of birth 04 MAR 1990\nDate of expiry 12 AUG 2031", people, today, true)
        assertEquals(Kind.IDENTITY, g.kind)
        assertEquals(LocalDate.of(2031, 8, 12), g.due)
        assertEquals("b", g.memberId)
        assertEquals("Republic passport", g.title)
    }

    @Test fun `reads a prescription`() {
        val g = guess("City Pharmacy\nPatient: Ana Silva\nMetformin 500 mg tablet\nRefill by July 9, 2026", people, today, false)
        assertEquals(Kind.MEDICAL, g.kind)
        assertEquals(LocalDate.of(2026, 7, 9), g.due)
        assertEquals("m", g.memberId)
    }

    @Test fun `handles date orders and card style expiry`() {
        assertEquals(LocalDate.of(2027, 4, 3), findDates("03/04/2027", dayFirst = true).single().second)
        assertEquals(LocalDate.of(2027, 3, 4), findDates("03/04/2027", dayFirst = false).single().second)
        assertEquals(LocalDate.of(2027, 1, 25), findDates("01/25/2027", dayFirst = true).single().second)
        assertEquals(LocalDate.of(2028, 2, 29), findDates("EXP 02/2028", dayFirst = true).single().second)
        assertEquals(LocalDate.of(2027, 1, 5), findDates("2027-01-05", dayFirst = true).single().second)
    }

    @Test fun `does not invent a due date`() {
        assertNull(guess("Invoice\nIssued 3 May 2026\nTotal 40", people, today, true).due)
        assertTrue(findDates("99/99/2027 and 31 foo 2027", true).isEmpty())
    }
}
