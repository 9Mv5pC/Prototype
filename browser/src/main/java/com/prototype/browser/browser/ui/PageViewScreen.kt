package com.prototype.browser.browser.ui

import android.graphics.Bitmap
import android.net.Uri
import android.view.View
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebView
import com.prototype.browser.browser.webview.WebDialogRequest
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.prototype.browser.browser.omnibar.OmnibarUrlClassifier
import com.prototype.browser.browser.tabs.BrowserErrorInfo
import com.prototype.browser.browser.tabs.BrowserTabState
import com.prototype.browser.browser.tabs.SslDetails
import com.prototype.browser.browser.tabs.TabRepository
import com.prototype.browser.browser.tabs.TabSecurityState
import com.prototype.browser.browser.webview.BrowserWebViewContainer
import com.prototype.browser.privacy.WebRequestInterceptor
import com.prototype.browser.core.ui.components.PrototypeButton
import com.prototype.browser.core.ui.components.PrototypeButtonStyle
import com.prototype.browser.core.ui.components.PrototypeCard
import com.prototype.browser.core.ui.components.PrototypeIcon
import com.prototype.browser.core.ui.components.PrototypeIconButton
import com.prototype.browser.core.ui.components.PrototypeIcons
import com.prototype.browser.core.ui.components.SkeletonBox
import com.prototype.browser.core.ui.theme.PrototypeRadii
import com.prototype.browser.core.ui.theme.PrototypeTheme
import com.prototype.browser.data.prefs.AppSettings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PageViewScreen(
    tab: BrowserTabState,
    tabRepository: TabRepository,
    settings: AppSettings,
    isBookmarked: Boolean,
    interceptor: WebRequestInterceptor?,
    onWebViewReady: (WebView) -> Unit,
    onSubmitUrl: (String) -> Unit,
    onBackToHome: () -> Unit,
    onReload: () -> Unit,
    onToggleBookmark: () -> Unit,
    onToggleDesktopSite: () -> Unit,
    onSharePage: () -> Unit,
    onPrintPage: (WebView) -> Unit,
    onAddToHomeScreen: () -> Unit,
    onConnectionInfoClick: () -> Unit,
    onToolbarVisibilityChanged: (Boolean) -> Unit,
    onUrlCommitted: (tabId: String, url: String, title: String, isIncognito: Boolean) -> Unit,
    onProgressChanged: (tabId: String, progress: Int) -> Unit,
    onTitleReceived: (tabId: String, title: String) -> Unit,
    onFirstPaint: (tabId: String) -> Unit,
    onPageFinished: (tabId: String, url: String, title: String, canBack: Boolean, canFwd: Boolean, ssl: SslDetails?, snapshot: Bitmap?) -> Unit,
    onError: (tabId: String, error: BrowserErrorInfo) -> Unit,
    onOpenNewTab: (url: String, parentTabId: String, incognito: Boolean, select: Boolean) -> Unit,
    onExternalScheme: (url: String) -> Unit,
    onDownloadRequested: (url: String, contentDisposition: String?, mimeType: String?) -> Unit,
    onShowFileChooser: (callback: ValueCallback<Array<Uri>>, params: WebChromeClient.FileChooserParams?) -> Boolean,
    onWebDialogRequest: (WebDialogRequest) -> Unit,
    onPermissionRequest: (origin: String, permissionType: String, onDecision: (Boolean) -> Unit) -> Unit,
    onSafeBrowsingWarning: (url: String, reason: String) -> Unit,
    onEnterFullscreen: (view: View, callback: WebChromeClient.CustomViewCallback) -> Unit,
    onExitFullscreen: () -> Unit,
    onShowToast: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = PrototypeTheme.colors
    val clipboard = LocalClipboardManager.current
    var editingUrl by remember(tab.tabId) { mutableStateOf(false) }
    var draftUrl by remember(tab.url) { mutableStateOf(tab.url) }
    var toolbarVisible by remember(tab.tabId) { mutableStateOf(true) }
    var showPageMenu by remember { mutableStateOf(false) }
    var showFindBar by remember(tab.tabId) { mutableStateOf(false) }
    var findQuery by remember(tab.tabId) { mutableStateOf("") }
    var findActiveIndex by remember(tab.tabId) { mutableIntStateOf(0) }
    var findTotalMatches by remember(tab.tabId) { mutableIntStateOf(0) }
    var webViewRef by remember(tab.tabId) { mutableStateOf<WebView?>(null) }
    var longPressedLink by remember { mutableStateOf<Pair<String, Boolean>?>(null) }

    val addressBarContent: @Composable () -> Unit = {
        AnimatedVisibility(
            visible = toolbarVisible || editingUrl || showFindBar,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (showFindBar) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                            .height(44.dp)
                            .clip(RoundedCornerShape(PrototypeRadii.r20))
                            .background(colors.surface2)
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        BasicTextField(
                            value = findQuery,
                            onValueChange = { q ->
                                findQuery = q
                                webViewRef?.let { wv ->
                                    wv.setFindListener { activeOrdinal, numberOfMatches, _ ->
                                        findActiveIndex = if (numberOfMatches > 0) activeOrdinal + 1 else 0
                                        findTotalMatches = numberOfMatches
                                    }
                                    if (q.isBlank()) {
                                        wv.clearMatches()
                                        findActiveIndex = 0
                                        findTotalMatches = 0
                                    } else {
                                        wv.findAllAsync(q)
                                    }
                                }
                            },
                            singleLine = true,
                            textStyle = PrototypeTheme.typography.body.copy(color = colors.text1),
                            cursorBrush = SolidColor(colors.accent),
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = if (findQuery.isBlank()) "" else "$findActiveIndex/$findTotalMatches",
                            style = PrototypeTheme.typography.subtitle,
                            color = colors.text2,
                        )
                        PrototypeIconButton(
                            iconRes = PrototypeIcons.Back,
                            contentDescription = "Previous match",
                            onClick = { webViewRef?.findNext(false) },
                        )
                        PrototypeIconButton(
                            iconRes = PrototypeIcons.Fwd,
                            contentDescription = "Next match",
                            onClick = { webViewRef?.findNext(true) },
                        )
                        PrototypeIconButton(
                            iconRes = PrototypeIcons.X,
                            contentDescription = "Close find",
                            onClick = {
                                showFindBar = false
                                findQuery = ""
                                webViewRef?.clearMatches()
                            },
                        )
                    }
                }

                // .pbar (48dp height, 24dp radius, surface2)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .height(48.dp)
                        .clip(RoundedCornerShape(PrototypeRadii.r24))
                        .background(colors.surface2)
                        .padding(start = 14.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val (lockIcon, lockTint) = when (tab.securityState) {
                        TabSecurityState.SECURE -> PrototypeIcons.Lock to colors.success
                        TabSecurityState.NOT_SECURE -> PrototypeIcons.Shield to colors.warning
                        TabSecurityState.WARNING -> PrototypeIcons.Shield to colors.danger
                        TabSecurityState.NEUTRAL -> PrototypeIcons.Globe to colors.text2
                    }
                    PrototypeIcon(
                        iconRes = lockIcon,
                        contentDescription = "Connection security",
                        tint = lockTint,
                        size = 18.dp,
                        modifier = Modifier.clickable { onConnectionInfoClick() },
                    )
                    Spacer(modifier = Modifier.width(8.dp))

                    if (editingUrl) {
                        BasicTextField(
                            value = draftUrl,
                            onValueChange = { draftUrl = it },
                            singleLine = true,
                            textStyle = PrototypeTheme.typography.body.copy(color = colors.text1),
                            cursorBrush = SolidColor(colors.accent),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                            keyboardActions = KeyboardActions(
                                onGo = {
                                    editingUrl = false
                                    onSubmitUrl(draftUrl)
                                },
                            ),
                            modifier = Modifier.weight(1f),
                        )
                        PrototypeIconButton(
                            iconRes = PrototypeIcons.X,
                            contentDescription = "Cancel editing",
                            onClick = { editingUrl = false },
                        )
                    } else {
                        Text(
                            text = OmnibarUrlClassifier.extractDisplayHost(tab.url),
                            style = PrototypeTheme.typography.bodyMedium,
                            color = colors.text1,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    draftUrl = tab.url
                                    editingUrl = true
                                },
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        val pillText = when (tab.securityState) {
                            TabSecurityState.SECURE -> "Secure"
                            TabSecurityState.NOT_SECURE -> "Not secure"
                            TabSecurityState.WARNING -> "Unsafe"
                            TabSecurityState.NEUTRAL -> ""
                        }
                        if (pillText.isNotEmpty()) {
                            val pillBg = when (tab.securityState) {
                                TabSecurityState.SECURE -> colors.successSoft
                                TabSecurityState.NOT_SECURE -> colors.warning.copy(alpha = 0.16f)
                                TabSecurityState.WARNING -> colors.dangerSoft
                                TabSecurityState.NEUTRAL -> colors.surface3
                            }
                            val pillFg = when (tab.securityState) {
                                TabSecurityState.SECURE -> colors.success
                                TabSecurityState.NOT_SECURE -> colors.warning
                                TabSecurityState.WARNING -> colors.danger
                                TabSecurityState.NEUTRAL -> colors.text2
                            }
                            Text(
                                text = pillText,
                                style = PrototypeTheme.typography.caption.copy(fontWeight = FontWeight.SemiBold),
                                color = pillFg,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(PrototypeRadii.pill))
                                    .background(pillBg)
                                    .clickable { onConnectionInfoClick() }
                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                        Box {
                            PrototypeIconButton(
                                iconRes = PrototypeIcons.More,
                                contentDescription = "Page actions",
                                onClick = { showPageMenu = true },
                            )
                            DropdownMenu(
                                expanded = showPageMenu,
                                onDismissRequest = { showPageMenu = false },
                                containerColor = colors.surface1,
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Reload", color = colors.text1) },
                                    onClick = {
                                        showPageMenu = false
                                        onReload()
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(if (isBookmarked) "Remove bookmark" else "Bookmark page", color = colors.text1) },
                                    onClick = {
                                        showPageMenu = false
                                        onToggleBookmark()
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Find in page", color = colors.text1) },
                                    onClick = {
                                        showPageMenu = false
                                        showFindBar = true
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(if (tab.desktopMode) "Mobile site" else "Desktop site", color = colors.text1) },
                                    onClick = {
                                        showPageMenu = false
                                        onToggleDesktopSite()
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Copy link", color = colors.text1) },
                                    onClick = {
                                        showPageMenu = false
                                        clipboard.setText(AnnotatedString(tab.url))
                                        onShowToast("Link copied")
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Share", color = colors.text1) },
                                    onClick = {
                                        showPageMenu = false
                                        onSharePage()
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Save as PDF / Print", color = colors.text1) },
                                    onClick = {
                                        showPageMenu = false
                                        webViewRef?.let(onPrintPage)
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Add to Home screen", color = colors.text1) },
                                    onClick = {
                                        showPageMenu = false
                                        onAddToHomeScreen()
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Close page", color = colors.danger) },
                                    onClick = {
                                        showPageMenu = false
                                        onBackToHome()
                                    },
                                )
                            }
                        }
                    }
                }

                // .prog (3dp accent progress bar)
                if (tab.isLoading && tab.progress in 1..99) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .height(3.dp)
                            .background(colors.surface3),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(fraction = tab.progress / 100f)
                                .height(3.dp)
                                .background(colors.accent),
                        )
                    }
                }
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bg),
    ) {
        if (!settings.addressBarBottom) {
            addressBarContent()
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            if (tab.errorInfo != null) {
                BrowserErrorPage(
                    error = tab.errorInfo,
                    onRetry = onReload,
                    onBackToSafety = onBackToHome,
                )
            } else {
                PullToRefreshBox(
                    isRefreshing = tab.isLoading && tab.progress < 40,
                    onRefresh = onReload,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    BrowserWebViewContainer(
                        tab = tab,
                        tabRepository = tabRepository,
                        settings = settings,
                        interceptor = interceptor,
                        onWebViewReady = { wv ->
                            webViewRef = wv
                            onWebViewReady(wv)
                        },
                        onUrlCommitted = onUrlCommitted,
                        onProgressChanged = onProgressChanged,
                        onTitleReceived = onTitleReceived,
                        onFirstPaint = onFirstPaint,
                        onPageFinished = onPageFinished,
                        onError = onError,
                        onOpenNewTab = { url, parentId, inc ->
                            onOpenNewTab(url, parentId, inc, true)
                        },
                        onExternalScheme = onExternalScheme,
                        onScrollChanged = { deltaY, scrollY ->
                            if (scrollY <= 10 || deltaY < -14) {
                                if (!toolbarVisible) {
                                    toolbarVisible = true
                                    onToolbarVisibilityChanged(true)
                                }
                            } else if (deltaY > 18 && scrollY > 120) {
                                if (toolbarVisible) {
                                    toolbarVisible = false
                                    onToolbarVisibilityChanged(false)
                                }
                            }
                        },
                        onDownloadRequested = onDownloadRequested,
                        onLinkLongPress = { linkUrl, isImg ->
                            longPressedLink = linkUrl to isImg
                        },
                        onShowFileChooser = onShowFileChooser,
                        onWebDialogRequest = onWebDialogRequest,
                        onPermissionRequest = onPermissionRequest,
                        onSafeBrowsingWarning = onSafeBrowsingWarning,
                        onEnterFullscreen = onEnterFullscreen,
                        onExitFullscreen = onExitFullscreen,
                    )
                }

                // Skeleton shimmer visible ONLY while first paint is pending
                androidx.compose.animation.AnimatedVisibility(
                    visible = tab.isLoading && !tab.hasCommittedFirstPaint,
                    enter = fadeIn(),
                    exit = fadeOut(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(colors.bg)
                            .padding(20.dp),
                    ) {
                        Text(
                            text = tab.title.ifBlank { OmnibarUrlClassifier.extractDisplayHost(tab.url) },
                            style = PrototypeTheme.typography.h1,
                            color = colors.text1,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        SkeletonBox(modifier = Modifier.fillMaxWidth().height(160.dp))
                        Spacer(modifier = Modifier.height(14.dp))
                        SkeletonBox(modifier = Modifier.fillMaxWidth().height(14.dp))
                        Spacer(modifier = Modifier.height(14.dp))
                        SkeletonBox(modifier = Modifier.fillMaxWidth().height(14.dp))
                        Spacer(modifier = Modifier.height(14.dp))
                        SkeletonBox(modifier = Modifier.fillMaxWidth(0.8f).height(14.dp))
                        Spacer(modifier = Modifier.height(20.dp))
                        SkeletonBox(modifier = Modifier.fillMaxWidth().height(96.dp))
                    }
                }
            }
        }

        if (settings.addressBarBottom) {
            addressBarContent()
            if (toolbarVisible) {
                Spacer(modifier = Modifier.height(84.dp))
            }
        }
    }

    longPressedLink?.let { (targetUrl, isImage) ->
        Dialog(onDismissRequest = { longPressedLink = null }) {
            Surface(
                shape = RoundedCornerShape(PrototypeRadii.r24),
                color = colors.surface1,
                border = BorderStroke(1.dp, colors.border),
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = targetUrl,
                        style = PrototypeTheme.typography.subtitle,
                        color = colors.text2,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                    LinkMenuRow("Open in new tab") {
                        longPressedLink = null
                        onOpenNewTab(targetUrl, tab.tabId, tab.isIncognito, false)
                    }
                    LinkMenuRow("Open in incognito tab") {
                        longPressedLink = null
                        onOpenNewTab(targetUrl, tab.tabId, true, false)
                    }
                    LinkMenuRow("Copy link") {
                        longPressedLink = null
                        clipboard.setText(AnnotatedString(targetUrl))
                        onShowToast("Link copied")
                    }
                    LinkMenuRow(if (isImage) "Download image" else "Download link") {
                        longPressedLink = null
                        onDownloadRequested(targetUrl, null, null)
                    }
                }
            }
        }
    }
}

@Composable
private fun LinkMenuRow(label: String, onClick: () -> Unit) {
    val colors = PrototypeTheme.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(PrototypeRadii.r12))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
    ) {
        Text(text = label, style = PrototypeTheme.typography.body, color = colors.text1)
    }
}

