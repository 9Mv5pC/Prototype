package com.prototype.browser.privacy

import org.junit.Assert.assertEquals
import org.junit.Test

class DomainUtilsTest {
    @Test
    fun registrableDomainHandlesMultiPartSuffixes() {
        assertEquals("example.co.uk", DomainUtils.registrableDomain("sub.ads.example.co.uk"))
        assertEquals("google-analytics.com", DomainUtils.registrableDomain("ssl.google-analytics.com"))
        assertEquals("example.com.bd", DomainUtils.registrableDomain("news.example.com.bd"))
        assertEquals("localhost", DomainUtils.registrableDomain("localhost"))
    }

    @Test
    fun stripsTrackingParametersAndPreservesFunctionalOnes() {
        val input = "https://example.org/article?id=42&utm_source=x&fbclid=abc123&gclid=xyz#top"
        assertEquals("https://example.org/article?id=42#top", DomainUtils.stripTrackingParameters(input))

        val onlyTrackers = "https://example.org/page?utm_medium=email&igshid=123"
        assertEquals("https://example.org/page", DomainUtils.stripTrackingParameters(onlyTrackers))
    }
}
