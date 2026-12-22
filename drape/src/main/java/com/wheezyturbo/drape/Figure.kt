package com.wheezyturbo.drape

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

/**
 * A paper-doll figure wearing the look, drawn in a 200 by 480 space. Width follows the
 * person's build and overall size follows their height.
 */
@Composable
fun Figure(profile: Profile, pieces: List<Piece>, modifier: Modifier = Modifier) {
    val w by animateFloatAsState(profile.build.width, spring(0.6f, 160f), label = "build")
    val tall by animateFloatAsState(0.84f + (profile.heightCm.coerceIn(140, 205) - 140) / 65f * 0.16f, spring(0.6f, 160f), label = "height")
    val skin by animateColorAsState(Color(SkinTones[profile.skin]), label = "skin")
    val summary = pieces.joinToString { it.title }.ifEmpty { "Your figure" }

    Canvas(modifier.semantics { contentDescription = summary }) {
        val s = minOf(size.width / 200f, size.height / 480f)
        withTransform({
            // Feet stay on the ground; a taller person reaches higher.
            translate((size.width - 200f * s) / 2f, size.height - 480f * s)
            scale(s, s, Offset.Zero)
            scale(tall, tall, Offset(100f, 474f))
        }) {
            drawOval(Color.Black.copy(alpha = 0.10f), Offset(100f - 58f * w, 462f), Size(116f * w, 14f))
            body(w, skin)
            fun find(slot: Slot) = pieces.firstOrNull { it.shape.slot == slot }
            val top = find(Slot.TOP)
            find(Slot.SHOES)?.let { shoes(it.shape, Color(it.shade.argb), w) }
            // Tunics fall over trousers; other tops tuck in.
            val over = top?.shape == Shape.TUNIC
            if (!over) top?.let { top(it.shape, Color(it.shade.argb), w) }
            find(Slot.BOTTOM)?.let { bottom(it.shape, Color(it.shade.argb), w) }
            if (over) top?.let { top(it.shape, Color(it.shade.argb), w) }
            find(Slot.LAYER)?.let { layer(it.shape, Color(it.shade.argb), w) }
        }
    }
}

private fun fold(c: Color) = lerp(c, if (c.red + c.green + c.blue > 1.1f) Color.Black else Color.White, 0.16f)

private fun DrawScope.line(c: Color, x1: Float, y1: Float, x2: Float, y2: Float, width: Float = 1.6f) =
    drawLine(c, Offset(x1, y1), Offset(x2, y2), width, StrokeCap.Round)

private fun DrawScope.arm(c: Color, w: Float, side: Int, endY: Float, thick: Float) {
    val shoulder = Offset(100f + side * 32f * w, 98f)
    val wrist = Offset(100f + side * 47f * w, 238f)
    val t = (endY - shoulder.y) / (wrist.y - shoulder.y)
    val end = Offset(shoulder.x + (wrist.x - shoulder.x) * t, endY)
    drawLine(c, shoulder, end, thick, StrokeCap.Round)
}

private fun DrawScope.body(w: Float, skin: Color) {
    val shadow = lerp(skin, Color.Black, 0.14f)
    drawRoundRect(shadow, Offset(91f, 58f), Size(18f, 34f), CornerRadius(8f))
    drawOval(skin, Offset(80f, 16f), Size(40f, 52f))
    val torso = Path().apply {
        moveTo(100f - 34f * w, 92f)
        quadraticTo(100f, 80f, 100f + 34f * w, 92f)
        lineTo(100f + 25f * w, 168f)
        lineTo(100f + 31f * w, 218f)
        lineTo(100f - 31f * w, 218f)
        lineTo(100f - 25f * w, 168f)
        close()
    }
    drawPath(torso, skin)
    for (side in listOf(-1, 1)) {
        arm(skin, w, side, 238f, 13f * w.coerceAtMost(1.1f))
        val leg = Path().apply {
            moveTo(100f + side * 2f, 210f)
            lineTo(100f + side * 31f * w, 210f)
            lineTo(100f + side * 24f * w, 330f)
            lineTo(100f + side * 19f * w, 456f)
            lineTo(100f + side * 9f * w, 456f)
            lineTo(100f + side * 6f * w, 330f)
            close()
        }
        drawPath(leg, skin)
    }
}

