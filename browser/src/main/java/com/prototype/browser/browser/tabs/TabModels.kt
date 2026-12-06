package com.prototype.browser.browser.tabs

import android.graphics.Bitmap
import android.os.Bundle
import com.prototype.browser.data.db.TabEntity
import java.util.UUID

enum class TabSecurityState {
    NEUTRAL,
    SECURE,
    NOT_SECURE,
    WARNING,
}

data class BrowserErrorInfo(
    val errorCode: Int,
    val title: String,
    val description: String,
    val failingUrl: String,
    val isSslError: Boolean = false,
)

data class SslDetails(
    val host: String,
    val isSecure: Boolean,
    val issuer: String = "",
    val subject: String = "",
    val validFrom: String = "",
    val validUntil: String = "",
    val errorSummary: String? = null,
)

data class BrowserTabState(
    val tabId: String,
    val title: String = "New tab",
    val url: String = "prototype://home",
    val isIncognito: Boolean = false,
    val position: Int = 0,
    val parentTabId: String? = null,
    val lastAccessedAt: Long = System.currentTimeMillis(),
    val isLoading: Boolean = false,
    val progress: Int = 0,
    val hasCommittedFirstPaint: Boolean = false,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val desktopMode: Boolean = false,
    val securityState: TabSecurityState = TabSecurityState.NEUTRAL,
    val sslDetails: SslDetails? = null,
    val errorInfo: BrowserErrorInfo? = null,
    val snapshot: Bitmap? = null,
    val scrollY: Int = 0,
    val trackersBlockedOnPage: Int = 0,
    val savedWebViewState: ByteArray? = null,
) {
    val isHome: Boolean get() = url.isBlank() || url == "prototype://home" || url == "about:blank"

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is BrowserTabState) return false
        return tabId == other.tabId &&
            title == other.title &&
            url == other.url &&
            isIncognito == other.isIncognito &&
            position == other.position &&
            parentTabId == other.parentTabId &&
            lastAccessedAt == other.lastAccessedAt &&
            isLoading == other.isLoading &&
            progress == other.progress &&
            hasCommittedFirstPaint == other.hasCommittedFirstPaint &&
            canGoBack == other.canGoBack &&
            canGoForward == other.canGoForward &&
            desktopMode == other.desktopMode &&
            securityState == other.securityState &&
            sslDetails == other.sslDetails &&
            errorInfo == other.errorInfo &&
            snapshot == other.snapshot &&
            scrollY == other.scrollY &&
            trackersBlockedOnPage == other.trackersBlockedOnPage &&
            savedWebViewState.contentEquals(other.savedWebViewState)
    }

    override fun hashCode(): Int {
        var result = tabId.hashCode()
        result = 31 * result + title.hashCode()
        result = 31 * result + url.hashCode()
        result = 31 * result + isIncognito.hashCode()
        result = 31 * result + position
        result = 31 * result + (parentTabId?.hashCode() ?: 0)
        result = 31 * result + lastAccessedAt.hashCode()
        result = 31 * result + isLoading.hashCode()
        result = 31 * result + progress
        result = 31 * result + hasCommittedFirstPaint.hashCode()
        result = 31 * result + canGoBack.hashCode()
        result = 31 * result + canGoForward.hashCode()
        result = 31 * result + desktopMode.hashCode()
        result = 31 * result + securityState.hashCode()
        result = 31 * result + (sslDetails?.hashCode() ?: 0)
        result = 31 * result + (errorInfo?.hashCode() ?: 0)
        result = 31 * result + (snapshot?.hashCode() ?: 0)
        result = 31 * result + scrollY
        result = 31 * result + trackersBlockedOnPage
        result = 31 * result + (savedWebViewState?.contentHashCode() ?: 0)
        return result
    }
}

fun TabEntity.toBrowserTabState(): BrowserTabState = BrowserTabState(
    tabId = tabId,
    title = title,
    url = url,
    isIncognito = false,
    position = position,
    parentTabId = parentTabId,
    lastAccessedAt = lastAccessedAt,
    desktopMode = desktopMode,
    scrollY = scrollY,
    savedWebViewState = webViewState,
)

fun BrowserTabState.toEntity(isSelected: Boolean): TabEntity = TabEntity(
    tabId = tabId,
    title = title,
    url = url,
    position = position,
    parentTabId = parentTabId,
    lastAccessedAt = lastAccessedAt,
    webViewState = savedWebViewState,
    scrollY = scrollY,
    desktopMode = desktopMode,
    isSelected = isSelected,
)

fun newTabId(): String = UUID.randomUUID().toString()
