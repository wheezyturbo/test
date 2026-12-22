package com.wheezyturbo.kit

import androidx.annotation.FontRes
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp

/** Every colour an app needs. Each app supplies its own light and dark pair. */
@Immutable
data class Palette(
    val bg: Color,
    val surface: Color,
    val raised: Color,
    val ink: Color,
    val muted: Color,
    val line: Color,
    val hero: Color,
    val onHero: Color,
    val accent: Color,
    val onAccent: Color,
    val good: Color,
    val bad: Color,
)

val LocalPalette = staticCompositionLocalOf<Palette> { error("Wrap content in KitTheme") }

val palette: Palette
    @Composable @ReadOnlyComposable get() = LocalPalette.current

/** Builds a family from one variable font file. */
fun variableFamily(@FontRes id: Int): FontFamily = FontFamily(
    listOf(400, 500, 600, 700, 800).map { w ->
        Font(id, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))
    },
)

@Composable
fun KitTheme(light: Palette, dark: Palette, @FontRes font: Int, content: @Composable () -> Unit) {
    val isDark = isSystemInDarkTheme()
    val p = if (isDark) dark else light
    val family = remember(font) { variableFamily(font) }
    val base = if (isDark) darkColorScheme() else lightColorScheme()
    val scheme = base.copy(
        primary = p.hero, onPrimary = p.onHero,
        primaryContainer = p.accent, onPrimaryContainer = p.onAccent,
        secondary = p.accent, onSecondary = p.onAccent,
        background = p.bg, onBackground = p.ink,
        surface = p.surface, onSurface = p.ink,
        surfaceVariant = p.raised, onSurfaceVariant = p.muted,
        surfaceContainer = p.surface, surfaceContainerHigh = p.surface,
        surfaceContainerHighest = p.raised, surfaceContainerLow = p.surface,
        outline = p.line, outlineVariant = p.line, error = p.bad,
    )
    val d = Typography()
    val type = Typography(
        headlineLarge = d.headlineLarge.copy(fontFamily = family),
        headlineMedium = d.headlineMedium.copy(fontFamily = family),
        titleLarge = d.titleLarge.copy(fontFamily = family),
        titleSmall = d.titleSmall.copy(fontFamily = family),
        bodyLarge = d.bodyLarge.copy(fontFamily = family),
        bodyMedium = d.bodyMedium.copy(fontFamily = family),
        labelLarge = d.labelLarge.copy(fontFamily = family),
        labelMedium = d.labelMedium.copy(fontFamily = family),
    )
    MaterialTheme(colorScheme = scheme, typography = type) {
        CompositionLocalProvider(
            LocalPalette provides p,
            LocalTextStyle provides TextStyle(fontFamily = family, fontSize = 16.sp, color = p.ink),
            content = content,
        )
    }
}

/** The one text primitive. Large sizes tighten automatically; [tabular] lines digits up. */
@Composable
fun T(
    text: String,
    modifier: Modifier = Modifier,
    size: Int = 16,
    weight: Int = 400,
    color: Color = palette.ink,
    align: TextAlign? = null,
    maxLines: Int = Int.MAX_VALUE,
    tabular: Boolean = false,
) {
    Text(
        text = text,
        modifier = modifier,
        style = LocalTextStyle.current.merge(kitStyle(size, weight, color, tabular)),
        textAlign = align,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
}

fun kitStyle(size: Int, weight: Int, color: Color, tabular: Boolean = false) = TextStyle(
    color = color,
    fontSize = size.sp,
    fontWeight = FontWeight(weight),
    lineHeight = (if (size >= 28) size * 1.06f else size * 1.35f).sp,
    letterSpacing = (if (size >= 28) size * -0.025f else 0f).sp,
    fontFeatureSettings = if (tabular) "tnum" else null,
)
