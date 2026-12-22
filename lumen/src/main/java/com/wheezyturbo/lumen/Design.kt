package com.wheezyturbo.lumen

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.wheezyturbo.kit.variableFamily
import kotlinx.coroutines.delay

val Ink = Color(0xFF07080D)
val Mist = Color.White.copy(alpha = 0.62f)
val Glass = Color.White.copy(alpha = 0.07f)
val GlassStroke = Brush.linearGradient(
    listOf(Color.White.copy(alpha = 0.24f), Color.White.copy(alpha = 0.03f)),
)

data class Scene(
    val id: Int,
    val title: String,
    val tagline: String,
    val a: Color,
    val b: Color,
    val c: Color,
    val minutes: Int,
)

val Scenes = listOf(
    Scene(0, "Aurora", "Slow light for a busy mind", Color(0xFF00E5A8), Color(0xFF5B5BFF), Color(0xFFB14DFF), 5),
    Scene(1, "Ember", "Warmth that winds you down", Color(0xFFFF7A3D), Color(0xFFFF2E7E), Color(0xFF7A1FFF), 8),
    Scene(2, "Tide", "Breathe with the water", Color(0xFF22D3EE), Color(0xFF2563EB), Color(0xFF0EA5A0), 10),
    Scene(3, "Bloom", "A soft start to the day", Color(0xFFFF9EC4), Color(0xFFFFB86B), Color(0xFF9B6BFF), 3),
    Scene(4, "Dusk", "Let the day go quiet", Color(0xFF6D5BFF), Color(0xFFFF6B9A), Color(0xFF1B1C55), 12),
)

@Composable
fun LumenTheme(content: @Composable () -> Unit) {
    val family = remember { variableFamily(R.font.face) }
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Color.White,
            onPrimary = Ink,
            background = Ink,
            onBackground = Color.White,
            surface = Ink,
            onSurface = Color.White,
        ),
    ) {
        ProvideTextStyle(TextStyle(fontFamily = family), content)
    }
}

/** Seconds since this composable entered the screen, updated every frame. */
@Composable
fun rememberTime(): State<Float> = produceState(0f) {
    val start = withFrameNanos { it }
    while (true) {
        withFrameNanos { value = (it - start) / 1_000_000_000f }
    }
}

fun Modifier.glass(shape: Shape): Modifier =
    this.clip(shape).background(Glass).border(1.dp, GlassStroke, shape)

/** Click with a springy press and a light haptic tick. */
@Composable
fun Modifier.bouncyClick(onClick: () -> Unit): Modifier {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 0.45f, stiffness = 500f),
        label = "press",
    )
    val haptic = LocalHapticFeedback.current
    return this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(interactionSource = interaction, indication = null) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        }
}

/** Slide-and-fade entrance, delayed by position in the list. */
@Composable
fun Modifier.staggerIn(index: Int): Modifier {
    val anim = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(index * 80L)
        anim.animateTo(1f, spring(dampingRatio = 0.75f, stiffness = 180f))
    }
    return this.graphicsLayer {
        alpha = anim.value.coerceIn(0f, 1f)
        translationY = (1f - anim.value) * 70f
    }
}
