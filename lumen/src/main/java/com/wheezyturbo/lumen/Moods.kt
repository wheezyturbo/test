package com.wheezyturbo.lumen

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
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
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Calendar
import kotlin.math.abs
import kotlin.math.floor

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Moods(
    pager: PagerState,
    onOpen: (Scene) -> Unit,
    shared: SharedTransitionScope,
    visibility: AnimatedVisibilityScope,
) {
    // Background colours follow the pager, blending between neighbouring scenes.
    fun blend(pick: (Scene) -> Color): Color {
        val pos = pager.currentPage + pager.currentPageOffsetFraction
        val i = floor(pos).toInt().coerceIn(0, Scenes.lastIndex)
        val j = (i + 1).coerceAtMost(Scenes.lastIndex)
        return lerp(pick(Scenes[i]), pick(Scenes[j]), (pos - i).coerceIn(0f, 1f))
    }

    val greeting = remember {
        when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
            in 5..11 -> "Good\nmorning."
            in 12..17 -> "Good\nafternoon."
            else -> "Good\nevening."
        }
    }

    Box(Modifier.fillMaxSize()) {
        Aurora(
            a = { blend { it.a } },
            b = { blend { it.b } },
            c = { blend { it.c } },
            modifier = Modifier.fillMaxSize(),
        )
        Box(Modifier.fillMaxSize().background(Ink.copy(alpha = 0.74f)))

        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(bottom = 100.dp),
        ) {
            Column(Modifier.padding(start = 28.dp, end = 28.dp, top = 24.dp).staggerIn(0)) {
                Text("LUMEN", color = Mist, fontSize = 12.sp, letterSpacing = 5.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(14.dp))
                Text(
                    greeting,
                    color = Color.White,
                    fontSize = 44.sp,
                    lineHeight = 46.sp,
                    letterSpacing = (-1.5).sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(10.dp))
                Text("Pick a mood and breathe into it.", color = Mist, fontSize = 16.sp)
            }
            Spacer(Modifier.height(24.dp))
            HorizontalPager(
                state = pager,
                contentPadding = PaddingValues(horizontal = 36.dp),
                pageSpacing = 14.dp,
                modifier = Modifier.weight(1f).staggerIn(2),
            ) { page ->
                SceneCard(page, pager, onOpen, shared, visibility)
            }
            Spacer(Modifier.height(20.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
            ) {
                Scenes.indices.forEach { i ->
                    val w by animateDpAsState(
                        targetValue = if (i == pager.currentPage) 26.dp else 6.dp,
                        animationSpec = spring(dampingRatio = 0.6f, stiffness = 300f),
                        label = "dot",
                    )
                    Box(
                        Modifier
                            .height(6.dp)
                            .width(w)
                            .clip(CircleShape)
                            .background(if (i == pager.currentPage) Color.White else Color.White.copy(alpha = 0.28f)),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun SceneCard(
    page: Int,
    pager: PagerState,
    onOpen: (Scene) -> Unit,
    shared: SharedTransitionScope,
    visibility: AnimatedVisibilityScope,
) {
    val scene = Scenes[page]
    val shape = RoundedCornerShape(40.dp)
    fun offset(): Float = (pager.currentPage - page) + pager.currentPageOffsetFraction

    val sharedModifier = with(shared) {
        Modifier.sharedBounds(
            sharedContentState = rememberSharedContentState(key = "scene-${scene.id}"),
            animatedVisibilityScope = visibility,
            resizeMode = SharedTransitionScope.ResizeMode.RemeasureToBounds,
            clipInOverlayDuringTransition = OverlayClip(shape),
        )
    }

    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                val off = offset().coerceIn(-1f, 1f)
                val d = abs(off)
                scaleX = 1f - 0.08f * d
                scaleY = 1f - 0.08f * d
                alpha = 1f - 0.4f * d
                rotationY = 10f * off
                cameraDistance = 14f * density
            }
            .then(sharedModifier)
            .clip(shape)
            .bouncyClick { onOpen(scene) },
    ) {
        Aurora(a = { scene.a }, b = { scene.b }, c = { scene.c }, modifier = Modifier.fillMaxSize())
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.45f to Color.Transparent,
                        1f to Color.Black.copy(alpha = 0.55f),
                    ),
                ),
        )
        Text(
            "${scene.minutes} min",
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(20.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.22f))
                .padding(horizontal = 14.dp, vertical = 8.dp),
        )
        Column(
            Modifier
                .align(Alignment.BottomStart)
                .padding(start = 26.dp, end = 96.dp, bottom = 28.dp)
                .graphicsLayer { translationX = offset() * -90f },
        ) {
            Text(
                scene.title,
                color = Color.White,
                fontSize = 46.sp,
                letterSpacing = (-1.5).sp,
                fontWeight = FontWeight.Black,
            )
            Text(scene.tagline, color = Color.White.copy(alpha = 0.82f), fontSize = 15.sp, lineHeight = 20.sp)
        }
        Box(
            Modifier
                .align(Alignment.BottomEnd)
                .padding(24.dp)
                .size(56.dp)
                .clip(CircleShape)
                .background(Color.White),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.PlayArrow, contentDescription = "Start ${scene.title}", tint = Ink)
        }
    }
}
