package com.wheezyturbo.kinspace

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import org.json.JSONArray
import org.json.JSONObject

/** AES-256-GCM. [label] is authenticated with the data, so sealed pieces cannot be swapped for one another. */
object Seal {
    private const val IV = 12

    fun close(key: SecretKey, data: ByteArray, label: String): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key)
        cipher.updateAAD(label.encodeToByteArray())
        return cipher.iv + cipher.doFinal(data)
    }

    fun open(key: SecretKey, sealed: ByteArray, label: String): ByteArray {
        if (sealed.size <= IV) throw IOException("Too short")
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, sealed, 0, IV))
        cipher.updateAAD(label.encodeToByteArray())
        return cipher.doFinal(sealed, IV, sealed.size - IV)
    }

    // No letters or digits that are easy to confuse.
    private const val ALPHABET = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ"

    /** 25 characters from an alphabet of 32: 125 random bits, too many to guess. */
    fun newCode(): String {
        val random = SecureRandom()
        return List(5) { String(CharArray(5) { ALPHABET[random.nextInt(ALPHABET.length)] }) }.joinToString("-")
    }

    fun tidy(code: String): String = code.uppercase().filter { it in ALPHABET }.chunked(5).joinToString("-")
    fun isCode(code: String) = tidy(code).length == 29

    /** The code is already random, so the derivation only has to spread it over a full-size key. */
    fun familyKey(code: String): SecretKey {
        val spec = PBEKeySpec(tidy(code).toCharArray(), "kinspace.family.v1".encodeToByteArray(), 20_000, 256)
        return SecretKeySpec(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded, "AES")
    }

    /** Lets phones of one family recognise each other without revealing the key. */
    fun tag(key: SecretKey): String =
        MessageDigest.getInstance("SHA-256").digest("kinspace.tag".encodeToByteArray() + key.encoded)
            .take(5).joinToString("") { "%02x".format(it) }
}

/** Where pages live. The app keeps them encrypted on disk; tests keep them in memory. */
interface Pages {
    fun ids(): Set<String>
    fun read(id: String): ByteArray
    fun write(id: String, data: ByteArray)
}

private val PageId = Regex("[A-Za-z0-9-]{1,64}")
private const val MAX = 64 * 1024 * 1024

/** A family pack: a zip whose entries are each sealed with the family key. */
object Pack {
    fun write(vault: Vault, pages: Pages, key: SecretKey, out: OutputStream) {
        ZipOutputStream(out).use { zip ->
            zip.setLevel(0)
            fun put(name: String, data: ByteArray) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(Seal.close(key, data, name))
                zip.closeEntry()
            }
            put("vault", vault.toJson().toString().encodeToByteArray())
            val have = pages.ids()
            vault.pageIds.filter { it in have }.forEach { put("page/$it", pages.read(it)) }
        }
    }

    /** Fails before changing anything if the key is wrong. New pages are stored; the caller merges the vault. */
    fun read(input: InputStream, pages: Pages, key: SecretKey): Vault {
        var vault: Vault? = null
        ZipInputStream(input).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                val data = Seal.open(key, zip.readBytes(), entry.name)
                if (entry.name == "vault") {
                    vault = Vault.fromJson(JSONObject(data.decodeToString()))
                } else {
                    val id = entry.name.removePrefix("page/")
                    if (vault == null || !PageId.matches(id)) throw IOException("Not a family pack")
                    if (id !in pages.ids()) pages.write(id, data)
                }
            }
        }
        return vault ?: throw IOException("Not a family pack")
    }
}

/**
 * Two phones swap changes over one connection. The caller speaks first at each step, so neither
 * side ever waits on the other to finish writing. Every message is sealed with the family key.
 */
object Swap {
    fun run(input: InputStream, output: OutputStream, caller: Boolean, mine: Vault, pages: Pages, key: SecretKey): Vault {
        val reader = DataInputStream(input.buffered())
        val writer = DataOutputStream(output.buffered())
        val me = if (caller) "caller" else "listener"
        val them = if (caller) "listener" else "caller"

        fun send(step: String, data: ByteArray) {
            val sealed = Seal.close(key, data, "$me/$step")
            writer.writeInt(sealed.size)
            writer.write(sealed)
        }
        fun receive(step: String): ByteArray {
            val size = reader.readInt()
            if (size !in 1..MAX) throw IOException("Bad message")
            return Seal.open(key, ByteArray(size).also(reader::readFully), "$them/$step")
        }
        fun <T> turns(speak: () -> Unit, listen: () -> T): T {
            if (caller) { speak(); writer.flush(); return listen() }
            val heard = listen()
            speak()
            writer.flush()
            return heard
        }

        val theirs = turns(
            { send("vault", mine.toJson().toString().encodeToByteArray()) },
            { Vault.fromJson(JSONObject(receive("vault").decodeToString())) },
        )
        val merged = mine.merge(theirs)
        val need = merged.pageIds - pages.ids()
        val asked = turns(
            { send("need", JSONArray(need.toList()).toString().encodeToByteArray()) },
            { JSONArray(receive("need").decodeToString()).let { a -> List(a.length()) { a.getString(it) } } },
        )
        // Only pages of live documents may be asked for.
        val give = asked.filter { it in merged.pageIds && it in pages.ids() }
        turns(
            {
                send("count", give.size.toString().encodeToByteArray())
                give.forEach { send("page/$it", pages.read(it)) }
            },
            {
                val count = receive("count").decodeToString().toInt()
                // They answer in the order asked, leaving out pages they do not have, so each label is tried in turn.
                val waiting = need.toMutableList()
                repeat(count) {
                    val size = reader.readInt()
                    if (size !in 1..MAX) throw IOException("Bad message")
                    val sealed = ByteArray(size).also(reader::readFully)
                    while (true) {
                        val id = (if (waiting.isEmpty()) null else waiting.removeAt(0)) ?: throw IOException("Unexpected page")
                        val data = runCatching { Seal.open(key, sealed, "$them/page/$id") }.getOrNull() ?: continue
                        pages.write(id, data)
                        break
                    }
                }
            },
        )
        return merged
    }
}
