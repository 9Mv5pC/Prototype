package com.prototype.browser.browser.omnibar

import java.net.URLEncoder
import java.nio.charset.StandardCharsets

data class SearchEngine(
    val id: String,
    val name: String,
    val searchUrlTemplate: String,
    val homeUrl: String,
)

object SearchEngines {
    val all: List<SearchEngine> = listOf(
        SearchEngine(
            id = "duckduckgo",
            name = "DuckDuckGo",
            searchUrlTemplate = "https://duckduckgo.com/?q={query}",
            homeUrl = "https://duckduckgo.com",
        ),
        SearchEngine(
            id = "startpage",
            name = "Startpage",
            searchUrlTemplate = "https://www.startpage.com/do/search?q={query}",
            homeUrl = "https://www.startpage.com",
        ),
        SearchEngine(
            id = "brave",
            name = "Brave Search",
            searchUrlTemplate = "https://search.brave.com/search?q={query}",
            homeUrl = "https://search.brave.com",
        ),
        SearchEngine(
            id = "qwant",
            name = "Qwant",
            searchUrlTemplate = "https://www.qwant.com/?q={query}",
            homeUrl = "https://www.qwant.com",
        ),
        SearchEngine(
            id = "wikipedia",
            name = "Wikipedia",
            searchUrlTemplate = "https://en.wikipedia.org/wiki/Special:Search?search={query}",
            homeUrl = "https://en.wikipedia.org",
        ),
    )

    fun byId(id: String): SearchEngine = all.firstOrNull { it.id == id } ?: all.first()
}

sealed interface OmnibarResolution {
    data class Navigate(val url: String) : OmnibarResolution
    data class Search(val query: String, val searchUrl: String) : OmnibarResolution
}

/**
 * Classifies omnibar input into direct URL navigation vs web search.
 * Handles explicit schemes, localhost, IPv4/IPv6 addresses, ports, known TLDs,
 * and rejects inputs containing whitespace.
 */
object OmnibarUrlClassifier {

    private val SCHEME_REGEX = Regex("^[a-zA-Z][a-zA-Z0-9+.-]*://.*")
    private val IPV4_REGEX = Regex("^((25[0-5]|2[0-4]\\d|[01]?\\d\\d?)\\.){3}(25[0-5]|2[0-4]\\d|[01]?\\d\\d?)(:\\d{1,5})?(/.*)?$")
    private val IPV6_BRACKET_REGEX = Regex("^\\[[0-9a-fA-F:]+\\](:\\d{1,5})?(/.*)?$")
    private val LOCALHOST_REGEX = Regex("^localhost(:\\d{1,5})?([/?#].*)?$", RegexOption.IGNORE_CASE)
    private val DOMAIN_REGEX = Regex("^([a-zA-Z0-9-]+\\.)+([a-zA-Z]{2,24}|xn--[a-zA-Z0-9]+)(:\\d{1,5})?([/?#].*)?$")

    private val COMMON_TLDS = setOf(
        "com", "org", "net", "io", "dev", "app", "co", "edu", "gov", "info", "me", "ai",
        "uk", "de", "fr", "jp", "ca", "au", "in", "bd", "nl", "se", "ch", "es", "it",
        "br", "ru", "cn", "kr", "sg", "nz", "xyz", "tech", "online", "site", "store",
        "blog", "news", "wiki", "tv", "cc", "gg", "sh", "to", "ly", "fm", "so", "page",
        "cloud", "design", "tools", "security", "privacy", "local", "onion",
    )

    fun resolve(
        rawInput: String,
        searchEngineId: String = "duckduckgo",
        httpsOnly: Boolean = false,
    ): OmnibarResolution {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) {
            return OmnibarResolution.Navigate("prototype://home")
        }

        if (trimmed.equals("about:blank", ignoreCase = true) || trimmed.startsWith("prototype://", ignoreCase = true)) {
            return OmnibarResolution.Navigate(trimmed.lowercase())
        }

        val hasWhitespace = trimmed.any { it.isWhitespace() }
        if (hasWhitespace) {
            return buildSearch(trimmed, searchEngineId)
        }

        if (SCHEME_REGEX.matches(trimmed)) {
            val normalized = if (httpsOnly && trimmed.startsWith("http://", ignoreCase = true)) {
                "https://" + trimmed.substring(7)
            } else {
                trimmed
            }
            return OmnibarResolution.Navigate(normalized)
        }

        if (LOCALHOST_REGEX.matches(trimmed) || IPV4_REGEX.matches(trimmed) || IPV6_BRACKET_REGEX.matches(trimmed)) {
            val scheme = if (httpsOnly) "https://" else "http://"
            return OmnibarResolution.Navigate("$scheme$trimmed")
        }

        val domainMatch = DOMAIN_REGEX.matchEntire(trimmed)
        if (domainMatch != null) {
            val tld = domainMatch.groupValues[2].lowercase()
            val hasExplicitPathOrPort = trimmed.contains('/') || trimmed.contains(':')
            if (tld in COMMON_TLDS || tld.startsWith("xn--") || hasExplicitPathOrPort) {
                return OmnibarResolution.Navigate("https://$trimmed")
            }
        }

        return buildSearch(trimmed, searchEngineId)
    }

    private fun buildSearch(query: String, searchEngineId: String): OmnibarResolution.Search {
        val engine = SearchEngines.byId(searchEngineId)
        val encoded = URLEncoder.encode(query, StandardCharsets.UTF_8.name())
        val searchUrl = engine.searchUrlTemplate.replace("{query}", encoded)
        return OmnibarResolution.Search(query = query, searchUrl = searchUrl)
    }

    fun extractDisplayHost(url: String): String {
        if (url.startsWith("prototype://")) return "Home"
        if (url == "about:blank") return "New tab"
        return runCatching {
            val withoutScheme = url.substringAfter("://", url)
            withoutScheme.substringBefore('/').substringBefore('?').substringBefore('#')
                .removePrefix("www.")
                .ifBlank { url }
        }.getOrDefault(url)
    }
}
