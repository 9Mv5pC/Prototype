package com.prototype.browser.settings

import android.app.LocaleManager
import android.content.Context
import android.os.Build
import android.os.LocaleList
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.prototype.browser.data.crypto.KeystoreCryptoManager
import com.prototype.browser.data.db.ProfileDao
import com.prototype.browser.data.db.ProfileEntity
import com.prototype.browser.data.db.VaultDao
import com.prototype.browser.data.prefs.AppSettings
import com.prototype.browser.data.prefs.SettingsDataStore
import com.prototype.browser.security.DnsStatusInspector
import com.prototype.browser.security.SecurityCenterViewModel
import com.prototype.browser.security.SecurityPosture
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject

enum class SettingsCategory(val title: String, val subtitle: String) {
    PRIVACY_SECURITY("Privacy & Security", "Trackers, HTTPS-only, App Lock, permissions"),
    SEARCH("Search", "Default search engine and homepage"),
    TABS("Tabs", "Tab opening and incognito behavior"),
    DOWNLOADS("Downloads", "Save location, Wi-Fi only, ZIP default"),
    APPEARANCE("Appearance", "Theme, accent color, text size, address bar"),
    ACCESSIBILITY("Accessibility", "App font scale, zoom, high contrast"),
    NOTIFICATIONS("Notifications", "Download progress and security alerts"),
    LANGUAGES("Languages", "English & Bangla app language"),
    ADVANCED("Advanced", "Fumux terminal, developer options, reset"),
    ABOUT("About", "Version, open source licenses, policies"),
}

data class SettingsSearchEntry(
    val category: SettingsCategory,
    val title: String,
    val subtitle: String,
    val synonyms: String = "",
)

