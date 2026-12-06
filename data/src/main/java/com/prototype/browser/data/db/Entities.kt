package com.prototype.browser.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "tabs")
data class TabEntity(
    @PrimaryKey val tabId: String,
    val title: String,
    val url: String,
    val position: Int,
    val parentTabId: String? = null,
    val lastAccessedAt: Long,
    val webViewState: ByteArray? = null,
    val scrollY: Int = 0,
    val desktopMode: Boolean = false,
    val isSelected: Boolean = false,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is TabEntity) return false
        return tabId == other.tabId &&
            title == other.title &&
            url == other.url &&
            position == other.position &&
            parentTabId == other.parentTabId &&
            lastAccessedAt == other.lastAccessedAt &&
            webViewState.contentEquals(other.webViewState) &&
            scrollY == other.scrollY &&
            desktopMode == other.desktopMode &&
            isSelected == other.isSelected
    }

    override fun hashCode(): Int {
        var result = tabId.hashCode()
        result = 31 * result + title.hashCode()
        result = 31 * result + url.hashCode()
        result = 31 * result + position
        result = 31 * result + (parentTabId?.hashCode() ?: 0)
        result = 31 * result + lastAccessedAt.hashCode()
        result = 31 * result + (webViewState?.contentHashCode() ?: 0)
        result = 31 * result + scrollY
        result = 31 * result + desktopMode.hashCode()
        result = 31 * result + isSelected.hashCode()
        return result
    }
}

@Entity(tableName = "bookmarks")
data class BookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val url: String,
    val folder: String = "Bookmarks",
    val createdAt: Long,
)

@Entity(tableName = "history")
data class HistoryEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val url: String,
    val query: String? = null,
    val visitedAt: Long,
    val tabId: String? = null,
)

@Entity(tableName = "shortcuts")
data class ShortcutEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val url: String,
    val iconKey: String,
    val colorHex: Long,
    val position: Int,
    val isDownloadShortcut: Boolean = false,
)

@Entity(tableName = "downloads")
data class DownloadEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fileName: String,
    val url: String,
    val mimeType: String,
    val mediaType: String,
    val totalBytes: Long,
    val downloadedBytes: Long,
    val status: String,
    val localUri: String? = null,
    val createdAt: Long,
    val isZip: Boolean = false,
)

@Entity(tableName = "tracker_daily_stats")
data class TrackerDailyStatEntity(
    @PrimaryKey val dateIso: String,
    val trackersBlocked: Int = 0,
    val adsBlocked: Int = 0,
    val bytesSaved: Long = 0L,
    val httpsUpgrades: Int = 0,
)

@Entity(tableName = "profile")
data class ProfileEntity(
    @PrimaryKey val id: Int = 1,
    val displayName: String = "Alex Khan",
    val statusText: String = "",
    val avatarColorIndex: Int = 0,
    val avatarPhotoPath: String? = null,
)

@Entity(tableName = "security_log")
data class SecurityLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val category: String,
    val domain: String,
    val detail: String,
    val timestamp: Long,
)

@Entity(tableName = "vault_credentials")
data class VaultCredentialEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val origin: String,
    val username: String,
    val encryptedPassword: String,
    val notes: String = "",
    val updatedAt: Long,
)

@Entity(tableName = "site_permissions", primaryKeys = ["origin", "permissionType"])
data class SitePermissionEntity(
    val origin: String,
    val permissionType: String,
    val grantState: String,
    val updatedAt: Long,
)
