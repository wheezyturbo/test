package com.wheezyturbo.lumen

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

private val Mint = Color(0xFF00E5A8)
private val Iris = Color(0xFF7C6BFF)
private val Rose = Color(0xFFFF6B9A)
private val CardShape = RoundedCornerShape(32.dp)

@Composable
fun Pulse() {
    var started by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(250)
        started = true
    }

    Box(Modifier.fillMaxSize()) {
        Aurora(a = { Iris }, b = { Mint }, c = { Rose }, modifier = Modifier.fillMaxSize())
        Box(Modifier.fillMaxSize().background(Ink.copy(alpha = 0.82f)))

        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(Modifier.padding(horizontal = 8.dp).staggerIn(0)) {
                Text("PULSE", color = Mist, fontSize = 12.sp, letterSpacing = 5.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(14.dp))
                Text(
                    "Your week,\nat rest.",
                    color = Color.White,
                    fontSize = 44.sp,
                    lineHeight = 46.sp,
                    letterSpacing = (-1.5).sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(Modifier.height(6.dp))
            HeroCard(started, Modifier.staggerIn(1))
            Row(Modifier.fillMaxWidth().staggerIn(2), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                RingCard(started, Modifier.weight(1f))
                ScoreCard(started, Modifier.weight(1f))
            }
            BarsCard(Modifier.staggerIn(3))
        }
    }
}

@Composable
private fun HeroCard(started: Boolean, modifier: Modifier = Modifier) {
    val minutes by animateIntAsState(if (started) 128 else 0, tween(1400, easing = FastOutSlowInEasing), label = "minutes")
    val progress by animateFloatAsState(if (started) 1f else 0f, tween(1600, easing = FastOutSlowInEasing), label = "line")
    val data = remember { listOf(12f, 18f, 9f, 22f, 16f, 28f, 23f) }

    Column(modifier.fillMaxWidth().glass(CardShape).padding(22.dp)) {
        Text("Minutes of calm", color = Mist, fontSize = 14.sp)
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                "$minutes",
                color = Color.White,
                fontSize = 64.sp,
                letterSpacing = (-2).sp,
                fontWeight = FontWeight.Black,
            )
            Spacer(Modifier.width(12.dp))
            Text(
                "+18%",
                color = Mint,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .padding(bottom = 16.dp)
                    .clip(CircleShape)
                    .background(Mint.copy(alpha = 0.14f))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
            )
        }
        Spacer(Modifier.height(8.dp))
        Canvas(Modifier.fillMaxWidth().height(120.dp)) {
            val max = data.max()
            val stepX = size.width / (data.size - 1)
            val pad = 12.dp.toPx()
            val pts = data.mapIndexed { i, v ->
                Offset(i * stepX, size.height - pad - (v / max) * (size.height - pad * 2))
            }
            val line = Path().apply {
                moveTo(pts[0].x, pts[0].y)
                for (i in 1 until pts.size) {
                    val p0 = pts[i - 1]
                    val p1 = pts[i]
                    val mid = (p0.x + p1.x) / 2f
                    cubicTo(mid, p0.y, mid, p1.y, p1.x, p1.y)
                }
            }
            val fill = Path().apply {
                addPath(line)
                lineTo(size.width, size.height)
                lineTo(0f, size.height)
                close()
            }
            clipRect(right = size.width * progress) {
                drawPath(fill, Brush.verticalGradient(listOf(Iris.copy(alpha = 0.38f), Color.Transparent)))
                drawPath(
                    line,
                    Brush.horizontalGradient(listOf(Mint, Iris, Rose)),
                    style = Stroke(3.dp.toPx(), cap = StrokeCap.Round),
                )
            }
            if (progress > 0.97f) {
                drawCircle(Color.White.copy(alpha = 0.22f), 11.dp.toPx(), pts.last())
                drawCircle(Color.White, 5.dp.toPx(), pts.last())
            }
        }
    }
}

@Composable
private fun RingCard(started: Boolean, modifier: Modifier = Modifier) {
    val sweep by animateFloatAsState(
        targetValue = if (started) 0.86f else 0f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 40f),
        label = "ring",
    )
    Column(
        modifier.glass(CardShape).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(104.dp)) {
                val stroke = 11.dp.toPx()
                val inset = Offset(stroke / 2f, stroke / 2f)
                val arc = Size(size.width - stroke, size.height - stroke)
                drawArc(
                    color = Color.White.copy(alpha = 0.1f),
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = inset,
                    size = arc,
                    style = Stroke(stroke),
                )
                drawArc(
                    brush = Brush.sweepGradient(listOf(Mint, Iris, Rose, Mint)),
                    startAngle = -90f,
                    sweepAngle = 360f * sweep.coerceIn(0f, 1f),
                    useCenter = false,
                    topLeft = inset,
                    size = arc,
                    style = Stroke(stroke, cap = StrokeCap.Round),
                )
            }
            Text("6", color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Black)
        }
        Spacer(Modifier.height(14.dp))
        Text("Day streak", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        Text("1 more for a record", color = Mist, fontSize = 12.sp)
    }
}

@Composable
private fun ScoreCard(started: Boolean, modifier: Modifier = Modifier) {
    val score by animateIntAsState(if (started) 87 else 0, tween(1600, easing = FastOutSlowInEasing), label = "score")
    Column(modifier.glass(CardShape).padding(20.dp)) {
        Text("Calm score", color = Mist, fontSize = 14.sp)
        Spacer(Modifier.height(18.dp))
        Text(
            "$score",
            color = Color.White,
            fontSize = 60.sp,
            letterSpacing = (-2).sp,
            fontWeight = FontWeight.Black,
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            repeat(8) { i ->
                Box(
                    Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(if (i < 7) Mint.copy(alpha = 0.35f + 0.09f * i) else Color.White.copy(alpha = 0.14f)),
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Text("Steadier than 9 in 10 weeks", color = Mist, fontSize = 12.sp, lineHeight = 16.sp)
    }
}

@Composable
private fun BarsCard(modifier: Modifier = Modifier) {
    val days = listOf("M", "T", "W", "T", "F", "S", "S")
    val values = listOf(0.45f, 0.62f, 0.3f, 0.78f, 0.55f, 1f, 0.8f)
    val today = 5
    Column(modifier.fillMaxWidth().glass(CardShape).padding(22.dp)) {
        Text("This week", color = Mist, fontSize = 14.sp)
        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth()) {
            days.forEachIndexed { i, day ->
                val h = remember { Animatable(0f) }
                LaunchedEffect(Unit) {
                    delay(450 + i * 70L)
                    h.animateTo(values[i], spring(dampingRatio = 0.5f, stiffness = 110f))
                }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.height(120.dp), contentAlignment = Alignment.BottomCenter) {
                        Box(
                            Modifier
                                .width(16.dp)
                                .fillMaxHeight(h.value.coerceIn(0.02f, 1f))
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (i == today) {
                                        Brush.verticalGradient(listOf(Mint, Iris))
                                    } else {
                                        Brush.verticalGradient(
                                            listOf(Color.White.copy(alpha = 0.3f), Color.White.copy(alpha = 0.1f)),
                                        )
                                    },
                                ),
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        day,
                        color = if (i == today) Color.White else Mist,
                        fontSize = 12.sp,
                        fontWeight = if (i == today) FontWeight.Bold else FontWeight.Normal,
                    )
                }
            }
        }
    }
}
