package com.prototype.browser.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import javax.inject.Inject
import javax.inject.Singleton

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "prototype_settings",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

@Serializable
data class AppSettings(
    val themeMode: String = "SYSTEM", // LIGHT, DARK, SYSTEM
    val accentIndex: Int = 0,
    val addressBarBottom: Boolean = false,
    val textZoomPercent: Int = 100,
    val fontScale: Float = 1.0f,
    val forceZoom: Boolean = false,
    val highContrast: Boolean = false,
    val searchEngineId: String = "duckduckgo",
    val homepageUrl: String = "prototype://home",
    val openLinksInNewTab: Boolean = true,
    val blockTrackers: Boolean = true,
    val blockAds: Boolean = true,
    val httpsOnly: Boolean = false,
    val clearDataOnExit: Boolean = false,
    val askWhereToSave: Boolean = false,
    val wifiOnlyDownloads: Boolean = false,
    val zipByDefault: Boolean = false,
    val downloadQualityDefault: String = "1080p",
    val downloadFormatDefault: String = "MP4",
    val appLockEnabled: Boolean = false,
    val appLockTimeoutSeconds: Int = 60,
    val lockIncognito: Boolean = false,
    val lockVault: Boolean = true,
    val lockDownloads: Boolean = false,
    val lockBookmarks: Boolean = false,
    val safeBrowsingEnabled: Boolean = true,
    val onboardingCompleted: Boolean = false,
    val incognitoBannerDismissed: Boolean = false,
    val downloadNoticeAccepted: Boolean = false,
    val breachCheckOptIn: Boolean = false,
    val notifyDownloads: Boolean = true,
    val notifySecurityAlerts: Boolean = true,
    val webViewDebugEnabled: Boolean = false,
    val lastSecurityCheckupAt: Long = 0L,
    val lastBlocklistUpdatedAt: Long = 0L,
    val siteExtractorsEnabled: Boolean = false,
)

