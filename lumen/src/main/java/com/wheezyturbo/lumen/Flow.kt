package com.wheezyturbo.lumen

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.collectLatest
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** A liquid you can drag around: one blob chases the finger, the rest trail behind and merge. */
@Composable
fun Flow() {
    val haptic = LocalHapticFeedback.current
    var box by remember { mutableStateOf(IntSize.Zero) }
    var target by remember { mutableStateOf(Offset.Unspecified) }
    var touched by remember { mutableStateOf(false) }
    val lead = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    val trail = remember { Animatable(Offset.Zero, Offset.VectorConverter) }

    LaunchedEffect(box) {
        if (box != IntSize.Zero) {
            val centre = Offset(box.width / 2f, box.height / 2f)
            lead.snapTo(centre)
            trail.snapTo(centre)
            target = centre
        }
    }
    LaunchedEffect(Unit) {
        snapshotFlow { target }.collectLatest {
            if (it.isSpecified) lead.animateTo(it, spring(dampingRatio = 0.5f, stiffness = 90f))
        }
    }
    LaunchedEffect(Unit) {
        snapshotFlow { target }.collectLatest {
            if (it.isSpecified) trail.animateTo(it, spring(dampingRatio = 0.7f, stiffness = 16f))
        }
    }

    val hintAlpha by animateFloatAsState(if (touched) 0f else 1f, tween(600), label = "hint")

    Box(
        Modifier
            .fillMaxSize()
            .onSizeChanged { box = it }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    touched = true
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    target = down.position
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull() ?: break
                        if (!change.pressed) break
                        target = change.position
                        change.consume()
                    }
                    target = Offset(size.width / 2f, size.height / 2f)
                }
            },
    ) {
        Blobs(
            a = Color(0xFF00E5A8),
            b = Color(0xFF5B5BFF),
            c = Color(0xFFFF6B9A),
            points = { t, w, h ->
                val l = lead.value
                val tr = trail.value
                val s = min(w, h)
                listOf(
                    l,
                    tr + Offset(cos(t * 0.9f), sin(t * 1.1f)) * (s * 0.22f),
                    tr + Offset(cos(t * 0.6f + 2f), sin(t * 0.8f + 1f)) * (s * 0.30f),
                    lerp(l, tr, 0.5f) + Offset(cos(t * 1.4f + 4f), sin(t * 1.2f + 3f)) * (s * 0.12f),
                    Offset(w / 2f + cos(t * 0.35f) * w * 0.3f, h / 2f + sin(t * 0.5f) * h * 0.3f),
                )
            },
            modifier = Modifier.fillMaxSize(),
        )
        Column(Modifier.statusBarsPadding().padding(start = 28.dp, end = 28.dp, top = 24.dp).staggerIn(0)) {
            Text("FLOW", color = Mist, fontSize = 12.sp, letterSpacing = 5.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(14.dp))
            Text(
                "Touch\nthe light.",
                color = Color.White,
                fontSize = 44.sp,
                lineHeight = 46.sp,
                letterSpacing = (-1.5).sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                "Drag anywhere. It follows.",
                color = Mist,
                fontSize = 16.sp,
                modifier = Modifier.graphicsLayer { alpha = hintAlpha },
            )
        }
    }
}
