package com.wheezyturbo.kinspace

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Cottage
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Diversity1
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.wheezyturbo.kit.CardShape
import com.wheezyturbo.kit.Choice
import com.wheezyturbo.kit.Empty
import com.wheezyturbo.kit.Field
import com.wheezyturbo.kit.Gap
import com.wheezyturbo.kit.Pill
import com.wheezyturbo.kit.RoundIcon
import com.wheezyturbo.kit.T
import com.wheezyturbo.kit.dial
import com.wheezyturbo.kit.palette
import com.wheezyturbo.kit.press
import com.wheezyturbo.kit.rise
import java.time.LocalDate
import java.time.LocalTime
import java.time.Period
import java.time.YearMonth
import java.time.format.DateTimeFormatter

val Kind.icon: ImageVector
    get() = when (this) {
        Kind.MEDICAL -> Icons.Rounded.Favorite
        Kind.IDENTITY -> Icons.Rounded.Badge
        Kind.INSURANCE -> Icons.Rounded.HealthAndSafety
        Kind.SCHOOL -> Icons.Rounded.School
        Kind.MONEY -> Icons.Rounded.AccountBalanceWallet
        Kind.HOME -> Icons.Rounded.Cottage
        Kind.TRAVEL -> Icons.Rounded.Flight
        Kind.LEGAL -> Icons.Rounded.Gavel
        Kind.OTHER -> Icons.Rounded.Description
    }

fun longDate(day: Long): String = LocalDate.ofEpochDay(day).format(DateTimeFormatter.ofPattern("d MMMM yyyy"))

private val PagePadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 170.dp)

@Composable
fun HomeScreen(kin: Kin) {
    val v = kin.vault
    val today = LocalDate.now().toEpochDay()
    var query by rememberSaveable { mutableStateOf("") }
    var adding by remember { mutableStateOf(false) }
    val hello = when (LocalTime.now().hour) { in 5..11 -> "Good morning"; in 12..17 -> "Good afternoon"; else -> "Good evening" }

    LazyColumn(Modifier.fillMaxSize().statusBarsPadding(), contentPadding = PagePadding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(Modifier.padding(start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    T(hello, size = 16, weight = 500, color = palette.muted)
                    T("The ${v.family} family", size = 28, weight = 800, maxLines = 1)
                }
                RoundIcon(Icons.Rounded.Diversity1, "Family and sync") { kin.go("family") }
            }
        }
        item { Field(query, { query = it }, "Ask, such as: Mum's passport, or expiring soon", size = 19) }
        if (query.isNotBlank()) {
            val hits = v.search(query, today)
            item { Heading(if (hits.isEmpty()) "Nothing matches yet" else if (hits.size == 1) "1 match" else "${hits.size} matches") }
            items(hits, key = { it.id }) { DocRow(kin, it, today, Modifier.animateItem()) }
            return@LazyColumn
        }
        item { Attention(kin, v.attention(today), today) }
        item { Heading("People") }
        item { PeopleGrid(kin) { adding = true } }
        val recent = v.live.sortedByDescending { it.added }.take(4)
        if (recent.isNotEmpty()) item { Heading("Added lately") }
        items(recent, key = { it.id }) { DocRow(kin, it, today, Modifier.animateItem()) }
    }
    if (adding) PersonSheet(null, v.people.size % PersonColors.size, { adding = false }, null) { m -> kin.update { it.save(m) } }
}

@Composable
fun Heading(text: String) = T(text, Modifier.padding(start = 4.dp, top = 12.dp), size = 20, weight = 700)

/** What needs doing, as a deck that opens out when tapped. */
@Composable
private fun Attention(kin: Kin, docs: List<Doc>, today: Long) {
    var open by rememberSaveable { mutableStateOf(false) }
    val soft = palette.onHero.copy(alpha = 0.78f)
    Column(
        Modifier.rise().fillMaxWidth().clip(RoundedCornerShape(36.dp)).background(palette.hero).animateContentSize().padding(24.dp),
    ) {
        if (docs.isEmpty()) {
            T("All clear", size = 34, weight = 800, color = palette.onHero)
            T("Nothing expires in the next 60 days.", color = soft)
            return@Column
        }
        T(if (docs.size == 1) "1 thing needs you" else "${docs.size} things need you", size = 30, weight = 800, color = palette.onHero)
        Gap(14)
        docs.take(if (open) docs.size else 2).forEach { d ->
            val late = d.due!! < today
            Row(
                Modifier.press { kin.go("doc:${d.id}") }.fillMaxWidth().padding(vertical = 5.dp).clip(RoundedCornerShape(24.dp))
                    .background(if (late) palette.accent else palette.onHero.copy(alpha = 0.12f)).padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val fg = if (late) palette.onAccent else palette.onHero
                Icon(d.kind.icon, null, Modifier.size(24.dp), tint = fg)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    T(d.title, weight = 700, color = fg, maxLines = 1)
                    kin.vault.member(d.memberId)?.let { T(it.name, size = 14, color = fg.copy(alpha = 0.8f), maxLines = 1) }
                }
                T(away(d.due, today), size = 15, weight = 600, color = fg)
            }
        }
        if (docs.size > 2) {
            T(
                if (open) "Show less" else "Show ${docs.size - 2} more", Modifier.press { open = !open }.padding(vertical = 12.dp),
                size = 15, weight = 700, color = palette.accent,
            )
        }
    }
}

