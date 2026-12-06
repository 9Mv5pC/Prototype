package com.prototype.browser.browser.ui

import android.graphics.Bitmap
import android.webkit.CookieManager
import android.webkit.WebStorage
import android.webkit.WebView
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.prototype.browser.browser.omnibar.OmnibarResolution
import com.prototype.browser.browser.omnibar.OmnibarUrlClassifier
import com.prototype.browser.browser.tabs.BrowserErrorInfo
import com.prototype.browser.browser.tabs.BrowserTabState
import com.prototype.browser.browser.tabs.SslDetails
import com.prototype.browser.browser.tabs.TabRepository
import com.prototype.browser.core.ui.theme.ThemeMode
import com.prototype.browser.data.db.BookmarkDao
import com.prototype.browser.data.db.BookmarkEntity
import com.prototype.browser.data.db.HistoryDao
import com.prototype.browser.data.db.HistoryEntryEntity
import com.prototype.browser.data.prefs.AppSettings
import com.prototype.browser.data.prefs.SettingsDataStore
import com.prototype.browser.privacy.DomainUtils
import com.prototype.browser.privacy.FireClearSelection
import com.prototype.browser.privacy.FireDataCleaner
import com.prototype.browser.privacy.PrivacyWebInterceptor
import com.prototype.browser.privacy.TrackerBlocklistEngine
import com.prototype.browser.security.AppLockManager
import com.prototype.browser.security.HomographDetector
import com.prototype.browser.security.PermissionFirewall
import com.prototype.browser.security.SitePermissionGrant
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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
    val selectedNormalId: String? = null,
    val selectedIncognitoId: String? = null,
    val activeTab: BrowserTabState? = null,
    val showingPage: Boolean = false,
    val activeTabCountForMode: Int = 1,
    val bookmarks: List<BookmarkEntity> = emptyList(),
    val history: List<HistoryEntryEntity> = emptyList(),
    val hasUndoClose: Boolean = false,
)

