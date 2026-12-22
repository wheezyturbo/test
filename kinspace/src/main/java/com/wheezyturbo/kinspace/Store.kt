package com.wheezyturbo.kinspace

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.wheezyturbo.kit.newId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.security.KeyStore
import java.util.concurrent.Executors
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec
import kotlin.coroutines.resume

/**
 * Everything on disk is encrypted with a random key. That key is itself locked by one held in the
 * phone's hardware-backed keystore, so the files are useless if copied off the phone.
 */
class Store private constructor(context: Context) : Pages {
    private val app = context.applicationContext
    private val pageDir = File(app.filesDir, "pages").apply { mkdirs() }
    private val vaultFile = AtomicFile(File(app.filesDir, "vault"))
    private val io = Executors.newSingleThreadExecutor()
    private val key: SecretKey by lazy { loadKey() }

    private fun loadKey(): SecretKey {
        val keys = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val lock = keys.getKey("vault", null) as? SecretKey ?: KeyGenerator.getInstance("AES", "AndroidKeyStore").run {
            init(
                KeyGenParameterSpec.Builder("vault", KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256).build(),
            )
            generateKey()
        }
        val file = AtomicFile(File(app.filesDir, "key"))
        val raw = if (file.baseFile.exists()) {
            Seal.open(lock, file.readFully(), "key")
        } else {
            KeyGenerator.getInstance("AES").apply { init(256) }.generateKey().encoded.also { save(file, Seal.close(lock, it, "key")) }
        }
        return SecretKeySpec(raw, "AES")
    }

    private fun save(file: AtomicFile, data: ByteArray) {
        val out = file.startWrite()
        try {
            out.write(data)
            file.finishWrite(out)
        } catch (e: IOException) {
            file.failWrite(out)
            throw e
        }
    }

    /** Null before a family exists. Throws if a vault is there but cannot be opened. */
    fun load(): Vault? {
        if (!vaultFile.baseFile.exists()) return null
        return Vault.fromJson(JSONObject(Seal.open(key, vaultFile.readFully(), "vault").decodeToString()))
    }

    fun save(vault: Vault) {
        io.execute {
            save(vaultFile, Seal.close(key, vault.toJson().toString().encodeToByteArray(), "vault"))
            // Pictures of deleted documents go too, after an hour in which Undo can still bring them back.
            val old = System.currentTimeMillis() - 3_600_000
            val keep = vault.pageIds + vault.docs.filter { it.gone && it.changed > old }.flatMap { it.pages }
            pageDir.listFiles()?.forEach { if (it.name !in keep && it.lastModified() < old) it.delete() }
        }
    }

    override fun ids(): Set<String> = pageDir.list().orEmpty().toSet()
    override fun read(id: String): ByteArray = Seal.open(key, File(pageDir, id).readBytes(), id)
    override fun write(id: String, data: ByteArray) {
        // Ids also arrive from other phones, so never let one name a file outside the folder.
        require(id.all { it.isLetterOrDigit() || it == '-' }) { "Bad page id" }
        save(AtomicFile(File(pageDir, id)), Seal.close(key, data, id))
    }

    private val pictures = object : LruCache<String, ImageBitmap>(48 * 1024) {
        override fun sizeOf(key: String, value: ImageBitmap) = value.width * value.height / 256
    }

    suspend fun picture(id: String, thumb: Boolean): ImageBitmap? = withContext(Dispatchers.IO) {
        val name = "$id/$thumb"
        pictures.get(name) ?: runCatching {
            val data = read(id)
            BitmapFactory.decodeByteArray(data, 0, data.size, BitmapFactory.Options().apply { inSampleSize = if (thumb) 4 else 1 })
                ?.asImageBitmap()?.also { pictures.put(name, it) }
        }.getOrNull()
    }

    /** Turns a photo or PDF into encrypted pages. Returns the page ids and any words found on them. */
    suspend fun import(uri: Uri): Pair<List<String>, String> = withContext(Dispatchers.IO) {
        val isPdf = app.contentResolver.getType(uri) == "application/pdf" || uri.path.orEmpty().endsWith(".pdf", true)
        val ids = mutableListOf<String>()
        val words = StringBuilder()
        suspend fun keep(bitmap: Bitmap) {
            val out = ByteArrayOutputStream()
            check(bitmap.compress(Bitmap.CompressFormat.JPEG, 86, out))
            val id = newId()
            write(id, out.toByteArray())
            ids += id
            words.append(recognise(bitmap)).append('\n')
            bitmap.recycle()
        }
        if (isPdf) {
            app.contentResolver.openFileDescriptor(uri, "r")!!.use { file ->
                PdfRenderer(file).use { pdf ->
                    for (i in 0 until minOf(pdf.pageCount, MAX_PAGES)) {
                        val bitmap = pdf.openPage(i).use { page ->
                            val k = 1700f / maxOf(page.width, page.height)
                            Bitmap.createBitmap((page.width * k).toInt().coerceAtLeast(1), (page.height * k).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888).also {
                                it.eraseColor(Color.WHITE)
                                page.render(it, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            }
                        }
                        keep(bitmap)
                    }
                }
            }
        } else {
            keep(photo(uri))
        }
        ids to words.toString().trim()
    }

    private fun photo(uri: Uri): Bitmap {
        if (Build.VERSION.SDK_INT < 28) {
            return app.contentResolver.openInputStream(uri)!!.use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = 2 })!!
            }
        }
        return ImageDecoder.decodeBitmap(ImageDecoder.createSource(app.contentResolver, uri)) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val k = 2200f / maxOf(info.size.width, info.size.height)
            if (k < 1f) decoder.setTargetSize((info.size.width * k).toInt().coerceAtLeast(1), (info.size.height * k).toInt().coerceAtLeast(1))
        }
    }

    /** Reads text on the phone. A page that cannot be read is still kept, just not searchable by content. */
    private suspend fun recognise(bitmap: Bitmap): String = suspendCancellableCoroutine { waiting ->
        runCatching {
            TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS).process(InputImage.fromBitmap(bitmap, 0))
                .addOnCompleteListener { waiting.resume(if (it.isSuccessful) it.result.text else "") }
        }.onFailure { waiting.resume("") }
    }

    companion object {
        const val MAX_PAGES = 30

        @Volatile private var one: Store? = null
        fun get(context: Context): Store = one ?: synchronized(this) { one ?: Store(context).also { one = it } }
    }
}
