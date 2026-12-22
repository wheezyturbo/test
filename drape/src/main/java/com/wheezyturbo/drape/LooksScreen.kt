package com.wheezyturbo.drape

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.wheezyturbo.kit.Choice
import com.wheezyturbo.kit.Empty
import com.wheezyturbo.kit.Gap
import com.wheezyturbo.kit.Pill
import com.wheezyturbo.kit.RoundIcon
import com.wheezyturbo.kit.Sheet
import com.wheezyturbo.kit.Snack
import com.wheezyturbo.kit.T
import com.wheezyturbo.kit.fit
import com.wheezyturbo.kit.palette
import com.wheezyturbo.kit.press
import kotlin.math.abs

@Composable
fun LooksScreen(
    closet: Closet,
    occasion: Occasion,
    weather: Weather,
    seed: Int,
    onOccasion: (Occasion) -> Unit,
    onWeather: (Weather) -> Unit,
    onShuffle: () -> Unit,
    update: Update,
    search: (String) -> Unit,
    go: (String) -> Unit,
) {
    val list = remember(closet.profile, occasion, weather, seed) { looks(closet.profile, occasion, weather, seed) }
    val pager = rememberPagerState { list.size }
    var open by remember { mutableStateOf<Look?>(null) }
    LaunchedEffect(list) { if (pager.currentPage != 0) pager.scrollToPage(0) }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Row(
            Modifier.padding(start = 22.dp, end = 18.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            T("Drape", Modifier.weight(1f), size = 30, weight = 800)
            RoundIcon(Icons.Rounded.Favorite, "Saved looks") { go("saved") }
            RoundIcon(Icons.Rounded.Person, "About you") { go("profile") }
        }
        Chips(Occasion.entries, occasion, { it.label }, onOccasion)
        Gap(8)
        Chips(Weather.entries, weather, { it.label }, onWeather)
        Gap(14)
        HorizontalPager(
            pager, Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 30.dp), pageSpacing = 12.dp,
            key = { list.getOrNull(it)?.key ?: it },
        ) { page ->
            val look = list.getOrNull(page) ?: return@HorizontalPager
            val off = (pager.currentPage - page) + pager.currentPageOffsetFraction
            LookCard(
                look, closet, Modifier.graphicsLayer {
                    val d = abs(off).coerceAtMost(1f)
                    scaleX = 1f - 0.07f * d
                    scaleY = 1f - 0.07f * d
                    rotationZ = off.coerceIn(-1f, 1f) * -2.5f
                },
                onSave = { update { it.toggle(look) } },
            ) { open = look }
        }
        Row(Modifier.padding(horizontal = 30.dp, vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Pill("Shuffle", Modifier.weight(1f), Icons.Rounded.Shuffle, palette.surface, palette.ink, height = 60, onClick = onShuffle)
            Pill("Find this look", Modifier.weight(1.35f), height = 60) { open = list.getOrNull(pager.currentPage) }
        }
    }
    open?.let { LookSheet(it, closet, { open = null }, search) }
}

@Composable
private fun <E> Chips(all: List<E>, selected: E, label: (E) -> String, onPick: (E) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        all.forEach { item ->
            val view = remember { BringIntoViewRequester() }
            LaunchedEffect(item == selected) { if (item == selected) view.bringIntoView() }
            Choice(label(item), item == selected, Modifier.bringIntoViewRequester(view)) { onPick(item) }
        }
    }
}

/** The card takes its colour from the strongest piece of the look. */
@Composable
fun LookCard(look: Look, closet: Closet, modifier: Modifier = Modifier, onSave: () -> Unit, onOpen: () -> Unit) {
    val accent = Color((look.pieces.firstOrNull { !it.shade.neutral } ?: look.pieces.first()).shade.argb)
    // Mixed with white in both themes, so dark clothes and shoes never sink into the backdrop.
    val back = accent.copy(alpha = 0.30f).compositeOver(Color.White)
    val ink = Color(0xFF17131C)
    val saved = closet.saved.any { it.key == look.key }
    val beat by animateFloatAsState(if (saved) 1f else 0.86f, spring(0.35f, 500f), label = "heart")
    Box(modifier.press(onClick = onOpen).fillMaxSize().clip(RoundedCornerShape(44.dp)).background(back)) {
        Box(Modifier.align(Alignment.Center).padding(top = 40.dp).fillMaxWidth(0.86f).height(300.dp).clip(CircleShape).background(accent.copy(alpha = 0.28f)))
        Figure(closet.profile, look.pieces, Modifier.fillMaxSize().padding(top = 78.dp, bottom = 74.dp))
        Row(Modifier.padding(start = 26.dp, end = 16.dp, top = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            T(look.name, Modifier.weight(1f), size = fit(look.name, 28, 11), weight = 800, color = ink, maxLines = 2)
            Box(
                Modifier.press(onClick = onSave).size(50.dp).clip(CircleShape).background(Color.White),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (saved) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    if (saved) "Remove from saved" else "Save look",
                    Modifier.graphicsLayer { scaleX = beat; scaleY = beat },
                    tint = if (saved) Color(0xFFD02560) else ink,
                )
            }
        }
        Row(
            Modifier.align(Alignment.BottomStart).padding(22.dp).clip(CircleShape).background(Color.White).padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            look.pieces.forEach { Dot(it.shade, 22) }
            T("${look.pieces.size} pieces", Modifier.padding(start = 4.dp), size = 15, weight = 600, color = ink)
        }
    }
}

@Composable
fun LookSheet(look: Look, closet: Closet, onDismiss: () -> Unit, search: (String) -> Unit) {
    Sheet(onDismiss) {
        T(look.name, size = 30, weight = 800)
        look.pieces.forEach { piece ->
            Row(
                Modifier.press(label = "Search the web") { search(query(piece, closet.profile, closet.budget)) }.fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp)).background(palette.raised).padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Dot(piece.shade, 44)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    T(piece.title, weight = 600, maxLines = 2)
                    T(piece.shape.slot.label, size = 14, color = palette.muted)
                }
                Icon(Icons.Rounded.Search, null, tint = palette.ink)
            }
        }
        Pill("Search the whole outfit", Modifier.fillMaxWidth(), Icons.Rounded.Search) { search(query(look, closet.profile)) }
        T("Why it works on you", Modifier.padding(top = 10.dp), size = 18, weight = 700)
        look.reasons.forEach { T(it, color = palette.muted) }
    }
}

@Composable
fun SavedScreen(closet: Closet, update: Update, snack: Snack, search: (String) -> Unit, onBack: () -> Unit) {
    var open by remember { mutableStateOf<Look?>(null) }
    Column(
        Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).navigationBarsPadding()
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            RoundIcon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onClick = onBack)
            T("Saved looks", size = 28, weight = 800)
        }
        if (closet.saved.isEmpty()) {
            Empty(Icons.Rounded.Favorite, "Nothing saved yet", "Tap the heart on a look to keep it here.") { Pill("Browse looks", onClick = onBack) }
        }
        closet.saved.forEach { look ->
            LookCard(
                look, closet, Modifier.height(470.dp),
                onSave = {
                    update { it.toggle(look) }
                    snack.show("${look.name} removed", "Undo") { update { it.toggle(look) } }
                },
            ) { open = look }
        }
    }
    open?.let { LookSheet(it, closet, { open = null }, search) }
}
