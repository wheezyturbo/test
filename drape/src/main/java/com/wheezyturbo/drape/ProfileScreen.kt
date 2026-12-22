package com.wheezyturbo.drape

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.wheezyturbo.kit.CardShape
import com.wheezyturbo.kit.Choice
import com.wheezyturbo.kit.Gap
import com.wheezyturbo.kit.Pill
import com.wheezyturbo.kit.Rolling
import com.wheezyturbo.kit.RoundIcon
import com.wheezyturbo.kit.T
import com.wheezyturbo.kit.palette
import com.wheezyturbo.kit.press
import kotlin.math.roundToInt

/** Answers change the figure as you go. [onBack] is null on first run. */
@Composable
fun ProfileScreen(closet: Closet, onBack: (() -> Unit)?, onSave: (Profile, Budget) -> Unit) {
    var p by remember { mutableStateOf(closet.profile) }
    var budget by remember { mutableStateOf(closet.budget) }
    val colours = p.bestColours(6)
    val neutrals = p.bestNeutrals(4)
    val preview = listOf(
        Piece("t-shirt", Shape.TEE, colours[0]),
        Piece("trousers", Shape.STRAIGHT, neutrals.first { kotlin.math.abs(it.light - colours[0].light) > 0.15f }),
        Piece("sneakers", Shape.SNEAKER, Shades.first { it.name == "white" }),
    )

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(Modifier.padding(horizontal = 18.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            if (onBack != null) RoundIcon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onClick = onBack)
            T(if (onBack == null) "Dress like you" else "About you", size = 28, weight = 800)
        }
        // The figure stays in view while the answers scroll beneath it.
        Row(
            Modifier.padding(horizontal = 18.dp).fillMaxWidth().height(250.dp).clip(RoundedCornerShape(36.dp))
                .background(Color(colours[0].argb).copy(alpha = 0.22f)).padding(start = 22.dp, end = 10.dp, top = 14.dp, bottom = 12.dp),
        ) {
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.Center) {
                T("Your colours", size = 17, weight = 700)
                Gap(10)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), maxItemsInEachRow = 5) {
                    (colours + neutrals).forEach { Dot(it) }
                }
            }
            Figure(p, preview, Modifier.width(140.dp).fillMaxHeight())
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).padding(top = 14.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Block("Height") {
                Row(verticalAlignment = Alignment.Bottom) {
                    Rolling("${p.heightCm}", size = 48, weight = 800)
                    T(" cm", Modifier.padding(bottom = 7.dp), size = 18, weight = 600, color = palette.muted)
                    val inches = (p.heightCm / 2.54f).roundToInt()
                    T("${inches / 12} ft ${inches % 12} in", Modifier.weight(1f).padding(start = 14.dp, bottom = 7.dp), size = 18, color = palette.muted)
                }
                Slider(
                    value = p.heightCm.toFloat(),
                    onValueChange = { p = p.copy(heightCm = it.roundToInt()) },
                    valueRange = 140f..205f,
                    modifier = Modifier.semantics { contentDescription = "Height in centimetres" },
                    colors = SliderDefaults.colors(thumbColor = palette.ink, activeTrackColor = palette.ink, inactiveTrackColor = palette.raised),
                )
            }
            Block("Skin tone") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    SkinTones.forEachIndexed { i, c ->
                        Box(
                            Modifier.weight(1f).press { p = p.copy(skin = i) }.height(60.dp).clip(RoundedCornerShape(18.dp)).background(Color(c))
                                .then(if (i == p.skin) Modifier.border(4.dp, palette.ink, RoundedCornerShape(18.dp)) else Modifier)
                                .semantics { contentDescription = "Skin tone ${i + 1} of ${SkinTones.size}" },
                        )
                    }
                }
            }
            Block("Undertone") {
                Options(Undertone.entries, p.undertone, { it.label }) { p = p.copy(undertone = it) }
                T(p.undertone.hint, size = 15, color = palette.muted)
            }
            Block("Build") { Options(Build.entries, p.build, { it.label }) { p = p.copy(build = it) } }
            Block("Show me") { Options(Cut.entries, p.cut, { it.label }) { p = p.copy(cut = it) } }
            Block("Budget") { Options(Budget.entries, budget, { it.label }) { budget = it } }
            T("Your answers stay on this phone. Only search words, such as a colour and a garment, go to the sites you open.", Modifier.padding(horizontal = 6.dp), size = 14, color = palette.muted)
        }
        Pill(
            if (onBack == null) "See my looks" else "Save",
            Modifier.navigationBarsPadding().padding(horizontal = 18.dp, vertical = 12.dp).fillMaxWidth(), height = 62,
        ) { onSave(p, budget) }
    }
}

@Composable
fun Dot(shade: Shade, size: Int = 30) {
    Box(
        Modifier.size(size.dp).clip(CircleShape).background(Color(shade.argb))
            .border(1.dp, palette.ink.copy(alpha = 0.12f), CircleShape)
            .semantics { contentDescription = shade.name },
    )
}

@Composable
private fun Block(title: String, content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(CardShape).background(palette.surface).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        T(title, size = 17, weight = 700)
        content()
    }
}

@Composable
private fun <E> Options(all: List<E>, selected: E, label: (E) -> String, onPick: (E) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        all.forEach { o ->
            // Unselected chips would vanish on the white card, so they sit on a tinted pill.
            Box(Modifier.clip(CircleShape).background(palette.raised)) {
                if (o == selected) Choice(label(o), true) { onPick(o) }
                else Pill(label(o), fill = palette.raised, tint = palette.muted, height = 44) { onPick(o) }
            }
        }
    }
}
