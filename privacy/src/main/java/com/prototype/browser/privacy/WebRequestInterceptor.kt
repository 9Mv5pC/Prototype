package com.prototype.browser.privacy

import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse

interface WebRequestInterceptor {
    fun shouldIntercept(
        request: WebResourceRequest,
        documentUrl: String?,
        tabId: String,
    ): WebResourceResponse?

    fun upgradeUrlIfNeeded(url: String, httpsOnly: Boolean): String? = null
    fun onHttpsUpgradeFailed(url: String) {}
    fun onSafeBrowsingThreat(url: String, threatType: Int) {}
}
