package com.prototype.browser.security

enum class DownloadRiskLevel {
    SAFE,
    CAUTION_INSECURE_HTTP,
    HIGH_RISK_EXECUTABLE,
}

data class DownloadRiskAssessment(
    val sanitizedFileName: String,
    val level: DownloadRiskLevel,
    val reason: String?,
)

object DownloadRiskClassifier {
    private val RISKY_EXTENSIONS = setOf(
        "apk", "apks", "xapk", "exe", "msi", "bat", "cmd", "sh", "ps1", "vbs", "js", "jar", "scr", "com", "deb", "rpm",
    )

    fun sanitizeFileName(rawName: String): String {
        val base = rawName
            .substringAfterLast('/')
            .substringAfterLast('\\')
            .replace(Regex("[\\x00-\\x1F\\x7F<>:\"|?*]"), "_")
            .replace("..", "_")
            .trim()
            .trim('.')
        return base.ifBlank { "download_${System.currentTimeMillis()}" }.take(120)
    }

    fun assess(rawFileName: String, sourceUrl: String): DownloadRiskAssessment {
        val sanitized = sanitizeFileName(rawFileName)
        val parts = sanitized.split('.').filter { it.isNotEmpty() }
        val ext = parts.lastOrNull()?.lowercase().orEmpty()
        val hasDoubleExtensionRisk = parts.size >= 3 && ext in RISKY_EXTENSIONS

        if (ext in RISKY_EXTENSIONS) {
            val detail = if (hasDoubleExtensionRisk) {
                "Suspicious double extension (.$ext) can run code or install apps."
            } else {
                "Executable or installer file (.$ext) could harm your device."
            }
            return DownloadRiskAssessment(sanitized, DownloadRiskLevel.HIGH_RISK_EXECUTABLE, detail)
        }

        if (sourceUrl.startsWith("http://", ignoreCase = true)) {
            return DownloadRiskAssessment(
                sanitized,
                DownloadRiskLevel.CAUTION_INSECURE_HTTP,
                "Download originates from an unencrypted HTTP page and may be tampered with.",
            )
        }

        return DownloadRiskAssessment(sanitized, DownloadRiskLevel.SAFE, null)
    }
}
