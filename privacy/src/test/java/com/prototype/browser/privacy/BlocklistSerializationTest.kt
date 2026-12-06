package com.prototype.browser.privacy

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BlocklistSerializationTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun blocklistDocumentDecodesAndRoundTrips() {
        val rawJson = """
            {
              "version": "2026.01",
              "license": "MPL-2.0",
              "extraIgnoredField": true,
              "rules": [
                {"domain": "doubleclick.net", "category": "Advertising", "entity": "Google"},
                {"domain": "analytics-example.test", "category": "Analytics", "entity": "Example"}
              ]
            }
        """.trimIndent()

        val decoded = json.decodeFromString<BlocklistDocument>(rawJson)
        assertEquals("2026.01", decoded.version)
        assertEquals("MPL-2.0", decoded.license)
        assertEquals(2, decoded.rules.size)
        assertEquals("doubleclick.net", decoded.rules[0].domain)
        assertEquals("Advertising", decoded.rules[0].category)
        assertEquals("Example", decoded.rules[1].entity)

        val encoded = Json.encodeToString(decoded)
        val roundTripped = Json.decodeFromString<BlocklistDocument>(encoded)
        assertEquals(decoded, roundTripped)
    }

    @Test
    fun deserializedRulesDriveTrackerBlocklistEngine() {
        val rawJson = """
            {
              "version": "2026.01",
              "license": "MPL-2.0",
              "rules": [
                {"domain": "doubleclick.net", "category": "Advertising", "entity": "Google"},
                {"domain": "analytics-example.test", "category": "Analytics", "entity": "Example"}
              ]
            }
        """.trimIndent()

        val decoded = json.decodeFromString<BlocklistDocument>(rawJson)
        val engine = TrackerBlocklistEngine(context = null, initialRules = decoded.rules)

        assertEquals(2, engine.ruleCount())

        val adVerdict = engine.evaluate(
            requestUrl = "https://pagead.doubleclick.net/pagead/js/adsbygoogle.js",
            documentUrl = "https://news.example.com/",
            blockTrackers = true,
            blockAds = true,
        )
        assertTrue(adVerdict is TrackerVerdict.Block)
        assertTrue((adVerdict as TrackerVerdict.Block).isAd)

        val adAllowedWhenAdsOff = engine.evaluate(
            requestUrl = "https://pagead.doubleclick.net/pagead/js/adsbygoogle.js",
            documentUrl = "https://news.example.com/",
            blockTrackers = true,
            blockAds = false,
        )
        assertEquals(TrackerVerdict.Allow, adAllowedWhenAdsOff)

        val trackerVerdict = engine.evaluate(
            requestUrl = "https://telemetry.analytics-example.test/collect",
            documentUrl = "https://news.example.com/",
            blockTrackers = true,
            blockAds = false,
        )
        assertTrue(trackerVerdict is TrackerVerdict.Block)
        assertFalse((trackerVerdict as TrackerVerdict.Block).isAd)
    }
}
