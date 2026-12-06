package com.prototype.browser.security

import java.net.IDN

data class HomographAssessment(
    val host: String,
    val isSuspicious: Boolean,
    val reason: String? = null,
)

/**
 * Detects punycode (xn--) and mixed-script Unicode homograph/look-alike domains.
 */
object HomographDetector {

    fun inspect(urlOrHost: String): HomographAssessment {
        val host = extractCleanHost(urlOrHost)
        if (host.isEmpty()) return HomographAssessment("", false)

        val ascii = runCatching { IDN.toASCII(host) }.getOrDefault(host)
        val unicode = runCatching { IDN.toUnicode(ascii) }.getOrDefault(host)

        if (ascii.contains("xn--", ignoreCase = true)) {
            val scripts = unicode
                .filter { it.isLetter() }
                .map { Character.UnicodeScript.of(it.code) }
                .filter { it != Character.UnicodeScript.COMMON && it != Character.UnicodeScript.INHERITED }
                .toSet()

            // Mixed non-Latin scripts with Latin, or any punycode spoofing common ASCII lookalikes
            if (scripts.size > 1 || (scripts.contains(Character.UnicodeScript.CYRILLIC) || scripts.contains(Character.UnicodeScript.GREEK))) {
                return HomographAssessment(
                    host = host,
                    isSuspicious = true,
                    reason = "Look-alike internationalized domain ($unicode / $ascii) may be impersonating another site.",
                )
            }
        }

        // Check raw mixed scripts (e.g. Cyrillic 'а' mixed with Latin in Unicode host)
        val rawScripts = host
            .filter { it.isLetter() }
            .map { Character.UnicodeScript.of(it.code) }
            .filter { it != Character.UnicodeScript.COMMON && it != Character.UnicodeScript.INHERITED }
            .toSet()
        if (rawScripts.size > 1) {
            return HomographAssessment(
                host = host,
                isSuspicious = true,
                reason = "Mixed-script domain detected ($host).",
            )
        }

        return HomographAssessment(host = host, isSuspicious = false)
    }

    private fun extractCleanHost(input: String): String {
        val noScheme = input.substringAfter("://", input)
        val authority = noScheme.substringBefore('/').substringBefore('?').substringBefore('#')
        // Strip userinfo spoofing tricks (https://google.com@evil.example)
        return authority.substringAfterLast('@').substringBefore(':').lowercase().trim()
    }
}
