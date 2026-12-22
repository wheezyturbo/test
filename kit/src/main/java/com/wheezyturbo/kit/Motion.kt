package com.wheezyturbo.kit

import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import kotlinx.coroutines.delay

/** Click with a springy press and a light haptic tick. */
@Composable
fun Modifier.press(enabled: Boolean = true, label: String? = null, onClick: () -> Unit): Modifier {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed) 0.955f else 1f,
        spring(dampingRatio = 0.5f, stiffness = 600f),
        label = "press",
    )
    val haptic = LocalHapticFeedback.current
    return this
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .clickable(source, null, enabled = enabled, onClickLabel = label, role = Role.Button) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        }
}

/** Rises into place the first time it appears; does not replay when scrolled back to. */
@Composable
fun Modifier.rise(index: Int = 0): Modifier {
    var done by rememberSaveable { mutableStateOf(false) }
    val anim = remember { Animatable(if (done) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!done) {
            delay(index.coerceAtMost(8) * 45L)
            anim.animateTo(1f, spring(dampingRatio = 0.8f, stiffness = 260f))
            done = true
        }
    }
    return this.graphicsLayer {
        alpha = anim.value.coerceIn(0f, 1f)
        translationY = (1f - anim.value) * 26f * density
    }
}

/** Seconds since this composable appeared, ticking every frame. Stands still when the phone is set to remove animations. */
@Composable
fun frameTime(): State<Float> {
    val context = LocalContext.current
    return produceState(0f) {
        val scale = Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        if (scale == 0f) return@produceState
        val start = withFrameNanos { it }
        while (true) withFrameNanos { value = (it - start) / 1_000_000_000f }
    }
}

/** Text whose characters roll individually when the value changes. */
@Composable
fun Rolling(
    text: String,
    modifier: Modifier = Modifier,
    size: Int = 56,
    weight: Int = 700,
    color: Color = palette.ink,
) {
    Row(modifier.clearAndSetSemantics { contentDescription = text }) {
        text.forEachIndexed { i, ch ->
            key(text.length - i) {
                AnimatedContent(
                    targetState = ch,
                    transitionSpec = {
                        val up = targetState >= initialState
                        val spec = spring<androidx.compose.ui.unit.IntOffset>(0.75f, 300f)
                        (slideInVertically(spec) { if (up) it else -it } + fadeIn(tween(160)))
                            .togetherWith(slideOutVertically(spec) { if (up) -it else it } + fadeOut(tween(120)))
                            .using(SizeTransform(clip = false))
                    },
                    label = "digit",
                ) { T(it.toString(), size = size, weight = weight, color = color, tabular = true, maxLines = 1) }
            }
        }
    }
}

/** Largest size from [base] down that keeps a number of this length on one line. */
fun fit(text: String, base: Int, chars: Int): Int =
    if (text.length <= chars) base else (base * chars / text.length).coerceAtLeast(20)

/** Slides between a list screen (null) and a detail screen. */
@Composable
fun <S : Any> DetailHost(target: S?, content: @Composable (S?) -> Unit) {
    AnimatedContent(
        targetState = target,
        contentKey = { it },
        transitionSpec = {
            val dir = if (targetState != null) 1 else -1
            val spec = spring<androidx.compose.ui.unit.IntOffset>(0.9f, 420f)
            (slideInHorizontally(spec) { dir * it / 5 } + fadeIn(tween(220)))
                .togetherWith(slideOutHorizontally(spec) { -dir * it / 8 } + fadeOut(tween(140)))
        },
        label = "detail",
    ) { content(it) }
}
