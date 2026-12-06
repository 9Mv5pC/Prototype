package com.prototype.browser.security

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.prototype.browser.data.db.SecurityLogDao
import com.prototype.browser.data.db.SecurityLogEntity
import com.prototype.browser.data.db.VaultDao
import com.prototype.browser.data.prefs.AppSettings
import com.prototype.browser.data.prefs.SettingsDataStore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class SecurityPosture(val label: String) {
    PROTECTED("Protected"),
    NEEDS_ATTENTION("Needs attention"),
    AT_RISK("At risk"),
}

data class SecurityCheckItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val passed: Boolean,
    val fixLabel: String? = null,
)

data class SecurityCenterUiState(
    val score: Int = 0,
    val posture: SecurityPosture = SecurityPosture.NEEDS_ATTENTION,
    val checks: List<SecurityCheckItem> = emptyList(),
    val logs: List<SecurityLogEntity> = emptyList(),
    val checking: Boolean = false,
    val lastCheckedAt: Long = 0L,
    val privateDnsLabel: String = "",
)

@HiltViewModel
class SecurityCenterViewModel @Inject constructor(
    private val settingsDataStore: SettingsDataStore,
    private val securityLogDao: SecurityLogDao,
    private val vaultDao: VaultDao,
    private val dnsStatusInspector: DnsStatusInspector,
) : ViewModel() {

    private val _checking = MutableStateFlow(false)
    private val _dnsStatus = MutableStateFlow(dnsStatusInspector.getSystemPrivateDnsStatus())

    private val sevenDaysAgo: Long get() = System.currentTimeMillis() - 7L * 24L * 3_600_000L

    val uiState: StateFlow<SecurityCenterUiState> = combine(
        settingsDataStore.settingsFlow,
        securityLogDao.observeSince(sevenDaysAgo),
        vaultDao.observeAll(),
        _checking,
        _dnsStatus,
    ) { settings, logs, vault, checking, dns ->
        val (score, checks) = evaluateChecks(settings, vault.isNotEmpty(), dns)
        val posture = when {
            score >= 80 -> SecurityPosture.PROTECTED
            score >= 50 -> SecurityPosture.NEEDS_ATTENTION
            else -> SecurityPosture.AT_RISK
        }
        SecurityCenterUiState(
            score = score,
            posture = posture,
            checks = checks,
            logs = logs,
            checking = checking,
            lastCheckedAt = settings.lastSecurityCheckupAt,
            privateDnsLabel = dns.label,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SecurityCenterUiState(),
    )

    fun runCheckup() {
        viewModelScope.launch {
            _checking.value = true
            _dnsStatus.value = dnsStatusInspector.getSystemPrivateDnsStatus()
            delay(850)
            settingsDataStore.update { it.copy(lastSecurityCheckupAt = System.currentTimeMillis()) }
            _checking.value = false
        }
    }

    fun applyOneTapFix(checkId: String) {
        viewModelScope.launch {
            settingsDataStore.update { s ->
                when (checkId) {
                    "app_lock" -> s.copy(appLockEnabled = true)
                    "https_only" -> s.copy(httpsOnly = true)
                    "safe_browsing" -> s.copy(safeBrowsingEnabled = true)
                    "trackers" -> s.copy(blockTrackers = true, blockAds = true)
                    else -> s
                }
            }
        }
    }

    fun clearLogs() {
        viewModelScope.launch { securityLogDao.deleteAll() }
    }

    fun exportLogsText(): String {
        return uiState.value.logs.joinToString("\n") {
            "${it.timestamp} | ${it.category} | ${it.domain} | ${it.detail}"
        }
    }

    companion object {
        fun evaluateChecks(
            settings: AppSettings,
            hasVaultCredentials: Boolean,
            dnsStatus: PrivateDnsStatus,
        ): Pair<Int, List<SecurityCheckItem>> {
            val checks = listOf(
                SecurityCheckItem(
                    id = "trackers",
                    title = "Tracker & ad blocking",
                    subtitle = if (settings.blockTrackers) "Active on all websites" else "Disabled",
                    passed = settings.blockTrackers,
                    fixLabel = if (!settings.blockTrackers) "Enable" else null,
                ),
                SecurityCheckItem(
                    id = "safe_browsing",
                    title = "WebView Safe Browsing",
                    subtitle = if (settings.safeBrowsingEnabled) "Phishing & malware warnings active" else "Disabled",
                    passed = settings.safeBrowsingEnabled,
                    fixLabel = if (!settings.safeBrowsingEnabled) "Turn on" else null,
                ),
                SecurityCheckItem(
                    id = "https_only",
                    title = "HTTPS-only mode",
                    subtitle = if (settings.httpsOnly) "All connections upgraded to HTTPS" else "Upgrades opportunistically with HTTP fallback",
                    passed = settings.httpsOnly,
                    fixLabel = if (!settings.httpsOnly) "Turn on HTTPS-only" else null,
                ),
                SecurityCheckItem(
                    id = "app_lock",
                    title = "App Lock (Biometric / PIN)",
                    subtitle = if (settings.appLockEnabled) "Enabled (${settings.appLockTimeoutSeconds}s timeout)" else "Off",
                    passed = settings.appLockEnabled,
                    fixLabel = if (!settings.appLockEnabled) "Enable App Lock" else null,
                ),
                SecurityCheckItem(
                    id = "private_dns",
                    title = "System Private DNS",
                    subtitle = dnsStatus.label,
                    passed = dnsStatus.active,
                ),
                SecurityCheckItem(
                    id = "vault",
                    title = "Encrypted Passwords Vault",
                    subtitle = if (hasVaultCredentials) "Active with Keystore AES-256-GCM" else "Ready (no saved entries yet)",
                    passed = hasVaultCredentials,
                ),
            )
            val weights = mapOf(
                "trackers" to 25,
                "safe_browsing" to 25,
                "https_only" to 20,
                "app_lock" to 15,
                "private_dns" to 10,
                "vault" to 5,
            )
            val score = checks.sumOf { if (it.passed) weights[it.id] ?: 0 else 0 }
            return score to checks
        }
    }
}
