package com.prototype.browser.settings

import com.prototype.browser.data.prefs.AppSettings
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsSearchTest {
    @Test
    fun searchCatalogCoversSynonymsAndSubtitles() {
        val entries = SettingsViewModel.searchCatalog(AppSettings())
        assertTrue(entries.any { it.synonyms.contains("biometric") && it.title == "App Lock" })
        assertTrue(entries.any { it.synonyms.contains("shell") && it.category == SettingsCategory.ADVANCED })
        assertTrue(entries.any { it.synonyms.contains("bn") && it.category == SettingsCategory.LANGUAGES })
    }
}
