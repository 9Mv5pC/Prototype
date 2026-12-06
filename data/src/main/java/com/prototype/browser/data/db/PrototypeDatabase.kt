package com.prototype.browser.data.db

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    version = 1,
    exportSchema = true,
    entities = [
        TabEntity::class,
        BookmarkEntity::class,
        HistoryEntryEntity::class,
        ShortcutEntity::class,
        DownloadEntity::class,
        TrackerDailyStatEntity::class,
        ProfileEntity::class,
        SecurityLogEntity::class,
        VaultCredentialEntity::class,
        SitePermissionEntity::class,
    ],
)
abstract class PrototypeDatabase : RoomDatabase() {
    abstract fun tabDao(): TabDao
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun historyDao(): HistoryDao
    abstract fun shortcutDao(): ShortcutDao
    abstract fun downloadDao(): DownloadDao
    abstract fun trackerStatsDao(): TrackerStatsDao
    abstract fun profileDao(): ProfileDao
    abstract fun securityLogDao(): SecurityLogDao
    abstract fun vaultDao(): VaultDao
    abstract fun sitePermissionDao(): SitePermissionDao
}
