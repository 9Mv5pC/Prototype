package com.prototype.browser.browser.webview

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.net.http.SslError
import android.os.Build
import android.os.Message
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.GeolocationPermissions
import android.webkit.HttpAuthHandler
import android.webkit.JsPromptResult
import android.webkit.JsResult
import android.webkit.PermissionRequest
import android.webkit.SafeBrowsingResponse
import android.webkit.SslErrorHandler
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.prototype.browser.browser.tabs.BrowserErrorInfo
import com.prototype.browser.browser.tabs.BrowserTabState
import com.prototype.browser.browser.tabs.SslDetails
import com.prototype.browser.browser.tabs.TabRepository
import com.prototype.browser.browser.tabs.TabSecurityState
import com.prototype.browser.data.prefs.AppSettings
import com.prototype.browser.privacy.WebRequestInterceptor
import java.text.DateFormat

@SuppressLint("SetJavaScriptEnabled")
fun createOrReuseBrowserWebView(
    context: Context,
    tab: BrowserTabState,
    tabRepository: TabRepository,
    settings: AppSettings,
    interceptor: WebRequestInterceptor?,
    onUrlCommitted: (tabId: String, url: String, title: String, isIncognito: Boolean) -> Unit,
    onProgressChanged: (tabId: String, progress: Int) -> Unit,
    onTitleReceived: (tabId: String, title: String) -> Unit,
    onFirstPaint: (tabId: String) -> Unit,
    onPageFinished: (tabId: String, url: String, title: String, canBack: Boolean, canFwd: Boolean, ssl: SslDetails?, snapshot: Bitmap?) -> Unit,
    onError: (tabId: String, error: BrowserErrorInfo) -> Unit,
    onOpenNewTab: (url: String, parentTabId: String, incognito: Boolean) -> Unit,
    onExternalScheme: (url: String) -> Unit,
    onScrollChanged: (deltaY: Int, scrollY: Int) -> Unit,
    onDownloadRequested: (url: String, contentDisposition: String?, mimeType: String?) -> Unit,
    onLinkLongPress: (url: String, isImage: Boolean) -> Unit,
    onShowFileChooser: (callback: ValueCallback<Array<Uri>>, params: WebChromeClient.FileChooserParams?) -> Boolean,
    onWebDialogRequest: (WebDialogRequest) -> Unit,
    onPermissionRequest: (origin: String, permissionType: String, onDecision: (Boolean) -> Unit) -> Unit,
    onSafeBrowsingWarning: (url: String, reason: String) -> Unit,
    onEnterFullscreen: (view: View, callback: WebChromeClient.CustomViewCallback) -> Unit,
    onExitFullscreen: () -> Unit,
): WebView {
    val existing = tabRepository.getCachedWebView(tab.tabId)
    val webView = existing ?: WebView(context).apply {
        layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
        )
        tabRepository.registerWebView(tab.tabId, this)
    }

    configureSecureWebSettings(webView, tab, settings)

    webView.setOnScrollChangeListener { _, _, scrollY, _, oldScrollY ->
        onScrollChanged(scrollY - oldScrollY, scrollY)
    }

    webView.setDownloadListener { url, _, contentDisposition, mimeType, _ ->
        onDownloadRequested(url, contentDisposition, mimeType)
    }

    webView.setOnLongClickListener {
        val hit = webView.hitTestResult
        val extra = hit.extra
        when (hit.type) {
            WebView.HitTestResult.SRC_ANCHOR_TYPE,
            WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE,
            -> {
                if (!extra.isNullOrBlank()) {
                    onLinkLongPress(extra, hit.type == WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE)
                    true
                } else {
                    false
                }
            }
            WebView.HitTestResult.IMAGE_TYPE -> {
                if (!extra.isNullOrBlank()) {
                    onLinkLongPress(extra, true)
                    true
                } else {
                    false
                }
            }
            else -> false
        }
    }

    webView.webViewClient = object : WebViewClient() {
        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
            val uri = request.url ?: return false
            val scheme = uri.scheme?.lowercase().orEmpty()
            if (scheme !in setOf("http", "https", "about", "data", "blob")) {
                onExternalScheme(uri.toString())
                return true
            }
            if (request.isForMainFrame) {
                val upgraded = interceptor?.upgradeUrlIfNeeded(uri.toString(), settings.httpsOnly)
                if (upgraded != null && upgraded != uri.toString()) {
                    view.loadUrl(upgraded)
                    return true
                }
            }
            return false
        }

        override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
            return interceptor?.shouldIntercept(request, tab.url, tab.tabId)
        }

        override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
            val committed = url ?: return
            view.evaluateJavascript(
                "try{Object.defineProperty(navigator,'globalPrivacyControl',{value:true,configurable:true});}catch(e){}",
                null,
            )
            val secState = when {
                committed.startsWith("https://", ignoreCase = true) -> TabSecurityState.SECURE
                committed.startsWith("http://", ignoreCase = true) -> TabSecurityState.NOT_SECURE
                else -> TabSecurityState.NEUTRAL
            }
            tabRepository.updateTab(tab.tabId) {
                it.copy(
                    url = committed,
                    isLoading = true,
                    progress = 5,
                    hasCommittedFirstPaint = false,
                    errorInfo = null,
                    securityState = secState,
                    canGoBack = view.canGoBack(),
                    canGoForward = view.canGoForward(),
                )
            }
            onUrlCommitted(tab.tabId, committed, view.title ?: committed, tab.isIncognito)
        }

        override fun onPageCommitVisible(view: WebView, url: String?) {
            onFirstPaint(tab.tabId)
        }

        override fun onPageFinished(view: WebView, url: String?) {
            val finalUrl = url ?: tab.url
            val title = view.title?.takeIf { it.isNotBlank() } ?: finalUrl
            val cert = view.certificate
            val host = runCatching { Uri.parse(finalUrl).host.orEmpty() }.getOrDefault("")
            val df = DateFormat.getDateInstance(DateFormat.MEDIUM)
            val sslDetails = when {
                finalUrl.startsWith("https://", ignoreCase = true) -> SslDetails(
                    host = host,
                    isSecure = true,
                    issuer = cert?.issuedBy?.dName ?: "Verified TLS Authority",
                    subject = cert?.issuedTo?.dName ?: host,
                    validFrom = cert?.validNotBeforeDate?.let { df.format(it) }.orEmpty(),
                    validUntil = cert?.validNotAfterDate?.let { df.format(it) }.orEmpty(),
                )
                finalUrl.startsWith("http://", ignoreCase = true) -> SslDetails(
                    host = host,
                    isSecure = false,
                    errorSummary = "Unencrypted HTTP connection",
                )
                else -> null
            }
            val snap = if (!tab.isIncognito) captureBitmapSnapshot(view) else null
            onPageFinished(
                tab.tabId,
                finalUrl,
                title,
                view.canGoBack(),
                view.canGoForward(),
                sslDetails,
                snap,
            )
        }

        override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
            if (!request.isForMainFrame) return
            val failing = request.url?.toString() ?: tab.url
            if (failing.startsWith("https://", ignoreCase = true) && !settings.httpsOnly) {
                interceptor?.onHttpsUpgradeFailed(failing)
            }
            val desc = error.description?.toString()?.takeIf { it.isNotBlank() } ?: "Unable to reach site"
            val title = when (error.errorCode) {
                ERROR_HOST_LOOKUP -> "Site can't be reached"
                ERROR_CONNECT, ERROR_TIMEOUT -> "Connection interrupted"
                else -> "Page failed to load"
            }
            onError(
                tab.tabId,
                BrowserErrorInfo(
                    errorCode = error.errorCode,
                    title = title,
                    description = "$desc (${error.errorCode})",
                    failingUrl = failing,
                    isSslError = false,
                ),
            )
        }

        override fun onReceivedSslError(view: WebView, handler: SslErrorHandler, error: SslError) {
            // Never silently bypass SSL errors
            handler.cancel()
            val url = error.url ?: tab.url
            onError(
                tab.tabId,
                BrowserErrorInfo(
                    errorCode = error.primaryError,
                    title = "Your connection is not private",
                    description = "Certificate validation failed (SSL error ${error.primaryError}).",
                    failingUrl = url,
                    isSslError = true,
                ),
            )
        }

        override fun onReceivedHttpAuthRequest(
            view: WebView,
            handler: HttpAuthHandler,
            host: String,
            realm: String,
        ) {
            onWebDialogRequest(WebDialogRequest.HttpAuth(host = host, realm = realm, handler = handler))
        }

        override fun onSafeBrowsingHit(
            view: WebView,
            request: WebResourceRequest,
            threatType: Int,
            callback: SafeBrowsingResponse,
        ) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                callback.backToSafety(true)
            }
            val badUrl = request.url?.toString() ?: tab.url
            interceptor?.onSafeBrowsingThreat(badUrl, threatType)
            onSafeBrowsingWarning(badUrl, "Safe Browsing flagged this page (threat code $threatType).")
        }
    }

    webView.webChromeClient = object : WebChromeClient() {
        override fun onProgressChanged(view: WebView?, newProgress: Int) {
            onProgressChanged(tab.tabId, newProgress)
        }

        override fun onReceivedTitle(view: WebView?, title: String?) {
            if (!title.isNullOrBlank()) {
                onTitleReceived(tab.tabId, title)
            }
        }

        override fun onCreateWindow(
            view: WebView?,
            isDialog: Boolean,
            isUserGesture: Boolean,
            resultMsg: Message?,
        ): Boolean {
            if (!isUserGesture) return false
            val href = view?.hitTestResult?.extra
            if (!href.isNullOrBlank()) {
                onOpenNewTab(href, tab.tabId, tab.isIncognito)
                return true
            }
            val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
            val temp = WebView(context)
            temp.webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(v: WebView, req: WebResourceRequest): Boolean {
                    val url = req.url?.toString()
                    if (!url.isNullOrBlank()) {
                        onOpenNewTab(url, tab.tabId, tab.isIncognito)
                    }
                    temp.destroy()
                    return true
                }
            }
            transport.webView = temp
            resultMsg.sendToTarget()
            return true
        }

        override fun onShowFileChooser(
            webView: WebView?,
            filePathCallback: ValueCallback<Array<Uri>>?,
            fileChooserParams: FileChooserParams?,
        ): Boolean {
            val cb = filePathCallback ?: return false
            return onShowFileChooser(cb, fileChooserParams)
        }

        override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
            if (view != null && callback != null) {
                onEnterFullscreen(view, callback)
            }
        }

        override fun onHideCustomView() {
            onExitFullscreen()
        }

        override fun onJsAlert(view: WebView?, url: String?, message: String?, result: JsResult?): Boolean {
            val res = result ?: return false
            onWebDialogRequest(WebDialogRequest.JsAlert(url.orEmpty(), message.orEmpty(), res, false))
            return true
        }

        override fun onJsConfirm(view: WebView?, url: String?, message: String?, result: JsResult?): Boolean {
            val res = result ?: return false
            onWebDialogRequest(WebDialogRequest.JsConfirm(url.orEmpty(), message.orEmpty(), res, false))
            return true
        }

        override fun onJsBeforeUnload(view: WebView?, url: String?, message: String?, result: JsResult?): Boolean {
            val res = result ?: return false
            onWebDialogRequest(WebDialogRequest.JsConfirm(url.orEmpty(), message ?: "Leave this page?", res, false))
            return true
        }

        override fun onJsPrompt(
            view: WebView?,
            url: String?,
            message: String?,
            defaultValue: String?,
            result: JsPromptResult?,
        ): Boolean {
            val res = result ?: return false
            onWebDialogRequest(WebDialogRequest.JsPrompt(url.orEmpty(), message.orEmpty(), defaultValue.orEmpty(), res, false))
            return true
        }

        override fun onPermissionRequest(request: PermissionRequest?) {
            val req = request ?: return
            val origin = req.origin?.toString().orEmpty()
            val label = req.resources.joinToString(", ") {
                when (it) {
                    PermissionRequest.RESOURCE_VIDEO_CAPTURE -> "Camera"
                    PermissionRequest.RESOURCE_AUDIO_CAPTURE -> "Microphone"
                    else -> it.substringAfterLast('.')
                }
            }.ifBlank { "Device permission" }
            onPermissionRequest(origin, label) { allow ->
                if (allow) req.grant(req.resources) else req.deny()
            }
        }

        override fun onGeolocationPermissionsShowPrompt(origin: String?, callback: GeolocationPermissions.Callback?) {
            val org = origin.orEmpty()
            val cb = callback ?: return
            onPermissionRequest(org, "Location") { allow ->
                cb.invoke(org, allow, false)
            }
        }
    }

    if (existing == null) {
        val restoredBundle = tabRepository.bytesToBundle(tab.savedWebViewState)
        if (restoredBundle != null) {
            webView.restoreState(restoredBundle)
        } else if (!tab.isHome) {
            webView.loadUrl(tab.url, mapOf("Sec-GPC" to "1"))
        }
    } else if (!tab.isHome && webView.url == null && !tab.isLoading) {
        webView.loadUrl(tab.url, mapOf("Sec-GPC" to "1"))
    }

    return webView
}

