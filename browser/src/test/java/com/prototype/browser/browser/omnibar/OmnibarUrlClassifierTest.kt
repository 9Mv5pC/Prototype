package com.prototype.browser.browser.omnibar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OmnibarUrlClassifierTest {

    @Test
    fun classifiesSchemesAsNavigation() {
        val res = OmnibarUrlClassifier.resolve("https://example.org/path?a=1")
        assertEquals(OmnibarResolution.Navigate("https://example.org/path?a=1"), res)

        val http = OmnibarUrlClassifier.resolve("http://example.org", httpsOnly = false)
        assertEquals(OmnibarResolution.Navigate("http://example.org"), http)

        val upgraded = OmnibarUrlClassifier.resolve("http://example.org", httpsOnly = true)
        assertEquals(OmnibarResolution.Navigate("https://example.org"), upgraded)
    }

    @Test
    fun classifiesLocalhostAndIpLiteralsAsNavigation() {
        assertEquals(
            OmnibarResolution.Navigate("http://localhost:8080/api"),
            OmnibarUrlClassifier.resolve("localhost:8080/api"),
        )
        assertEquals(
            OmnibarResolution.Navigate("http://192.168.1.1"),
            OmnibarUrlClassifier.resolve("192.168.1.1"),
        )
        assertEquals(
            OmnibarResolution.Navigate("http://[::1]:3000"),
            OmnibarUrlClassifier.resolve("[::1]:3000"),
        )
    }

    @Test
    fun classifiesKnownTldDomainsWithoutSchemeAsHttpsNavigation() {
        assertEquals(
            OmnibarResolution.Navigate("https://wikipedia.org/wiki/Kotlin"),
            OmnibarUrlClassifier.resolve("wikipedia.org/wiki/Kotlin"),
        )
        assertEquals(
            OmnibarResolution.Navigate("https://typeforge.dev"),
            OmnibarUrlClassifier.resolve("typeforge.dev"),
        )
    }

    @Test
    fun classifiesWordsAndSpacesAsSearchWithConfiguredEngine() {
        val res = OmnibarUrlClassifier.resolve("weather in Dhaka this week", searchEngineId = "startpage")
        assertTrue(res is OmnibarResolution.Search)
        val search = res as OmnibarResolution.Search
        assertEquals("weather in Dhaka this week", search.query)
        assertEquals("https://www.startpage.com/do/search?q=weather+in+Dhaka+this+week", search.searchUrl)
    }

    @Test
    fun rejectsUnknownSingleWordOrBogusTldAsSearch() {
        val singleWord = OmnibarUrlClassifier.resolve("kotlin")
        assertTrue(singleWord is OmnibarResolution.Search)

        val bogusTld = OmnibarUrlClassifier.resolve("bbc.comcomcomcom")
        assertTrue(bogusTld is OmnibarResolution.Search)
    }
}
