package com.wheezyturbo.vital

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.wheezyturbo.kit.CardShape
import com.wheezyturbo.kit.Choice
import com.wheezyturbo.kit.Field
import com.wheezyturbo.kit.Gap
import com.wheezyturbo.kit.PickDate
import com.wheezyturbo.kit.Pill
import com.wheezyturbo.kit.RoundIcon
import com.wheezyturbo.kit.Sheet
import com.wheezyturbo.kit.Snack
import com.wheezyturbo.kit.T
import com.wheezyturbo.kit.dial
import com.wheezyturbo.kit.fit
import com.wheezyturbo.kit.newId
import com.wheezyturbo.kit.open
import com.wheezyturbo.kit.palette
import com.wheezyturbo.kit.press
import com.wheezyturbo.kit.rememberContactPicker
import com.wheezyturbo.kit.rise
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
fun CardScreen(card: Card, update: Update, snack: Snack, onView: (String) -> Unit) {
    val context = LocalContext.current
    var editing by remember { mutableStateOf(false) }
    var contact by remember { mutableStateOf<Contact?>(null) }
    var addingContact by remember { mutableStateOf(false) }
    var addingPhoto by remember { mutableStateOf(false) }

    Column(
        Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).navigationBarsPadding()
            .padding(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(Modifier.padding(start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            T("Vital", Modifier.weight(1f), size = 28, weight = 800)
            RoundIcon(Icons.Rounded.Edit, "Edit card") { editing = true }
        }
        Hero(card, Modifier.rise().press { editing = true })
        Facts(card) { editing = true }

        Title("People to call", "Add person") { addingContact = true }
        if (card.contacts.isEmpty()) Hint("The first person here also shows on your lock screen notice.")
        card.contacts.forEach { ContactRow(it, onEdit = { contact = it }) { context.dial(it.phone) } }

        Title("Documents", "Add document") { addingPhoto = true }
        if (card.documents.isEmpty()) {
            Hint("Keep photos of your ID, insurance or prescriptions here. They stay on this phone and never show on the lock screen.")
        }
        card.documents.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                pair.forEach { doc -> DocumentTile(doc, Modifier.weight(1f)) { onView(doc.id) } }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        Gap(4)
        LockToggle(card, update, snack)
    }

    if (editing) EditSheet(card, update) { editing = false }
    if (addingContact) ContactSheet(null, { addingContact = false }, {}) { c -> update { it.copy(contacts = it.contacts + c) } }
    contact?.let { old ->
        ContactSheet(
            old, { contact = null },
            onDelete = {
                update { c -> c.copy(contacts = c.contacts.filter { it.id != old.id }) }
                snack.show("${old.name} removed", "Undo") { update { it.copy(contacts = it.contacts + old) } }
            },
        ) { saved -> update { c -> c.copy(contacts = c.contacts.map { if (it.id == saved.id) saved else it }) } }
    }
    if (addingPhoto) {
        PhotoSheet(snack, { addingPhoto = false }) { doc -> update { it.copy(documents = it.documents + doc) } }
    }
}

@Composable
fun Hero(card: Card, modifier: Modifier = Modifier) {
    val soft = palette.onHero.copy(alpha = 0.8f)
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(36.dp)).background(palette.hero).padding(26.dp)) {
        T(card.name.ifBlank { "Add your name" }, size = 30, weight = 800, color = palette.onHero)
        card.birth?.let { birth ->
            val date = LocalDate.ofEpochDay(birth).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG))
            T("Age ${card.age()}, born $date", color = soft, weight = 500)
        }
        Gap(26)
        T("Blood group", color = soft, weight = 500)
        val blood = card.blood.ifBlank { "Not set" }
        T(blood, size = fit(blood, 112, 3), weight = 800, color = palette.onHero, maxLines = 1)
    }
}

/** Medical details. With no [onEdit], empty sections are left out. */
@Composable
fun Facts(card: Card, onEdit: (() -> Unit)?) {
    Fact(Icons.Rounded.Warning, "Allergies", card.allergies, onEdit, alert = true)
    Fact(Icons.Rounded.MonitorHeart, "Conditions", card.conditions, onEdit)
    Fact(Icons.Rounded.Medication, "Medicines", card.medicines, onEdit)
    if (card.notes.isNotBlank()) Fact(Icons.AutoMirrored.Rounded.Notes, "Notes", card.notes, onEdit)
}

