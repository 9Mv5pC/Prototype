package com.prototype.browser.privacy

import java.util.Collections
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Upgrades HTTP main-frame navigations to HTTPS with safe fallback when a site
 * fails TLS/connection in standard mode (not HTTPS-only mode).
 */
@Singleton
class HttpsUpgrader @Inject constructor() {

    private val failedHosts: MutableSet<String> = Collections.synchronizedSet(HashSet())

    fun upgradeIfEligible(url: String, httpsOnly: Boolean): String? {
        if (!url.startsWith("http://", ignoreCase = true)) return null
        val host = DomainUtils.extractHost(url) ?: return null
        if (host == "localhost" || host == "127.0.0.1" || host.startsWith("192.168.") || host.startsWith("10.")) {
            return null
        }
        if (!httpsOnly && host in failedHosts) {
            return null
        }
        return "https://" + url.substring(7)
    }

    fun markHttpsFailed(url: String) {
        DomainUtils.extractHost(url)?.let { failedHosts.add(it) }
    }

    fun clearFailedCache() {
        failedHosts.clear()
    }
}
