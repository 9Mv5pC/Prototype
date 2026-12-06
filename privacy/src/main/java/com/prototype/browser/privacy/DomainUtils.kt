package com.prototype.browser.privacy

import java.net.URI

/**
 * Domain, eTLD+1 registrable domain, and tracking-parameter stripping utilities.
 */
object DomainUtils {

    private val MULTI_PART_SUFFIXES = setOf(
        "co.uk", "org.uk", "ac.uk", "gov.uk", "me.uk",
        "com.au", "net.au", "org.au", "edu.au",
        "co.jp", "ne.jp", "or.jp",
        "com.br", "org.br", "net.br",
        "com.bd", "org.bd", "net.bd", "edu.bd",
        "co.in", "net.in", "org.in",
        "co.nz", "co.za", "com.mx", "com.sg", "com.hk", "com.tw",
        "github.io", "pages.dev", "netlify.app",
    )

    private val TRACKING_QUERY_PARAMS = setOf(
        "utm_source", "utm_medium", "utm_campaign", "utm_term", "utm_content", "utm_id",
        "fbclid", "gclid", "dclid", "gbraid", "wbraid", "msclkid", "yclid",
        "mc_cid", "mc_eid", "igshid", "igsh", "_hsenc", "_hsmi", "oly_enc_id", "oly_anon_id",
        "vero_id", "mkt_tok", "ref_src", "si",
    )

    fun extractHost(url: String?): String? {
        if (url.isNullOrBlank()) return null
        return runCatching {
            val host = URI(url).host ?: url.substringAfter("://", url).substringBefore('/').substringBefore(':')
            host.lowercase().trimEnd('.')
        }.getOrNull()?.takeIf { it.isNotBlank() }
    }

    /**
     * Computes registrable domain (eTLD+1) for host matching and omnibar domain emphasis.
     */
    fun registrableDomain(host: String?): String {
        val clean = host?.lowercase()?.trimEnd('.') ?: return ""
        if (clean.isEmpty() || clean == "localhost" || clean.all { it.isDigit() || it == '.' }) {
            return clean
        }
        val labels = clean.split('.').filter { it.isNotEmpty() }
        if (labels.size <= 2) return clean
        val lastTwo = "${labels[labels.size - 2]}.${labels[labels.size - 1]}"
        return if (lastTwo in MULTI_PART_SUFFIXES && labels.size >= 3) {
            "${labels[labels.size - 3]}.$lastTwo"
        } else {
            lastTwo
        }
    }

    /**
     * Strips known cross-site tracking parameters (utm_*, fbclid, gclid, etc.) while preserving
     * functional query parameters.
     */
    fun stripTrackingParameters(rawUrl: String): String {
        val qIdx = rawUrl.indexOf('?')
        if (qIdx < 0) return rawUrl
        val hashIdx = rawUrl.indexOf('#', startIndex = qIdx)
        val base = rawUrl.substring(0, qIdx)
        val query = if (hashIdx >= 0) rawUrl.substring(qIdx + 1, hashIdx) else rawUrl.substring(qIdx + 1)
        val fragment = if (hashIdx >= 0) rawUrl.substring(hashIdx) else ""
        if (query.isEmpty()) return rawUrl

        val kept = query.split('&').filter { pair ->
            val key = pair.substringBefore('=').lowercase()
            key.isNotEmpty() && key !in TRACKING_QUERY_PARAMS && !key.startsWith("utm_")
        }
        return if (kept.isEmpty()) {
            base + fragment
        } else {
            "$base?${kept.joinToString("&")}$fragment"
        }
    }
}