@HiltViewModel
class BrowserViewModel @Inject constructor(
    val tabRepository: TabRepository,
    val privacyInterceptor: PrivacyWebInterceptor,
    val blocklistEngine: TrackerBlocklistEngine,
    val permissionFirewall: PermissionFirewall,
    val appLockManager: AppLockManager,
    private val fireDataCleaner: FireDataCleaner,
    private val settingsDataStore: SettingsDataStore,
    private val historyDao: HistoryDao,
    private val bookmarkDao: BookmarkDao,
) : ViewModel() {

    private val _showingPage = MutableStateFlow(false)
    private val _backgroundOpenedTabId = MutableStateFlow<String?>(null)
    val backgroundOpenedTabId: StateFlow<String?> = _backgroundOpenedTabId.asStateFlow()

    private val _warningPage = MutableStateFlow<Pair<String, String>?>(null)
    val warningPage: StateFlow<Pair<String, String>?> = _warningPage.asStateFlow()

    private var currentWebViewRef: WeakReference<WebView>? = null
    private var undoTimerActive = false

    val uiState: StateFlow<BrowserUiState> = combine(
        settingsDataStore.settingsFlow,
        tabRepository.normalTabs,
        tabRepository.incognitoTabs,
        tabRepository.isIncognitoMode,
        tabRepository.selectedNormalTabId,
        tabRepository.selectedIncognitoTabId,
        _showingPage,
        bookmarkDao.observeAll(),
        historyDao.observeRecent(limit = 300),
        tabRepository.lastClosedUndo,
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
        @Suppress("UNCHECKED_CAST")
        val bookmarks = values[7] as List<BookmarkEntity>
        @Suppress("UNCHECKED_CAST")
        val history = values[8] as List<HistoryEntryEntity>
        @Suppress("UNCHECKED_CAST")
        val undoList = values[9] as List<*>

        val activeList = if (isIncognito) incognitoTabs else normalTabs
        val selectedId = if (isIncognito) incId else normId
        val active = activeList.firstOrNull { it.tabId == selectedId } ?: activeList.firstOrNull()

        BrowserUiState(
            settings = settings,
            normalTabs = normalTabs,
            incognitoTabs = incognitoTabs,
            isIncognitoMode = isIncognito,
            selectedNormalId = normId,
            selectedIncognitoId = incId,
            activeTab = active,
            showingPage = showingPage && active != null && !active.isHome,
            activeTabCountForMode = activeList.size,
            bookmarks = bookmarks,
            history = history,
            hasUndoClose = undoList.isNotEmpty(),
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

    fun burnData(selection: FireClearSelection, onDone: () -> Unit) {
        viewModelScope.launch {
            fireDataCleaner.clear(selection) {
                tabRepository.resetAllForFireButton()
            }
            if (selection.clearTabs) {
                _showingPage.value = false
            }
            onDone()
        }
    }

    fun submitQueryOrUrl(rawInput: String) {
        val state = uiState.value
        val resolved = OmnibarUrlClassifier.resolve(
            rawInput = rawInput,
            searchEngineId = state.settings.searchEngineId,
            httpsOnly = state.settings.httpsOnly,
        )
        val targetUrl = when (resolved) {
            is OmnibarResolution.Navigate -> DomainUtils.stripTrackingParameters(resolved.url)
            is OmnibarResolution.Search -> resolved.searchUrl
        }
        navigateActiveTab(targetUrl)
    }

    fun navigateActiveTab(url: String, bypassWarning: Boolean = false) {
        if (url == "prototype://home") {
            _showingPage.value = false
            _warningPage.value = null
            return
        }
        if (!bypassWarning) {
            val homograph = HomographDetector.inspect(url)
            if (homograph.isSuspicious) {
                _warningPage.value = url to (homograph.reason ?: "Suspicious look-alike domain detected.")
                return
            }
        }
        _warningPage.value = null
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
            if (wv.url != url) wv.loadUrl(url, mapOf("Sec-GPC" to "1"))
        }
    }

    fun showWarningPage(url: String, reason: String) {
        _warningPage.value = url to reason
    }

    fun dismissWarningBackToSafety() {
        _warningPage.value = null
        _showingPage.value = false
    }

    suspend fun checkSavedPermission(origin: String, permissionType: String): SitePermissionGrant {
        return permissionFirewall.getSavedGrant(origin, permissionType)
    }

    fun saveSitePermission(origin: String, permissionType: String, allow: Boolean) {
        viewModelScope.launch {
            permissionFirewall.saveGrant(
                origin = origin,
                permissionType = permissionType,
                grant = if (allow) SitePermissionGrant.ALLOW else SitePermissionGrant.DENY,
            )
        }
    }

    fun openTab(tabId: String) {
        tabRepository.selectTab(tabId)
        val tab = tabRepository.activeTab()
        _showingPage.value = tab != null && !tab.isHome
    }

    fun openNewTab(
        url: String = "prototype://home",
        incognito: Boolean = false,
        parentTabId: String? = null,
        select: Boolean = true,
    ) {
        val tab = tabRepository.createTab(
            url = url,
            incognito = incognito,
            parentTabId = parentTabId,
            select = select,
        )
        if (select) {
            _showingPage.value = !tab.isHome
        } else {
            _backgroundOpenedTabId.value = tab.tabId
            viewModelScope.launch {
                delay(4000)
                if (_backgroundOpenedTabId.value == tab.tabId) {
                    _backgroundOpenedTabId.value = null
                }
            }
        }
    }

    fun switchToBackgroundOpenedTab() {
        val id = _backgroundOpenedTabId.value ?: return
        _backgroundOpenedTabId.value = null
        openTab(id)
    }

    fun closeTab(tabId: String) {
        tabRepository.closeTab(tabId, onAllIncognitoClosed = ::wipeIncognitoWebStorage)
        scheduleUndoClear()
        val active = tabRepository.activeTab()
        _showingPage.value = active != null && !active.isHome
    }

    fun closeAllTabs(incognito: Boolean) {
        tabRepository.closeAllTabs(incognito, onAllIncognitoClosed = ::wipeIncognitoWebStorage)
        scheduleUndoClear()
        _showingPage.value = false
    }

    fun closeOtherTabs(keepTabId: String, incognito: Boolean) {
        tabRepository.closeOtherTabs(keepTabId, incognito)
        scheduleUndoClear()
    }

    fun duplicateTab(tabId: String) {
        val dup = tabRepository.duplicateTab(tabId) ?: return
        _showingPage.value = !dup.isHome
    }

    fun reorderTabs(incognito: Boolean, fromIndex: Int, toIndex: Int) {
        tabRepository.reorderTabs(incognito, fromIndex, toIndex)
    }

    fun undoLastClose() {
        tabRepository.undoLastClose()
        val active = tabRepository.activeTab()
        _showingPage.value = active != null && !active.isHome
    }

    private fun scheduleUndoClear() {
        if (undoTimerActive) return
        undoTimerActive = true
        viewModelScope.launch {
            delay(5000)
            tabRepository.clearUndo()
            undoTimerActive = false
        }
    }

    private fun wipeIncognitoWebStorage() {
        runCatching {
            CookieManager.getInstance().removeSessionCookies(null)
            WebStorage.getInstance().deleteAllData()
        }
    }

    fun setIncognitoMode(incognito: Boolean) {
        tabRepository.setIncognitoMode(incognito)
    }

    fun dismissIncognitoBanner() {
        viewModelScope.launch {
            settingsDataStore.update { it.copy(incognitoBannerDismissed = true) }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            settingsDataStore.update { it.copy(themeMode = mode.name) }
        }
    }

    fun setAccentIndex(index: Int) {
        viewModelScope.launch {
            settingsDataStore.update { it.copy(accentIndex = index) }
        }
    }

    fun setAppLockEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsDataStore.update { it.copy(appLockEnabled = enabled) }
        }
    }

    fun completeOnboarding() {
        viewModelScope.launch {
            settingsDataStore.update { it.copy(onboardingCompleted = true) }
        }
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

    fun toggleDesktopSite() {
        val active = tabRepository.activeTab() ?: return
        val next = !active.desktopMode
        tabRepository.updateTab(active.tabId) { it.copy(desktopMode = next, isLoading = true) }
    }

    fun toggleCurrentBookmark() {
        val active = tabRepository.activeTab() ?: return
        if (active.isHome) return
        viewModelScope.launch {
            val existing = bookmarkDao.findByUrl(active.url)
            if (existing != null) {
                bookmarkDao.deleteById(existing.id)
            } else {
                bookmarkDao.insert(
                    BookmarkEntity(
                        title = active.title.ifBlank { active.url },
                        url = active.url,
                        folder = "Bookmarks",
                        createdAt = System.currentTimeMillis(),
                    ),
                )
            }
        }
    }

    fun addBookmark(title: String, url: String, folder: String) {
        viewModelScope.launch {
            bookmarkDao.insert(
                BookmarkEntity(
                    title = title,
                    url = url,
                    folder = folder,
                    createdAt = System.currentTimeMillis(),
                ),
            )
        }
    }

    fun updateBookmark(bookmark: BookmarkEntity) {
        viewModelScope.launch { bookmarkDao.update(bookmark) }
    }

    fun deleteBookmark(id: Long) {
        viewModelScope.launch { bookmarkDao.deleteById(id) }
    }

    fun buildBookmarksHtml(): String {
        val items = uiState.value.bookmarks
        val sb = StringBuilder("<!DOCTYPE NETSCAPE-Bookmark-file-1>\n<META HTTP-EQUIV=\"Content-Type\" CONTENT=\"text/html; charset=UTF-8\">\n<TITLE>Bookmarks</TITLE>\n<H1>Bookmarks</H1>\n<DL><p>\n")
        items.forEach { bm ->
            val escUrl = bm.url.replace("\"", "&quot;")
            val escTitle = bm.title.replace("<", "&lt;").replace(">", "&gt;")
            sb.append("    <DT><A HREF=\"$escUrl\">$escTitle</A>\n")
        }
        sb.append("</DL><p>\n")
        return sb.toString()
    }

    fun importBookmarksFromHtml(html: String): Int {
        val regex = Regex("<A\\s+[^>]*HREF=\"([^\"]+)\"[^>]*>([^<]+)</A>", RegexOption.IGNORE_CASE)
        val matches = regex.findAll(html).toList()
        if (matches.isEmpty()) return 0
        viewModelScope.launch {
            matches.forEach { m ->
                val url = m.groupValues[1].trim()
                val title = m.groupValues[2].trim()
                if (url.startsWith("http://") || url.startsWith("https://")) {
                    bookmarkDao.insert(
                        BookmarkEntity(
                            title = title.ifBlank { url },
                            url = url,
                            folder = "Imported",
                            createdAt = System.currentTimeMillis(),
                        ),
                    )
                }
            }
        }
        return matches.size
    }

    fun deleteHistoryEntry(id: Long) {
        viewModelScope.launch { historyDao.deleteById(id) }
    }

    fun clearHistorySince(sinceMillis: Long) {
        viewModelScope.launch {
            if (sinceMillis <= 0L) historyDao.deleteAll() else historyDao.deleteSince(sinceMillis)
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
