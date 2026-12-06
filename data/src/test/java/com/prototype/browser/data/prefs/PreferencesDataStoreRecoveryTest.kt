package com.prototype.browser.data.prefs

import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class PreferencesDataStoreRecoveryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun writesAndReadsPreferenceMapAndStringSetProtobuf() = runBlocking {
        val storeFile = File(tempFolder.root, "prototype_settings.preferences_pb")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val dataStore = PreferenceDataStoreFactory.create(
                corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
                scope = scope,
            ) { storeFile }

            val onboardedKey = booleanPreferencesKey("onboarding_completed")
            val zoomKey = intPreferencesKey("text_zoom_percent")
            val updatedAtKey = longPreferencesKey("last_blocklist_updated_at")
            val engineKey = stringPreferencesKey("search_engine_id")
            val historyKey = stringSetPreferencesKey("search_engines_enabled")

            dataStore.edit { prefs ->
                prefs[onboardedKey] = true
                prefs[zoomKey] = 115
                prefs[updatedAtKey] = 1_796_543_185_272L
                prefs[engineKey] = "duckduckgo"
                prefs[historyKey] = setOf("duckduckgo", "startpage")
            }

            val snapshot = dataStore.data.first()
            assertEquals(true, snapshot[onboardedKey])
            assertEquals(115, snapshot[zoomKey])
            assertEquals(1_796_543_185_272L, snapshot[updatedAtKey])
            assertEquals("duckduckgo", snapshot[engineKey])
            assertEquals(setOf("duckduckgo", "startpage"), snapshot[historyKey])
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun corruptedPreferencesFileRecoversWithEmptyPreferences() = runBlocking {
        val storeFile = File(tempFolder.root, "corrupt_settings.preferences_pb")
        storeFile.writeBytes("not-a-valid-protobuf-payload".toByteArray())

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val dataStore = PreferenceDataStoreFactory.create(
                corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
                scope = scope,
            ) { storeFile }

            val updatedAtKey = longPreferencesKey("last_blocklist_updated_at")
            assertNull(dataStore.data.first()[updatedAtKey])

            dataStore.edit { prefs ->
                prefs[updatedAtKey] = 42L
            }
            assertEquals(42L, dataStore.data.first()[updatedAtKey])
        } finally {
            scope.cancel()
        }
    }
}
