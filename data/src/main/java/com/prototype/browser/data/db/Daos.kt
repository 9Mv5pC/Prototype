package com.prototype.browser.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TabDao {
    @Query("SELECT * FROM tabs ORDER BY position ASC")
    fun observeTabs(): Flow<List<TabEntity>>

    @Query("SELECT * FROM tabs ORDER BY position ASC")
    suspend fun getTabs(): List<TabEntity>

    @Query("SELECT * FROM tabs WHERE tabId = :tabId")
    suspend fun getTab(tabId: String): TabEntity?

    @Query("SELECT * FROM tabs WHERE isSelected = 1 LIMIT 1")
    suspend fun getSelectedTab(): TabEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTab(tab: TabEntity)

    @Update
    suspend fun updateTabs(tabs: List<TabEntity>)

    @Query("UPDATE tabs SET isSelected = (tabId = :tabId)")
    suspend fun selectTab(tabId: String)

    @Query("DELETE FROM tabs WHERE tabId = :tabId")
    suspend fun deleteTab(tabId: String)

    @Query("DELETE FROM tabs")
    suspend fun deleteAll()
}

@Dao
interface BookmarkDao {
    @Query("SELECT * FROM bookmarks ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<BookmarkEntity>>

    @Query("SELECT * FROM bookmarks WHERE url = :url LIMIT 1")
    suspend fun findByUrl(url: String): BookmarkEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(bookmark: BookmarkEntity): Long

    @Update
    suspend fun update(bookmark: BookmarkEntity)

    @Query("DELETE FROM bookmarks WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM bookmarks WHERE url = :url")
    suspend fun deleteByUrl(url: String)

    @Query("DELETE FROM bookmarks")
    suspend fun deleteAll()
}

@Dao
interface HistoryDao {
    @Query("SELECT * FROM history ORDER BY visitedAt DESC LIMIT :limit")
    fun observeRecent(limit: Int = 200): Flow<List<HistoryEntryEntity>>

    @Query("SELECT * FROM history WHERE title LIKE '%' || :q || '%' OR url LIKE '%' || :q || '%' ORDER BY visitedAt DESC LIMIT :limit")
    fun search(q: String, limit: Int = 100): Flow<List<HistoryEntryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: HistoryEntryEntity): Long

    @Query("DELETE FROM history WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM history WHERE visitedAt >= :since")
    suspend fun deleteSince(since: Long)

    @Query("DELETE FROM history")
    suspend fun deleteAll()
}

@Dao
interface ShortcutDao {
    @Query("SELECT * FROM shortcuts ORDER BY position ASC")
    fun observeAll(): Flow<List<ShortcutEntity>>

    @Query("SELECT COUNT(*) FROM shortcuts")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(shortcuts: List<ShortcutEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(shortcut: ShortcutEntity): Long

    @Query("DELETE FROM shortcuts WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface DownloadDao {
    @Query("SELECT * FROM downloads ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM downloads WHERE id = :id")
    suspend fun getById(id: Long): DownloadEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(download: DownloadEntity): Long

    @Update
    suspend fun update(download: DownloadEntity)

    @Query("DELETE FROM downloads WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM downloads WHERE status = 'DONE'")
    suspend fun deleteCompleted()
}

@Dao
interface TrackerStatsDao {
    @Query("SELECT * FROM tracker_daily_stats ORDER BY dateIso DESC LIMIT 7")
    fun observeLast7Days(): Flow<List<TrackerDailyStatEntity>>

    @Query("SELECT * FROM tracker_daily_stats WHERE dateIso = :dateIso")
    suspend fun getDay(dateIso: String): TrackerDailyStatEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(stat: TrackerDailyStatEntity)

    @Transaction
    suspend fun increment(dateIso: String, trackers: Int, ads: Int, bytesSaved: Long, httpsUpgrades: Int) {
        val current = getDay(dateIso) ?: TrackerDailyStatEntity(dateIso = dateIso)
        upsert(
            current.copy(
                trackersBlocked = current.trackersBlocked + trackers,
                adsBlocked = current.adsBlocked + ads,
                bytesSaved = current.bytesSaved + bytesSaved,
                httpsUpgrades = current.httpsUpgrades + httpsUpgrades,
            ),
        )
    }

    @Query("DELETE FROM tracker_daily_stats")
    suspend fun deleteAll()
}

@Dao
interface ProfileDao {
    @Query("SELECT * FROM profile WHERE id = 1")
    fun observeProfile(): Flow<ProfileEntity?>

    @Query("SELECT * FROM profile WHERE id = 1")
    suspend fun getProfile(): ProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(profile: ProfileEntity)

    @Query("DELETE FROM profile")
    suspend fun deleteAll()
}

@Dao
interface SecurityLogDao {
    @Query("SELECT * FROM security_log WHERE timestamp >= :since ORDER BY timestamp DESC")
    fun observeSince(since: Long): Flow<List<SecurityLogEntity>>

    @Insert
    suspend fun insert(entry: SecurityLogEntity)

    @Query("DELETE FROM security_log WHERE timestamp < :olderThan")
    suspend fun pruneOlderThan(olderThan: Long)

    @Query("DELETE FROM security_log")
    suspend fun deleteAll()
}

@Dao
interface VaultDao {
    @Query("SELECT * FROM vault_credentials ORDER BY origin ASC")
    fun observeAll(): Flow<List<VaultCredentialEntity>>

    @Query("SELECT * FROM vault_credentials WHERE origin LIKE '%' || :origin || '%'")
    suspend fun findForOrigin(origin: String): List<VaultCredentialEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: VaultCredentialEntity): Long

    @Query("DELETE FROM vault_credentials WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface SitePermissionDao {
    @Query("SELECT * FROM site_permissions ORDER BY origin ASC")
    fun observeAll(): Flow<List<SitePermissionEntity>>

    @Query("SELECT * FROM site_permissions WHERE origin = :origin AND permissionType = :permissionType")
    suspend fun getPermission(origin: String, permissionType: String): SitePermissionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(permission: SitePermissionEntity)

    @Query("DELETE FROM site_permissions WHERE origin = :origin")
    suspend fun deleteForOrigin(origin: String)

    @Query("DELETE FROM site_permissions")
    suspend fun deleteAll()
}
