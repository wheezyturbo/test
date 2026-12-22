package com.wheezyturbo.kinspace

import android.Manifest
import android.net.Uri
import android.os.Build
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.wheezyturbo.kit.Choice
import com.wheezyturbo.kit.Field
import com.wheezyturbo.kit.PickDate
import com.wheezyturbo.kit.Pill
import com.wheezyturbo.kit.RoundIcon
import com.wheezyturbo.kit.Sheet
import com.wheezyturbo.kit.T
import com.wheezyturbo.kit.palette
import com.wheezyturbo.kit.rememberContactPicker
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDate

/** Collects pages, reads them, then moves on to a prefilled details sheet. */
@Composable
fun AddSheet(kin: Kin, memberId: String?, onDone: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val shot = remember { File(sharedFolder(context), "capture.jpg") }
    var draft by remember { mutableStateOf<Doc?>(null) }
    var reading by remember { mutableStateOf(false) }

    fun take(uris: List<Uri>) {
        if (uris.isEmpty()) return
        reading = true
        scope.launch {
            val results = uris.map { runCatching { kin.store.import(it) }.getOrNull() }
            shot.delete()
            reading = false
            val good = results.filterNotNull()
            if (good.isEmpty()) {
                kin.snack.show("That file could not be read")
                onDone()
                return@launch
            }
            val text = good.joinToString("\n") { it.second }.trim()
            val dayFirst = DateFormat.getDateFormatOrder(context).let { it.indexOf('d') < it.indexOf('M') }
            val g = guess(text, kin.vault.people, LocalDate.now(), dayFirst)
            draft = Doc(
                title = g.title, kind = g.kind, memberId = memberId ?: g.memberId, due = g.due?.toEpochDay(),
                pages = good.flatMap { it.first }, text = text.take(20_000),
            )
        }
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { if (it) take(listOf(Uri.fromFile(shot))) }
    val photos = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(10)) { take(it) }
    val files = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { take(listOfNotNull(it)) }

    val ready = draft
    if (ready != null) {
        DetailsSheet(kin, ready, isNew = true, onDismiss = onDone, onDelete = null) { doc ->
            kin.update { it.save(doc) }
            kin.snack.show("${doc.title} saved")
        }
        return
    }
    Sheet(onDone) {
        T(if (reading) "Reading your document" else "Add a document", size = 28, weight = 800)
        if (reading) {
            T("This happens on your phone.", color = palette.muted)
            LinearProgressIndicator(Modifier.fillMaxWidth().padding(vertical = 26.dp), color = palette.hero, trackColor = palette.raised)
            return@Sheet
        }
        T("Kinspace reads the page and suggests a title, person and date.", color = palette.muted)
        Pill("Scan with camera", Modifier.fillMaxWidth(), Icons.Rounded.PhotoCamera, height = 64) {
            runCatching { camera.launch(FileProvider.getUriForFile(context, "${context.packageName}.files", shot)) }
                .onFailure { kin.snack.show("No camera app found"); onDone() }
        }
        Pill("Choose photos", Modifier.fillMaxWidth(), Icons.Rounded.PhotoLibrary, palette.raised, palette.ink) {
            photos.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }
        Pill("Choose a PDF", Modifier.fillMaxWidth(), Icons.Rounded.PictureAsPdf, palette.raised, palette.ink) {
            files.launch(arrayOf("application/pdf", "image/*"))
        }
        Pill("Just write the details", Modifier.fillMaxWidth(), Icons.Rounded.Edit, palette.raised, palette.ink) {
            draft = Doc(title = "", kind = Kind.OTHER, memberId = memberId)
        }
    }
}

