package com.prototype.browser.downloads

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Environment
import android.os.IBinder
import android.provider.MediaStore
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.prototype.browser.data.db.DownloadDao
import com.prototype.browser.data.db.DownloadEntity
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import javax.inject.Inject
import javax.inject.Singleton

data class ActiveTransferTelemetry(
    val id: Long,
    val bytesPerSecond: Long,
    val etaSeconds: Long,
)

@Singleton
class DownloadEngine @Inject constructor(
    @ApplicationContext private val context: Context,
    private val downloadDao: DownloadDao,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val client = OkHttpClient.Builder().followRedirects(true).build()
    private val activeJobs = ConcurrentHashMap<Long, Job>()

    private val _telemetry = MutableStateFlow<Map<Long, ActiveTransferTelemetry>>(emptyMap())
    val telemetry: StateFlow<Map<Long, ActiveTransferTelemetry>> = _telemetry.asStateFlow()

    fun isOnUnmeteredWifi(): Boolean {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return false
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
    }

    fun enqueueSingle(
        fileName: String,
        url: String,
        mediaType: String,
        mimeType: String = "application/octet-stream",
    ) {
        scope.launch {
            val id = downloadDao.insert(
                DownloadEntity(
                    fileName = fileName,
                    url = url,
                    mimeType = mimeType,
                    mediaType = mediaType,
                    totalBytes = 0L,
                    downloadedBytes = 0L,
                    status = "ACTIVE",
                    createdAt = System.currentTimeMillis(),
                ),
            )
            startServiceAndJob(id)
        }
    }

    fun enqueueZipBundle(
        zipFileName: String,
        items: List<ResolvedMediaItem>,
    ) {
        scope.launch {
            val cleanZipName = if (zipFileName.endsWith(".zip", true)) zipFileName else "$zipFileName.zip"
            val id = downloadDao.insert(
                DownloadEntity(
                    fileName = cleanZipName,
                    url = items.firstOrNull()?.url.orEmpty(),
                    mimeType = "application/zip",
                    mediaType = "ZIP",
                    totalBytes = items.sumOf { it.sizeBytes },
                    downloadedBytes = 0L,
                    status = "ACTIVE",
                    createdAt = System.currentTimeMillis(),
                    isZip = true,
                ),
            )
            startServiceForZip(id, cleanZipName, items)
        }
    }

    fun pause(id: Long) {
        activeJobs.remove(id)?.cancel()
        scope.launch {
            val current = downloadDao.getById(id) ?: return@launch
            if (current.status == "ACTIVE") {
                downloadDao.update(current.copy(status = "PAUSED"))
            }
        }
    }

    fun resume(id: Long) {
        scope.launch {
            val current = downloadDao.getById(id) ?: return@launch
            if (current.status == "PAUSED" || current.status == "FAILED") {
                downloadDao.update(current.copy(status = "ACTIVE"))
                startServiceAndJob(id)
            }
        }
    }

    fun cancel(id: Long) {
        activeJobs.remove(id)?.cancel()
        _telemetry.update { it - id }
        scope.launch {
            partialFileFor(id).delete()
            downloadDao.deleteById(id)
        }
    }

    private fun startServiceAndJob(id: Long) {
        DownloadForegroundService.start(context, id)
        val job = scope.launch {
            runCatching { executeTransfer(id) }
                .onFailure { t ->
                    if (t !is CancellationException) {
                        downloadDao.getById(id)?.let { entity ->
                            downloadDao.update(entity.copy(status = "FAILED"))
                        }
                    }
                }
            _telemetry.update { it - id }
            activeJobs.remove(id)
        }
        activeJobs[id] = job
    }

    private fun startServiceForZip(id: Long, zipFileName: String, items: List<ResolvedMediaItem>) {
        DownloadForegroundService.start(context, id)
        val job = scope.launch {
            runCatching { executeZipTransfer(id, zipFileName, items) }
                .onFailure { t ->
                    if (t !is CancellationException) {
                        downloadDao.getById(id)?.let { entity ->
                            downloadDao.update(entity.copy(status = "FAILED"))
                        }
                    }
                }
            _telemetry.update { it - id }
            activeJobs.remove(id)
        }
        activeJobs[id] = job
    }

    private suspend fun executeTransfer(id: Long) {
        val entity = downloadDao.getById(id) ?: return
        val tmpFile = partialFileFor(id)
        val existingBytes = if (tmpFile.exists()) tmpFile.length() else 0L

        val reqBuilder = Request.Builder().url(entity.url)
        if (existingBytes > 0L) {
            reqBuilder.header("Range", "bytes=$existingBytes-")
        }
        client.newCall(reqBuilder.build()).execute().use { resp ->
            if (!resp.isSuccessful && resp.code != 206) {
                error("HTTP ${resp.code}")
            }
            val isResumed = resp.code == 206
            val startOffset = if (isResumed) existingBytes else 0L
            val contentLength = resp.header("Content-Length")?.toLongOrNull() ?: 0L
            val totalBytes = if (contentLength > 0L) startOffset + contentLength else entity.totalBytes
            val mime = resp.header("Content-Type")?.substringBefore(';')?.trim()?.ifBlank { entity.mimeType } ?: entity.mimeType

            var downloaded = startOffset
            var lastTick = System.currentTimeMillis()
            var bytesSinceTick = 0L

            resp.body.byteStream().use { input ->
                FileOutputStream(tmpFile, isResumed).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        bytesSinceTick += read

                        val now = System.currentTimeMillis()
                        if (now - lastTick >= 400L) {
                            val elapsedSec = ((now - lastTick) / 1000.0).coerceAtLeast(0.1)
                            val bps = (bytesSinceTick / elapsedSec).toLong()
                            val remaining = (totalBytes - downloaded).coerceAtLeast(0L)
                            val eta = if (bps > 0) remaining / bps else 0L
                            _telemetry.update { it + (id to ActiveTransferTelemetry(id, bps, eta)) }
                            downloadDao.update(
                                entity.copy(
                                    totalBytes = totalBytes,
                                    downloadedBytes = downloaded,
                                    mimeType = mime,
                                    status = "ACTIVE",
                                ),
                            )
                            DownloadForegroundService.updateProgress(context, entity.fileName, downloaded, totalBytes)
                            lastTick = now
                            bytesSinceTick = 0L
                        }
                    }
                }
            }

            val finalUri = persistCompletedFile(tmpFile, entity.fileName, mime)
            tmpFile.delete()
            downloadDao.update(
                entity.copy(
                    totalBytes = if (totalBytes > 0L) totalBytes else downloaded,
                    downloadedBytes = downloaded,
                    mimeType = mime,
                    status = "DONE",
                    localUri = finalUri,
                ),
            )
            DownloadForegroundService.notifyCompleted(context, entity.fileName)
        }
    }

    private suspend fun executeZipTransfer(id: Long, zipFileName: String, items: List<ResolvedMediaItem>) {
        val entity = downloadDao.getById(id) ?: return
        val zipTmp = partialFileFor(id)
        var totalWritten = 0L

        ZipOutputStream(FileOutputStream(zipTmp)).use { zos ->
            items.forEachIndexed { idx, item ->
                val req = Request.Builder().url(item.url).build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use
                    val entryName = "${idx + 1}_${item.title.take(32)}.${item.formatLabel.lowercase()}"
                    zos.putNextEntry(ZipEntry(entryName))
                    resp.body.byteStream().use { input ->
                        val buf = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buf)
                            if (read < 0) break
                            zos.write(buf, 0, read)
                            totalWritten += read
                        }
                    }
                    zos.closeEntry()
                    downloadDao.update(entity.copy(downloadedBytes = totalWritten, status = "ACTIVE"))
                }
            }
        }
        val finalUri = persistCompletedFile(zipTmp, zipFileName, "application/zip")
        zipTmp.delete()
        downloadDao.update(
            entity.copy(
                totalBytes = totalWritten,
                downloadedBytes = totalWritten,
                status = "DONE",
                localUri = finalUri,
            ),
        )
        DownloadForegroundService.notifyCompleted(context, zipFileName)
    }

    private fun partialFileFor(id: Long): File {
        val dir = File(context.filesDir, "downloads_tmp").apply { mkdirs() }
        return File(dir, "transfer_$id.part")
    }

    private fun persistCompletedFile(sourceFile: File, fileName: String, mimeType: String): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, mimeType)
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/Prototype")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            if (uri != null) {
                resolver.openOutputStream(uri)?.use { out ->
                    FileInputStream(sourceFile).use { it.copyTo(out) }
                }
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                return uri.toString()
            }
        }
        val destDir = File(context.filesDir, "PrototypeDownloads").apply { mkdirs() }
        val destFile = File(destDir, fileName)
        sourceFile.copyTo(destFile, overwrite = true)
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", destFile).toString()
    }
}