@Composable
private fun Fact(icon: ImageVector, label: String, text: String, onEdit: (() -> Unit)?, alert: Boolean = false) {
    if (text.isBlank() && onEdit == null) return
    val strong = alert && text.isNotBlank()
    val fg = if (strong) palette.onAccent else palette.ink
    Row(
        (if (onEdit != null) Modifier.press(onClick = onEdit) else Modifier)
            .fillMaxWidth().clip(CardShape)
            .background(if (strong) palette.accent else palette.surface)
            .padding(20.dp),
    ) {
        Icon(icon, null, Modifier.size(26.dp), tint = if (strong) fg else palette.hero)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            T(label, size = 15, weight = 600, color = if (strong) fg else palette.muted)
            Gap(2)
            T(
                text.ifBlank { "Tap to add" }, size = 19,
                weight = if (text.isBlank()) 400 else 600,
                color = if (text.isBlank()) palette.muted else fg,
            )
        }
    }
}

@Composable
private fun Title(text: String, action: String, onAdd: () -> Unit) {
    Row(Modifier.padding(start = 4.dp, top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        T(text, Modifier.weight(1f), size = 21, weight = 700)
        RoundIcon(Icons.Rounded.Add, action, onClick = onAdd)
    }
}

@Composable
private fun Hint(text: String) = T(text, Modifier.padding(horizontal = 4.dp), size = 15, color = palette.muted)

@Composable
fun ContactRow(contact: Contact, onEdit: (() -> Unit)?, onCall: () -> Unit) {
    Row(
        (if (onEdit != null) Modifier.press(onClick = onEdit) else Modifier)
            .fillMaxWidth().clip(CardShape).background(palette.surface).padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            T(contact.name, size = 18, weight = 700, maxLines = 1)
            T(listOf(contact.relation, contact.phone).filter { it.isNotBlank() }.joinToString(", "), size = 15, color = palette.muted)
        }
        Spacer(Modifier.width(10.dp))
        Box(
            Modifier.press(onClick = onCall).size(56.dp).clip(CircleShape).background(palette.good),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Rounded.Call, "Call ${contact.name}", tint = palette.surface) }
    }
}

@Composable
private fun DocumentTile(doc: Document, modifier: Modifier, onClick: () -> Unit) {
    val photo by rememberPhoto(doc.id, thumb = true)
    Column(modifier.press(onClick = onClick)) {
        Box(Modifier.fillMaxWidth().aspectRatio(1.25f).clip(CardShape).background(palette.surface)) {
            photo?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
        }
        T(doc.title, Modifier.padding(start = 6.dp, top = 6.dp), weight = 600, maxLines = 1)
    }
}

@Composable
private fun LockToggle(card: Card, update: Update, snack: Snack) {
    val context = LocalContext.current
    fun turn(on: Boolean) = update { it.copy(onLockScreen = on) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (canNotify(context)) {
            turn(true)
        } else {
            snack.show("Notifications are off for Vital", "Settings") {
                context.open(
                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
                )
            }
        }
    }
    val on = card.onLockScreen && canNotify(context)
    Row(
        Modifier.fillMaxWidth().clip(CardShape).background(palette.surface).padding(20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Lock, null, tint = palette.hero)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            T("Show on lock screen", size = 17, weight = 700)
            T("Anyone holding your phone can then read your medical details and first contact.", size = 14, color = palette.muted)
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = on,
            onCheckedChange = { want ->
                if (!want || canNotify(context)) turn(want)
                else if (Build.VERSION.SDK_INT >= 33) ask.launch(Manifest.permission.POST_NOTIFICATIONS)
                else snack.show("Turn on notifications for Vital in Settings first")
            },
            colors = SwitchDefaults.colors(checkedTrackColor = palette.hero, checkedThumbColor = Color.White),
        )
    }
}