@Suppress("DEPRECATION")
@SuppressLint("SetJavaScriptEnabled")
private fun configureSecureWebSettings(
    webView: WebView,
    tab: BrowserTabState,
    settings: AppSettings,
) {
    webView.settings.apply {
        javaScriptEnabled = true
        allowFileAccess = false
        allowContentAccess = false
        allowFileAccessFromFileURLs = false
        allowUniversalAccessFromFileURLs = false
        safeBrowsingEnabled = settings.safeBrowsingEnabled
        mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        javaScriptCanOpenWindowsAutomatically = false
        setSupportMultipleWindows(true)
        domStorageEnabled = !tab.isIncognito
        saveFormData = false
        loadWithOverviewMode = true
        useWideViewPort = true
        setSupportZoom(true)
        builtInZoomControls = true
        displayZoomControls = false
        textZoom = settings.textZoomPercent
        cacheMode = if (tab.isIncognito) WebSettings.LOAD_NO_CACHE else WebSettings.LOAD_DEFAULT
        if (tab.desktopMode) {
            userAgentString = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
        }
    }
    CookieManager.getInstance().setAcceptThirdPartyCookies(webView, false)
}

private fun captureBitmapSnapshot(webView: WebView): Bitmap? {
    if (webView.width <= 0 || webView.height <= 0) return null
    return runCatching {
        val targetW = 360
        val ratio = webView.height.toFloat() / webView.width.toFloat()
        val targetH = (targetW * ratio).toInt().coerceIn(200, 640)
        val bitmap = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.RGB_565)
        val canvas = Canvas(bitmap)
        val scale = targetW.toFloat() / webView.width.toFloat()
        canvas.scale(scale, scale)
        webView.draw(canvas)
        bitmap
    }.getOrNull()
}