@Composable
fun DetailsSheet(kin: Kin, doc: Doc, isNew: Boolean, onDismiss: () -> Unit, onDelete: (() -> Unit)?, onSave: (Doc) -> Unit) {
    val context = LocalContext.current
    var title by rememberSaveable { mutableStateOf(doc.title) }
    var kind by rememberSaveable { mutableStateOf(doc.kind) }
    var member by rememberSaveable { mutableStateOf(doc.memberId) }
    var due by rememberSaveable { mutableStateOf(doc.due) }
    var notes by rememberSaveable { mutableStateOf(doc.notes) }
    var picking by remember { mutableStateOf(false) }
    // Asked for once there is a date to be reminded about. A refusal only means no reminder.
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}

    Sheet(onDismiss) { close ->
        T(if (!isNew) "Edit document" else if (doc.text.isNotEmpty()) "Check the details" else "Document details", size = 28, weight = 800)
        if (isNew && doc.text.isNotEmpty()) T("These came from the page and may be wrong.", color = palette.muted)
        Field(title, { title = it }, "Title")
        T("Who is it for?", Modifier.padding(top = 6.dp), weight = 600)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Option("Whole family", member == null) { member = null }
            kin.vault.people.forEach { m -> Option(m.name, member == m.id) { member = m.id } }
        }
        T("What is it?", Modifier.padding(top = 6.dp), weight = 600)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Kind.entries.forEach { k -> Option(k.label, kind == k) { kind = k } }
        }
        Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill(due?.let { "Due ${longDate(it)}" } ?: "Set expiry or renewal", Modifier.weight(1f), Icons.Rounded.CalendarMonth, palette.raised, palette.ink) { picking = true }
            if (due != null) RoundIcon(Icons.Rounded.Close, "Clear date", Modifier.padding(top = 5.dp), palette.raised) { due = null }
        }
        Field(notes, { notes = it }, "Notes (optional)", lines = 2)
        Pill("Save document", Modifier.fillMaxWidth(), height = 62, enabled = title.isNotBlank()) {
            onSave(doc.copy(title = title.trim(), kind = kind, memberId = member, due = due, notes = notes.trim()))
            if (due != null && !canNotify(context) && Build.VERSION.SDK_INT >= 33) ask.launch(Manifest.permission.POST_NOTIFICATIONS)
            close()
        }
        if (onDelete != null) Pill("Delete document", Modifier.fillMaxWidth(), Icons.Rounded.Delete, palette.raised, palette.bad) { onDelete(); close() }
    }
    if (picking) PickDate(due?.let(LocalDate::ofEpochDay) ?: LocalDate.now(), { picking = false }) { due = it.toEpochDay() }
}

/** A chip for white sheets, where the unselected state needs its own fill. */
@Composable
private fun Option(text: String, selected: Boolean, onClick: () -> Unit) {
    if (selected) Choice(text, true, onClick = onClick) else Pill(text, fill = palette.raised, tint = palette.muted, height = 44, onClick = onClick)
}

@Composable
fun PersonSheet(old: Member?, suggested: Int, onDismiss: () -> Unit, onDelete: (() -> Unit)?, onSave: (Member) -> Unit) {
    var name by rememberSaveable { mutableStateOf(old?.name.orEmpty()) }
    var relation by rememberSaveable { mutableStateOf(old?.relation.orEmpty()) }
    var color by rememberSaveable { mutableIntStateOf(suggested) }
    var birth by rememberSaveable { mutableStateOf(old?.birth) }
    var phone by rememberSaveable { mutableStateOf(old?.phone.orEmpty()) }
    var blood by rememberSaveable { mutableStateOf(old?.blood.orEmpty()) }
    var allergies by rememberSaveable { mutableStateOf(old?.allergies.orEmpty()) }
    var notes by rememberSaveable { mutableStateOf(old?.notes.orEmpty()) }
    var picking by remember { mutableStateOf(false) }
    val pick = rememberContactPicker { n, p -> if (name.isBlank()) name = n; phone = p }
    Sheet(onDismiss) { close ->
        T(if (old == null) "Add a person" else "Edit person", size = 28, weight = 800)
        Field(name, { name = it }, "Name")
        Field(relation, { relation = it }, "Relation, such as Grandma")
        ColorDots(color) { color = it }
        Pill(birth?.let { "Born ${longDate(it)}" } ?: "Set birthday", Modifier.fillMaxWidth(), Icons.Rounded.CalendarMonth, palette.raised, palette.ink) { picking = true }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Field(phone, { phone = it }, "Phone", Modifier.weight(1f), KeyboardType.Phone)
            RoundIcon(Icons.Rounded.Contacts, "Choose from contacts", Modifier.padding(top = 8.dp), palette.raised) { pick() }
        }
        Field(blood, { blood = it }, "Blood group")
        Field(allergies, { allergies = it }, "Allergies")
        Field(notes, { notes = it }, "Good to know, such as doctor or school", lines = 2)
        Pill("Save person", Modifier.fillMaxWidth(), height = 62, enabled = name.isNotBlank()) {
            onSave(
                (old ?: Member(name = "")).copy(
                    name = name.trim(), relation = relation.trim(), color = color, birth = birth, phone = phone.trim(),
                    blood = blood.trim(), allergies = allergies.trim(), notes = notes.trim(),
                ),
            )
            close()
        }
        if (onDelete != null) Pill("Remove person", Modifier.fillMaxWidth(), Icons.Rounded.Delete, palette.raised, palette.bad) { onDelete(); close() }
    }
    if (picking) PickDate(birth?.let(LocalDate::ofEpochDay) ?: LocalDate.of(1990, 1, 1), { picking = false }) { birth = it.toEpochDay() }
}
