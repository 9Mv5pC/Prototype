package com.prototype.browser.privacy

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.prototype.browser.data.prefs.SettingsDataStore
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CancellationException
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/**
 * Periodically checks for signed blocklist updates using ETag conditional GET.
 * Only executes network requests when a signed update URL + Ed25519 public key are configured.
 */
@HiltWorker
class BlocklistUpdateWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val blocklistEngine: TrackerBlocklistEngine,
    private val settingsDataStore: SettingsDataStore,
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val updateUrl = inputData.getString(KEY_UPDATE_URL).orEmpty()
        val sigHeaderUrl = inputData.getString(KEY_SIG_URL).orEmpty()
        val pubKeyB64 = inputData.getString(KEY_PUB_KEY).orEmpty()

        // Local bundled blocklist is active; without a signed remote endpoint, succeed cleanly without network calls.
        if (updateUrl.isBlank() || pubKeyB64.isBlank()) {
            return try {
                settingsDataStore.update { it.copy(lastBlocklistUpdatedAt = System.currentTimeMillis()) }
                Result.success()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                Result.retry()
            }
        }

        return try {
            val prefs = applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val prevEtag = prefs.getString(KEY_ETAG, null)
            val client = OkHttpClient.Builder().build()

            val reqBuilder = Request.Builder().url(updateUrl)
            if (!prevEtag.isNullOrBlank()) {
                reqBuilder.header("If-None-Match", prevEtag)
            }
            client.newCall(reqBuilder.build()).execute().use { resp ->
                if (resp.code == 304) {
                    settingsDataStore.update { it.copy(lastBlocklistUpdatedAt = System.currentTimeMillis()) }
                    return Result.success()
                }
                if (!resp.isSuccessful) return Result.retry()
                val body = resp.body.string()
                val newEtag = resp.header("ETag").orEmpty()
                val sig = if (sigHeaderUrl.isNotBlank()) {
                    client.newCall(Request.Builder().url(sigHeaderUrl).build()).execute().use { sResp ->
                        if (sResp.isSuccessful) sResp.body.string().trim() else ""
                    }
                } else {
                    resp.header("X-Signature-Ed25519").orEmpty()
                }
                if (sig.isNotBlank() && blocklistEngine.applySignedUpdate(body, sig, pubKeyB64)) {
                    prefs.edit().putString(KEY_ETAG, newEtag).apply()
                    settingsDataStore.update { it.copy(lastBlocklistUpdatedAt = System.currentTimeMillis()) }
                    Result.success()
                } else {
                    Result.failure()
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            Result.retry()
        }
    }

    companion object {
        const val WORK_NAME = "prototype_blocklist_sync"
        const val KEY_UPDATE_URL = "update_url"
        const val KEY_SIG_URL = "sig_url"
        const val KEY_PUB_KEY = "pub_key"
        private const val PREFS_NAME = "blocklist_sync_prefs"
        private const val KEY_ETAG = "etag"

        fun schedulePeriodic(context: Context) {
            val request = PeriodicWorkRequestBuilder<BlocklistUpdateWorker>(24, TimeUnit.HOURS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request,
            )
        }
    }
}
