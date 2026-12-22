package com.wheezyturbo.kinspace

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.provider.CalendarContract
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import com.wheezyturbo.kit.CardShape
import com.wheezyturbo.kit.Gap
import com.wheezyturbo.kit.Pill
import com.wheezyturbo.kit.RoundIcon
import com.wheezyturbo.kit.T
import com.wheezyturbo.kit.open
import com.wheezyturbo.kit.palette
import com.wheezyturbo.kit.press
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate

@Composable
fun DocScreen(kin: Kin, doc: Doc) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val today = LocalDate.now().toEpochDay()
    val who = kin.vault.member(doc.memberId)
    var editing by remember { mutableStateOf(false) }
    var zoomed by remember { mutableStateOf<String?>(null) }
    val pager = rememberPagerState { doc.pages.size }

    Column(
        Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RoundIcon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") { kin.go(null) }
            Box(Modifier.weight(1f))
            if (doc.pages.isNotEmpty()) {
                RoundIcon(Icons.Rounded.Share, "Share document") {
                    scope.launch { if (!sharePages(context, kin.store, doc)) kin.snack.show("These pages haven't synced to this phone yet") }
                }
            }
            RoundIcon(Icons.Rounded.Edit, "Edit document") { editing = true }
        }
        if (doc.pages.isNotEmpty()) {
            Box(Modifier.fillMaxWidth().height(400.dp).clip(RoundedCornerShape(36.dp)).background(palette.surface)) {
                HorizontalPager(pager) { i ->
                    val id = doc.pages[i]
                    val picture = rememberPicture(kin.store, id, thumb = false)
                    Box(Modifier.fillMaxSize().press(label = "Zoom") { zoomed = id }, contentAlignment = Alignment.Center) {
                        if (picture != null) Image(picture, "Page ${i + 1}", Modifier.fillMaxSize().padding(14.dp), contentScale = ContentScale.Fit)
                        else Icon(doc.kind.icon, null, Modifier.size(54.dp), tint = palette.muted)
                    }
                }
                if (doc.pages.size > 1) {
                    T(
                        "${pager.currentPage + 1} of ${doc.pages.size}",
                        Modifier.align(Alignment.BottomCenter).padding(14.dp).clip(CircleShape).background(palette.ink).padding(horizontal = 14.dp, vertical = 6.dp),
                        size = 14, weight = 600, color = palette.bg,
                    )
                }
            }
        }
        T(doc.title, Modifier.padding(start = 4.dp, top = 4.dp), size = 32, weight = 800)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            if (who != null) Face(who, 38)
            T(listOf(who?.name ?: "Whole family", doc.kind.label).joinToString(", "), Modifier.padding(start = 4.dp), size = 17, weight = 500, color = palette.muted)
        }
        if (doc.due != null) {
            val near = doc.due <= today + 60
            val bg = if (near) palette.accent else palette.surface
            val fg = if (near) palette.onAccent else palette.ink
            Column(Modifier.fillMaxWidth().clip(CardShape).background(bg).padding(20.dp)) {
                T("Due ${away(doc.due, today)}", size = 24, weight = 800, color = fg)
                T(longDate(doc.due), color = fg)
                Gap(14)
                Pill("Add to calendar", Modifier.fillMaxWidth(), Icons.Rounded.CalendarMonth, fg, bg, height = 50) {
                    context.open(
                        Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI)
                            .putExtra(CalendarContract.Events.TITLE, listOfNotNull(doc.title, who?.name).joinToString(", "))
                            .putExtra(CalendarContract.EXTRA_EVENT_ALL_DAY, true)
                            .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, doc.due * 86_400_000L)
                            .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, (doc.due + 1) * 86_400_000L),
                    )
                }
            }
        }
        if (doc.notes.isNotBlank()) Note("Notes", doc.notes)
        if (doc.text.isNotBlank()) Note("Words found on the page", doc.text)
        Gap(20)
    }
    if (editing) {
        DetailsSheet(
            kin, doc, isNew = false, onDismiss = { editing = false },
            onDelete = {
                kin.go(null)
                kin.update { it.save(doc.copy(gone = true)) }
                kin.snack.show("${doc.title} deleted", "Undo") {
                    kin.update { v -> v.save((v.docs.find { it.id == doc.id } ?: doc).copy(gone = false)) }
                }
            },
        ) { saved -> kin.update { it.save(saved) } }
    }
    zoomed?.let { Zoom(kin.store, it) { zoomed = null } }
}

