package com.prototype.browser.browser.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.prototype.browser.browser.tabs.BrowserTabState
import com.prototype.browser.browser.tabs.TabRepository
import com.prototype.browser.data.db.HistoryDao
import com.prototype.browser.data.db.ProfileDao
import com.prototype.browser.data.db.ProfileEntity
import com.prototype.browser.data.db.ShortcutDao
import com.prototype.browser.data.db.ShortcutEntity
import com.prototype.browser.data.db.TrackerDailyStatEntity
import com.prototype.browser.data.db.TrackerStatsDao
import com.prototype.browser.data.prefs.SettingsDataStore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

data class HomeUiState(
    val profileName: String = "Alex Khan",
    val profileStatus: String = "",
    val profileInitials: String = "AK",
    val shortcuts: List<ShortcutEntity> = emptyList(),
    val recentSuggestions: List<String> = emptyList(),
    val trendingSuggestions: List<String> = emptyList(),
    val recentTabs: List<BrowserTabState> = emptyList(),
    val todayTrackersBlocked: Int = 0,
    val todayAdsBlocked: Int = 0,
    val todayBytesSaved: Long = 0L,
    val sevenDayBars: List<Int> = List(7) { 0 },
    val discoverLoading: Boolean = true,
    val discoverItems: List<DiscoverItem> = emptyList(),
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val shortcutDao: ShortcutDao,
    private val historyDao: HistoryDao,
    private val trackerStatsDao: TrackerStatsDao,
    private val profileDao: ProfileDao,
    private val settingsDataStore: SettingsDataStore,
    private val tabRepository: TabRepository,
    private val trendingProvider: TrendingProvider,
    private val discoverProvider: DiscoverProvider,
) : ViewModel() {

    private val trendingFlow = MutableStateFlow<List<String>>(emptyList())
    private val discoverState = MutableStateFlow<Pair<Boolean, List<DiscoverItem>>>(true to emptyList())

    val uiState: StateFlow<HomeUiState> = combine(
        profileDao.observeProfile(),
        shortcutDao.observeAll(),
        historyDao.observeRecent(limit = 12),
        trackerStatsDao.observeLast7Days(),
        tabRepository.normalTabs,
        trendingFlow,
        discoverState,
    ) { values ->
        val profile = values[0] as ProfileEntity?
        @Suppress("UNCHECKED_CAST")
        val shortcuts = values[1] as List<ShortcutEntity>
        @Suppress("UNCHECKED_CAST")
        val history = values[2] as List<com.prototype.browser.data.db.HistoryEntryEntity>
        @Suppress("UNCHECKED_CAST")
        val stats = values[3] as List<TrackerDailyStatEntity>
        @Suppress("UNCHECKED_CAST")
        val tabs = values[4] as List<BrowserTabState>
        @Suppress("UNCHECKED_CAST")
        val trending = values[5] as List<String>
        @Suppress("UNCHECKED_CAST")
        val discover = values[6] as Pair<Boolean, List<DiscoverItem>>

        val name = profile?.displayName?.takeIf { it.isNotBlank() } ?: "Alex Khan"
        val initials = computeInitials(name)
        val todayIso = LocalDate.now().toString()
        val todayStat = stats.firstOrNull { it.dateIso == todayIso }
        val byDate = stats.associateBy { it.dateIso }
        val sevenDays = (6 downTo 0).map { offset ->
            val day = LocalDate.now().minusDays(offset.toLong()).toString()
            byDate[day]?.trackersBlocked ?: 0
        }

        val recentSug = history
            .mapNotNull { entry -> entry.query?.takeIf { it.isNotBlank() } ?: entry.title.takeIf { it.isNotBlank() } }
            .distinct()
            .take(5)

        val recentWebTabs = tabs
            .filter { !it.isHome }
            .sortedByDescending { it.lastAccessedAt }
            .take(6)

        HomeUiState(
            profileName = name,
            profileStatus = profile?.statusText.orEmpty(),
            profileInitials = initials,
            shortcuts = shortcuts,
            recentSuggestions = recentSug,
            trendingSuggestions = trending,
            recentTabs = recentWebTabs,
            todayTrackersBlocked = todayStat?.trackersBlocked ?: 0,
            todayAdsBlocked = todayStat?.adsBlocked ?: 0,
            todayBytesSaved = todayStat?.bytesSaved ?: 0L,
            sevenDayBars = sevenDays,
            discoverLoading = discover.first,
            discoverItems = discover.second,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState(),
    )

    init {
        viewModelScope.launch {
            if (shortcutDao.count() == 0) {
                shortcutDao.insertAll(DefaultShortcuts.seedEntities())
            }
            if (profileDao.getProfile() == null) {
                profileDao.upsert(ProfileEntity())
            }
        }
        viewModelScope.launch {
            trendingFlow.value = trendingProvider.getTrendingQueries()
        }
        viewModelScope.launch {
            delay(800)
            discoverState.value = false to discoverProvider.getDiscoverItems()
        }
    }

    fun toggleTheme(currentlyDark: Boolean) {
        viewModelScope.launch {
            settingsDataStore.update {
                it.copy(themeMode = if (currentlyDark) "LIGHT" else "DARK")
            }
        }
    }

    fun addShortcut(title: String, rawUrl: String) {
        val cleanTitle = title.trim().take(24)
        var cleanUrl = rawUrl.trim()
        if (cleanTitle.isEmpty() || cleanUrl.isEmpty()) return
        if (!cleanUrl.startsWith("http://") && !cleanUrl.startsWith("https://")) {
            cleanUrl = "https://$cleanUrl"
        }
        viewModelScope.launch {
            val nextPos = (uiState.value.shortcuts.maxOfOrNull { it.position } ?: -1) + 1
            shortcutDao.insert(
                ShortcutEntity(
                    title = cleanTitle,
                    url = cleanUrl,
                    iconKey = "globe",
                    colorHex = 0xFF1A73E8,
                    position = nextPos,
                ),
            )
        }
    }

    fun removeShortcut(id: Long) {
        viewModelScope.launch {
            shortcutDao.deleteById(id)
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
