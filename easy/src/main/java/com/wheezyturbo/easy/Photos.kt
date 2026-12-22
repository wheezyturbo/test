package com.wheezyturbo.easy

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

fun photoFile(context: Context, id: String) = File(File(context.filesDir, "photos").apply { mkdirs() }, "$id.jpg")

suspend fun importPhoto(context: Context, uri: Uri, id: String): Boolean = withContext(Dispatchers.IO) {
    runCatching {
        val bitmap = if (Build.VERSION.SDK_INT >= 28) {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val k = 1000f / maxOf(info.size.width, info.size.height)
                if (k < 1f) {
                    decoder.setTargetSize((info.size.width * k).toInt().coerceAtLeast(1), (info.size.height * k).toInt().coerceAtLeast(1))
                }
            }
        } else {
            context.contentResolver.openInputStream(uri)!!.use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = 4 })!!
            }
        }
        photoFile(context, id).outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.JPEG, 88, it)) }
    }.isSuccess
}

@Composable
fun rememberPhoto(person: Person): State<ImageBitmap?> {
    val context = LocalContext.current
    return produceState<ImageBitmap?>(null, person, photoFile(context, person.id).lastModified()) {
        value = if (!person.photo) null else withContext(Dispatchers.IO) {
            BitmapFactory.decodeFile(photoFile(context, person.id).path)?.asImageBitmap()
        }
    }
}
