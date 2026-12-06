package com.prototype.browser.privacy

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HttpsUpgraderTest {
    @Test
    fun upgradesHttpAndFallsBackAfterFailureUnlessHttpsOnly() {
        val upgrader = HttpsUpgrader()
        assertEquals("https://example.org/news", upgrader.upgradeIfEligible("http://example.org/news", httpsOnly = false))
        assertNull(upgrader.upgradeIfEligible("http://localhost:8080", httpsOnly = false))

        upgrader.markHttpsFailed("https://example.org/news")
        assertNull(upgrader.upgradeIfEligible("http://example.org/news", httpsOnly = false))
        assertEquals("https://example.org/news", upgrader.upgradeIfEligible("http://example.org/news", httpsOnly = true))
    }
}