private fun DrawScope.top(shape: Shape, c: Color, w: Float) {
    val f = fold(c)
    val straps = shape == Shape.TANK || shape == Shape.DRESS
    val hem = when (shape) {
        Shape.TUNIC -> 318f
        Shape.DRESS -> 338f
        Shape.GOWN -> 452f
        Shape.KNIT -> 222f
        else -> 212f
    }
    val flare = when (shape) {
        Shape.TUNIC -> 38f
        Shape.DRESS -> 46f
        Shape.GOWN -> 62f
        Shape.KNIT -> 34f
        else -> 32f
    } * w
    val sleeve = when (shape) {
        Shape.TANK, Shape.DRESS -> null
        Shape.TEE -> 142f
        Shape.GOWN -> 150f
        else -> 226f
    }
    if (sleeve != null) for (side in listOf(-1, 1)) arm(c, w, side, sleeve, if (shape == Shape.KNIT) 24f else 20f)
    val path = Path().apply {
        if (straps) {
            moveTo(100f - 24f * w, 90f)
            lineTo(100f - 17f * w, 88f)
            quadraticTo(100f, 124f, 100f + 17f * w, 88f)
            lineTo(100f + 24f * w, 90f)
            lineTo(100f + 29f * w, 122f)
        } else {
            moveTo(100f - 36f * w, 92f)
            lineTo(88f, 84f)
            quadraticTo(100f, if (shape == Shape.KNIT) 90f else 102f, 112f, 84f)
            lineTo(100f + 36f * w, 92f)
            lineTo(100f + 32f * w, 130f)
        }
        lineTo(100f + 27f * w, 170f)
        quadraticTo(100f + 30f * w, 200f, 100f + flare, hem)
        quadraticTo(100f, hem + 8f, 100f - flare, hem)
        quadraticTo(100f - 30f * w, 200f, 100f - 27f * w, 170f)
        lineTo(100f - (if (straps) 29f else 32f) * w, if (straps) 122f else 130f)
        close()
    }
    drawPath(path, c)
    when (shape) {
        Shape.SHIRT, Shape.TUNIC -> {
            line(f, 100f, 100f, 100f, if (shape == Shape.TUNIC) 170f else hem)
            drawPath(Path().apply { moveTo(87f, 82f); lineTo(100f, 100f); lineTo(90f, 106f); lineTo(82f, 90f); close() }, f)
            drawPath(Path().apply { moveTo(113f, 82f); lineTo(100f, 100f); lineTo(110f, 106f); lineTo(118f, 90f); close() }, f)
        }
        Shape.KNIT -> {
            drawRoundRect(f, Offset(88f, 76f), Size(24f, 14f), CornerRadius(6f))
            for (x in -24..24 step 8) line(f, 100f + x * w, 208f, 100f + x * w, 218f, 1.2f)
        }
        Shape.DRESS, Shape.GOWN -> {
            line(f, 100f - 26f * w, 172f, 100f + 26f * w, 172f, 2.4f)
            for (k in listOf(-0.5f, 0f, 0.5f)) line(f, 100f + k * 30f * w, 186f, 100f + k * flare * 1.3f, hem - 8f, 1.2f)
        }
        else -> Unit
    }
}

private fun DrawScope.bottom(shape: Shape, c: Color, w: Float) {
    val f = fold(c)
    if (shape == Shape.SKIRT) {
        val skirt = Path().apply {
            moveTo(100f - 27f * w, 184f)
            lineTo(100f + 27f * w, 184f)
            quadraticTo(100f + 38f * w, 260f, 100f + 44f * w, 366f)
            quadraticTo(100f, 376f, 100f - 44f * w, 366f)
            quadraticTo(100f - 38f * w, 260f, 100f - 27f * w, 184f)
            close()
        }
        drawPath(skirt, c)
        for (k in listOf(-0.5f, 0f, 0.5f)) line(f, 100f + k * 26f * w, 206f, 100f + k * 54f * w, 358f, 1.2f)
    } else {
        val (hem, inner, outer) = when (shape) {
            Shape.SHORTS -> Triple(306f, 5f, 33f)
            Shape.SLIM -> Triple(446f, 7f, 21f)
            Shape.WIDE -> Triple(454f, 4f, 40f)
            else -> Triple(450f, 6f, 28f)
        }
        val legs = Path().apply {
            moveTo(100f - 27.5f * w, 184f)
            lineTo(100f + 27.5f * w, 184f)
            quadraticTo(100f + 35f * w, 214f, 100f + 33f * w, 240f)
            lineTo(100f + outer * w, hem)
            lineTo(100f + inner * w, hem)
            lineTo(100f + 1.5f, 236f)
            lineTo(100f - 1.5f, 236f)
            lineTo(100f - inner * w, hem)
            lineTo(100f - outer * w, hem)
            lineTo(100f - 33f * w, 240f)
            quadraticTo(100f - 35f * w, 214f, 100f - 27.5f * w, 184f)
            close()
        }
        drawPath(legs, c)
        line(f, 100f, 194f, 100f, 232f, 1.4f)
        if (shape == Shape.WIDE || shape == Shape.STRAIGHT) {
            for (side in listOf(-1, 1)) line(f, 100f + side * 17f * w, 204f, 100f + side * (inner + outer) / 2f * w, hem - 6f, 1.2f)
        }
    }
    line(f, 100f - 26f * w, 192f, 100f + 26f * w, 192f, 1.6f)
}

