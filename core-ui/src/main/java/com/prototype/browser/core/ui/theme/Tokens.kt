package com.prototype.browser.core.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class ThemeMode { LIGHT, DARK, SYSTEM }

@Immutable
data class AccentSwatch(
    val name: String,
    val lightColor: Color,
    val darkColor: Color,
)

val AccentSwatches = listOf(
    AccentSwatch("Blue", Color(0xFF1A73E8), Color(0xFF5B9DFF)),
    AccentSwatch("Teal", Color(0xFF0EA5A4), Color(0xFF0EA5A4)),
    AccentSwatch("Indigo", Color(0xFF4F63F0), Color(0xFF4F63F0)),
    AccentSwatch("Green", Color(0xFF1E9E6A), Color(0xFF1E9E6A)),
    AccentSwatch("Orange", Color(0xFFE8710A), Color(0xFFE8710A)),
)

/** Computes WCAG contrast >= 4.5 readable foreground color matching index.html `onc()`. */
fun computeOnAccent(accent: Color): Color {
    val l = accent.luminance()
    val contrastWhite = 1.05f / (l + 0.05f)
    return if (contrastWhite >= 4.5f) Color.White else Color(0xFF08111F)
}

@Immutable
data class PrototypeColors(
    val bg: Color,
    val surface1: Color,
    val surface2: Color,
    val surface3: Color,
    val border: Color,
    val borderStrong: Color,
    val text1: Color,
    val text2: Color,
    val text3: Color,
    val accent: Color,
    val accentHover: Color,
    val accentSoft: Color,
    val onAccent: Color,
    val success: Color,
    val successSoft: Color,
    val danger: Color,
    val dangerSoft: Color,
    val warning: Color,
    val isDark: Boolean,
)

val LightBaseColors = PrototypeColors(
    bg = Color(0xFFF4F6FA),
    surface1 = Color(0xFFFFFFFF),
    surface2 = Color(0xFFEEF1F7),
    surface3 = Color(0xFFE3E8F1),
    border = Color(0x14101828),
    borderStrong = Color(0x24101828),
    text1 = Color(0xFF0F172A),
    text2 = Color(0xFF475467),
    text3 = Color(0xFF7B8794),
    accent = Color(0xFF1A73E8),
    accentHover = Color(0xFF1765CC),
    accentSoft = Color(0x1A1A73E8),
    onAccent = Color(0xFFFFFFFF),
    success = Color(0xFF12B76A),
    successSoft = Color(0x1F12B76A),
    danger = Color(0xFFE5484D),
    dangerSoft = Color(0x1FE5484D),
    warning = Color(0xFFF59E0B),
    isDark = false,
)

val DarkBaseColors = PrototypeColors(
    bg = Color(0xFF0E1116),
    surface1 = Color(0xFF161B22),
    surface2 = Color(0xFF1E252E),
    surface3 = Color(0xFF28313C),
    border = Color(0x12FFFFFF),
    borderStrong = Color(0x21FFFFFF),
    text1 = Color(0xFFE8ECF2),
    text2 = Color(0xFFA3ADBA),
    text3 = Color(0xFF6F7A88),
    accent = Color(0xFF5B9DFF),
    accentHover = Color(0xFF7AB0FF),
    accentSoft = Color(0x245B9DFF),
    onAccent = Color(0xFF08111F),
    success = Color(0xFF3DD68C),
    successSoft = Color(0x1F12B76A),
    danger = Color(0xFFFF6B70),
    dangerSoft = Color(0x1FE5484D),
    warning = Color(0xFFFBBF24),
    isDark = true,
)

object FumuxColors {
    val bg = Color(0xFF0B0F14)
    val surface = Color(0x12FFFFFF)
    val border = Color(0x14FFFFFF)
    val text = Color(0xFFD6DEEB)
    val promptGreen = Color(0xFF7EE787)
    val pathBlue = Color(0xFF79C0FF)
    val error = Color(0xFFFF7B72)
    val warn = Color(0xFFE3B341)
    val dim = Color(0xFF6E7681)
}

object PrototypeRadii {
    val r8: Dp = 8.dp
    val r12: Dp = 12.dp
    val r16: Dp = 16.dp
    val r18: Dp = 18.dp
    val r20: Dp = 20.dp
    val r24: Dp = 24.dp
    val r28: Dp = 28.dp
    val r32: Dp = 32.dp
    val pill: Dp = 999.dp
}

object PrototypeSizes {
    val minTouch: Dp = 44.dp
    val navHeight: Dp = 64.dp
    val navMargin: Dp = 24.dp
    val searchBarHeight: Dp = 56.dp
    val tileIconSize: Dp = 56.dp
    val iconSize: Dp = 24.dp
}

object PrototypeMotion {
    const val fastMs = 120
    const val durationMs = 200
    const val slowMs = 320
    val ease = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)
}

object PrototypeTextSizes {
    val s12 = 12.sp
    val s13 = 13.sp
    val s15 = 15.sp
    val s17 = 17.sp
    val s22 = 22.sp
    val s28 = 28.sp
}
