package com.wheezyturbo.vital

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

fun documentFile(context: Context, id: String) = File(File(context.filesDir, "documents").apply { mkdirs() }, "$id.jpg")

/** Copies a picture into private storage, upright and at a size that stays readable when zoomed. */
suspend fun importPhoto(context: Context, uri: Uri, id: String): Boolean = withContext(Dispatchers.IO) {
    runCatching {
        val limit = 2600
        val bitmap = if (Build.VERSION.SDK_INT >= 28) {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val longest = maxOf(info.size.width, info.size.height)
                if (longest > limit) {
                    val k = limit.toFloat() / longest
                    decoder.setTargetSize((info.size.width * k).toInt().coerceAtLeast(1), (info.size.height * k).toInt().coerceAtLeast(1))
                }
            }
        } else {
            context.contentResolver.openInputStream(uri)!!.use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = 2 })!!
            }
        }
        documentFile(context, id).outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.JPEG, 88, it)) }
    }.isSuccess
}

@Composable
fun rememberPhoto(id: String, thumb: Boolean): State<ImageBitmap?> {
    val context = LocalContext.current
    return produceState<ImageBitmap?>(null, id, thumb) {
        value = withContext(Dispatchers.IO) {
            val options = BitmapFactory.Options().apply { inSampleSize = if (thumb) 4 else 1 }
            BitmapFactory.decodeFile(documentFile(context, id).path, options)?.asImageBitmap()
        }
    }
}
