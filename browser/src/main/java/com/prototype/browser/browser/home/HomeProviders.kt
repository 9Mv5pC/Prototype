package com.prototype.browser.browser.home

import com.prototype.browser.data.db.ShortcutEntity
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Inject
import javax.inject.Singleton

data class DiscoverItem(
    val id: String,
    val source: String,
    val title: String,
    val ageLabel: String,
    val url: String,
    val gradientStartHex: Long,
    val gradientEndHex: Long,
    val isOfflineSample: Boolean = false,
)

interface TrendingProvider {
    suspend fun getTrendingQueries(): List<String>
}

interface DiscoverProvider {
    suspend fun getDiscoverItems(): List<DiscoverItem>
}

@Singleton
class LocalTrendingProvider @Inject constructor() : TrendingProvider {
    override suspend fun getTrendingQueries(): List<String> = listOf(
        "solar eclipse viewing guide",
        "free open-source fonts",
        "budget flights to Lisbon",
        "privacy preserving DNS",
    )
}

@Singleton
class OfflineSampleDiscoverProvider @Inject constructor() : DiscoverProvider {
    override suspend fun getDiscoverItems(): List<DiscoverItem> = listOf(
        DiscoverItem(
            id = "sample-1",
            source = "Harbor Daily · Sample feed (offline)",
            title = "New ferry route cuts island commute time nearly in half",
            ageLabel = "2 hr ago",
            url = "https://en.wikipedia.org/wiki/Ferry",
            gradientStartHex = 0xFF7B93B8,
            gradientEndHex = 0xFF4A6A99,
            isOfflineSample = true,
        ),
        DiscoverItem(
            id = "sample-2",
            source = "Open Science Weekly · Sample feed (offline)",
            title = "Researchers publish largest open dataset of coastal tides",
            ageLabel = "5 hr ago",
            url = "https://en.wikipedia.org/wiki/Tide",
            gradientStartHex = 0xFF6B7C8F,
            gradientEndHex = 0xFF3F5266,
            isOfflineSample = true,
        ),
        DiscoverItem(
            id = "sample-3",
            source = "Field Notes · Sample feed (offline)",
            title = "Why more hikers are choosing slower, shorter trails",
            ageLabel = "Yesterday",
            url = "https://en.wikipedia.org/wiki/Hiking",
            gradientStartHex = 0xFF5FA3A0,
            gradientEndHex = 0xFF2F7D7A,
            isOfflineSample = true,
        ),
    )
}

@Module
@InstallIn(SingletonComponent::class)
abstract class HomeProviderModule {
    @Binds
    abstract fun bindTrendingProvider(impl: LocalTrendingProvider): TrendingProvider

    @Binds
    abstract fun bindDiscoverProvider(impl: OfflineSampleDiscoverProvider): DiscoverProvider
}

object DefaultShortcuts {
    fun seedEntities(): List<ShortcutEntity> = listOf(
        ShortcutEntity(title = "Google", url = "https://www.google.com", iconKey = "goog", colorHex = 0xFF1A73E8, position = 0),
        ShortcutEntity(title = "YouTube", url = "https://www.youtube.com", iconKey = "yt", colorHex = 0xFFE5484D, position = 1),
        ShortcutEntity(title = "Facebook", url = "https://www.facebook.com", iconKey = "fb", colorHex = 0xFF4F63F0, position = 2),
        ShortcutEntity(title = "Wikipedia", url = "https://www.wikipedia.org", iconKey = "wiki", colorHex = 0xFF475467, position = 3),
        ShortcutEntity(title = "News", url = "https://news.ycombinator.com", iconKey = "news", colorHex = 0xFFF59E0B, position = 4),
        ShortcutEntity(title = "Maps", url = "https://www.openstreetmap.org", iconKey = "maps", colorHex = 0xFF12B76A, position = 5),
        ShortcutEntity(title = "Gmail", url = "https://mail.google.com", iconKey = "mail", colorHex = 0xFFE8710A, position = 6),
        ShortcutEntity(title = "Download", url = "", iconKey = "dl", colorHex = 0xFF0EA5A4, position = 7, isDownloadShortcut = true),
    )
}