@Composable
private fun BrowserErrorPage(
    error: BrowserErrorInfo,
    onRetry: () -> Unit,
    onBackToSafety: () -> Unit,
) {
    val colors = PrototypeTheme.colors
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        PrototypeCard(
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(PrototypeRadii.r16))
                        .background(if (error.isSslError) colors.dangerSoft else colors.surface2),
                    contentAlignment = Alignment.Center,
                ) {
                    PrototypeIcon(
                        iconRes = if (error.isSslError) PrototypeIcons.Shield else PrototypeIcons.Globe,
                        contentDescription = null,
                        tint = if (error.isSslError) colors.danger else colors.text2,
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = error.title,
                    style = PrototypeTheme.typography.h1,
                    color = colors.text1,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = error.description,
                    style = PrototypeTheme.typography.subtitle,
                    color = colors.text2,
                )
                Spacer(modifier = Modifier.height(20.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    PrototypeButton(
                        text = "Back to safety",
                        onClick = onBackToSafety,
                        style = if (error.isSslError) PrototypeButtonStyle.PRIMARY else PrototypeButtonStyle.SECONDARY,
                        modifier = Modifier.weight(1f),
                    )
                    if (!error.isSslError) {
                        PrototypeButton(
                            text = "Retry",
                            onClick = onRetry,
                            style = PrototypeButtonStyle.PRIMARY,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}
