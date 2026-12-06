package com.prototype.browser.core.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

@Immutable
data class PrototypeTypography(
    val display: TextStyle,
    val h1: TextStyle,
    val h2: TextStyle,
    val body: TextStyle,
    val bodyMedium: TextStyle,
    val subtitle: TextStyle,
    val caption: TextStyle,
    val mono: TextStyle,
)

fun buildPrototypeTypography(fontScale: Float = 1f): PrototypeTypography {
    val s = fontScale.coerceIn(0.85f, 2.0f)
    return PrototypeTypography(
        display = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Bold,
            fontSize = (28f * s).sp,
            letterSpacing = (-0.02).sp,
        ),
        h1 = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Bold,
            fontSize = (22f * s).sp,
            letterSpacing = (-0.02).sp,
        ),
        h2 = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.SemiBold,
            fontSize = (17f * s).sp,
            letterSpacing = (-0.02).sp,
        ),
        body = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Normal,
            fontSize = (15f * s).sp,
            lineHeight = (21f * s).sp,
            letterSpacing = (-0.01).sp,
        ),
        bodyMedium = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Medium,
            fontSize = (15f * s).sp,
            lineHeight = (21f * s).sp,
            letterSpacing = (-0.01).sp,
        ),
        subtitle = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Normal,
            fontSize = (13f * s).sp,
            lineHeight = (18f * s).sp,
        ),
        caption = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.SemiBold,
            fontSize = (12f * s).sp,
            letterSpacing = 0.4.sp,
        ),
        mono = TextStyle(
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Normal,
            fontSize = 13.sp,
            lineHeight = 19.5.sp,
        ),
    )
}

val LocalPrototypeColors = staticCompositionLocalOf { LightBaseColors }
val LocalPrototypeTypography = staticCompositionLocalOf { buildPrototypeTypography() }

object PrototypeTheme {
    val colors: PrototypeColors
        @Composable get() = LocalPrototypeColors.current

    val typography: PrototypeTypography
        @Composable get() = LocalPrototypeTypography.current
}

fun resolvePrototypeColors(
    isDark: Boolean,
    accentIndex: Int,
    highContrast: Boolean = false,
): PrototypeColors {
    val base = if (isDark) DarkBaseColors else LightBaseColors
    val swatch = AccentSwatches.getOrElse(accentIndex) { AccentSwatches.first() }
    val accent = if (isDark) swatch.darkColor else swatch.lightColor
    val accentHover = if (accentIndex == 0) {
        base.accentHover
    } else {
        lerp(accent, Color.Black, 0.15f)
    }
    val accentSoft = if (accentIndex == 0) {
        base.accentSoft
    } else {
        accent.copy(alpha = 0.14f)
    }
    val onAccent = if (accentIndex == 0) base.onAccent else computeOnAccent(accent)

    val resolved = base.copy(
        accent = accent,
        accentHover = accentHover,
        accentSoft = accentSoft,
        onAccent = onAccent,
    )
    if (!highContrast) return resolved
    return resolved.copy(
        border = if (isDark) Color(0x47FFFFFF) else Color(0x40101828),
        borderStrong = if (isDark) Color(0x66FFFFFF) else Color(0x66101828),
        text1 = if (isDark) Color.White else Color.Black,
        text2 = if (isDark) Color(0xFFD5DCE6) else Color(0xFF1E293B),
        text3 = if (isDark) Color(0xFFABB5C4) else Color(0xFF334155),
    )
}

@Composable
fun PrototypeTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    accentIndex: Int = 0,
    fontScale: Float = 1f,
    highContrast: Boolean = false,
    animateTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val isDark = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val target = resolvePrototypeColors(
        isDark = isDark,
        accentIndex = accentIndex,
        highContrast = highContrast,
    )
    val colors = if (animateTheme) {
        val spec = tween<Color>(durationMillis = PrototypeMotion.durationMs, easing = PrototypeMotion.ease)
        target.copy(
            bg = animateColorAsState(target.bg, spec, label = "bg").value,
            surface1 = animateColorAsState(target.surface1, spec, label = "s1").value,
            surface2 = animateColorAsState(target.surface2, spec, label = "s2").value,
            surface3 = animateColorAsState(target.surface3, spec, label = "s3").value,
            text1 = animateColorAsState(target.text1, spec, label = "t1").value,
            text2 = animateColorAsState(target.text2, spec, label = "t2").value,
            text3 = animateColorAsState(target.text3, spec, label = "t3").value,
            accent = animateColorAsState(target.accent, spec, label = "ac").value,
            accentHover = animateColorAsState(target.accentHover, spec, label = "ach").value,
            accentSoft = animateColorAsState(target.accentSoft, spec, label = "acs").value,
            onAccent = animateColorAsState(target.onAccent, spec, label = "on").value,
        )
    } else {
        target
    }

    val typography = buildPrototypeTypography(fontScale)
    val m3Colors = if (isDark) {
        darkColorScheme(
            primary = colors.accent,
            onPrimary = colors.onAccent,
            background = colors.bg,
            onBackground = colors.text1,
            surface = colors.surface1,
            onSurface = colors.text1,
            surfaceVariant = colors.surface2,
            onSurfaceVariant = colors.text2,
            error = colors.danger,
        )
    } else {
        lightColorScheme(
            primary = colors.accent,
            onPrimary = colors.onAccent,
            background = colors.bg,
            onBackground = colors.text1,
            surface = colors.surface1,
            onSurface = colors.text1,
            surfaceVariant = colors.surface2,
            onSurfaceVariant = colors.text2,
            error = colors.danger,
        )
    }

    CompositionLocalProvider(
        LocalPrototypeColors provides colors,
        LocalPrototypeTypography provides typography,
    ) {
        MaterialTheme(
            colorScheme = m3Colors,
            typography = Typography(
                bodyLarge = typography.body,
                bodyMedium = typography.subtitle,
                titleLarge = typography.h1,
                titleMedium = typography.h2,
                labelSmall = typography.caption,
            ),
            content = content,
        )
    }
}
