package com.wheezyturbo.easy

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.wheezyturbo.kit.Gap
import com.wheezyturbo.kit.T
import com.wheezyturbo.kit.palette
import com.wheezyturbo.kit.press

@Composable
fun Magnifier(onBack: () -> Unit) {
    val context = LocalContext.current
    var allowed by remember {
        mutableStateOf(context.checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed = it }

    if (allowed) {
        Live(onBack)
    } else {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        ) {
            T("The magnifier uses the camera", size = 40, weight = 700)
            T("Nothing is recorded or saved. If nothing happens when you press Allow, turn the camera on for Easy in the phone's settings.", size = 22)
            Gap(10)
            BigButton("Allow", Icons.Rounded.PhotoCamera, palette.good) { ask.launch(Manifest.permission.CAMERA) }
            BigButton("Go back", Icons.AutoMirrored.Rounded.ArrowBack, palette.bad, onBack)
        }
    }
}

@Composable
private fun Live(onBack: () -> Unit) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    var zoom by remember { mutableFloatStateOf(0.35f) }
    var light by remember { mutableStateOf(false) }
    var frozen by remember { mutableStateOf<Bitmap?>(null) }
    val controller = remember { LifecycleCameraController(context) }
    val preview = remember {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
            this.controller = controller
        }
    }
    DisposableEffect(owner) {
        runCatching {
            controller.cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA
            controller.bindToLifecycle(owner)
            // Settings made before the camera is open are applied once it is ready.
            controller.setLinearZoom(zoom)
        }
        onDispose { controller.unbind() }
    }
    LaunchedEffect(zoom) { controller.setLinearZoom(zoom) }
    LaunchedEffect(light) { controller.enableTorch(light) }
    val view = LocalView.current
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView({ preview }, Modifier.fillMaxSize())
        frozen?.let { Image(it.asImageBitmap(), "Held picture", Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
        Square(Icons.AutoMirrored.Rounded.ArrowBack, "Go back", Modifier.align(Alignment.TopStart).statusBarsPadding().padding(16.dp).size(84.dp), onClick = onBack)
        Column(
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                val m = Modifier.weight(1f).height(96.dp)
                Square(Icons.Rounded.Remove, "Smaller", m) { zoom = (zoom - 0.15f).coerceAtLeast(0f) }
                Square(Icons.Rounded.Add, "Bigger", m) { zoom = (zoom + 0.15f).coerceAtMost(1f) }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                val m = Modifier.weight(1f).height(96.dp)
                Square(Icons.Rounded.FlashlightOn, "Light", m, active = light) { light = !light }
                Square(if (frozen == null) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (frozen == null) "Hold" else "Move again", m, active = frozen != null) {
                    frozen = if (frozen == null) preview.bitmap else null
                }
            }
        }
    }
}

@Composable
private fun Square(icon: ImageVector, label: String, modifier: Modifier, active: Boolean = false, onClick: () -> Unit) {
    Column(
        modifier.press(onClick = onClick).clip(RoundedCornerShape(30.dp)).background(if (active) palette.accent else Color(0xFFFFFBEB)),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, null, Modifier.size(38.dp), tint = Color(0xFF17150E))
        T(label, size = 17, weight = 700, color = Color(0xFF17150E), maxLines = 1)
    }
}
