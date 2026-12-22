package com.wheezyturbo.vital

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.wheezyturbo.kit.Field
import com.wheezyturbo.kit.Pill
import com.wheezyturbo.kit.RoundIcon
import com.wheezyturbo.kit.Sheet
import com.wheezyturbo.kit.T
import com.wheezyturbo.kit.palette

/** Full-screen document with pinch to zoom. */
@Composable
fun Viewer(doc: Document, onBack: () -> Unit, onRename: (String) -> Unit, onDelete: () -> Unit) {
    val photo by rememberPhoto(doc.id, thumb = false)
    var scale by remember { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    var editing by remember { mutableStateOf(false) }
    val dark = Color(0xFF120809)
    val chip = Color(0xFF382427)

    Box(Modifier.fillMaxSize().background(dark)) {
        photo?.let {
            Image(
                it, doc.title,
                Modifier.fillMaxSize()
                    .pointerInput(Unit) {
                        detectTransformGestures { _, drag, zoom, _ ->
                            scale = (scale * zoom).coerceIn(1f, 6f)
                            val limitX = size.width * (scale - 1f) / 2f
                            val limitY = size.height * (scale - 1f) / 2f
                            pan = Offset((pan.x + drag.x).coerceIn(-limitX, limitX), (pan.y + drag.y).coerceIn(-limitY, limitY))
                        }
                    }
                    .graphicsLayer { scaleX = scale; scaleY = scale; translationX = pan.x; translationY = pan.y },
                contentScale = ContentScale.Fit,
            )
        }
        Row(
            Modifier.statusBarsPadding().fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            RoundIcon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", fill = chip, tint = Color.White, onClick = onBack)
            T(doc.title, Modifier.weight(1f), size = 19, weight = 700, color = Color.White, maxLines = 1)
            RoundIcon(Icons.Rounded.Edit, "Rename or delete", fill = chip, tint = Color.White) { editing = true }
        }
    }
    if (editing) {
        var title by rememberSaveable { mutableStateOf(doc.title) }
        Sheet({ editing = false }) { close ->
            T("Document", size = 26, weight = 800)
            Field(title, { title = it }, "Title")
            Pill("Save title", Modifier.fillMaxWidth(), enabled = title.isNotBlank()) { onRename(title.trim()); close() }
            Pill("Delete for good", Modifier.fillMaxWidth(), Icons.Rounded.Delete, palette.raised, palette.bad) { onDelete() }
        }
    }
}
