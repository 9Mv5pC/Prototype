package com.prototype.browser.profile

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.prototype.browser.data.crypto.KeystoreCryptoManager
import com.prototype.browser.data.db.ProfileDao
import com.prototype.browser.data.db.ProfileEntity
import com.prototype.browser.data.db.VaultDao
import com.prototype.browser.data.prefs.SettingsDataStore
import com.prototype.browser.security.DnsStatusInspector
import com.prototype.browser.security.SecurityCenterViewModel
import com.prototype.browser.security.SecurityCheckItem
import com.prototype.browser.security.SecurityPosture
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import javax.inject.Inject

data class ProfileUiState(
    val profile: ProfileEntity = ProfileEntity(),
    val initials: String = "AK",
    val securityScore: Int = 50,
    val securityPosture: SecurityPosture = SecurityPosture.NEEDS_ATTENTION,
    val topIssues: List<SecurityCheckItem> = emptyList(),
    val appLockEnabled: Boolean = false,
)

@HiltViewModel
class ProfileViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val profileDao: ProfileDao,
    private val settingsDataStore: SettingsDataStore,
    private val vaultDao: VaultDao,
    private val dnsStatusInspector: DnsStatusInspector,
    private val cryptoManager: KeystoreCryptoManager,
) : ViewModel() {

    private val json = Json { prettyPrint = true }

    val uiState: StateFlow<ProfileUiState> = combine(
        profileDao.observeProfile(),
        settingsDataStore.settingsFlow,
        vaultDao.observeAll(),
    ) { profileEntity, settings, vault ->
        val profile = profileEntity ?: ProfileEntity()
        val (score, checks) = SecurityCenterViewModel.evaluateChecks(
            settings = settings,
            hasVaultCredentials = vault.isNotEmpty(),
            dnsStatus = dnsStatusInspector.getSystemPrivateDnsStatus(),
        )
        val posture = when {
            score >= 80 -> SecurityPosture.PROTECTED
            score >= 50 -> SecurityPosture.NEEDS_ATTENTION
            else -> SecurityPosture.AT_RISK
        }
        ProfileUiState(
            profile = profile,
            initials = computeInitials(profile.displayName),
            securityScore = score,
            securityPosture = posture,
            topIssues = checks.filter { !it.passed }.take(3),
            appLockEnabled = settings.appLockEnabled,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProfileUiState())

    fun validateName(name: String): String? {
        val trimmed = name.trim()
        return when {
            trimmed.isEmpty() -> "Name cannot be empty"
            trimmed.length > 40 -> "Name must be 40 characters or fewer"
            else -> null
        }
    }

    fun updateName(rawName: String): Boolean {
        val trimmed = rawName.trim()
        if (validateName(trimmed) != null) return false
        viewModelScope.launch {
            val cur = profileDao.getProfile() ?: ProfileEntity()
            profileDao.upsert(cur.copy(displayName = trimmed))
        }
        return true
    }

    fun updateStatus(rawStatus: String) {
        val trimmed = rawStatus.trim().take(60)
        viewModelScope.launch {
            val cur = profileDao.getProfile() ?: ProfileEntity()
            profileDao.upsert(cur.copy(statusText = trimmed))
        }
    }

    fun setAvatarColorIndex(index: Int) {
        viewModelScope.launch {
            val cur = profileDao.getProfile() ?: ProfileEntity()
            profileDao.upsert(cur.copy(avatarColorIndex = index))
        }
    }

    fun saveAvatarPhoto(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val dest = File(context.filesDir, "profile_avatar.jpg")
            context.contentResolver.openInputStream(uri)?.use { input ->
                dest.outputStream().use { out -> input.copyTo(out) }
            }
            val cur = profileDao.getProfile() ?: ProfileEntity()
            profileDao.upsert(cur.copy(avatarPhotoPath = dest.absolutePath))
        }
    }

    fun removeAvatarPhoto() {
        viewModelScope.launch(Dispatchers.IO) {
            File(context.filesDir, "profile_avatar.jpg").delete()
            val cur = profileDao.getProfile() ?: ProfileEntity()
            profileDao.upsert(cur.copy(avatarPhotoPath = null))
        }
    }

    suspend fun buildEncryptedExport(): String = withContext(Dispatchers.IO) {
        val p = profileDao.getProfile() ?: ProfileEntity()
        val payload = json.encodeToString(
            mapOf(
                "displayName" to p.displayName,
                "statusText" to p.statusText,
                "avatarColorIndex" to p.avatarColorIndex.toString(),
            ),
        )
        cryptoManager.encryptString(payload)
    }

    fun deleteProfileData() {
        viewModelScope.launch(Dispatchers.IO) {
            File(context.filesDir, "profile_avatar.jpg").delete()
            profileDao.deleteAll()
            profileDao.upsert(ProfileEntity())
        }
    }

    fun applyQuickFix(checkId: String) {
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

    companion object {
        fun computeInitials(name: String): String {
            val parts = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
            return when {
                parts.isEmpty() -> "PR"
                parts.size == 1 -> parts[0].take(2).uppercase()
                else -> (parts.first().take(1) + parts.last().take(1)).uppercase()
            }
        }
    }
}
