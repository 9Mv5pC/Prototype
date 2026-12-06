package com.prototype.browser.security

import com.prototype.browser.data.prefs.AppSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SecurityTests {

    @Test
    fun homographDetectorFlagsPunycodeCyrillicAndUserinfoSpoofing() {
        val clean = HomographDetector.inspect("https://wikipedia.org/wiki/Security")
        assertFalse(clean.isSuspicious)

        // Cyrillic 'а' (U+0430) in "exаmple.com"
        val mixedScript = HomographDetector.inspect("https://ex\u0430mple.com")
        assertTrue(mixedScript.isSuspicious)

        val punycode = HomographDetector.inspect("https://xn--e1awd.com")
        assertTrue(punycode.isSuspicious)

        val userinfo = HomographDetector.inspect("https://google.com@ex\u0430mple.com")
        assertEquals("ex\u0430mple.com", userinfo.host)
        assertTrue(userinfo.isSuspicious)
    }

    @Test
    fun downloadRiskClassifierDetectsDoubleExtensionsAndSanitizesTraversal() {
        val doubleExt = DownloadRiskClassifier.assess("../../invoice.pdf.apk", "https://example.org/invoice.pdf.apk")
        assertEquals(DownloadRiskLevel.HIGH_RISK_EXECUTABLE, doubleExt.level)
        assertFalse(doubleExt.sanitizedFileName.contains(".."))
        assertFalse(doubleExt.sanitizedFileName.contains("/"))

        val httpSource = DownloadRiskClassifier.assess("guide.pdf", "http://example.org/guide.pdf")
        assertEquals(DownloadRiskLevel.CAUTION_INSECURE_HTTP, httpSource.level)

        val safe = DownloadRiskClassifier.assess("photo.jpg", "https://example.org/photo.jpg")
        assertEquals(DownloadRiskLevel.SAFE, safe.level)
    }

    @Test
    fun securityScoreReflectsRealEnabledSettings() {
        val defaultScore = SecurityCenterViewModel.evaluateChecks(
            settings = AppSettings(),
            hasVaultCredentials = false,
            dnsStatus = PrivateDnsStatus(false, null, "Off"),
        ).first
        assertEquals(50, defaultScore)

        val hardenedScore = SecurityCenterViewModel.evaluateChecks(
            settings = AppSettings(appLockEnabled = true, httpsOnly = true),
            hasVaultCredentials = true,
            dnsStatus = PrivateDnsStatus(true, "dns.quad9.net", "Strict: dns.quad9.net"),
        ).first
        assertEquals(100, hardenedScore)
    }

    @Test
    fun passwordGeneratorProducesStrongRandomPasswords() {
        val p1 = PasswordGenerator.generate(24)
        val p2 = PasswordGenerator.generate(24)
        assertEquals(24, p1.length)
        assertFalse(p1 == p2)
    }
}
