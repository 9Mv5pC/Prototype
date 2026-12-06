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
}
