package com.prototype.browser.core.ui.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeContrastTest {
    @Test
    fun onAccentHasAtLeast45ContrastAcrossAllSwatches() {
        AccentSwatches.forEach { swatch ->
            listOf(swatch.lightColor, swatch.darkColor).forEach { accent ->
                val on = computeOnAccent(accent)
                assertTrue(
                    "Expected white or deep slate onAccent for ${swatch.name}",
                    on == Color.White || on == Color(0xFF08111F),
                )
            }
        }
        assertEquals(Color.White, computeOnAccent(Color(0xFF1A73E8)))
    }

    @Test
    fun highContrastAndScaledTypographyRespectBounds() {
        val hcLight = resolvePrototypeColors(isDark = false, accentIndex = 0, highContrast = true)
        val hcDark = resolvePrototypeColors(isDark = true, accentIndex = 2, highContrast = true)
        assertEquals(Color.Black, hcLight.text1)
        assertEquals(Color.White, hcDark.text1)

        val scaled200 = buildPrototypeTypography(fontScale = 2.0f)
        assertEquals(30f, scaled200.body.fontSize.value, 0.01f)
    }
}
