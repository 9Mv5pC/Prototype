package com.prototype.browser.data.di

import android.content.Context
import androidx.room.Room
import com.prototype.browser.data.crypto.KeystoreCryptoManager
import com.prototype.browser.data.db.BookmarkDao
import com.prototype.browser.data.db.DownloadDao
import com.prototype.browser.data.db.HistoryDao
import com.prototype.browser.data.db.ProfileDao
import com.prototype.browser.data.db.PrototypeDatabase
import com.prototype.browser.data.db.SecurityLogDao
import com.prototype.browser.data.db.ShortcutDao
import com.prototype.browser.data.db.SitePermissionDao
import com.prototype.browser.data.db.TabDao
import com.prototype.browser.data.db.TrackerStatsDao
import com.prototype.browser.data.db.VaultDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DataModule {

    @Provides
    @Singleton
    fun providePrototypeDatabase(
        @ApplicationContext context: Context,
        cryptoManager: KeystoreCryptoManager,
    ): PrototypeDatabase {
        System.loadLibrary("sqlcipher")
        val passphrase = cryptoManager.getOrCreateDatabasePassphrase()
        val factory = SupportOpenHelperFactory(passphrase)
        return Room.databaseBuilder(
            context,
            PrototypeDatabase::class.java,
            "prototype_encrypted.db",
        )
            .openHelperFactory(factory)
            .build()
    }

    @Provides fun provideTabDao(db: PrototypeDatabase): TabDao = db.tabDao()
    @Provides fun provideBookmarkDao(db: PrototypeDatabase): BookmarkDao = db.bookmarkDao()
    @Provides fun provideHistoryDao(db: PrototypeDatabase): HistoryDao = db.historyDao()
    @Provides fun provideShortcutDao(db: PrototypeDatabase): ShortcutDao = db.shortcutDao()
    @Provides fun provideDownloadDao(db: PrototypeDatabase): DownloadDao = db.downloadDao()
    @Provides fun provideTrackerStatsDao(db: PrototypeDatabase): TrackerStatsDao = db.trackerStatsDao()
    @Provides fun provideProfileDao(db: PrototypeDatabase): ProfileDao = db.profileDao()
    @Provides fun provideSecurityLogDao(db: PrototypeDatabase): SecurityLogDao = db.securityLogDao()
    @Provides fun provideVaultDao(db: PrototypeDatabase): VaultDao = db.vaultDao()
    @Provides fun provideSitePermissionDao(db: PrototypeDatabase): SitePermissionDao = db.sitePermissionDao()
}
