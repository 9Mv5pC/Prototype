package com.prototype.browser.browser.ui

import android.graphics.Bitmap
import android.webkit.WebView
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.prototype.browser.browser.omnibar.OmnibarResolution
import com.prototype.browser.browser.omnibar.OmnibarUrlClassifier
import com.prototype.browser.browser.tabs.BrowserErrorInfo
import com.prototype.browser.browser.tabs.BrowserTabState
import com.prototype.browser.browser.tabs.SslDetails
import com.prototype.browser.browser.tabs.TabRepository
import com.prototype.browser.data.db.HistoryDao
import com.prototype.browser.data.db.HistoryEntryEntity
import com.prototype.browser.data.prefs.AppSettings
import com.prototype.browser.data.prefs.SettingsDataStore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.lang.ref.WeakReference
import javax.inject.Inject

data class BrowserUiState(
    val settings: AppSettings = AppSettings(),
    val normalTabs: List<BrowserTabState> = emptyList(),
    val incognitoTabs: List<BrowserTabState> = emptyList(),
    val isIncognitoMode: Boolean = false,
    val activeTab: BrowserTabState? = null,
    val showingPage: Boolean = false,
    val activeTabCountForMode: Int = 1,
)

@HiltViewModel
class BrowserViewModel @Inject constructor(
    val tabRepository: TabRepository,
    private val settingsDataStore: SettingsDataStore,
    private val historyDao: HistoryDao,
) : ViewModel() {

    private val _showingPage = MutableStateFlow(false)
    private var currentWebViewRef: WeakReference<WebView>? = null

    val uiState: StateFlow<BrowserUiState> = combine(
        settingsDataStore.settingsFlow,
        tabRepository.normalTabs,
        tabRepository.incognitoTabs,
        tabRepository.isIncognitoMode,
        tabRepository.selectedNormalTabId,
        tabRepository.selectedIncognitoTabId,
        _showingPage,
    ) { values ->
        val settings = values[0] as AppSettings
        @Suppress("UNCHECKED_CAST")
        val normalTabs = values[1] as List<BrowserTabState>
        @Suppress("UNCHECKED_CAST")
        val incognitoTabs = values[2] as List<BrowserTabState>
        val isIncognito = values[3] as Boolean
        val normId = values[4] as String?
        val incId = values[5] as String?
        val showingPage = values[6] as Boolean

        val activeList = if (isIncognito) incognitoTabs else normalTabs
        val selectedId = if (isIncognito) incId else normId
        val active = activeList.firstOrNull { it.tabId == selectedId } ?: activeList.firstOrNull()

        BrowserUiState(
            settings = settings,
            normalTabs = normalTabs,
            incognitoTabs = incognitoTabs,
            isIncognitoMode = isIncognito,
            activeTab = active,
            showingPage = showingPage && active != null && !active.isHome,
            activeTabCountForMode = activeList.size,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = BrowserUiState(),
    )

    init {
        viewModelScope.launch {
            tabRepository.restoreIfNeeded()
        }
    }

    fun attachWebView(webView: WebView) {
        currentWebViewRef = WeakReference(webView)
    }

    fun submitQueryOrUrl(rawInput: String) {
        val state = uiState.value
        val resolved = OmnibarUrlClassifier.resolve(
            rawInput = rawInput,
            searchEngineId = state.settings.searchEngineId,
            httpsOnly = state.settings.httpsOnly,
        )
        val targetUrl = when (resolved) {
            is OmnibarResolution.Navigate -> resolved.url
            is OmnibarResolution.Search -> resolved.searchUrl
        }
        navigateActiveTab(targetUrl)
    }

    fun navigateActiveTab(url: String) {
        if (url == "prototype://home") {
            _showingPage.value = false
            return
        }
        val active = tabRepository.activeTab() ?: tabRepository.createTab(url = url)
        tabRepository.updateTab(active.tabId) {
            it.copy(
                url = url,
                title = OmnibarUrlClassifier.extractDisplayHost(url),
                isLoading = true,
                progress = 5,
                hasCommittedFirstPaint = false,
                errorInfo = null,
            )
        }
        _showingPage.value = true
        currentWebViewRef?.get()?.let { wv ->
            if (wv.url != url) wv.loadUrl(url)
        }
    }

    fun openTab(tabId: String) {
        tabRepository.selectTab(tabId)
        val tab = tabRepository.activeTab()
        _showingPage.value = tab != null && !tab.isHome
    }

    fun openNewTab(url: String = "prototype://home", incognito: Boolean = false, parentTabId: String? = null) {
        val tab = tabRepository.createTab(
            url = url,
            incognito = incognito,
            parentTabId = parentTabId,
            select = true,
        )
        _showingPage.value = !tab.isHome
    }

    fun returnHome() {
        _showingPage.value = false
    }

    fun goBack(): Boolean {
        val wv = currentWebViewRef?.get()
        if (_showingPage.value && wv != null && wv.canGoBack()) {
            wv.goBack()
            return true
        }
        if (_showingPage.value) {
            _showingPage.value = false
            return true
        }
        return false
    }

    fun goForward(): Boolean {
        val wv = currentWebViewRef?.get()
        if (_showingPage.value && wv != null && wv.canGoForward()) {
            wv.goForward()
            return true
        }
        return false
    }

    fun reload() {
        val active = tabRepository.activeTab() ?: return
        tabRepository.updateTab(active.tabId) { it.copy(errorInfo = null, isLoading = true) }
        currentWebViewRef?.get()?.let { wv ->
            if (wv.url.isNullOrBlank()) wv.loadUrl(active.url) else wv.reload()
        }
    }

    fun onUrlCommitted(tabId: String, url: String, title: String, isIncognito: Boolean) {
        if (!isIncognito && url.startsWith("http")) {
            viewModelScope.launch {
                historyDao.insert(
                    HistoryEntryEntity(
                        title = title,
                        url = url,
                        visitedAt = System.currentTimeMillis(),
                        tabId = tabId,
                    ),
                )
            }
        }
    }

    fun onProgressChanged(tabId: String, progress: Int) {
        tabRepository.updateTab(tabId) {
            it.copy(progress = progress, isLoading = progress < 100)
        }
    }

    fun onTitleReceived(tabId: String, title: String) {
        tabRepository.updateTab(tabId) { it.copy(title = title) }
    }

    fun onFirstPaint(tabId: String) {
        tabRepository.updateTab(tabId) { it.copy(hasCommittedFirstPaint = true) }
    }

    fun onPageFinished(
        tabId: String,
        url: String,
        title: String,
        canBack: Boolean,
        canFwd: Boolean,
        ssl: SslDetails?,
        snapshot: Bitmap?,
    ) {
        tabRepository.updateTab(tabId) {
            it.copy(
                url = url,
                title = title,
                isLoading = false,
                progress = 100,
                hasCommittedFirstPaint = true,
                canGoBack = canBack,
                canGoForward = canFwd,
                sslDetails = ssl,
                snapshot = snapshot ?: it.snapshot,
            )
        }
    }

    fun onError(tabId: String, error: BrowserErrorInfo) {
        tabRepository.updateTab(tabId) {
            it.copy(
                isLoading = false,
                progress = 100,
                hasCommittedFirstPaint = true,
                errorInfo = error,
            )
        }
    }
}