@Composable
fun BrowserWebViewContainer(
    tab: BrowserTabState,
    tabRepository: TabRepository,
    settings: AppSettings,
    interceptor: WebRequestInterceptor?,
    onWebViewReady: (WebView) -> Unit,
    onUrlCommitted: (tabId: String, url: String, title: String, isIncognito: Boolean) -> Unit,
    onProgressChanged: (tabId: String, progress: Int) -> Unit,
    onTitleReceived: (tabId: String, title: String) -> Unit,
    onFirstPaint: (tabId: String) -> Unit,
    onPageFinished: (tabId: String, url: String, title: String, canBack: Boolean, canFwd: Boolean, ssl: SslDetails?, snapshot: Bitmap?) -> Unit,
    onError: (tabId: String, error: BrowserErrorInfo) -> Unit,
    onOpenNewTab: (url: String, parentTabId: String, incognito: Boolean) -> Unit,
    onExternalScheme: (url: String) -> Unit,
    onScrollChanged: (deltaY: Int, scrollY: Int) -> Unit,
    onDownloadRequested: (url: String, contentDisposition: String?, mimeType: String?) -> Unit,
    onLinkLongPress: (url: String, isImage: Boolean) -> Unit,
    onShowFileChooser: (callback: ValueCallback<Array<Uri>>, params: WebChromeClient.FileChooserParams?) -> Boolean,
    onWebDialogRequest: (WebDialogRequest) -> Unit,
    onPermissionRequest: (origin: String, permissionType: String, onDecision: (Boolean) -> Unit) -> Unit,
    onSafeBrowsingWarning: (url: String, reason: String) -> Unit,
    onEnterFullscreen: (view: View, callback: WebChromeClient.CustomViewCallback) -> Unit,
    onExitFullscreen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val webView = remember(tab.tabId, tab.desktopMode, settings.textZoomPercent, settings.safeBrowsingEnabled) {
        createOrReuseBrowserWebView(
            context = context,
            tab = tab,
            tabRepository = tabRepository,
            settings = settings,
            interceptor = interceptor,
            onUrlCommitted = onUrlCommitted,
            onProgressChanged = onProgressChanged,
            onTitleReceived = onTitleReceived,
            onFirstPaint = onFirstPaint,
            onPageFinished = onPageFinished,
            onError = onError,
            onOpenNewTab = onOpenNewTab,
            onExternalScheme = onExternalScheme,
            onScrollChanged = onScrollChanged,
            onDownloadRequested = onDownloadRequested,
            onLinkLongPress = onLinkLongPress,
            onShowFileChooser = onShowFileChooser,
            onWebDialogRequest = onWebDialogRequest,
            onPermissionRequest = onPermissionRequest,
            onSafeBrowsingWarning = onSafeBrowsingWarning,
            onEnterFullscreen = onEnterFullscreen,
            onExitFullscreen = onExitFullscreen,
        )
    }

    DisposableEffect(tab.tabId) {
        onWebViewReady(webView)
        onDispose {
            (webView.parent as? ViewGroup)?.removeView(webView)
        }
    }

    AndroidView(
        factory = {
            (webView.parent as? ViewGroup)?.removeView(webView)
            webView
        },
        update = { view ->
            if (view.settings.textZoom != settings.textZoomPercent) {
                view.settings.textZoom = settings.textZoomPercent
            }
        },
        modifier = modifier.fillMaxSize(),
    )
}
