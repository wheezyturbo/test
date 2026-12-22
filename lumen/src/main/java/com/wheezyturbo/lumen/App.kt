package com.wheezyturbo.lumen

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.wheezyturbo.kit.JsonFile

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun LumenApp() {
    // Kept through a restart of the screen, such as the phone switching to dark mode mid-session.
    var openId by rememberSaveable { mutableStateOf<Int?>(null) }
    val open = Scenes.firstOrNull { it.id == openId }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val context = LocalContext.current
    val file = remember { JsonFile(context, "history") }
    var history by remember {
        mutableStateOf(runCatching { file.read()?.let(History::fromJson) }.getOrNull() ?: History())
    }
    val pager = rememberPagerState(pageCount = { Scenes.size })

    BackHandler(enabled = open != null) { openId = null }

    Box(Modifier.fillMaxSize().background(Ink)) {
        SharedTransitionLayout {
            AnimatedContent(
                targetState = open,
                transitionSpec = { fadeIn(tween(380)) togetherWith fadeOut(tween(380)) },
                label = "root",
            ) { scene ->
                if (scene == null) {
                    Tabs(
                        tab = tab,
                        onTab = { tab = it },
                        pager = pager,
                        history = history,
                        onOpen = { openId = it.id },
                        shared = this@SharedTransitionLayout,
                        visibility = this@AnimatedContent,
                    )
                } else {
                    Session(
                        scene = scene,
                        onClose = { openId = null },
                        onProgress = {
                            history = history.put(it)
                            file.write(history.toJson())
                        },
                        shared = this@SharedTransitionLayout,
                        visibility = this@AnimatedContent,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun Tabs(
    tab: Int,
    onTab: (Int) -> Unit,
    pager: PagerState,
    history: History,
    onOpen: (Scene) -> Unit,
    shared: SharedTransitionScope,
    visibility: AnimatedVisibilityScope,
) {
    Box(Modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = tab,
            transitionSpec = {
                (fadeIn(tween(320)) + scaleIn(tween(320), initialScale = 0.96f)) togetherWith
                    fadeOut(tween(180))
            },
            label = "tab",
        ) { current ->
            when (current) {
                0 -> Moods(pager, onOpen, shared, visibility)
                1 -> Flow()
                else -> Pulse(history)
            }
        }
        BottomBar(
            tab = tab,
            onTab = onTab,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 16.dp),
        )
    }
}

@Composable
private fun BottomBar(tab: Int, onTab: (Int) -> Unit, modifier: Modifier = Modifier) {
    val itemWidth = 84.dp
    val items = listOf(
        Icons.Rounded.Home to "Moods",
        Icons.Rounded.Star to "Flow",
        Icons.Rounded.Favorite to "Pulse",
    )
    val haptic = LocalHapticFeedback.current
    val x by animateDpAsState(
        targetValue = itemWidth * tab,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 320f),
        label = "indicator",
    )
    Box(
        modifier
            .height(64.dp)
            .clip(CircleShape)
            .background(Color(0xE610121A))
            .border(1.dp, GlassStroke, CircleShape)
            .padding(6.dp),
    ) {
        Box(
            Modifier
                .offset { IntOffset(x.roundToPx(), 0) }
                .width(itemWidth)
                .fillMaxHeight()
                .clip(CircleShape)
                .background(Color.White),
        )
        Row {
            items.forEachIndexed { index, (icon, label) ->
                val tint by animateColorAsState(
                    targetValue = if (index == tab) Ink else Color.White.copy(alpha = 0.7f),
                    label = "tint",
                )
                Box(
                    modifier = Modifier
                        .width(itemWidth)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onTab(index)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(icon, contentDescription = label, tint = tint)
                }
            }
        }
    }
}
