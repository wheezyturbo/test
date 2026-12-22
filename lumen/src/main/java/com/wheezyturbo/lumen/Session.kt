package com.wheezyturbo.lumen

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wheezyturbo.kit.newId
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Shorter visits are not counted as a session. */
private const val MIN_SECONDS = 20

/** Moves to [target], always taking [ms] so the breathing keeps its pace when the phone removes animations. */
private suspend fun Animatable<Float, AnimationVector1D>.over(ms: Int, target: Float) = coroutineScope {
    launch { animateTo(target, tween(ms, easing = EaseInOutSine)) }
    delay(ms.toLong())
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Session(
    scene: Scene,
    onClose: () -> Unit,
    onProgress: (Sit) -> Unit,
    shared: SharedTransitionScope,
    visibility: AnimatedVisibilityScope,
) {
    val haptic = LocalHapticFeedback.current
    var running by rememberSaveable { mutableStateOf(false) }
    var elapsed by rememberSaveable { mutableIntStateOf(0) }
    var phase by remember { mutableStateOf("Ready when you are") }
    val breath = remember { Animatable(0.62f) }
    val total = scene.minutes * 60
    val done = elapsed >= total

    // Saved every few seconds, so a session still counts if the phone closes the app.
    val id = rememberSaveable { newId() }
    val day = rememberSaveable { LocalDate.now().toEpochDay() }
    val save by rememberUpdatedState { if (elapsed >= MIN_SECONDS) onProgress(Sit(id, day, elapsed, scene.id)) }
    LaunchedEffect(elapsed) { if (elapsed % 10 == 0 || elapsed >= total) save() }
    DisposableEffect(Unit) { onDispose { save() } }

    val view = LocalView.current
    DisposableEffect(running) {
        view.keepScreenOn = running
        onDispose { view.keepScreenOn = false }
    }

    // The light in the background drifts towards wherever the finger is.
    var touchTarget by remember { mutableStateOf(Offset(0.5f, 0.42f)) }
    val touch = remember { Animatable(Offset(0.5f, 0.42f), Offset.VectorConverter) }
    LaunchedEffect(Unit) {
        snapshotFlow { touchTarget }.collectLatest {
            touch.animateTo(it, spring(dampingRatio = 0.8f, stiffness = 40f))
        }
    }

    LaunchedEffect(running) {
        if (!running) {
            phase = if (elapsed == 0) "Ready when you are" else if (elapsed >= total) "Beautifully done" else "Paused"
            breath.animateTo(0.62f, spring(dampingRatio = 0.6f, stiffness = 60f))
            return@LaunchedEffect
        }
        while (true) {
            phase = "Breathe in"
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            breath.over(4000, 1f)
            phase = "Hold"
            delay(1400)
            phase = "Breathe out"
            breath.over(5200, 0.55f)
        }
    }
    LaunchedEffect(running) {
        while (running && elapsed < total) {
            delay(1000)
            elapsed++
        }
        if (elapsed >= total) running = false
    }

    val sharedModifier = with(shared) {
        Modifier.sharedBounds(
            sharedContentState = rememberSharedContentState(key = "scene-${scene.id}"),
            animatedVisibilityScope = visibility,
            resizeMode = SharedTransitionScope.ResizeMode.RemeasureToBounds,
            clipInOverlayDuringTransition = OverlayClip(RoundedCornerShape(40.dp)),
        )
    }

    Box(
        Modifier
            .fillMaxSize()
            .then(sharedModifier)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    touchTarget = Offset(down.position.x / size.width, down.position.y / size.height)
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull() ?: break
                        if (!change.pressed) break
                        touchTarget = Offset(change.position.x / size.width, change.position.y / size.height)
                    }
                }
            },
    ) {
        Aurora(
            a = { scene.a },
            b = { scene.b },
            c = { scene.c },
            modifier = Modifier.fillMaxSize(),
            touch = { touch.value },
        )
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.28f),
                        0.4f to Color.Transparent,
                        1f to Color.Black.copy(alpha = 0.5f),
                    ),
                ),
        )

        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(48.dp).glass(CircleShape).bouncyClick(onClose),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
                }
                Spacer(Modifier.width(16.dp))
                Column {
                    Text(scene.title, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Text("${scene.minutes} minute session", color = Color.White.copy(alpha = 0.75f), fontSize = 13.sp)
                }
            }

            Spacer(Modifier.weight(1f))

            Box(contentAlignment = Alignment.Center) {
                Canvas(Modifier.size(300.dp)) {
                    val r = size.minDimension / 2f
                    val s = breath.value
                    for (i in 0..3) {
                        drawCircle(
                            color = Color.White.copy(alpha = 0.06f + 0.04f * i),
                            radius = r * 0.9f * s * (1f - i * 0.17f),
                        )
                    }
                    drawCircle(
                        brush = Brush.radialGradient(
                            listOf(Color.White.copy(alpha = 0.95f), Color.White.copy(alpha = 0.3f)),
                            radius = r * 0.4f * s + 1f,
                        ),
                        radius = r * 0.36f * s,
                    )
                    val stroke = 3.dp.toPx()
                    val inset = Offset(stroke / 2f, stroke / 2f)
                    val arcSize = Size(size.width - stroke, size.height - stroke)
                    drawArc(
                        color = Color.White.copy(alpha = 0.16f),
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = inset,
                        size = arcSize,
                        style = Stroke(stroke),
                    )
                    drawArc(
                        color = Color.White,
                        startAngle = -90f,
                        sweepAngle = 360f * (elapsed.toFloat() / total).coerceIn(0f, 1f),
                        useCenter = false,
                        topLeft = inset,
                        size = arcSize,
                        style = Stroke(stroke, cap = StrokeCap.Round),
                    )
                }
            }

            Spacer(Modifier.height(36.dp))
            AnimatedContent(
                targetState = phase,
                transitionSpec = {
                    (fadeIn(tween(400)) + slideInVertically(tween(400)) { it / 2 }) togetherWith
                        (fadeOut(tween(250)) + slideOutVertically(tween(250)) { -it / 2 })
                },
                label = "phase",
            ) { text ->
                Text(
                    text,
                    color = Color.White,
                    fontSize = 30.sp,
                    letterSpacing = (-0.5).sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "%02d:%02d".format(elapsed / 60, elapsed % 60),
                color = Color.White.copy(alpha = 0.75f),
                fontSize = 16.sp,
                letterSpacing = 2.sp,
            )

            Spacer(Modifier.weight(1f))

            Box(
                Modifier
                    .width(220.dp)
                    .height(64.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .bouncyClick { if (done) onClose() else running = !running },
                contentAlignment = Alignment.Center,
            ) {
                AnimatedContent(targetState = if (done) "Finish" else if (running) "Pause" else if (elapsed == 0) "Begin" else "Resume", label = "cta") { label ->
                    Text(
                        label,
                        color = Ink,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}
