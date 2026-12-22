package com.wheezyturbo.easy

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Handler
import android.os.Looper
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.wheezyturbo.kit.Gap
import com.wheezyturbo.kit.Pill
import com.wheezyturbo.kit.T
import com.wheezyturbo.kit.dial
import com.wheezyturbo.kit.open
import com.wheezyturbo.kit.palette
import com.wheezyturbo.kit.press
import com.wheezyturbo.kit.rise
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

private val TileShape = RoundedCornerShape(40.dp)

/** Strong, distinct colours with white text above 4.5:1, so people can be found by colour. */
private val TileColors = listOf(
    Color(0xFF1C5FB8), Color(0xFFB23A12), Color(0xFF6B3FB0), Color(0xFF0B7066), Color(0xFFAA2468), Color(0xFF4E6313),
)

@Composable
fun HomeScreen(home: Home, go: (String) -> Unit) {
    val context = LocalContext.current
    val now by produceState(LocalDateTime.now()) {
        while (true) {
            value = LocalDateTime.now()
            delay(1000)
        }
    }
    Column(
        Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(Modifier.padding(start = 6.dp), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                T(now.format(DateTimeFormatter.ofPattern(if (DateFormat.is24HourFormat(context)) "H:mm" else "h:mm")), size = 84, weight = 700, tabular = true)
                T(now.format(DateTimeFormatter.ofPattern("EEEE, d MMMM")), size = 26, weight = 600)
            }
            HoldButton { go("setup") }
        }
        Battery()
        if (home.people.isEmpty()) {
            Column(Modifier.fillMaxWidth().clip(TileShape).background(palette.raised).padding(26.dp)) {
                T("Let's add family", size = 32, weight = 700)
                Gap(8)
                T("Add the people to call. Later, hold the gear for two seconds to change them.", size = 20)
                Gap(18)
                Pill("Set up", Modifier.fillMaxWidth(), height = 72) { go("setup") }
            }
        }
        home.people.chunked(2).forEachIndexed { r, row ->
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                row.forEachIndexed { c, person ->
                    val i = r * 2 + c
                    PersonTile(person, TileColors[i % TileColors.size], Modifier.weight(1f).rise(i)) { go("call:${person.id}") }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Torch(Modifier.weight(1f))
            Tool("Magnifier", Icons.Rounded.ZoomIn, palette.surface, palette.ink, Modifier.weight(1f)) { go("magnifier") }
        }
        Gap(8)
    }
}

/** Settings open only after a two-second hold, so a stray tap changes nothing. */
@Composable
private fun HoldButton(onHeld: () -> Unit) {
    val progress = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val ring = palette.ink
    val fill = palette.raised
    Box(
        Modifier.size(64.dp)
            .semantics {
                contentDescription = "Settings. Hold for two seconds."
                onClick { onHeld(); true }
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown()
                    val job = scope.launch {
                        progress.animateTo(1f, tween(2000, easing = LinearEasing))
                        onHeld()
                    }
                    waitForUpOrCancellation()
                    job.cancel()
                    scope.launch { progress.animateTo(0f, tween(200)) }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize().padding(4.dp)) {
            drawCircle(fill)
            drawArc(ring, -90f, 360f * progress.value, false, style = Stroke(5.dp.toPx(), cap = StrokeCap.Round))
        }
        Icon(Icons.Rounded.Settings, null, Modifier.size(28.dp), tint = ring)
    }
}

/** Appears only when the phone needs charging. */
@Composable
private fun Battery() {
    val context = LocalContext.current
    var percent by remember { mutableIntStateOf(100) }
    var charging by remember { mutableStateOf(false) }
    DisposableEffect(Unit) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) {
                val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
                percent = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, scale) * 100 / scale
                charging = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
            }
        }
        ContextCompat.registerReceiver(context, receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose { context.unregisterReceiver(receiver) }
    }
    if (percent <= 25 && !charging) {
        Box(Modifier.fillMaxWidth().clip(TileShape).background(palette.bad).padding(22.dp)) {
            T("Battery is low. Please charge the phone.", size = 24, weight = 700, color = Color.White)
        }
    }
}

