package com.prototype.browser.browser.tabs

import android.os.Bundle
import android.os.Parcel
import android.webkit.WebView
import com.prototype.browser.data.db.TabDao
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

data class ClosedTabUndoRecord(
    val tab: BrowserTabState,
    val wasSelected: Boolean,
)

/**
 * Manages Normal tabs (persisted to encrypted Room) and Incognito tabs (strictly in-memory).
 * Also maintains an LRU pool of up to [maxLiveWebViews] active WebView instances.
 */
@Singleton
class TabRepository(
    private val tabDao: TabDao,
    ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    @Inject
    constructor(tabDao: TabDao) : this(tabDao, Dispatchers.IO)

    private val scope = CoroutineScope(SupervisorJob() + ioDispatcher)
    private val dbMutex = Mutex()

    private val _normalTabs = MutableStateFlow<List<BrowserTabState>>(emptyList())
    val normalTabs: StateFlow<List<BrowserTabState>> = _normalTabs.asStateFlow()

    private val _incognitoTabs = MutableStateFlow<List<BrowserTabState>>(emptyList())
    val incognitoTabs: StateFlow<List<BrowserTabState>> = _incognitoTabs.asStateFlow()

    private val _selectedNormalTabId = MutableStateFlow<String?>(null)
    val selectedNormalTabId: StateFlow<String?> = _selectedNormalTabId.asStateFlow()

    private val _selectedIncognitoTabId = MutableStateFlow<String?>(null)
    val selectedIncognitoTabId: StateFlow<String?> = _selectedIncognitoTabId.asStateFlow()

    private val _isIncognitoMode = MutableStateFlow(false)
    val isIncognitoMode: StateFlow<Boolean> = _isIncognitoMode.asStateFlow()

    private val _lastClosedUndo = MutableStateFlow<List<ClosedTabUndoRecord>>(emptyList())
    val lastClosedUndo: StateFlow<List<ClosedTabUndoRecord>> = _lastClosedUndo.asStateFlow()

    var maxLiveWebViews: Int = 5

    // In-memory pool of live WebViews keyed by tabId (LRU order via LinkedHashMap accessOrder=true)
    private val webViewPool = object : LinkedHashMap<String, WebView>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, WebView>?): Boolean {
            return if (size > maxLiveWebViews && eldest != null) {
                suspendAndDestroyWebView(eldest.key, eldest.value)
                true
            } else {
                false
            }
        }
    }

    private var restored = false

    suspend fun restoreIfNeeded() {
        if (restored) return
        val entities = tabDao.getTabs()
        if (entities.isEmpty()) {
            val initial = BrowserTabState(tabId = newTabId(), title = "New tab", url = "prototype://home", position = 0)
            _normalTabs.value = listOf(initial)
            _selectedNormalTabId.value = initial.tabId
            tabDao.upsertTab(initial.toEntity(isSelected = true))
        } else {
            _normalTabs.value = entities.map { it.toBrowserTabState() }
            val selected = entities.firstOrNull { it.isSelected }?.tabId ?: entities.first().tabId
            _selectedNormalTabId.value = selected
        }
        restored = true
    }

    fun activeTab(): BrowserTabState? {
        return if (_isIncognitoMode.value) {
            val id = _selectedIncognitoTabId.value
            _incognitoTabs.value.firstOrNull { it.tabId == id } ?: _incognitoTabs.value.firstOrNull()
        } else {
            val id = _selectedNormalTabId.value
            _normalTabs.value.firstOrNull { it.tabId == id } ?: _normalTabs.value.firstOrNull()
        }
    }

    fun setIncognitoMode(incognito: Boolean) {
        _isIncognitoMode.value = incognito
    }

    fun createTab(
        url: String = "prototype://home",
        title: String = if (url == "prototype://home") "New tab" else url,
        incognito: Boolean = _isIncognitoMode.value,
        parentTabId: String? = null,
        select: Boolean = true,
    ): BrowserTabState {
        val currentList = if (incognito) _incognitoTabs.value else _normalTabs.value
        val tab = BrowserTabState(
            tabId = newTabId(),
            title = if (incognito && url == "prototype://home") "Private tab" else title,
            url = url,
            isIncognito = incognito,
            position = currentList.size,
            parentTabId = parentTabId,
        )
        if (incognito) {
            _incognitoTabs.update { it + tab }
            if (select) {
                _selectedIncognitoTabId.value = tab.tabId
                _isIncognitoMode.value = true
            }
        } else {
            _normalTabs.update { it + tab }
            if (select) {
                _selectedNormalTabId.value = tab.tabId
                _isIncognitoMode.value = false
            }
            scope.launch {
                dbMutex.withLock {
                    tabDao.upsertTab(tab.toEntity(isSelected = select))
                    if (select) tabDao.selectTab(tab.tabId)
                }
            }
        }
        return tab
    }

    fun selectTab(tabId: String) {
        val inc = _incognitoTabs.value.firstOrNull { it.tabId == tabId }
        if (inc != null) {
            _isIncognitoMode.value = true
            _selectedIncognitoTabId.value = tabId
            updateTab(tabId) { it.copy(lastAccessedAt = System.currentTimeMillis()) }
            return
        }
        val norm = _normalTabs.value.firstOrNull { it.tabId == tabId }
        if (norm != null) {
            _isIncognitoMode.value = false
            _selectedNormalTabId.value = tabId
            updateTab(tabId) { it.copy(lastAccessedAt = System.currentTimeMillis()) }
            scope.launch { dbMutex.withLock { tabDao.selectTab(tabId) } }
        }
    }

    fun updateTab(tabId: String, transform: (BrowserTabState) -> BrowserTabState) {
        val isInc = _incognitoTabs.value.any { it.tabId == tabId }
        if (isInc) {
            _incognitoTabs.update { list -> list.map { if (it.tabId == tabId) transform(it) else it } }
        } else {
            var updatedTab: BrowserTabState? = null
            _normalTabs.update { list ->
                list.map {
                    if (it.tabId == tabId) {
                        transform(it).also { u -> updatedTab = u }
                    } else {
                        it
                    }
                }
            }
            updatedTab?.let { tab ->
                val isSelected = _selectedNormalTabId.value == tab.tabId
                scope.launch { dbMutex.withLock { tabDao.upsertTab(tab.toEntity(isSelected = isSelected)) } }
            }
        }
    }

    fun closeTab(tabId: String, onAllIncognitoClosed: () -> Unit = {}) {
        val incIndex = _incognitoTabs.value.indexOfFirst { it.tabId == tabId }
        if (incIndex >= 0) {
            val closed = _incognitoTabs.value[incIndex]
            val wasSelected = _selectedIncognitoTabId.value == tabId
            saveSnapshotAndDestroyWebView(tabId)
            _lastClosedUndo.value = listOf(ClosedTabUndoRecord(closed, wasSelected))
            val remaining = _incognitoTabs.value.filterNot { it.tabId == tabId }
                .mapIndexed { idx, t -> t.copy(position = idx) }
            _incognitoTabs.value = remaining
            if (wasSelected) {
                val parent = closed.parentTabId?.takeIf { pid -> remaining.any { it.tabId == pid } }
                _selectedIncognitoTabId.value = parent ?: remaining.getOrNull(incIndex.coerceAtMost(remaining.lastIndex))?.tabId
            }
            if (remaining.isEmpty()) {
                _isIncognitoMode.value = false
                onAllIncognitoClosed()
            }
            return
        }

        val normIndex = _normalTabs.value.indexOfFirst { it.tabId == tabId }
        if (normIndex >= 0) {
            val closed = _normalTabs.value[normIndex]
            val wasSelected = _selectedNormalTabId.value == tabId
            saveSnapshotAndDestroyWebView(tabId)
            _lastClosedUndo.value = listOf(ClosedTabUndoRecord(closed, wasSelected))
            val remaining = _normalTabs.value.filterNot { it.tabId == tabId }
                .mapIndexed { idx, t -> t.copy(position = idx) }
            _normalTabs.value = remaining
            if (wasSelected) {
                val parent = closed.parentTabId?.takeIf { pid -> remaining.any { it.tabId == pid } }
                _selectedNormalTabId.value = parent ?: remaining.getOrNull(normIndex.coerceAtMost(remaining.lastIndex))?.tabId
            }
            scope.launch {
                tabDao.deleteTab(tabId)
                _selectedNormalTabId.value?.let { tabDao.selectTab(it) }
            }
        }
    }

    fun closeAllTabs(incognito: Boolean, onAllIncognitoClosed: () -> Unit = {}) {
        if (incognito) {
            val closed = _incognitoTabs.value.map { ClosedTabUndoRecord(it, it.tabId == _selectedIncognitoTabId.value) }
            _lastClosedUndo.value = closed
            closed.forEach { saveSnapshotAndDestroyWebView(it.tab.tabId) }
            _incognitoTabs.value = emptyList()
            _selectedIncognitoTabId.value = null
            _isIncognitoMode.value = false
            onAllIncognitoClosed()
        } else {
            val closed = _normalTabs.value.map { ClosedTabUndoRecord(it, it.tabId == _selectedNormalTabId.value) }
            _lastClosedUndo.value = closed
            closed.forEach { saveSnapshotAndDestroyWebView(it.tab.tabId) }
            _normalTabs.value = emptyList()
            _selectedNormalTabId.value = null
            scope.launch { tabDao.deleteAll() }
        }
    }

    fun closeOtherTabs(keepTabId: String, incognito: Boolean) {
        val list = if (incognito) _incognitoTabs.value else _normalTabs.value
        val toClose = list.filter { it.tabId != keepTabId }
        if (toClose.isEmpty()) return
        _lastClosedUndo.value = toClose.map { ClosedTabUndoRecord(it, false) }
        toClose.forEach { saveSnapshotAndDestroyWebView(it.tabId) }
        val kept = list.first { it.tabId == keepTabId }.copy(position = 0)
        if (incognito) {
            _incognitoTabs.value = listOf(kept)
            _selectedIncognitoTabId.value = kept.tabId
        } else {
            _normalTabs.value = listOf(kept)
            _selectedNormalTabId.value = kept.tabId
            scope.launch {
                tabDao.deleteAll()
                tabDao.upsertTab(kept.toEntity(isSelected = true))
            }
        }
    }

    fun undoLastClose() {
        val records = _lastClosedUndo.value
        if (records.isEmpty()) return
        _lastClosedUndo.value = emptyList()
        records.forEach { record ->
            val tab = record.tab
            if (tab.isIncognito) {
                _incognitoTabs.update { list ->
                    (list + tab).sortedBy { it.position }.mapIndexed { i, t -> t.copy(position = i) }
                }
                if (record.wasSelected || _selectedIncognitoTabId.value == null) {
                    _selectedIncognitoTabId.value = tab.tabId
                    _isIncognitoMode.value = true
                }
            } else {
                _normalTabs.update { list ->
                    (list + tab).sortedBy { it.position }.mapIndexed { i, t -> t.copy(position = i) }
                }
                if (record.wasSelected || _selectedNormalTabId.value == null) {
                    _selectedNormalTabId.value = tab.tabId
                    _isIncognitoMode.value = false
                }
                scope.launch {
                    tabDao.upsertTab(tab.toEntity(isSelected = record.wasSelected))
                }
            }
        }
    }

    fun clearUndo() {
        _lastClosedUndo.value = emptyList()
    }

    fun reorderTabs(incognito: Boolean, fromIndex: Int, toIndex: Int) {
        val current = (if (incognito) _incognitoTabs.value else _normalTabs.value).toMutableList()
        if (fromIndex !in current.indices || toIndex !in current.indices || fromIndex == toIndex) return
        val item = current.removeAt(fromIndex)
        current.add(toIndex, item)
        val reindexed = current.mapIndexed { i, t -> t.copy(position = i) }
        if (incognito) {
            _incognitoTabs.value = reindexed
        } else {
            _normalTabs.value = reindexed
            val selectedId = _selectedNormalTabId.value
            scope.launch {
                tabDao.updateTabs(reindexed.map { it.toEntity(isSelected = it.tabId == selectedId) })
            }
        }
    }

    fun duplicateTab(tabId: String): BrowserTabState? {
        val source = (_incognitoTabs.value + _normalTabs.value).firstOrNull { it.tabId == tabId } ?: return null
        return createTab(
            url = source.url,
            title = source.title,
            incognito = source.isIncognito,
            parentTabId = source.tabId,
            select = true,
        )
    }

    fun resetAllForFireButton() {
        webViewPool.values.forEach { runCatching { it.destroy() } }
        webViewPool.clear()
        _incognitoTabs.value = emptyList()
        _selectedIncognitoTabId.value = null
        _isIncognitoMode.value = false
        val fresh = BrowserTabState(tabId = newTabId(), title = "New tab", url = "prototype://home", position = 0)
        _normalTabs.value = listOf(fresh)
        _selectedNormalTabId.value = fresh.tabId
        _lastClosedUndo.value = emptyList()
        scope.launch {
            tabDao.deleteAll()
            tabDao.upsertTab(fresh.toEntity(isSelected = true))
        }
    }

    fun registerWebView(tabId: String, webView: WebView) {
        webViewPool[tabId] = webView
    }

    fun getCachedWebView(tabId: String): WebView? = webViewPool[tabId]

    private fun saveSnapshotAndDestroyWebView(tabId: String) {
        val wv = webViewPool.remove(tabId) ?: return
        suspendAndDestroyWebView(tabId, wv)
    }

    private fun suspendAndDestroyWebView(tabId: String, webView: WebView) {
        val bundle = Bundle()
        runCatching { webView.saveState(bundle) }
        val bytes = bundle.toBytes()
        val scrollY = runCatching { webView.scrollY }.getOrDefault(0)
        updateTab(tabId) { it.copy(savedWebViewState = bytes, scrollY = scrollY) }
        runCatching {
            webView.stopLoading()
            (webView.parent as? android.view.ViewGroup)?.removeView(webView)
            webView.destroy()
        }
    }

    private fun Bundle.toBytes(): ByteArray? {
        val parcel = Parcel.obtain()
        return try {
            parcel.writeBundle(this)
            parcel.marshall()
        } catch (_: Throwable) {
            null
        } finally {
            parcel.recycle()
        }
    }

    fun bytesToBundle(bytes: ByteArray?): Bundle? {
        if (bytes == null || bytes.isEmpty()) return null
        val parcel = Parcel.obtain()
        return try {
            parcel.unmarshall(bytes, 0, bytes.size)
            parcel.setDataPosition(0)
            parcel.readBundle(WebView::class.java.classLoader)
        } catch (_: Throwable) {
            null
        } finally {
            parcel.recycle()
        }
    }
}