@Singleton
class SettingsDataStore @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_INDEX = intPreferencesKey("accent_index")
        val ADDRESS_BAR_BOTTOM = booleanPreferencesKey("address_bar_bottom")
        val TEXT_ZOOM_PERCENT = intPreferencesKey("text_zoom_percent")
        val FONT_SCALE = intPreferencesKey("font_scale_pct")
        val FORCE_ZOOM = booleanPreferencesKey("force_zoom")
        val HIGH_CONTRAST = booleanPreferencesKey("high_contrast")
        val SEARCH_ENGINE = stringPreferencesKey("search_engine")
        val HOMEPAGE = stringPreferencesKey("homepage")
        val OPEN_IN_NEW_TAB = booleanPreferencesKey("open_in_new_tab")
        val BLOCK_TRACKERS = booleanPreferencesKey("block_trackers")
        val BLOCK_ADS = booleanPreferencesKey("block_ads")
        val HTTPS_ONLY = booleanPreferencesKey("https_only")
        val CLEAR_ON_EXIT = booleanPreferencesKey("clear_on_exit")
        val ASK_SAVE = booleanPreferencesKey("ask_save")
        val WIFI_ONLY = booleanPreferencesKey("wifi_only")
        val ZIP_DEFAULT = booleanPreferencesKey("zip_default")
        val DL_QUALITY = stringPreferencesKey("dl_quality")
        val DL_FORMAT = stringPreferencesKey("dl_format")
        val APP_LOCK = booleanPreferencesKey("app_lock")
        val APP_LOCK_TIMEOUT = intPreferencesKey("app_lock_timeout")
        val LOCK_INCOGNITO = booleanPreferencesKey("lock_incognito")
        val LOCK_VAULT = booleanPreferencesKey("lock_vault")
        val LOCK_DOWNLOADS = booleanPreferencesKey("lock_downloads")
        val LOCK_BOOKMARKS = booleanPreferencesKey("lock_bookmarks")
        val SAFE_BROWSING = booleanPreferencesKey("safe_browsing")
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val INCOGNITO_BANNER_DISMISSED = booleanPreferencesKey("incognito_banner_dismissed")
        val DL_NOTICE_ACCEPTED = booleanPreferencesKey("dl_notice_accepted")
        val BREACH_CHECK_OPT_IN = booleanPreferencesKey("breach_check_opt_in")
        val NOTIFY_DOWNLOADS = booleanPreferencesKey("notify_downloads")
        val NOTIFY_SECURITY = booleanPreferencesKey("notify_security")
        val WEBVIEW_DEBUG = booleanPreferencesKey("webview_debug")
        val LAST_CHECKUP = longPreferencesKey("last_checkup")
        val LAST_BLOCKLIST_UPDATE = longPreferencesKey("last_blocklist_update")
        val SITE_EXTRACTORS = booleanPreferencesKey("site_extractors")
    }

    val settingsFlow: Flow<AppSettings> = context.settingsDataStore.data.map { p ->
        AppSettings(
            themeMode = p[Keys.THEME_MODE] ?: "SYSTEM",
            accentIndex = p[Keys.ACCENT_INDEX] ?: 0,
            addressBarBottom = p[Keys.ADDRESS_BAR_BOTTOM] ?: false,
            textZoomPercent = p[Keys.TEXT_ZOOM_PERCENT] ?: 100,
            fontScale = (p[Keys.FONT_SCALE] ?: 100) / 100f,
            forceZoom = p[Keys.FORCE_ZOOM] ?: false,
            highContrast = p[Keys.HIGH_CONTRAST] ?: false,
            searchEngineId = p[Keys.SEARCH_ENGINE] ?: "duckduckgo",
            homepageUrl = p[Keys.HOMEPAGE] ?: "prototype://home",
            openLinksInNewTab = p[Keys.OPEN_IN_NEW_TAB] ?: true,
            blockTrackers = p[Keys.BLOCK_TRACKERS] ?: true,
            blockAds = p[Keys.BLOCK_ADS] ?: true,
            httpsOnly = p[Keys.HTTPS_ONLY] ?: false,
            clearDataOnExit = p[Keys.CLEAR_ON_EXIT] ?: false,
            askWhereToSave = p[Keys.ASK_SAVE] ?: false,
            wifiOnlyDownloads = p[Keys.WIFI_ONLY] ?: false,
            zipByDefault = p[Keys.ZIP_DEFAULT] ?: false,
            downloadQualityDefault = p[Keys.DL_QUALITY] ?: "1080p",
            downloadFormatDefault = p[Keys.DL_FORMAT] ?: "MP4",
            appLockEnabled = p[Keys.APP_LOCK] ?: false,
            appLockTimeoutSeconds = p[Keys.APP_LOCK_TIMEOUT] ?: 60,
            lockIncognito = p[Keys.LOCK_INCOGNITO] ?: false,
            lockVault = p[Keys.LOCK_VAULT] ?: true,
            lockDownloads = p[Keys.LOCK_DOWNLOADS] ?: false,
            lockBookmarks = p[Keys.LOCK_BOOKMARKS] ?: false,
            safeBrowsingEnabled = p[Keys.SAFE_BROWSING] ?: true,
            onboardingCompleted = p[Keys.ONBOARDING_DONE] ?: false,
            incognitoBannerDismissed = p[Keys.INCOGNITO_BANNER_DISMISSED] ?: false,
            downloadNoticeAccepted = p[Keys.DL_NOTICE_ACCEPTED] ?: false,
            breachCheckOptIn = p[Keys.BREACH_CHECK_OPT_IN] ?: false,
            notifyDownloads = p[Keys.NOTIFY_DOWNLOADS] ?: true,
            notifySecurityAlerts = p[Keys.NOTIFY_SECURITY] ?: true,
            webViewDebugEnabled = p[Keys.WEBVIEW_DEBUG] ?: false,
            lastSecurityCheckupAt = p[Keys.LAST_CHECKUP] ?: 0L,
            lastBlocklistUpdatedAt = p[Keys.LAST_BLOCKLIST_UPDATE] ?: 0L,
            siteExtractorsEnabled = p[Keys.SITE_EXTRACTORS] ?: false,
        )
    }

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        context.settingsDataStore.edit { p ->
            val current = AppSettings(
                themeMode = p[Keys.THEME_MODE] ?: "SYSTEM",
                accentIndex = p[Keys.ACCENT_INDEX] ?: 0,
                addressBarBottom = p[Keys.ADDRESS_BAR_BOTTOM] ?: false,
                textZoomPercent = p[Keys.TEXT_ZOOM_PERCENT] ?: 100,
                fontScale = (p[Keys.FONT_SCALE] ?: 100) / 100f,
                forceZoom = p[Keys.FORCE_ZOOM] ?: false,
                highContrast = p[Keys.HIGH_CONTRAST] ?: false,
                searchEngineId = p[Keys.SEARCH_ENGINE] ?: "duckduckgo",
                homepageUrl = p[Keys.HOMEPAGE] ?: "prototype://home",
                openLinksInNewTab = p[Keys.OPEN_IN_NEW_TAB] ?: true,
                blockTrackers = p[Keys.BLOCK_TRACKERS] ?: true,
                blockAds = p[Keys.BLOCK_ADS] ?: true,
                httpsOnly = p[Keys.HTTPS_ONLY] ?: false,
                clearDataOnExit = p[Keys.CLEAR_ON_EXIT] ?: false,
                askWhereToSave = p[Keys.ASK_SAVE] ?: false,
                wifiOnlyDownloads = p[Keys.WIFI_ONLY] ?: false,
                zipByDefault = p[Keys.ZIP_DEFAULT] ?: false,
                downloadQualityDefault = p[Keys.DL_QUALITY] ?: "1080p",
                downloadFormatDefault = p[Keys.DL_FORMAT] ?: "MP4",
                appLockEnabled = p[Keys.APP_LOCK] ?: false,
                appLockTimeoutSeconds = p[Keys.APP_LOCK_TIMEOUT] ?: 60,
                lockIncognito = p[Keys.LOCK_INCOGNITO] ?: false,
                lockVault = p[Keys.LOCK_VAULT] ?: true,
                lockDownloads = p[Keys.LOCK_DOWNLOADS] ?: false,
                lockBookmarks = p[Keys.LOCK_BOOKMARKS] ?: false,
                safeBrowsingEnabled = p[Keys.SAFE_BROWSING] ?: true,
                onboardingCompleted = p[Keys.ONBOARDING_DONE] ?: false,
                incognitoBannerDismissed = p[Keys.INCOGNITO_BANNER_DISMISSED] ?: false,
                downloadNoticeAccepted = p[Keys.DL_NOTICE_ACCEPTED] ?: false,
                breachCheckOptIn = p[Keys.BREACH_CHECK_OPT_IN] ?: false,
                notifyDownloads = p[Keys.NOTIFY_DOWNLOADS] ?: true,
                notifySecurityAlerts = p[Keys.NOTIFY_SECURITY] ?: true,
                webViewDebugEnabled = p[Keys.WEBVIEW_DEBUG] ?: false,
                lastSecurityCheckupAt = p[Keys.LAST_CHECKUP] ?: 0L,
                lastBlocklistUpdatedAt = p[Keys.LAST_BLOCKLIST_UPDATE] ?: 0L,
                siteExtractorsEnabled = p[Keys.SITE_EXTRACTORS] ?: false,
            )
            val next = transform(current)
            p[Keys.THEME_MODE] = next.themeMode
            p[Keys.ACCENT_INDEX] = next.accentIndex
            p[Keys.ADDRESS_BAR_BOTTOM] = next.addressBarBottom
            p[Keys.TEXT_ZOOM_PERCENT] = next.textZoomPercent
            p[Keys.FONT_SCALE] = (next.fontScale * 100f).toInt().coerceIn(85, 140)
            p[Keys.FORCE_ZOOM] = next.forceZoom
            p[Keys.HIGH_CONTRAST] = next.highContrast
            p[Keys.SEARCH_ENGINE] = next.searchEngineId
            p[Keys.HOMEPAGE] = next.homepageUrl
            p[Keys.OPEN_IN_NEW_TAB] = next.openLinksInNewTab
            p[Keys.BLOCK_TRACKERS] = next.blockTrackers
            p[Keys.BLOCK_ADS] = next.blockAds
            p[Keys.HTTPS_ONLY] = next.httpsOnly
            p[Keys.CLEAR_ON_EXIT] = next.clearDataOnExit
            p[Keys.ASK_SAVE] = next.askWhereToSave
            p[Keys.WIFI_ONLY] = next.wifiOnlyDownloads
            p[Keys.ZIP_DEFAULT] = next.zipByDefault
            p[Keys.DL_QUALITY] = next.downloadQualityDefault
            p[Keys.DL_FORMAT] = next.downloadFormatDefault
            p[Keys.APP_LOCK] = next.appLockEnabled
            p[Keys.APP_LOCK_TIMEOUT] = next.appLockTimeoutSeconds
            p[Keys.LOCK_INCOGNITO] = next.lockIncognito
            p[Keys.LOCK_VAULT] = next.lockVault
            p[Keys.LOCK_DOWNLOADS] = next.lockDownloads
            p[Keys.LOCK_BOOKMARKS] = next.lockBookmarks
            p[Keys.SAFE_BROWSING] = next.safeBrowsingEnabled
            p[Keys.ONBOARDING_DONE] = next.onboardingCompleted
            p[Keys.INCOGNITO_BANNER_DISMISSED] = next.incognitoBannerDismissed
            p[Keys.DL_NOTICE_ACCEPTED] = next.downloadNoticeAccepted
            p[Keys.BREACH_CHECK_OPT_IN] = next.breachCheckOptIn
            p[Keys.NOTIFY_DOWNLOADS] = next.notifyDownloads
            p[Keys.NOTIFY_SECURITY] = next.notifySecurityAlerts
            p[Keys.WEBVIEW_DEBUG] = next.webViewDebugEnabled
            p[Keys.LAST_CHECKUP] = next.lastSecurityCheckupAt
            p[Keys.LAST_BLOCKLIST_UPDATE] = next.lastBlocklistUpdatedAt
            p[Keys.SITE_EXTRACTORS] = next.siteExtractorsEnabled
        }
    }

    suspend fun resetToDefaults() {
        context.settingsDataStore.edit { it.clear() }
    }
}