data class SettingsUiState(
    val settings: AppSettings = AppSettings(),
    val profileName: String = "Alex Khan",
    val profileStatus: String = "",
    val securityScore: Int = 50,
    val securityPosture: SecurityPosture = SecurityPosture.NEEDS_ATTENTION,
    val recentlyChangedHint: String? = null,
    val currentLanguageTag: String = "en",
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settingsDataStore: SettingsDataStore,
    private val profileDao: ProfileDao,
    private val vaultDao: VaultDao,
    private val dnsStatusInspector: DnsStatusInspector,
    private val cryptoManager: KeystoreCryptoManager,
) : ViewModel() {

    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true }
    private val _recentHint = MutableStateFlow<String?>(null)
    private val _langTag = MutableStateFlow(readCurrentLanguageTag())

    val uiState: StateFlow<SettingsUiState> = combine(
        settingsDataStore.settingsFlow,
        profileDao.observeProfile(),
        vaultDao.observeAll(),
        _recentHint,
        _langTag,
    ) { settings, profileEntity, vault, hint, lang ->
        val p = profileEntity ?: ProfileEntity()
        val (score, _) = SecurityCenterViewModel.evaluateChecks(
            settings = settings,
            hasVaultCredentials = vault.isNotEmpty(),
            dnsStatus = dnsStatusInspector.getSystemPrivateDnsStatus(),
        )
        val posture = when {
            score >= 80 -> SecurityPosture.PROTECTED
            score >= 50 -> SecurityPosture.NEEDS_ATTENTION
            else -> SecurityPosture.AT_RISK
        }
        SettingsUiState(
            settings = settings,
            profileName = p.displayName,
            profileStatus = p.statusText,
            securityScore = score,
            securityPosture = posture,
            recentlyChangedHint = hint,
            currentLanguageTag = lang,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    fun updateSettings(label: String, transform: (AppSettings) -> AppSettings) {
        _recentHint.value = label
        viewModelScope.launch {
            settingsDataStore.update(transform)
        }
    }

    fun resetCategory(category: SettingsCategory) {
        _recentHint.value = "Reset ${category.title}"
        val d = AppSettings()
        viewModelScope.launch {
            settingsDataStore.update { s ->
                when (category) {
                    SettingsCategory.PRIVACY_SECURITY -> s.copy(
                        blockTrackers = d.blockTrackers,
                        blockAds = d.blockAds,
                        httpsOnly = d.httpsOnly,
                        clearDataOnExit = d.clearDataOnExit,
                        safeBrowsingEnabled = d.safeBrowsingEnabled,
                        appLockEnabled = d.appLockEnabled,
                        appLockTimeoutSeconds = d.appLockTimeoutSeconds,
                        breachCheckOptIn = d.breachCheckOptIn,
                    )
                    SettingsCategory.SEARCH -> s.copy(searchEngineId = d.searchEngineId, homepageUrl = d.homepageUrl)
                    SettingsCategory.TABS -> s.copy(openLinksInNewTab = d.openLinksInNewTab, incognitoBannerDismissed = false)
                    SettingsCategory.DOWNLOADS -> s.copy(
                        askWhereToSave = d.askWhereToSave,
                        wifiOnlyDownloads = d.wifiOnlyDownloads,
                        zipByDefault = d.zipByDefault,
                        downloadQualityDefault = d.downloadQualityDefault,
                        downloadFormatDefault = d.downloadFormatDefault,
                    )
                    SettingsCategory.APPEARANCE -> s.copy(
                        themeMode = d.themeMode,
                        accentIndex = d.accentIndex,
                        textZoomPercent = d.textZoomPercent,
                        addressBarBottom = d.addressBarBottom,
                    )
                    SettingsCategory.ACCESSIBILITY -> s.copy(fontScale = d.fontScale, forceZoom = d.forceZoom, highContrast = d.highContrast)
                    SettingsCategory.NOTIFICATIONS -> s.copy(notifyDownloads = d.notifyDownloads, notifySecurityAlerts = d.notifySecurityAlerts)
                    SettingsCategory.LANGUAGES -> s
                    SettingsCategory.ADVANCED -> s.copy(webViewDebugEnabled = d.webViewDebugEnabled, siteExtractorsEnabled = d.siteExtractorsEnabled)
                    SettingsCategory.ABOUT -> s
                }
            }
        }
    }

    fun resetAllSettings() {
        _recentHint.value = "All settings reset"
        viewModelScope.launch { settingsDataStore.resetToDefaults() }
    }

    fun setAppLanguage(tag: String) {
        _langTag.value = tag
        _recentHint.value = "Language"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.getSystemService(LocaleManager::class.java)?.applicationLocales =
                LocaleList.forLanguageTags(tag)
        }
    }

    private fun readCurrentLanguageTag(): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val list = context.getSystemService(LocaleManager::class.java)?.applicationLocales
            val tag = list?.takeIf { !it.isEmpty }?.get(0)?.language
            if (!tag.isNullOrBlank()) return tag
        }
        return "en"
    }

    fun exportEncryptedSettings(): String {
        val raw = json.encodeToString(uiState.value.settings)
        return cryptoManager.encryptString(raw)
    }

    fun importEncryptedSettings(payload: String): Boolean {
        return runCatching {
            val raw = cryptoManager.decryptString(payload)
            val decoded = json.decodeFromString<AppSettings>(raw)
            viewModelScope.launch { settingsDataStore.update { decoded } }
            true
        }.getOrDefault(false)
    }

    companion object {
        fun searchCatalog(settings: AppSettings): List<SettingsSearchEntry> = listOf(
            SettingsSearchEntry(SettingsCategory.PRIVACY_SECURITY, "Block trackers", if (settings.blockTrackers) "On" else "Off", "privacy tracking"),
            SettingsSearchEntry(SettingsCategory.PRIVACY_SECURITY, "Block ads", if (settings.blockAds) "On" else "Off", "advertisements"),
            SettingsSearchEntry(SettingsCategory.PRIVACY_SECURITY, "HTTPS-only mode", if (settings.httpsOnly) "On" else "Off", "ssl encryption"),
            SettingsSearchEntry(SettingsCategory.PRIVACY_SECURITY, "Clear data on exit", if (settings.clearDataOnExit) "On" else "Off", "fire exit wipe"),
            SettingsSearchEntry(SettingsCategory.PRIVACY_SECURITY, "App Lock", if (settings.appLockEnabled) "Enabled" else "Off", "biometric fingerprint pin"),
            SettingsSearchEntry(SettingsCategory.PRIVACY_SECURITY, "Security Center", "Score & 7-day log", "audit checkup"),
            SettingsSearchEntry(SettingsCategory.SEARCH, "Default search engine", settings.searchEngineId, "duckduckgo startpage brave qwant"),
            SettingsSearchEntry(SettingsCategory.SEARCH, "Homepage", settings.homepageUrl, "start page"),
            SettingsSearchEntry(SettingsCategory.TABS, "Open links in new tab", if (settings.openLinksInNewTab) "On" else "Off", "tabs background"),
            SettingsSearchEntry(SettingsCategory.DOWNLOADS, "Ask where to save", if (settings.askWhereToSave) "On" else "Off", "folder picker"),
            SettingsSearchEntry(SettingsCategory.DOWNLOADS, "ZIP by default", if (settings.zipByDefault) "On" else "Off", "archive pack"),
            SettingsSearchEntry(SettingsCategory.DOWNLOADS, "Wi-Fi only", if (settings.wifiOnlyDownloads) "On" else "Off", "metered data"),
            SettingsSearchEntry(SettingsCategory.APPEARANCE, "Theme", settings.themeMode, "dark light system"),
            SettingsSearchEntry(SettingsCategory.APPEARANCE, "Accent color", "Swatch ${settings.accentIndex + 1}", "blue teal indigo green orange"),
            SettingsSearchEntry(SettingsCategory.APPEARANCE, "Text size", "${settings.textZoomPercent}%", "zoom font size"),
            SettingsSearchEntry(SettingsCategory.APPEARANCE, "Address bar position", if (settings.addressBarBottom) "Bottom" else "Top", "toolbar omnibar"),
            SettingsSearchEntry(SettingsCategory.ACCESSIBILITY, "App font scale", "${(settings.fontScale * 100).toInt()}%", "talkback large text"),
            SettingsSearchEntry(SettingsCategory.ACCESSIBILITY, "Force enable zoom", if (settings.forceZoom) "On" else "Off", "pinch zoom"),
            SettingsSearchEntry(SettingsCategory.NOTIFICATIONS, "Download notifications", if (settings.notifyDownloads) "On" else "Off", "alerts"),
            SettingsSearchEntry(SettingsCategory.LANGUAGES, "Language", "English / Bangla", "bn locale translation"),
            SettingsSearchEntry(SettingsCategory.ADVANCED, "Fumux · Built-in Linux terminal", "Terminal workspace", "shell cli"),
            SettingsSearchEntry(SettingsCategory.ADVANCED, "Make default browser", "System browser role", "default app"),
            SettingsSearchEntry(SettingsCategory.ADVANCED, "Export / Import settings", "Encrypted JSON backup", "backup restore"),
            SettingsSearchEntry(SettingsCategory.ADVANCED, "Reset all settings", "Restore defaults", "factory reset"),
            SettingsSearchEntry(SettingsCategory.ABOUT, "Open source licenses", "Apache 2.0, BSD, MIT", "notice attribution"),
        )
    }
}
