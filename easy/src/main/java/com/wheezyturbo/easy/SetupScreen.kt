package com.wheezyturbo.easy

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PhotoLibrary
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.wheezyturbo.kit.CardShape
import com.wheezyturbo.kit.Field
import com.wheezyturbo.kit.Pill
import com.wheezyturbo.kit.RoundIcon
import com.wheezyturbo.kit.Sheet
import com.wheezyturbo.kit.Snack
import com.wheezyturbo.kit.T
import com.wheezyturbo.kit.newId
import com.wheezyturbo.kit.palette
import com.wheezyturbo.kit.press
import com.wheezyturbo.kit.rememberContactPicker
import kotlinx.coroutines.launch

@Composable
fun SetupScreen(home: Home, update: Update, snack: Snack, onBack: () -> Unit) {
    var editing by remember { mutableStateOf<Person?>(null) }
    var adding by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize().statusBarsPadding(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 130.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Row(Modifier.padding(bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    RoundIcon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onClick = onBack)
                    Spacer(Modifier.width(14.dp))
                    T("People to call", size = 28, weight = 700)
                }
                T("They appear as large buttons in this order. This page is for whoever sets up the phone.", size = 17, color = palette.muted)
            }
            items(home.people, key = { it.id }) { person ->
                val photo by rememberPhoto(person)
                Row(
                    Modifier.animateItem().press { editing = person }.fillMaxWidth().clip(CardShape)
                        .background(palette.surface).padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(56.dp).clip(CircleShape).background(palette.raised), contentAlignment = Alignment.Center) {
                        photo?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                            ?: T(person.name.take(1).uppercase(), size = 24, weight = 700)
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        T(person.name, size = 19, weight = 700, maxLines = 1)
                        T(person.phone, color = palette.muted, maxLines = 1)
                    }
                    if (person != home.people.first()) {
                        RoundIcon(Icons.Rounded.ArrowUpward, "Move ${person.name} up", fill = palette.raised) { update { it.raise(person.id) } }
                    }
                }
            }
        }
        Pill(
            "Add person", Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 18.dp),
            Icons.Rounded.PersonAdd, palette.accent, palette.onAccent, height = 66,
        ) { adding = true }
    }
    if (adding) PersonSheet(null, snack, { adding = false }, {}) { p -> update { it.save(p) } }
    editing?.let { old ->
        PersonSheet(
            old, snack, { editing = null },
            onDelete = {
                update { it.remove(old.id) }
                snack.show("${old.name} removed", "Undo") { update { it.save(old) } }
            },
        ) { p -> update { it.save(p) } }
    }
}

@Composable
private fun PersonSheet(old: Person?, snack: Snack, onDismiss: () -> Unit, onDelete: () -> Unit, onSave: (Person) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val id = rememberSaveable { old?.id ?: newId() }
    var name by rememberSaveable { mutableStateOf(old?.name.orEmpty()) }
    var phone by rememberSaveable { mutableStateOf(old?.phone.orEmpty()) }
    var photo by rememberSaveable { mutableStateOf(old?.photo ?: false) }
    val contacts = rememberContactPicker { n, p -> name = n; phone = p }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                if (importPhoto(context, uri, id)) photo = true else snack.show("That picture could not be read")
            }
        }
    }
    Sheet(onDismiss) { close ->
        T(if (old == null) "Add a person" else "Edit person", size = 26, weight = 700)
        Pill("Choose from contacts", Modifier.fillMaxWidth(), Icons.Rounded.Contacts, palette.raised, palette.ink) { contacts() }
        Field(name, { name = it }, "Name on the button, such as Mum")
        Field(phone, { phone = it }, "Phone", keyboard = KeyboardType.Phone)
        Pill(if (photo) "Photo added, tap to change" else "Add a photo", Modifier.fillMaxWidth(), Icons.Rounded.PhotoLibrary, palette.raised, palette.ink) {
            gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }
        Pill("Save person", Modifier.fillMaxWidth(), enabled = name.isNotBlank() && phone.isNotBlank()) {
            onSave(Person(id, name.trim(), phone.trim(), photo))
            close()
        }
        if (old != null) {
            Pill("Remove person", Modifier.fillMaxWidth(), Icons.Rounded.Delete, palette.raised, palette.bad) { onDelete(); close() }
        }
    }
}