private fun DrawScope.layer(shape: Shape, c: Color, w: Float) {
    val f = fold(c)
    if (shape == Shape.SHAWL) {
        val shawl = Path().apply {
            moveTo(100f - 40f * w, 96f)
            quadraticTo(100f, 74f, 100f + 40f * w, 96f)
            lineTo(100f + 30f * w, 130f)
            quadraticTo(100f + 6f * w, 150f, 100f - 14f * w, 290f)
            lineTo(100f - 40f * w, 300f)
            quadraticTo(100f - 34f * w, 180f, 100f - 40f * w, 96f)
            close()
        }
        drawPath(shawl, c)
        line(f, 100f - 20f * w, 120f, 100f - 30f * w, 288f, 1.2f)
        line(f, 100f - 8f * w, 116f, 100f - 24f * w, 280f, 1.2f)
        return
    }
    val hem = when (shape) { Shape.COAT -> 352f; Shape.BLAZER -> 238f; else -> 212f }
    val flare = if (shape == Shape.COAT) 43f else 37f
    for (side in listOf(-1, 1)) {
        arm(c, w, side, 230f, 25f)
        val panel = Path().apply {
            moveTo(100f + side * 9f, 82f)
            lineTo(100f + side * 39f * w, 92f)
            lineTo(100f + side * 33f * w, 168f)
            lineTo(100f + side * flare * w, hem)
            lineTo(100f + side * 11f * w, hem + 3f)
            lineTo(100f + side * 12f * w, 150f)
            close()
        }
        drawPath(panel, c)
        if (shape == Shape.JACKET) {
            drawRoundRect(f, Offset(100f + (if (side < 0) -flare * w else 11f * w), hem - 7f), Size((flare - 11f) * w, 7f), CornerRadius(3f))
            line(f, 100f + side * 9f, 84f, 100f + side * 12f * w, 150f, 4f)
        } else {
            val lapel = Path().apply {
                moveTo(100f + side * 9f, 82f)
                lineTo(100f + side * 24f * w, 112f)
                lineTo(100f + side * 18f * w, 118f)
                lineTo(100f + side * 12f * w, 152f)
                close()
            }
            drawPath(lapel, f)
            line(f, 100f + side * 18f * w, 196f, 100f + side * 29f * w, 194f, 2f)
        }
        // The arm and body are one colour, so a seam keeps them apart.
        line(f, 100f + side * 34f * w, 120f, 100f + side * 34f * w, 206f, 1.2f)
    }
}

private fun DrawScope.shoes(shape: Shape, c: Color, w: Float) {
    val f = fold(c)
    for (side in listOf(-1, 1)) {
        val x = 100f + side * 14f * w
        fun box(top: Float, half: Float, height: Float, color: Color, r: Float) =
            drawRoundRect(color, Offset(x - half + side * 2f, top), Size(half * 2, height), CornerRadius(r))
        when (shape) {
            Shape.BOOT -> { box(418f, 9.5f, 46f, c, 5f); box(454f, 13f, 14f, c, 7f); box(465f, 13f, 4f, f, 2f) }
            Shape.SNEAKER -> { box(450f, 13f, 18f, c, 8f); box(463f, 14f, 6f, if (c.red > 0.85f) f else Color.White, 3f) }
            Shape.HEEL -> { box(456f, 9f, 10f, c, 5f); line(c, x + side * 2f, 462f, x + side * 2f, 472f, 3f) }
            Shape.SANDAL -> { box(464f, 12f, 5f, c, 2f); line(c, x - 8f, 456f, x + 8f + side * 2f, 460f, 4f) }
            else -> { box(454f, 12f, 14f, c, 7f); box(465f, 12f, 4f, f, 2f) }
        }
    }
}
