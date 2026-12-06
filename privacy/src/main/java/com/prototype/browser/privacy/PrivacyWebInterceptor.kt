package com.prototype.browser.privacy

import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import com.prototype.browser.data.db.SecurityLogDao
import com.prototype.browser.data.db.SecurityLogEntity
import com.prototype.browser.data.db.TrackerStatsDao
import com.prototype.browser.data.prefs.AppSettings
import com.prototype.browser.data.prefs.SettingsDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.ByteArrayInputStream
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PrivacyWebInterceptor @Inject constructor(
    private val blocklistEngine: TrackerBlocklistEngine,
    private val httpsUpgrader: HttpsUpgrader,
    private val trackerStatsDao: TrackerStatsDao,
    private val securityLogDao: SecurityLogDao,
    private val settingsDataStore: SettingsDataStore,
) : WebRequestInterceptor {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var currentSettings: AppSettings = AppSettings()

    init {
        scope.launch {
            settingsDataStore.settingsFlow.collect { currentSettings = it }
        }
    }

    override fun shouldIntercept(
        request: WebResourceRequest,
        documentUrl: String?,
        tabId: String,
    ): WebResourceResponse? {
        if (request.isForMainFrame) return null
        val url = request.url?.toString() ?: return null
        val verdict = blocklistEngine.evaluate(
            requestUrl = url,
            documentUrl = documentUrl,
            blockTrackers = currentSettings.blockTrackers,
            blockAds = currentSettings.blockAds,
        )
        return when (verdict) {
            TrackerVerdict.Allow -> null
            is TrackerVerdict.Block -> {
                val today = LocalDate.now().toString()
                val estBytes = if (verdict.isAd) 24_576L else 14_336L
                scope.launch {
                    trackerStatsDao.increment(
                        dateIso = today,
                        trackers = if (verdict.isAd) 0 else 1,
                        ads = if (verdict.isAd) 1 else 0,
                        bytesSaved = estBytes,
                        httpsUpgrades = 0,
                    )
                    securityLogDao.insert(
                        SecurityLogEntity(
                            category = if (verdict.isAd) "AD_BLOCKED" else "TRACKER_BLOCKED",
                            domain = DomainUtils.extractHost(url).orEmpty(),
                            detail = "${verdict.rule.entity} (${verdict.rule.category})",
                            timestamp = System.currentTimeMillis(),
                        ),
                    )
                }
                WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
            }
        }
    }

    override fun upgradeUrlIfNeeded(url: String, httpsOnly: Boolean): String? {
        val upgraded = httpsUpgrader.upgradeIfEligible(url, httpsOnly)
        if (upgraded != null) {
            val today = LocalDate.now().toString()
            scope.launch {
                trackerStatsDao.increment(
                    dateIso = today,
                    trackers = 0,
                    ads = 0,
                    bytesSaved = 0L,
                    httpsUpgrades = 1,
                )
            }
        }
        return upgraded
    }

    override fun onHttpsUpgradeFailed(url: String) {
        httpsUpgrader.markHttpsFailed(url)
    }

    override fun onSafeBrowsingThreat(url: String, threatType: Int) {
        scope.launch {
            securityLogDao.insert(
                SecurityLogEntity(
                    category = "SAFE_BROWSING_BLOCKED",
                    domain = DomainUtils.extractHost(url).orEmpty(),
                    detail = "Safe Browsing threat code $threatType",
                    timestamp = System.currentTimeMillis(),
                ),
            )
        }
    }
}
