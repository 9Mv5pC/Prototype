package com.prototype.browser.privacy

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackerBlocklistEngineTest {
    private val engine = TrackerBlocklistEngine(
        context = null,
        initialRules = listOf(
            BlocklistRule("doubleclick.net", "Advertising", "Google Ads"),
            BlocklistRule("google-analytics.com", "Analytics", "Google Analytics"),
        ),
    )

    @Test
    fun blocksThirdPartyTrackerSubdomainsByEtldPlusOne() {
        val verdict = engine.evaluate(
            requestUrl = "https://stats.g.doubleclick.net/pixel.js",
            documentUrl = "https://trailnotes.org/guide",
            blockTrackers = true,
            blockAds = true,
        )
        assertTrue(verdict is TrackerVerdict.Block)
        assertTrue((verdict as TrackerVerdict.Block).isAd)
    }

    @Test
    fun allowsFirstPartyAndAllowlistedSites() {
        val firstParty = engine.evaluate(
            requestUrl = "https://www.google-analytics.com/collect",
            documentUrl = "https://analytics.google-analytics.com/dashboard",
            blockTrackers = true,
            blockAds = true,
        )
        assertEquals(TrackerVerdict.Allow, firstParty)

        engine.allowSite("trailnotes.org")
        val allowlisted = engine.evaluate(
            requestUrl = "https://www.google-analytics.com/ga.js",
            documentUrl = "https://sub.trailnotes.org/page",
            blockTrackers = true,
            blockAds = true,
        )
        assertEquals(TrackerVerdict.Allow, allowlisted)
    }
}