@Composable
private fun EditSheet(card: Card, update: Update, onDismiss: () -> Unit) {
    var name by rememberSaveable { mutableStateOf(card.name) }
    var birth by rememberSaveable { mutableStateOf(card.birth) }
    var blood by rememberSaveable { mutableStateOf(card.blood) }
    var allergies by rememberSaveable { mutableStateOf(card.allergies) }
    var conditions by rememberSaveable { mutableStateOf(card.conditions) }
    var medicines by rememberSaveable { mutableStateOf(card.medicines) }
    var notes by rememberSaveable { mutableStateOf(card.notes) }
    var picking by remember { mutableStateOf(false) }
    Sheet(onDismiss) { close ->
        T("Your details", size = 26, weight = 800)
        Field(name, { name = it }, "Full name")
        Pill(
            birth?.let { "Born " + LocalDate.ofEpochDay(it).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG)) } ?: "Set date of birth",
            Modifier.fillMaxWidth(), Icons.Rounded.CalendarMonth, palette.raised, palette.ink,
        ) { picking = true }
        T("Blood group", Modifier.padding(top = 6.dp), weight = 600)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("O+", "O\u2212", "A+", "A\u2212", "B+", "B\u2212", "AB+", "AB\u2212").forEach { b ->
                Choice(b, blood == b) { blood = if (blood == b) "" else b }
            }
        }
        Field(allergies, { allergies = it }, "Allergies", lines = 2)
        Field(conditions, { conditions = it }, "Conditions", lines = 2)
        Field(medicines, { medicines = it }, "Medicines and doses", lines = 2)
        Field(notes, { notes = it }, "Anything else a helper should know", lines = 2)
        Pill("Save details", Modifier.fillMaxWidth(), height = 62) {
            update {
                it.copy(
                    name = name.trim(), birth = birth, blood = blood, allergies = allergies.trim(),
                    conditions = conditions.trim(), medicines = medicines.trim(), notes = notes.trim(),
                )
            }
            close()
        }
    }
    if (picking) PickDate(birth?.let(LocalDate::ofEpochDay) ?: LocalDate.of(1990, 1, 1), { picking = false }) { birth = it.toEpochDay() }
}

@Composable
private fun ContactSheet(old: Contact?, onDismiss: () -> Unit, onDelete: () -> Unit, onSave: (Contact) -> Unit) {
    var name by rememberSaveable { mutableStateOf(old?.name.orEmpty()) }
    var phone by rememberSaveable { mutableStateOf(old?.phone.orEmpty()) }
    var relation by rememberSaveable { mutableStateOf(old?.relation.orEmpty()) }
    val pick = rememberContactPicker { n, p -> name = n; phone = p }
    Sheet(onDismiss) { close ->
        T(if (old == null) "Person to call" else "Edit person", size = 26, weight = 800)
        Field(name, { name = it }, "Name")
        Field(phone, { phone = it }, "Phone", keyboard = KeyboardType.Phone)
        Field(relation, { relation = it }, "Relation, such as Sister")
        Pill("Choose from contacts", Modifier.fillMaxWidth(), Icons.Rounded.Contacts, palette.raised, palette.ink) { pick() }
        Pill("Save person", Modifier.fillMaxWidth(), enabled = name.isNotBlank() && phone.isNotBlank()) {
            onSave((old ?: Contact(name = "", phone = "", relation = "")).copy(name = name.trim(), phone = phone.trim(), relation = relation.trim()))
            close()
        }
        if (old != null) {
            Pill("Remove person", Modifier.fillMaxWidth(), Icons.Rounded.Delete, palette.raised, palette.bad) { onDelete(); close() }
        }
    }
}

@Composable
private fun PhotoSheet(snack: Snack, onDismiss: () -> Unit, onAdd: (Document) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var title by rememberSaveable { mutableStateOf("") }
    val shot = remember { File(File(context.cacheDir, "shared").apply { mkdirs() }, "capture.jpg") }

    Sheet(onDismiss) { close ->
        fun take(uri: Uri) {
            scope.launch {
                val id = newId()
                val ok = importPhoto(context, uri, id)
                shot.delete()
                if (ok) onAdd(Document(id, title.trim().ifBlank { "Document" })) else snack.show("That picture could not be read")
                close()
            }
        }
        val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { if (it != null) take(it) }
        val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { if (it) take(Uri.fromFile(shot)) }

        T("Add a document", size = 26, weight = 800)
        Field(title, { title = it }, "Title, such as Insurance card")
        Pill("Take a photo", Modifier.fillMaxWidth(), Icons.Rounded.PhotoCamera) {
            runCatching { camera.launch(FileProvider.getUriForFile(context, "${context.packageName}.files", shot)) }
                .onFailure { snack.show("No camera app found"); close() }
        }
        Pill("Choose a picture", Modifier.fillMaxWidth(), Icons.Rounded.PhotoLibrary, palette.raised, palette.ink) {
            gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }
    }
}
