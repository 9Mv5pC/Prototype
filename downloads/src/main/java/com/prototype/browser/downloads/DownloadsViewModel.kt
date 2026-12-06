package com.prototype.browser.downloads

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.prototype.browser.data.db.DownloadDao
import com.prototype.browser.data.db.DownloadEntity
import com.prototype.browser.data.prefs.AppSettings
import com.prototype.browser.data.prefs.SettingsDataStore
import com.prototype.browser.security.DownloadRiskAssessment
import com.prototype.browser.security.DownloadRiskClassifier
import com.prototype.browser.security.DownloadRiskLevel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class DownloadSegment { Video, Audio, Images, Everything }

data class DownloadAnythingUiState(
    val urlInput: String = "",
    val analyzing: Boolean = false,
    val error: String? = null,
    val bundle: ResolvedMediaBundle? = null,
    val selectedSegment: DownloadSegment = DownloadSegment.Video,
    val selectedVideoId: String? = null,
    val selectedAudioId: String? = null,
    val selectedImageIds: Set<String> = emptySet(),
    val imageFormatFilter: String = "All",
    val selectedGroups: Set<MediaKind> = setOf(MediaKind.VIDEO),
    val filenameTemplate: String = "{title} - {quality}",
    val zipName: String = "Prototype download",
    val settings: AppSettings = AppSettings(),
    val pendingRiskPrompt: Pair<DownloadRiskAssessment, List<Pair<String, ResolvedMediaItem>>>? = null,
    val showResponsibilityNotice: Boolean = false,
) {
    val selectedItems: List<ResolvedMediaItem>
        get() {
            val b = bundle ?: return emptyList()
            return when (selectedSegment) {
                DownloadSegment.Video -> b.items.filter { it.kind == MediaKind.VIDEO && it.id == selectedVideoId }
                DownloadSegment.Audio -> b.items.filter { it.kind == MediaKind.AUDIO && it.id == selectedAudioId }
                DownloadSegment.Images -> b.items.filter { it.kind == MediaKind.IMAGE && it.id in selectedImageIds }
                DownloadSegment.Everything -> b.items.filter { it.kind in selectedGroups }
            }
        }
}

