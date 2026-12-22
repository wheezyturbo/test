package com.wheezyturbo.kinspace

import android.app.KeyguardManager
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.wheezyturbo.kit.CardShape
import com.wheezyturbo.kit.Gap
import com.wheezyturbo.kit.OnSurface
import com.wheezyturbo.kit.Pill
import com.wheezyturbo.kit.RoundIcon
import com.wheezyturbo.kit.T
import com.wheezyturbo.kit.open
import com.wheezyturbo.kit.palette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate

@Composable
fun FamilyScreen(kin: Kin) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val vault = kin.vault
    var shown by remember { mutableStateOf(false) }
    var syncing by remember { mutableStateOf(false) }
    var synced by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }

    val openPack = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            busy = true
            scope.launch {
                withContext(Dispatchers.IO) {
                    runCatching { context.contentResolver.openInputStream(uri)!!.use { Pack.read(it, kin.store, Seal.familyKey(vault.code)) } }
                }.onSuccess { other ->
                    kin.update { it.merge(other) }
                    kin.snack.show("Changes from the pack are in")
                }.onFailure { kin.snack.show("That isn't a pack from this family") }
                busy = false
            }
        }
    }

    Column(
        Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            RoundIcon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") { kin.go(null) }
            T("Family", size = 28, weight = 800)
        }

        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(36.dp)).background(palette.hero).padding(24.dp)) {
            T("Family code", weight = 500, color = palette.onHero.copy(alpha = 0.8f))
            Gap(6)
            T(if (shown) vault.code else "\u2022\u2022\u2022\u2022\u2022-\u2022\u2022\u2022\u2022\u2022-\u2022\u2022\u2022\u2022\u2022-\u2022\u2022\u2022\u2022\u2022-\u2022\u2022\u2022\u2022\u2022", size = 24, weight = 700, color = palette.onHero, tabular = true)
            Gap(8)
            T("It unlocks everything you share. Tell it only to family, and don't send it with a pack.", size = 15, color = palette.onHero.copy(alpha = 0.8f))
            Gap(16)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill(if (shown) "Hide code" else "Show code", Modifier.weight(1f), fill = palette.accent, tint = palette.onAccent, height = 50) { shown = !shown }
                Pill("Send code", Modifier.weight(1f), fill = palette.onHero.copy(alpha = 0.14f), tint = palette.onHero, height = 50) {
                    val text = "Join the ${vault.family} family on Kinspace with this code: ${vault.code}"
                    context.open(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), "Send family code"))
                }
            }
        }

        Panel("Sync over Wi-Fi", "Open this on two family phones on the same Wi-Fi. They find each other and swap changes directly, with no server.") {
            if (syncing) {
                Radar(if (synced == 0) "Looking for family phones" else if (synced == 1) "Synced with 1 phone" else "Synced $synced times")
                NearbySync(vault, kin.store, { merged ->
                    kin.update { it.merge(merged) }
                    synced++
                }) { kin.snack.show("A sync stopped partway. Nothing was lost.") }
            }
            Pill(if (syncing) "Stop" else "Start syncing", Modifier.fillMaxWidth(), Icons.Rounded.Wifi, if (syncing) palette.raised else palette.hero, if (syncing) palette.ink else palette.onHero) {
                syncing = !syncing
                synced = 0
            }
        }

        Panel("Sync with a file", "For family far away. Send the pack in any app. It can only be opened with your code.") {
            Pill(if (busy) "Working" else "Send a family pack", Modifier.fillMaxWidth(), Icons.Rounded.Share, palette.raised, palette.ink, enabled = !busy) {
                busy = true
                scope.launch {
                    val file = File(sharedFolder(context), "${vault.family.filter { it.isLetterOrDigit() }.ifEmpty { "family" }}-${LocalDate.now()}.kinpack")
                    withContext(Dispatchers.IO) { runCatching { file.outputStream().use { Pack.write(vault, kin.store, Seal.familyKey(vault.code), it) } } }
                        .onSuccess { shareFiles(context, listOf(file), "application/octet-stream", "Send family pack") }
                        .onFailure { kin.snack.show("The pack could not be made") }
                    busy = false
                }
            }
            Pill("Open a pack", Modifier.fillMaxWidth(), Icons.Rounded.FileOpen, palette.raised, palette.ink, enabled = !busy) { openPack.launch(arrayOf("*/*")) }
        }

        Panel("App lock", "Ask for your fingerprint, face or phone PIN, and hide Kinspace from screenshots.") {
            var on by remember { mutableStateOf(Lock.isOn(context)) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                T(if (on) "On" else "Off", Modifier.weight(1f), weight = 600)
                Switch(
                    on,
                    { want ->
                        if (want && !context.getSystemService(KeyguardManager::class.java).isDeviceSecure) {
                            kin.snack.show("Set a screen lock on this phone first")
                        } else {
                            on = want
                            Lock.set(context, want)
                            if (want) kin.snack.show("Lock is on from the next time you open Kinspace")
                        }
                    },
                    colors = SwitchDefaults.colors(checkedTrackColor = palette.hero, checkedThumbColor = Color.White),
                )
            }
        }
        T(
            "Documents are encrypted on this phone and are not uploaded. Google's text reader runs on the phone too, and may send Google anonymous usage statistics, never your documents.",
            Modifier.padding(horizontal = 6.dp), size = 14, color = palette.muted,
        )
        Gap(20)
    }
}

@Composable
private fun Panel(title: String, body: String, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().clip(CardShape).background(palette.surface).padding(22.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        T(title, size = 20, weight = 700)
        T(body, size = 15, color = palette.muted)
        OnSurface(content)
    }
}

/** Searches and syncs for as long as it is on screen. */
@Composable
fun NearbySync(vault: Vault, store: Store, onSynced: (Vault) -> Unit, onError: () -> Unit) {
    val context = LocalContext.current
    val current by rememberUpdatedState(vault)
    val done by rememberUpdatedState(onSynced)
    val failed by rememberUpdatedState(onError)
    LaunchedEffect(vault.code) {
        val key = withContext(Dispatchers.Default) { Seal.familyKey(vault.code) }
        Nearby(context, key, store).run({ current }, { done(it) }, { failed() })
    }
}

/** Rings spreading out while phones look for each other. */
@Composable
fun Radar(text: String) {
    val turn = rememberInfiniteTransition(label = "radar")
    val t by turn.animateFloat(0f, 1f, infiniteRepeatable(tween(2600, easing = LinearEasing)), label = "t")
    val ring = palette.hero
    val dot = palette.accent
    Column(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(170.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                for (i in 0..2) {
                    val p = (t + i / 3f) % 1f
                    drawCircle(ring.copy(alpha = (1f - p) * 0.55f), size.minDimension / 2f * (0.25f + 0.75f * p), style = Stroke(3.dp.toPx()))
                }
                drawCircle(dot, size.minDimension * 0.19f)
            }
            Icon(Icons.Rounded.Wifi, null, Modifier.size(30.dp), tint = palette.onAccent)
        }
        T(text, Modifier.padding(top = 6.dp), weight = 600, align = TextAlign.Center)
    }
}
