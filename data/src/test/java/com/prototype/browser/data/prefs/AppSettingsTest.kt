package com.prototype.browser.data.prefs

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppSettingsTest {
    @Test
    fun defaultSettingsMatchPrototypeSpec() {
        val defaults = AppSettings()
        assertEquals("SYSTEM", defaults.themeMode)
        assertEquals(0, defaults.accentIndex)
        assertFalse(defaults.addressBarBottom)
        assertTrue(defaults.blockTrackers)
        assertTrue(defaults.blockAds)
        assertFalse(defaults.httpsOnly)
        assertFalse(defaults.zipByDefault)
        assertFalse(defaults.siteExtractorsEnabled)
    }
}
