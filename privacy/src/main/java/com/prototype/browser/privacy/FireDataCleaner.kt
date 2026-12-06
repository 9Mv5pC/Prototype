package com.prototype.browser.privacy

import android.content.Context
import android.webkit.CookieManager
import android.webkit.WebStorage
import com.prototype.browser.data.db.DownloadDao
import com.prototype.browser.data.db.HistoryDao
import com.prototype.browser.data.db.TrackerStatsDao
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

data class FireClearSelection(
    val clearTabs: Boolean = true,
    val clearHistory: Boolean = true,
    val clearCookies: Boolean = true,
    val clearSiteData: Boolean = true,
    val clearDownloadsList: Boolean = true,
)

@Singleton
class FireDataCleaner @Inject constructor(
    @ApplicationContext private val context: Context,
    private val historyDao: HistoryDao,
    private val trackerStatsDao: TrackerStatsDao,
    private val downloadDao: DownloadDao,
    private val httpsUpgrader: HttpsUpgrader,
) {
    suspend fun clear(selection: FireClearSelection, onResetTabs: () -> Unit) {
        if (selection.clearTabs) {
            withContext(Dispatchers.Main) {
                onResetTabs()
            }
        }
        if (selection.clearHistory) {
            withContext(Dispatchers.IO) {
                historyDao.deleteAll()
            }
        }
        if (selection.clearCookies) {
            withContext(Dispatchers.Main) {
                removeAllCookiesAsync()
            }
        }
        if (selection.clearSiteData) {
            withContext(Dispatchers.Main) {
                runCatching { WebStorage.getInstance().deleteAllData() }
            }
            withContext(Dispatchers.IO) {
                runCatching { context.cacheDir.deleteRecursively() }
                httpsUpgrader.clearFailedCache()
            }
        }
        if (selection.clearDownloadsList) {
            withContext(Dispatchers.IO) {
                downloadDao.deleteCompleted()
            }
        }
        withContext(Dispatchers.IO) {
            trackerStatsDao.deleteAll()
        }
    }

    private suspend fun removeAllCookiesAsync() {
        suspendCancellableCoroutine { cont ->
            runCatching {
                val cm = CookieManager.getInstance()
                cm.removeAllCookies {
                    cm.flush()
                    if (cont.isActive) cont.resume(Unit)
                }
            }.onFailure {
                if (cont.isActive) cont.resume(Unit)
            }
        }
    }
}