@AndroidEntryPoint
class DownloadForegroundService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureChannel(this)
        val notif = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Downloading files")
            .setContentText("Prototype download active")
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setOngoing(true)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(NOTIF_ID, notif)
        }
        return START_NOT_STICKY
    }

    companion object {
        private const val CHANNEL_ID = "prototype_downloads"
        private const val NOTIF_ID = 4201

        fun start(context: Context, transferId: Long) {
            val intent = Intent(context, DownloadForegroundService::class.java).apply {
                putExtra("transfer_id", transferId)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun updateProgress(context: Context, name: String, downloaded: Long, total: Long) {
            ensureChannel(context)
            val pct = if (total > 0L) ((downloaded * 100L) / total).toInt().coerceIn(0, 100) else 0
            val notif = NotificationCompat.Builder(context, CHANNEL_ID)
                .setContentTitle(name)
                .setContentText("$pct%")
                .setSmallIcon(android.R.drawable.stat_sys_download)
                .setProgress(100, pct, total <= 0L)
                .setOngoing(true)
                .build()
            context.getSystemService(NotificationManager::class.java)?.notify(NOTIF_ID, notif)
        }

        fun notifyCompleted(context: Context, name: String) {
            ensureChannel(context)
            val notif = NotificationCompat.Builder(context, CHANNEL_ID)
                .setContentTitle("Saved $name")
                .setSmallIcon(android.R.drawable.stat_sys_download_done)
                .setAutoCancel(true)
                .build()
            context.getSystemService(NotificationManager::class.java)?.notify(NOTIF_ID + 1, notif)
            context.stopService(Intent(context, DownloadForegroundService::class.java))
        }

        private fun ensureChannel(context: Context) {
            val nm = context.getSystemService(NotificationManager::class.java) ?: return
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(CHANNEL_ID, "Downloads", NotificationManager.IMPORTANCE_LOW),
                )
            }
        }
    }
}
