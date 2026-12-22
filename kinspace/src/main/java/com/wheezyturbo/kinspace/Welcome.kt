package com.wheezyturbo.kinspace

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Wifi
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.wheezyturbo.kit.Field
import com.wheezyturbo.kit.Gap
import com.wheezyturbo.kit.Pill
import com.wheezyturbo.kit.Snack
import com.wheezyturbo.kit.T
import com.wheezyturbo.kit.palette
import com.wheezyturbo.kit.rise
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun Welcome(store: Store, snack: Snack, onReady: (Vault) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var mode by rememberSaveable { mutableStateOf("") }
    var family by rememberSaveable { mutableStateOf("") }
    var me by rememberSaveable { mutableStateOf("") }
    var code by rememberSaveable { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    BackHandler(mode.isNotEmpty()) { mode = ""; searching = false }

    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            busy = true
            scope.launch {
                withContext(Dispatchers.IO) {
                    runCatching { context.contentResolver.openInputStream(uri)!!.use { Pack.read(it, store, Seal.familyKey(code)) } }
                }.onSuccess(onReady).onFailure { snack.show("The code and the file don't match") }
                busy = false
            }
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().navigationBarsPadding().imePadding().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        when (mode) {
            "" -> {
                FloatingTiles(Modifier.fillMaxWidth().height(330.dp))
                T("Everything your family needs, kept close.", Modifier.rise(1), size = 42, weight = 800)
                T("Passports, prescriptions, policies and school forms, sorted by person and locked on your own phones.", Modifier.rise(2), size = 18, color = palette.muted)
                Gap(10)
                Pill("Start a family", Modifier.rise(3).fillMaxWidth(), height = 64) { mode = "new" }
                Pill("Join my family", Modifier.rise(4).fillMaxWidth(), fill = palette.surface, tint = palette.ink, height = 64) { mode = "join" }
            }
            "new" -> {
                Spacer(Modifier.height(40.dp))
                T("Name your family", size = 40, weight = 800)
                T("You can add everyone else in a moment.", size = 18, color = palette.muted)
                Gap(8)
                Field(family, { family = it }, "Family name")
                Field(me, { me = it }, "Your name")
                Gap(4)
                Pill("Create", Modifier.fillMaxWidth(), height = 64, enabled = family.isNotBlank() && me.isNotBlank()) {
                    onReady(Vault(family.trim(), Seal.newCode(), listOf(Member(name = me.trim(), relation = "Me"))))
                }
            }
            else -> {
                Spacer(Modifier.height(40.dp))
                T("Join your family", size = 40, weight = 800)
                T("On a phone that already has Kinspace, open Family to see the code.", size = 18, color = palette.muted)
                Gap(8)
                Field(code, { code = it }, "Family code")
                val ready = Seal.isCode(code) && !busy
                if (searching) {
                    val blank = remember { Vault("", Seal.tidy(code)) }
                    Radar("Keep the Family screen's Wi-Fi sync open on the other phone too.")
                    NearbySync(blank, store, { if (it.family.isNotEmpty()) onReady(it) }) { snack.show("Found a phone, but the sync stopped. Trying again helps.") }
                    Pill("Stop looking", Modifier.fillMaxWidth(), fill = palette.surface, tint = palette.ink) { searching = false }
                } else {
                    Pill("Find phones on this Wi-Fi", Modifier.fillMaxWidth(), Icons.Rounded.Wifi, height = 64, enabled = ready) { searching = true }
                    Pill(if (busy) "Opening" else "Open a family pack", Modifier.fillMaxWidth(), Icons.Rounded.FileOpen, palette.surface, palette.ink, enabled = ready) {
                        open.launch(arrayOf("*/*"))
                    }
                }
            }
        }
    }
}

/** Colour tiles that drift like papers on a table. */
@Composable
private fun FloatingTiles(modifier: Modifier) {
    val drift = rememberInfiniteTransition(label = "drift")
    val t by drift.animateFloat(-1f, 1f, infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Reverse), label = "t")
    val tiles = listOf(
        Triple(-92, -72, 128 to 150), Triple(58, -96, 116 to 116), Triple(-40, 62, 150 to 112), Triple(104, 34, 104 to 142),
    )
    Box(modifier, contentAlignment = Alignment.Center) {
        tiles.forEachIndexed { i, (x, y, size) ->
            val (bg, fg) = PersonColors[i]
            val s = if (i % 2 == 0) t else -t
            Box(
                Modifier.offset(x.dp, y.dp).rise(i)
                    .graphicsLayer { translationY = s * 9f * density; rotationZ = (i - 1.5f) * 5f + s * 2.5f }
                    .size(size.first.dp, size.second.dp).clip(RoundedCornerShape(34.dp)).background(bg).padding(18.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.size(30.dp).clip(RoundedCornerShape(11.dp)).background(fg))
                    Box(Modifier.fillMaxWidth(0.9f).height(7.dp).clip(RoundedCornerShape(4.dp)).background(fg.copy(alpha = 0.45f)))
                    Box(Modifier.fillMaxWidth(0.6f).height(7.dp).clip(RoundedCornerShape(4.dp)).background(fg.copy(alpha = 0.45f)))
                }
            }
        }
    }
}