@Composable
private fun Note(label: String, text: String) {
    Column(Modifier.fillMaxWidth().clip(CardShape).background(palette.surface).padding(20.dp)) {
        T(label, size = 14, weight = 600, color = palette.muted)
        Gap(4)
        SelectionContainer { T(text) }
    }
}

@Composable
private fun Zoom(store: Store, id: String, onClose: () -> Unit) {
    val picture = rememberPicture(store, id, thumb = false)
    var scale by remember { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize().background(Color(0xFF050B0C))) {
            picture?.let {
                Image(
                    it, null,
                    Modifier.fillMaxSize()
                        .pointerInput(Unit) { detectTapGestures(onDoubleTap = { scale = if (scale > 1f) 1f else 2.5f; pan = Offset.Zero }) }
                        .pointerInput(Unit) {
                            detectTransformGestures { _, drag, zoom, _ ->
                                scale = (scale * zoom).coerceIn(1f, 6f)
                                val x = size.width * (scale - 1f) / 2f
                                val y = size.height * (scale - 1f) / 2f
                                pan = Offset((pan.x + drag.x).coerceIn(-x, x), (pan.y + drag.y).coerceIn(-y, y))
                            }
                        }
                        .graphicsLayer { scaleX = scale; scaleY = scale; translationX = pan.x; translationY = pan.y },
                    contentScale = ContentScale.Fit,
                )
            }
            RoundIcon(Icons.Rounded.Close, "Close", Modifier.statusBarsPadding().padding(18.dp), Color(0xFF1D3135), Color.White, onClose)
        }
    }
}

fun sharedFolder(context: Context) = File(context.cacheDir, "shared").apply { mkdirs() }

fun shareFiles(context: Context, files: List<File>, type: String, title: String) {
    val uris = ArrayList(files.map { FileProvider.getUriForFile(context, "${context.packageName}.files", it) })
    val send = if (uris.size == 1) Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, uris[0])
    else Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
    send.setType(type).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    send.clipData = ClipData.newRawUri(null, uris[0]).apply { uris.drop(1).forEach { addItem(ClipData.Item(it)) } }
    context.open(Intent.createChooser(send, title))
}

/** Shares unlocked copies of the pages. The copies are deleted the next time the app starts. */
private suspend fun sharePages(context: Context, store: Store, doc: Doc): Boolean {
    val files = withContext(Dispatchers.IO) {
        val name = doc.title.replace(Regex("[^\\p{L}\\p{N}]+"), "-").trim('-').ifBlank { "document" }
        doc.pages.mapIndexedNotNull { i, id ->
            runCatching { File(sharedFolder(context), "$name-${i + 1}.jpg").apply { writeBytes(store.read(id)) } }.getOrNull()
        }
    }
    if (files.isNotEmpty()) shareFiles(context, files, "image/jpeg", "Share document")
    return files.isNotEmpty()
}

/** A plain-text summary for a sitter, school or doctor. */
fun sharePass(context: Context, m: Member) {
    val text = listOfNotNull(
        m.name,
        m.birth?.let { "Born ${longDate(it)}" },
        m.blood.ifBlank { null }?.let { "Blood group: $it" },
        m.allergies.ifBlank { null }?.let { "Allergies: $it" },
        m.notes.ifBlank { null }?.let { "Good to know: $it" },
        m.phone.ifBlank { null }?.let { "Phone: $it" },
    ).joinToString("\n")
    context.open(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), "Share pass"))
}