@Composable
fun Face(member: Member, size: Int) {
    val (bg, fg) = PersonColors[member.color % PersonColors.size]
    Box(Modifier.size(size.dp).clip(RoundedCornerShape((size * 0.38f).dp)).background(bg), contentAlignment = Alignment.Center) {
        T(member.name.take(1).uppercase(), size = (size * 0.46f).toInt(), weight = 800, color = fg)
    }
}

@Composable
private fun PeopleGrid(kin: Kin, onAdd: () -> Unit) {
    val v = kin.vault
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        (v.people + null).chunked(2).forEachIndexed { r, row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEachIndexed { c, m ->
                    val shape = RoundedCornerShape(34.dp)
                    if (m == null) {
                        Column(
                            Modifier.weight(1f).rise(r * 2 + c).press(onClick = onAdd).height(148.dp).clip(shape).background(palette.raised).padding(20.dp),
                            verticalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Icon(Icons.Rounded.PersonAdd, null, Modifier.size(32.dp), tint = palette.ink)
                            T("Add person", size = 18, weight = 700)
                        }
                    } else {
                        val (bg, fg) = PersonColors[m.color % PersonColors.size]
                        val count = v.live.count { it.memberId == m.id }
                        Column(
                            Modifier.weight(1f).rise(r * 2 + c).press { kin.go("person:${m.id}") }.height(148.dp).clip(shape).background(bg).padding(20.dp),
                            verticalArrangement = Arrangement.SpaceBetween,
                        ) {
                            T(m.name.take(1).uppercase(), size = 50, weight = 800, color = fg)
                            Column {
                                T(m.name, size = 18, weight = 700, color = fg, maxLines = 1)
                                T(if (count == 1) "1 document" else "$count documents", size = 14, weight = 500, color = fg)
                            }
                        }
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun rememberPicture(store: Store, id: String?, thumb: Boolean): ImageBitmap? {
    val picture by produceState<ImageBitmap?>(null, id) { value = id?.let { store.picture(it, thumb) } }
    return picture
}

@Composable
fun DocRow(kin: Kin, doc: Doc, today: Long, modifier: Modifier = Modifier) {
    val who = kin.vault.member(doc.memberId)
    val picture = rememberPicture(kin.store, doc.pages.firstOrNull(), thumb = true)
    Row(
        modifier.press { kin.go("doc:${doc.id}") }.fillMaxWidth().clip(CardShape).background(palette.surface).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(58.dp, 68.dp).clip(RoundedCornerShape(18.dp)).background(palette.raised), contentAlignment = Alignment.Center) {
            if (picture != null) Image(picture, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            else Icon(doc.kind.icon, null, tint = palette.muted)
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            T(doc.title, size = 17, weight = 700, maxLines = 1)
            T(listOfNotNull(who?.name ?: "Whole family", doc.kind.label).joinToString(", "), size = 14, color = palette.muted, maxLines = 1)
            if (doc.due != null) {
                val near = doc.due <= today + 60
                T("Due ${away(doc.due, today)}", size = 14, weight = 600, color = if (near) palette.bad else palette.muted)
            }
        }
    }
}

@Composable
fun FilesScreen(kin: Kin, onAdd: () -> Unit) {
    val today = LocalDate.now().toEpochDay()
    var kind by rememberSaveable { mutableStateOf<Kind?>(null) }
    val all = kin.vault.live
    val shown = all.filter { kind == null || it.kind == kind }.sortedByDescending { it.added }
    LazyColumn(Modifier.fillMaxSize().statusBarsPadding(), contentPadding = PagePadding, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { T("Files", Modifier.padding(start = 4.dp, top = 6.dp), size = 30, weight = 800) }
        if (all.isEmpty()) {
            item {
                Empty(Icons.Rounded.FolderCopy, "Your vault is empty", "Scan a card, choose a photo or add a PDF. Kinspace reads it and suggests the details.") {
                    Pill("Add a document", onClick = onAdd)
                }
            }
        } else {
            item {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Choice("All", kind == null) { kind = null }
                    Kind.entries.filter { k -> all.any { it.kind == k } }.forEach { k -> Choice(k.label, kind == k) { kind = k } }
                }
            }
        }
        items(shown, key = { it.id }) { DocRow(kin, it, today, Modifier.animateItem()) }
    }
}

/** Every dated document on one line through time. */
@Composable
fun DatesScreen(kin: Kin) {
    val today = LocalDate.now().toEpochDay()
    val groups = kin.vault.dated().groupBy { YearMonth.from(LocalDate.ofEpochDay(it.due!!)) }
    LazyColumn(Modifier.fillMaxSize().statusBarsPadding(), contentPadding = PagePadding, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { T("Dates", Modifier.padding(start = 4.dp, top = 6.dp), size = 30, weight = 800) }
        if (groups.isEmpty()) {
            item { Empty(Icons.Rounded.CalendarMonth, "No dates to watch", "Add an expiry or renewal date to a document and it appears here, with a reminder before it's due.") }
        }
        groups.forEach { (month, docs) ->
            item(key = month.toString()) { Heading(month.format(DateTimeFormatter.ofPattern("MMMM yyyy"))) }
            items(docs, key = { it.id }) { d ->
                val date = LocalDate.ofEpochDay(d.due!!)
                val near = d.due <= today + 60
                Row(
                    Modifier.press { kin.go("doc:${d.id}") }.fillMaxWidth().clip(CardShape).background(palette.surface).padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        Modifier.size(64.dp).clip(RoundedCornerShape(22.dp)).background(if (near) palette.accent else palette.raised),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                    ) {
                        val fg = if (near) palette.onAccent else palette.ink
                        T("${date.dayOfMonth}", size = 25, weight = 800, color = fg)
                        T(date.format(DateTimeFormatter.ofPattern("EEE")), size = 13, weight = 600, color = fg)
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        T(d.title, size = 17, weight = 700, maxLines = 1)
                        T(kin.vault.member(d.memberId)?.name ?: "Whole family", size = 14, color = palette.muted, maxLines = 1)
                    }
                    T(away(d.due, today), size = 14, weight = 600, color = if (near) palette.bad else palette.muted)
                }
            }
        }
    }
}

@Composable
fun PersonScreen(kin: Kin, m: Member) {
    val context = LocalContext.current
    val today = LocalDate.now().toEpochDay()
    val docs = kin.vault.live.filter { it.memberId == m.id }.sortedByDescending { it.added }
    val (bg, fg) = PersonColors[m.color % PersonColors.size]
    var editing by remember { mutableStateOf(false) }
    var adding by remember { mutableStateOf(false) }
    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 60.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RoundIcon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") { kin.go(null) }
                Spacer(Modifier.weight(1f))
                RoundIcon(Icons.Rounded.Edit, "Edit person") { editing = true }
            }
        }
        item {
            Column(Modifier.rise().padding(vertical = 4.dp).fillMaxWidth().clip(RoundedCornerShape(40.dp)).background(bg).padding(26.dp)) {
                T(m.name, size = 38, weight = 800, color = fg)
                val age = m.birth?.let { Period.between(LocalDate.ofEpochDay(it), LocalDate.now()).years }?.takeIf { it >= 0 }
                val line = listOfNotNull(m.relation.ifBlank { null }, age?.let { "age $it" }).joinToString(", ")
                if (line.isNotEmpty()) T(line, size = 17, weight = 500, color = fg)
                if (m.blood.isNotBlank() || m.allergies.isNotBlank() || m.notes.isNotBlank()) {
                    Gap(20)
                    if (m.blood.isNotBlank()) Detail("Blood group", m.blood, fg)
                    if (m.allergies.isNotBlank()) Detail("Allergies", m.allergies, fg)
                    if (m.notes.isNotBlank()) Detail("Good to know", m.notes, fg)
                }
                Gap(18)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (m.phone.isNotBlank()) Pill("Call", Modifier.weight(1f), Icons.Rounded.Call, fg, bg, height = 50) { context.dial(m.phone) }
                    Pill("Share pass", Modifier.weight(1f), Icons.Rounded.Share, fg, bg, height = 50) { sharePass(context, m) }
                }
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { Heading("Documents") }
                Pill("Add", fill = palette.surface, tint = palette.ink, height = 44) { adding = true }
            }
        }
        if (docs.isEmpty()) item { T("Nothing for ${m.name} yet.", Modifier.padding(horizontal = 4.dp), color = palette.muted) }
        items(docs, key = { it.id }) { DocRow(kin, it, today, Modifier.animateItem()) }
    }
    if (adding) AddSheet(kin, m.id) { adding = false }
    if (editing) {
        PersonSheet(
            m, m.color, { editing = false },
            onDelete = {
                kin.go(null)
                kin.update { it.save(m.copy(gone = true)) }
                kin.snack.show("${m.name} removed. Their documents stay.", "Undo") {
                    kin.update { v -> v.save((v.members.find { it.id == m.id } ?: m).copy(gone = false)) }
                }
            },
        ) { saved -> kin.update { it.save(saved) } }
    }
}

@Composable
private fun Detail(label: String, text: String, color: Color) {
    Column(Modifier.padding(vertical = 5.dp)) {
        T(label, size = 14, weight = 500, color = color.copy(alpha = 0.8f))
        T(text, size = 19, weight = 700, color = color)
    }
}

@Composable
fun ColorDots(selected: Int, onPick: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        PersonColors.forEachIndexed { i, (bg, fg) ->
            Box(Modifier.press(label = "Colour ${i + 1}") { onPick(i) }.size(48.dp).clip(CircleShape).background(bg), contentAlignment = Alignment.Center) {
                if (i == selected) Box(Modifier.size(18.dp).clip(CircleShape).background(fg))
            }
        }
    }
}