@HiltViewModel
class DownloadsViewModel @Inject constructor(
    private val mediaResolver: MediaResolver,
    private val downloadEngine: DownloadEngine,
    private val downloadDao: DownloadDao,
    private val settingsDataStore: SettingsDataStore,
) : ViewModel() {

    private val _daState = MutableStateFlow(DownloadAnythingUiState())
    val daState: StateFlow<DownloadAnythingUiState> = combine(
        _daState,
        settingsDataStore.settingsFlow,
    ) { local, settings ->
        local.copy(settings = settings)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DownloadAnythingUiState())

    val downloads: StateFlow<List<DownloadEntity>> = downloadDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val telemetry: StateFlow<Map<Long, ActiveTransferTelemetry>> = downloadEngine.telemetry

    fun setUrlInput(url: String) {
        _daState.value = _daState.value.copy(urlInput = url, error = null)
    }

    fun clearInput() {
        _daState.value = _daState.value.copy(urlInput = "", bundle = null, error = null)
    }

    fun analyze() {
        val target = _daState.value.urlInput.trim()
        if (target.isBlank()) {
            _daState.value = _daState.value.copy(error = "Paste a link to analyze")
            return
        }
        viewModelScope.launch {
            _daState.value = _daState.value.copy(analyzing = true, error = null)
            val start = System.currentTimeMillis()
            val result = runCatching {
                mediaResolver.resolve(target, _daState.value.settings.siteExtractorsEnabled)
            }
            val elapsed = System.currentTimeMillis() - start
            if (elapsed < 900L) delay(900L - elapsed)

            result.onSuccess { bundle ->
                val videos = bundle.items.filter { it.kind == MediaKind.VIDEO }
                val audios = bundle.items.filter { it.kind == MediaKind.AUDIO }
                val images = bundle.items.filter { it.kind == MediaKind.IMAGE }
                val initialSegment = when {
                    videos.isNotEmpty() -> DownloadSegment.Video
                    audios.isNotEmpty() -> DownloadSegment.Audio
                    images.isNotEmpty() -> DownloadSegment.Images
                    else -> DownloadSegment.Everything
                }
                val availableKinds = bundle.items.map { it.kind }.toSet()
                _daState.value = _daState.value.copy(
                    analyzing = false,
                    bundle = bundle,
                    selectedSegment = initialSegment,
                    selectedVideoId = videos.firstOrNull()?.id,
                    selectedAudioId = audios.firstOrNull()?.id,
                    selectedImageIds = images.take(3).map { it.id }.toSet(),
                    selectedGroups = availableKinds,
                    error = if (bundle.items.isEmpty()) "No downloadable media links found on this page" else null,
                )
            }.onFailure { err ->
                _daState.value = _daState.value.copy(
                    analyzing = false,
                    bundle = null,
                    error = err.message ?: "Failed to analyze link",
                )
            }
        }
    }

    fun selectSegment(segment: DownloadSegment) {
        _daState.value = _daState.value.copy(selectedSegment = segment)
    }

    fun selectVideo(id: String) {
        _daState.value = _daState.value.copy(selectedVideoId = id)
    }

    fun selectAudio(id: String) {
        _daState.value = _daState.value.copy(selectedAudioId = id)
    }

    fun setImageFormatFilter(filter: String) {
        _daState.value = _daState.value.copy(imageFormatFilter = filter)
    }

    fun toggleImage(id: String) {
        val current = _daState.value.selectedImageIds
        _daState.value = _daState.value.copy(
            selectedImageIds = if (id in current) current - id else current + id,
        )
    }

    fun selectAllVisibleImages() {
        val bundle = _daState.value.bundle ?: return
        val filter = _daState.value.imageFormatFilter
        val visibleIds = bundle.items
            .filter { it.kind == MediaKind.IMAGE && (filter == "All" || it.formatLabel.equals(filter, true)) }
            .map { it.id }
            .toSet()
        _daState.value = _daState.value.copy(selectedImageIds = _daState.value.selectedImageIds + visibleIds)
    }

    fun toggleGroup(kind: MediaKind, checked: Boolean) {
        val current = _daState.value.selectedGroups
        _daState.value = _daState.value.copy(
            selectedGroups = if (checked) current + kind else current - kind,
        )
    }

    fun updateTemplate(template: String) {
        _daState.value = _daState.value.copy(filenameTemplate = template)
    }

    fun updateZipName(name: String) {
        _daState.value = _daState.value.copy(zipName = name)
    }

    fun setPackAsZip(enabled: Boolean) {
        viewModelScope.launch {
            settingsDataStore.update { it.copy(zipByDefault = enabled) }
        }
    }

    fun resetCustomizeDefaults() {
        _daState.value = _daState.value.copy(
            filenameTemplate = "{title} - {quality}",
            zipName = "Prototype download",
        )
        setPackAsZip(false)
    }

    fun startDownload(): String? {
        val current = daState.value
        if (!current.settings.downloadNoticeAccepted) {
            _daState.value = _daState.value.copy(showResponsibilityNotice = true)
            return null
        }
        if (current.settings.wifiOnlyDownloads && !downloadEngine.isOnUnmeteredWifi()) {
            return "Wi-Fi only downloads enabled — connect to Wi-Fi"
        }
        val items = current.selectedItems
        if (items.isEmpty()) return "Nothing selected"

        val planned = items.map { item ->
            val name = FilenameTemplateEngine.render(
                template = current.filenameTemplate,
                title = item.title,
                quality = item.qualityLabel,
                ext = item.formatLabel,
            )
            name to item
        }
        val firstRisk = planned.firstNotNullOfOrNull { (name, item) ->
            val assessment = DownloadRiskClassifier.assess(name, item.url)
            if (assessment.level != DownloadRiskLevel.SAFE) assessment else null
        }
        if (firstRisk != null) {
            _daState.value = _daState.value.copy(pendingRiskPrompt = firstRisk to planned)
            return null
        }
        dispatchPlannedDownloads(planned, current.settings.zipByDefault, current.zipName)
        return "Download started"
    }

    fun acceptResponsibilityNotice() {
        viewModelScope.launch {
            settingsDataStore.update { it.copy(downloadNoticeAccepted = true) }
            _daState.value = _daState.value.copy(showResponsibilityNotice = false)
            startDownload()
        }
    }

    fun dismissResponsibilityNotice() {
        _daState.value = _daState.value.copy(showResponsibilityNotice = false)
    }

    fun confirmRiskyDownload() {
        val pending = _daState.value.pendingRiskPrompt ?: return
        _daState.value = _daState.value.copy(pendingRiskPrompt = null)
        dispatchPlannedDownloads(pending.second, daState.value.settings.zipByDefault, daState.value.zipName)
    }

    fun dismissRiskyDownload() {
        _daState.value = _daState.value.copy(pendingRiskPrompt = null)
    }

    fun enqueueDirectDownload(url: String, fileName: String, mimeType: String?) {
        val assessment = DownloadRiskClassifier.assess(fileName, url)
        if (assessment.level != DownloadRiskLevel.SAFE) {
            val item = ResolvedMediaItem("direct", url, assessment.sanitizedFileName, MediaKind.DOCUMENT, fileName.substringAfterLast('.', "bin"))
            _daState.value = _daState.value.copy(pendingRiskPrompt = assessment to listOf(assessment.sanitizedFileName to item))
        } else {
            downloadEngine.enqueueSingle(assessment.sanitizedFileName, url, "Document", mimeType ?: "application/octet-stream")
        }
    }

    private fun dispatchPlannedDownloads(
        planned: List<Pair<String, ResolvedMediaItem>>,
        packAsZip: Boolean,
        zipName: String,
    ) {
        if (packAsZip && planned.size > 1) {
            downloadEngine.enqueueZipBundle(zipName, planned.map { it.second })
        } else {
            planned.forEach { (name, item) ->
                downloadEngine.enqueueSingle(
                    fileName = name,
                    url = item.url,
                    mediaType = item.kind.groupLabel,
                )
            }
        }
    }

    fun pauseTransfer(id: Long) = downloadEngine.pause(id)
    fun resumeTransfer(id: Long) = downloadEngine.resume(id)
    fun cancelTransfer(id: Long) = downloadEngine.cancel(id)

    fun renameDownload(item: DownloadEntity, newName: String) {
        val safe = DownloadRiskClassifier.sanitizeFileName(newName)
        viewModelScope.launch { downloadDao.update(item.copy(fileName = safe)) }
    }

    fun deleteDownload(id: Long) {
        viewModelScope.launch { downloadDao.deleteById(id) }
    }
}
