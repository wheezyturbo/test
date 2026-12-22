package com.wheezyturbo.lumen

import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import com.wheezyturbo.kit.frameTime
import kotlin.math.sin

/** Flowing, domain-warped colour field with a soft light that follows a touch point. */
private const val AURORA = """
uniform float2 iRes;
uniform float iTime;
uniform float2 iTouch;
uniform float3 cA;
uniform float3 cB;
uniform float3 cC;

half4 main(float2 fc) {
    float2 uv = fc / iRes;
    float aspect = iRes.x / iRes.y;
    float2 p = uv - 0.5;
    p.x *= aspect;
    float t = iTime * 0.22;
    for (int i = 1; i < 4; i++) {
        float f = float(i);
        p.x += 0.38 / f * sin(f * 2.2 * p.y + t + f * 1.7);
        p.y += 0.38 / f * cos(f * 1.9 * p.x + t * 1.2 + f * 0.6);
    }
    float m1 = 0.5 + 0.5 * sin(p.x * 2.0 + t);
    float m2 = 0.5 + 0.5 * cos(p.y * 2.4 - t * 0.8);
    float3 col = mix(cA, cB, m1);
    col = mix(col, cC, m2 * 0.65);

    float2 tp = uv - iTouch;
    tp.x *= aspect;
    col += float3(exp(-dot(tp, tp) * 12.0) * 0.38);

    float v = smoothstep(1.05, 0.15, length(uv - 0.5));
    col *= mix(0.5, 1.0, v);

    float n = fract(sin(dot(fc, float2(12.9898, 78.233))) * 43758.5453);
    col += float3((n - 0.5) * 0.03);
    return half4(half3(clamp(col, 0.0, 1.0)), 1.0);
}
"""

/** Five metaballs that merge like liquid. Positions are in pixels. */
private const val BLOBS = """
uniform float2 iRes;
uniform float iTime;
uniform float2 p0;
uniform float2 p1;
uniform float2 p2;
uniform float2 p3;
uniform float2 p4;
uniform float3 cA;
uniform float3 cB;
uniform float3 cC;

float ball(float2 fc, float2 p, float r) {
    float2 d = fc - p;
    return r * r / (dot(d, d) + 1.0);
}

half4 main(float2 fc) {
    float s = min(iRes.x, iRes.y);
    float f = ball(fc, p0, s * 0.17) + ball(fc, p1, s * 0.11) + ball(fc, p2, s * 0.09)
            + ball(fc, p3, s * 0.07) + ball(fc, p4, s * 0.12);
    float2 uv = fc / iRes;
    float3 grad = mix(cA, cB, clamp(uv.y + 0.18 * sin(iTime * 0.6 + uv.x * 4.0), 0.0, 1.0));
    grad = mix(grad, cC, clamp(f - 1.0, 0.0, 1.0) * 0.55);
    float3 bg = float3(0.027, 0.031, 0.051);
    float glow = smoothstep(0.15, 1.0, f);
    float3 col = bg + grad * glow * 0.28;
    col = mix(col, grad, smoothstep(0.96, 1.04, f));
    col += float3(smoothstep(1.7, 3.2, f) * 0.2);
    float n = fract(sin(dot(fc, float2(12.9898, 78.233))) * 43758.5453);
    col += float3((n - 0.5) * 0.025);
    return half4(half3(clamp(col, 0.0, 1.0)), 1.0);
}
"""

private fun newShader(src: String): RuntimeShader? =
    if (Build.VERSION.SDK_INT >= 33) runCatching { RuntimeShader(src) }.getOrNull() else null

/**
 * Animated colour field. Colours and touch are read at draw time, so they can
 * change every frame without recomposing. Falls back to a moving gradient
 * below Android 13.
 */
@Composable
fun Aurora(
    a: () -> Color,
    b: () -> Color,
    c: () -> Color,
    modifier: Modifier = Modifier,
    touch: () -> Offset = { Offset(-9f, -9f) },
) {
    val time = frameTime()
    val shader = remember { newShader(AURORA) }
    if (shader != null && Build.VERSION.SDK_INT >= 33) {
        Box(
            modifier.drawWithCache {
                val brush = ShaderBrush(shader)
                onDrawBehind {
                    val ca = a()
                    val cb = b()
                    val cc = c()
                    val tp = touch()
                    shader.setFloatUniform("iRes", size.width, size.height)
                    shader.setFloatUniform("iTime", time.value)
                    shader.setFloatUniform("iTouch", tp.x, tp.y)
                    shader.setFloatUniform("cA", ca.red, ca.green, ca.blue)
                    shader.setFloatUniform("cB", cb.red, cb.green, cb.blue)
                    shader.setFloatUniform("cC", cc.red, cc.green, cc.blue)
                    drawRect(brush)
                }
            },
        )
    } else {
        Box(
            modifier.drawBehind {
                val k = 0.5f + 0.5f * sin(time.value * 0.3f)
                drawRect(
                    Brush.linearGradient(
                        colors = listOf(a(), b(), c()),
                        start = Offset(size.width * k, 0f),
                        end = Offset(size.width * (1f - k), size.height),
                    ),
                )
            },
        )
    }
}

/** Liquid blobs. [points] returns five positions in pixels for the current frame. */
@Composable
fun Blobs(
    a: Color,
    b: Color,
    c: Color,
    points: (time: Float, width: Float, height: Float) -> List<Offset>,
    modifier: Modifier = Modifier,
) {
    val time = frameTime()
    val shader = remember { newShader(BLOBS) }
    if (shader != null && Build.VERSION.SDK_INT >= 33) {
        Box(
            modifier.drawWithCache {
                val brush = ShaderBrush(shader)
                onDrawBehind {
                    val t = time.value
                    val pts = points(t, size.width, size.height)
                    shader.setFloatUniform("iRes", size.width, size.height)
                    shader.setFloatUniform("iTime", t)
                    shader.setFloatUniform("p0", pts[0].x, pts[0].y)
                    shader.setFloatUniform("p1", pts[1].x, pts[1].y)
                    shader.setFloatUniform("p2", pts[2].x, pts[2].y)
                    shader.setFloatUniform("p3", pts[3].x, pts[3].y)
                    shader.setFloatUniform("p4", pts[4].x, pts[4].y)
                    shader.setFloatUniform("cA", a.red, a.green, a.blue)
                    shader.setFloatUniform("cB", b.red, b.green, b.blue)
                    shader.setFloatUniform("cC", c.red, c.green, c.blue)
                    drawRect(brush)
                }
            },
        )
    } else {
        Box(
            modifier.drawBehind {
                val pts = points(time.value, size.width, size.height)
                val s = size.minDimension
                val radii = listOf(0.17f, 0.11f, 0.09f, 0.07f, 0.12f)
                drawRect(Ink)
                pts.forEachIndexed { i, p ->
                    drawCircle(
                        brush = Brush.radialGradient(listOf(a, b), center = p, radius = s * radii[i]),
                        radius = s * radii[i],
                        center = p,
                    )
                }
            },
        )
    }
}