@Composable
private fun PersonTile(person: Person, color: Color, modifier: Modifier, onClick: () -> Unit) {
    val photo by rememberPhoto(person)
    Box(modifier.press(label = "Call", onClick = onClick).aspectRatio(0.86f).clip(TileShape).background(color)) {
        val picture = photo
        if (picture != null) {
            Image(picture, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.45f to Color.Transparent, 0.85f to Color.Black.copy(alpha = 0.8f))))
        } else {
            T(
                person.name.trim().take(1).uppercase(), Modifier.align(Alignment.TopStart).padding(start = 22.dp, top = 12.dp),
                size = 88, weight = 700, color = Color.White.copy(alpha = 0.92f),
            )
        }
        T(
            person.name, Modifier.align(Alignment.BottomStart).padding(20.dp),
            size = 28, weight = 700, color = Color.White, maxLines = 2,
        )
    }
}

@Composable
private fun Tool(text: String, icon: ImageVector, fill: Color, tint: Color, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.press(onClick = onClick).clip(TileShape).background(fill).heightIn(min = 150.dp).padding(22.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Icon(icon, null, Modifier.size(56.dp), tint = tint)
        Gap(18)
        T(text, size = 26, weight = 700, color = tint, maxLines = 1)
    }
}

@Composable
private fun Torch(modifier: Modifier) {
    val context = LocalContext.current
    val manager = remember { context.getSystemService(CameraManager::class.java) }
    val camera = remember {
        runCatching {
            manager.cameraIdList.firstOrNull {
                manager.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        }.getOrNull()
    }
    var on by remember { mutableStateOf(false) }
    // Follow the real light, which can also be switched from the phone's own shortcuts.
    DisposableEffect(camera) {
        val callback = object : CameraManager.TorchCallback() {
            override fun onTorchModeChanged(id: String, enabled: Boolean) {
                if (id == camera) on = enabled
            }
        }
        manager.registerTorchCallback(callback, Handler(Looper.getMainLooper()))
        onDispose { manager.unregisterTorchCallback(callback) }
    }
    Tool(
        if (camera == null) "No light" else if (on) "Light is on" else "Light",
        if (on) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff,
        if (on) palette.accent else palette.surface,
        if (on) palette.onAccent else palette.ink,
        modifier,
    ) { if (camera != null) runCatching { manager.setTorchMode(camera, !on) } }
}

/** A clear yes or no before calling, so a wrong tap never rings anyone. */
@Composable
fun CallScreen(person: Person, onBack: () -> Unit) {
    val context = LocalContext.current
    val photo by rememberPhoto(person)
    fun call(allowed: Boolean) {
        if (allowed) context.open(Intent(Intent.ACTION_CALL, Uri.fromParts("tel", person.phone, null))) else context.dial(person.phone)
        onBack()
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { call(it) }

    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Spacer(Modifier.weight(1f))
        photo?.let { Image(it, null, Modifier.size(220.dp).clip(CircleShape), contentScale = ContentScale.Crop) }
        T("Call ${person.name}?", size = 48, weight = 700, align = TextAlign.Center)
        T(person.phone, size = 24, color = palette.muted)
        Spacer(Modifier.weight(1f))
        BigButton("Call", Icons.Rounded.Call, palette.good) {
            if (context.checkSelfPermission(Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED) call(true)
            else ask.launch(Manifest.permission.CALL_PHONE)
        }
        BigButton("No, go back", Icons.Rounded.Close, palette.bad, onBack)
    }
}

@Composable
fun BigButton(text: String, icon: ImageVector, fill: Color, onClick: () -> Unit) {
    Row(
        Modifier.press(onClick = onClick).fillMaxWidth().height(112.dp).clip(TileShape).background(fill).padding(horizontal = 28.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(icon, null, Modifier.size(44.dp), tint = Color.White)
        Spacer(Modifier.width(18.dp))
        T(text, size = 32, weight = 700, color = Color.White)
    }
}
