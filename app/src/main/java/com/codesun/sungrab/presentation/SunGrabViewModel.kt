package com.codesun.sungrab.presentation

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.codesun.sungrab.SunGrabApplication
import com.codesun.sungrab.core.security.DiagnosticLogger
import com.codesun.sungrab.core.security.UrlValidator
import com.codesun.sungrab.core.storage.StorageStats
import com.codesun.sungrab.domain.model.AppUpdateInfo
import com.codesun.sungrab.domain.model.AudioContainer
import com.codesun.sungrab.domain.model.DownloadState
import com.codesun.sungrab.domain.model.DownloadTask
import com.codesun.sungrab.domain.model.DownloadType
import com.codesun.sungrab.domain.model.EngineInfo
import com.codesun.sungrab.domain.model.EngineUpdateRecord
import com.codesun.sungrab.domain.model.HistoryItem
import com.example.BuildConfig
import com.codesun.sungrab.domain.model.MediaFormat
import com.codesun.sungrab.domain.model.MediaInfo
import com.codesun.sungrab.domain.model.PlaylistInfo
import com.codesun.sungrab.domain.model.SubtitleFormat
import com.codesun.sungrab.domain.model.SubtitleTrack
import com.codesun.sungrab.domain.model.SupportedSource
import com.codesun.sungrab.domain.model.ThemeMode
import com.codesun.sungrab.domain.model.TranscriptCue
import com.codesun.sungrab.domain.model.TranscriptFormat
import com.codesun.sungrab.domain.model.UrlValidationResult
import com.codesun.sungrab.domain.model.UserSettings
import com.codesun.sungrab.domain.model.VideoContainer
import com.codesun.sungrab.utils.FormatUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

sealed interface AnalysisState {
    data object Idle : AnalysisState
    data object Loading : AnalysisState
    data class Success(val media: MediaInfo) : AnalysisState
    data class Error(val title: String, val message: String, val techDetails: String? = null) : AnalysisState
}

sealed interface PlaylistState {
    data object Idle : PlaylistState
    data object Loading : PlaylistState
    data class Success(val playlist: PlaylistInfo) : PlaylistState
    data class Error(val title: String, val message: String, val techDetails: String? = null) : PlaylistState
}

data class SubtitlePreviewState(
    val track: SubtitleTrack,
    val cues: List<TranscriptCue>,
    val formattedText: String,
    val isTranscript: Boolean,
    val isLoading: Boolean = false,
    val error: String? = null
)

class SunGrabViewModel(private val app: SunGrabApplication) : ViewModel() {

    val settingsState: StateFlow<UserSettings?> = app.settingsDataStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val settings: StateFlow<UserSettings> = app.settingsDataStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, UserSettings())

    val downloads: StateFlow<List<DownloadTask>> = app.downloadQueueManager.tasks
    val history: StateFlow<List<HistoryItem>> = app.historyRepository.historyItems
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val engineUpdateLogs: StateFlow<List<EngineUpdateRecord>> = app.historyRepository.engineUpdateLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _urlInput = MutableStateFlow("")
    val urlInput: StateFlow<String> = _urlInput.asStateFlow()

    private val _detectedSource = MutableStateFlow<SupportedSource?>(null)
    val detectedSource: StateFlow<SupportedSource?> = _detectedSource.asStateFlow()

    private val _analysisState = MutableStateFlow<AnalysisState>(AnalysisState.Idle)
    val analysisState: StateFlow<AnalysisState> = _analysisState.asStateFlow()

    private val _selectedDownloadType = MutableStateFlow(DownloadType.VIDEO_AUDIO)
    val selectedDownloadType: StateFlow<DownloadType> = _selectedDownloadType.asStateFlow()

    private val _selectedVideoContainer = MutableStateFlow(VideoContainer.MP4)
    val selectedVideoContainer: StateFlow<VideoContainer> = _selectedVideoContainer.asStateFlow()

    private val _selectedAudioContainer = MutableStateFlow(AudioContainer.M4A)
    val selectedAudioContainer: StateFlow<AudioContainer> = _selectedAudioContainer.asStateFlow()

    private val _selectedFormatId = MutableStateFlow<String?>(null)
    val selectedFormatId: StateFlow<String?> = _selectedFormatId.asStateFlow()

    private val _downloadSubtitlesWithVideo = MutableStateFlow(false)
    val downloadSubtitlesWithVideo: StateFlow<Boolean> = _downloadSubtitlesWithVideo.asStateFlow()

    private val _selectedSubtitleCodes = MutableStateFlow<Set<String>>(emptySet())
    val selectedSubtitleCodes: StateFlow<Set<String>> = _selectedSubtitleCodes.asStateFlow()

    private val _selectedSubtitleFormat = MutableStateFlow(SubtitleFormat.SRT)
    val selectedSubtitleFormat: StateFlow<SubtitleFormat> = _selectedSubtitleFormat.asStateFlow()

    private val _selectedTranscriptFormat = MutableStateFlow(TranscriptFormat.TXT)
    val selectedTranscriptFormat: StateFlow<TranscriptFormat> = _selectedTranscriptFormat.asStateFlow()

    private val _subtitlePreview = MutableStateFlow<SubtitlePreviewState?>(null)
    val subtitlePreview: StateFlow<SubtitlePreviewState?> = _subtitlePreview.asStateFlow()

    // Playlist workspace
    private val _playlistInput = MutableStateFlow("")
    val playlistInput: StateFlow<String> = _playlistInput.asStateFlow()

    private val _playlistState = MutableStateFlow<PlaylistState>(PlaylistState.Idle)
    val playlistState: StateFlow<PlaylistState> = _playlistState.asStateFlow()

    private val _playlistDownloadType = MutableStateFlow(DownloadType.VIDEO_AUDIO)
    val playlistDownloadType: StateFlow<DownloadType> = _playlistDownloadType.asStateFlow()

    private val _playlistQuality = MutableStateFlow("1080p")
    val playlistQuality: StateFlow<String> = _playlistQuality.asStateFlow()

    // Storage & Engine
    private val _storageStats = MutableStateFlow(app.storageManager.computeStorageStats())
    val storageStats: StateFlow<StorageStats> = _storageStats.asStateFlow()

    private val _engineInfo = MutableStateFlow(EngineInfo())
    val engineInfo: StateFlow<EngineInfo> = _engineInfo.asStateFlow()

    private val _appUpdateInfo = MutableStateFlow(AppUpdateInfo(currentVersion = BuildConfig.VERSION_NAME))
    val appUpdateInfo: StateFlow<AppUpdateInfo> = _appUpdateInfo.asStateFlow()

    private var didAutoCheckAppUpdate = false

    // Transient feedback snackbar messages
    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    init {
        viewModelScope.launch {
            settings.collect { s ->
                DiagnosticLogger.enabled = s.debugLogging
                _engineInfo.value = app.engineUpdateManager.buildEngineInfo(
                    installedVersion = s.installedEngineVersion,
                    latestVersion = s.latestDetectedEngineVersion,
                    lastCheckedAt = s.lastEngineCheckTimestamp,
                    changelog = s.lastEngineChangelog,
                    isChecking = _engineInfo.value.isChecking,
                    shaVerified = _engineInfo.value.sha256Verified
                )
                if (!didAutoCheckAppUpdate && s.onboardingCompleted) {
                    didAutoCheckAppUpdate = true
                    checkAppUpdates(silent = true, repoOverride = s.appUpdateRepo)
                }
            }
        }
        refreshStorageStats()
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun showMessage(message: String) {
        _statusMessage.value = message
    }

    fun updateUrlInput(newText: String) {
        _urlInput.value = newText
        val validation = UrlValidator.validate(newText)
        _detectedSource.value = (validation as? UrlValidationResult.Valid)?.source
    }

    fun handleIncomingSharedUrl(sharedText: String) {
        val urls = UrlValidator.extractMultipleUrls(sharedText)
        val first = urls.firstOrNull() ?: return
        updateUrlInput(first)
        analyzeCurrentUrl()
    }

    fun pasteUrlFromClipboard(context: Context) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val text = clipboard?.primaryClip?.getItemAt(0)?.text?.toString()?.trim().orEmpty()
        if (text.isBlank()) {
            showMessage("Clipboard is empty.")
            return
        }
        updateUrlInput(text)
        showMessage("Pasted URL from clipboard.")
    }

    fun clearUrl() {
        _urlInput.value = ""
        _detectedSource.value = null
        _analysisState.value = AnalysisState.Idle
        _selectedFormatId.value = null
        _selectedSubtitleCodes.value = emptySet()
    }

    fun analyzeCurrentUrl() {
        val validation = UrlValidator.validate(_urlInput.value)
        if (validation is UrlValidationResult.Invalid) {
            _analysisState.value = AnalysisState.Error(
                title = "Invalid URL",
                message = validation.reason
            )
            return
        }
        val valid = validation as UrlValidationResult.Valid
        _detectedSource.value = valid.source
        _analysisState.value = AnalysisState.Loading

        viewModelScope.launch {
            val result = app.mediaExtractor.extract(valid.normalizedUrl, valid.source)
            result.onSuccess { info ->
                _analysisState.value = AnalysisState.Success(info)
                val defaultType = settings.value.defaultDownloadType
                _selectedDownloadType.value = defaultType
                _selectedVideoContainer.value = settings.value.defaultVideoFormat
                _selectedAudioContainer.value = settings.value.defaultAudioFormat
                _selectedSubtitleFormat.value = settings.value.defaultSubtitleFormat
                _selectedTranscriptFormat.value = settings.value.defaultTranscriptFormat
                val firstMatching = pickDefaultFormat(info.formats, defaultType)
                _selectedFormatId.value = firstMatching?.formatId
                _selectedSubtitleCodes.value = emptySet()
            }.onFailure { err ->
                DiagnosticLogger.log("ERROR", "Analyze failed: ${err.message}")
                _analysisState.value = AnalysisState.Error(
                    title = "Could not analyze link",
                    message = "Check your internet connection and verify the link is public.",
                    techDetails = "${err::class.java.simpleName}: ${err.message}"
                )
            }
        }
    }

    fun setDownloadType(type: DownloadType) {
        _selectedDownloadType.value = type
        val currentMedia = (_analysisState.value as? AnalysisState.Success)?.media ?: return
        _selectedFormatId.value = pickDefaultFormat(currentMedia.formats, type)?.formatId
    }

    fun setVideoContainer(container: VideoContainer) {
        _selectedVideoContainer.value = container
    }

    fun setAudioContainer(container: AudioContainer) {
        _selectedAudioContainer.value = container
    }

    fun selectFormat(formatId: String) {
        _selectedFormatId.value = formatId
    }

    fun toggleDownloadSubtitlesWithVideo(enabled: Boolean) {
        _downloadSubtitlesWithVideo.value = enabled
    }

    fun toggleSubtitleLanguage(code: String) {
        _selectedSubtitleCodes.update { current ->
            if (code in current) current - code else current + code
        }
    }

    fun setSubtitleFormat(format: SubtitleFormat) {
        _selectedSubtitleFormat.value = format
    }

    fun setTranscriptFormat(format: TranscriptFormat) {
        _selectedTranscriptFormat.value = format
    }

    fun startSelectedDownload() {
        val media = (_analysisState.value as? AnalysisState.Success)?.media ?: return
        val format = media.formats.find { it.formatId == _selectedFormatId.value }
            ?: pickDefaultFormat(media.formats, _selectedDownloadType.value)

        if (format == null || format.url.isNullOrBlank()) {
            showMessage("No direct downloadable stream is exposed for this format. You can still save subtitles/transcripts or open the original URL.")
            return
        }

        val containerExt = when (_selectedDownloadType.value) {
            DownloadType.AUDIO_ONLY -> _selectedAudioContainer.value.ext
            else -> format.container
        }

        val task = DownloadTask(
            id = UUID.randomUUID().toString(),
            sourceUrl = media.sourceUrl,
            title = media.title,
            uploader = media.uploader,
            thumbnailUrl = media.thumbnailUrl,
            downloadType = _selectedDownloadType.value,
            formatExt = containerExt,
            quality = format.quality,
            downloadUrl = format.url,
            secondaryDownloadUrl = if (_selectedDownloadType.value == DownloadType.VIDEO_AUDIO) format.secondaryAudioUrl else null,
            requestUserAgent = format.requestUserAgent,
            requestReferer = format.requestReferer,
            requestCookie = format.requestCookie,
            totalBytes = format.filesizeBytes ?: 0L,
            state = DownloadState.QUEUED
        )
        app.downloadQueueManager.enqueue(task)
        showMessage("Added \"${media.title}\" to download queue.")

        if (_downloadSubtitlesWithVideo.value && _selectedSubtitleCodes.value.isNotEmpty()) {
            downloadSelectedSubtitles(media)
        }
    }

    fun downloadSelectedSubtitles(media: MediaInfo) {
        val chosen = media.subtitles.filter { it.languageCode in _selectedSubtitleCodes.value }
        if (chosen.isEmpty()) {
            showMessage("Select at least one subtitle language first.")
            return
        }
        val format = _selectedSubtitleFormat.value
        viewModelScope.launch {
            var saved = 0
            chosen.forEach { track ->
                app.subtitleManager.fetchCues(track).onSuccess { cues ->
                    val content = app.subtitleManager.formatSubtitles(cues, format)
                    val fileName = "${UrlValidator.sanitizeFilename(media.title, 60)}.${track.languageCode}.${format.ext}"
                    val (path, uri) = app.storageManager.saveTextFile(
                        fileName = fileName,
                        content = content,
                        mimeType = app.storageManager.mimeTypeForExt(format.ext),
                        customFolderUri = settings.value.customFolderUri
                    )
                    app.historyRepository.addHistory(
                        HistoryItem(
                            taskId = UUID.randomUUID().toString(),
                            title = "${media.title} (${track.languageName} subtitles)",
                            uploader = media.uploader,
                            sourceUrl = media.sourceUrl,
                            thumbnailUrl = media.thumbnailUrl,
                            downloadType = "Subtitles",
                            formatExt = format.ext,
                            quality = track.languageCode.uppercase(),
                            fileSizeBytes = content.toByteArray().size.toLong(),
                            filePath = path,
                            fileUri = uri?.toString(),
                            status = DownloadState.COMPLETED.label
                        )
                    )
                    saved++
                }
            }
            refreshStorageStats()
            showMessage(if (saved > 0) "Saved $saved subtitle file(s) as ${format.label}." else "Could not retrieve selected subtitles.")
        }
    }

    fun previewTrack(track: SubtitleTrack, isTranscript: Boolean) {
        _subtitlePreview.value = SubtitlePreviewState(
            track = track,
            cues = emptyList(),
            formattedText = "",
            isTranscript = isTranscript,
            isLoading = true
        )
        viewModelScope.launch {
            app.subtitleManager.fetchCues(track).onSuccess { cues ->
                val text = if (isTranscript) {
                    app.subtitleManager.formatTranscript(cues, _selectedTranscriptFormat.value)
                } else {
                    app.subtitleManager.formatSubtitles(cues, _selectedSubtitleFormat.value)
                }
                _subtitlePreview.value = SubtitlePreviewState(
                    track = track,
                    cues = cues,
                    formattedText = text,
                    isTranscript = isTranscript,
                    isLoading = false
                )
            }.onFailure { err ->
                _subtitlePreview.value = SubtitlePreviewState(
                    track = track,
                    cues = emptyList(),
                    formattedText = "",
                    isTranscript = isTranscript,
                    isLoading = false,
                    error = err.message ?: "Unable to fetch captions from source."
                )
            }
        }
    }

    fun savePreviewedTrack(mediaTitle: String, uploader: String, sourceUrl: String, thumb: String?) {
        val preview = _subtitlePreview.value ?: return
        if (preview.formattedText.isBlank()) return
        val ext = if (preview.isTranscript) _selectedTranscriptFormat.value.ext else _selectedSubtitleFormat.value.ext
        viewModelScope.launch {
            val fileName = "${UrlValidator.sanitizeFilename(mediaTitle, 58)}_${if (preview.isTranscript) "transcript" else "subs"}_${preview.track.languageCode}.$ext"
            val (path, uri) = app.storageManager.saveTextFile(
                fileName = fileName,
                content = preview.formattedText,
                mimeType = app.storageManager.mimeTypeForExt(ext),
                customFolderUri = settings.value.customFolderUri
            )
            app.historyRepository.addHistory(
                HistoryItem(
                    taskId = UUID.randomUUID().toString(),
                    title = "$mediaTitle (${if (preview.isTranscript) "Transcript" else "Subtitles"} · ${preview.track.languageName})",
                    uploader = uploader,
                    sourceUrl = sourceUrl,
                    thumbnailUrl = thumb,
                    downloadType = if (preview.isTranscript) "Transcript" else "Subtitles",
                    formatExt = ext,
                    quality = preview.track.languageCode.uppercase(),
                    fileSizeBytes = preview.formattedText.toByteArray().size.toLong(),
                    filePath = path,
                    fileUri = uri?.toString(),
                    status = DownloadState.COMPLETED.label
                )
            )
            refreshStorageStats()
            showMessage("Saved ${fileName}.")
        }
    }

    fun dismissSubtitlePreview() {
        _subtitlePreview.value = null
    }

    // --- Queue actions ---
    fun pauseDownload(taskId: String) = app.downloadQueueManager.pause(taskId)
    fun resumeDownload(taskId: String) = app.downloadQueueManager.resume(taskId)
    fun retryDownload(taskId: String) = app.downloadQueueManager.retry(taskId)
    fun cancelDownload(taskId: String) = app.downloadQueueManager.cancel(taskId)
    fun removeDownload(taskId: String) = app.downloadQueueManager.remove(taskId)
    fun clearFinishedDownloads() = app.downloadQueueManager.clearFinished()

    // --- Playlist actions ---
    fun updatePlaylistInput(text: String) {
        _playlistInput.value = text
    }

    fun setPlaylistDownloadType(type: DownloadType) {
        _playlistDownloadType.value = type
    }

    fun setPlaylistQuality(quality: String) {
        _playlistQuality.value = quality
    }

    fun analyzePlaylist() {
        _playlistState.value = PlaylistState.Loading
        viewModelScope.launch {
            app.playlistManager.analyzeInput(_playlistInput.value)
                .onSuccess { info ->
                    _playlistState.value = PlaylistState.Success(info)
                }
                .onFailure { err ->
                    _playlistState.value = PlaylistState.Error(
                        title = "Playlist analysis failed",
                        message = err.message ?: "Verify the playlist or links are public.",
                        techDetails = "${err::class.java.simpleName}: ${err.message}"
                    )
                }
        }
    }

    fun togglePlaylistEntry(id: String) {
        val current = (_playlistState.value as? PlaylistState.Success)?.playlist ?: return
        val updated = current.entries.map {
            if (it.id == id && it.isAvailable) it.copy(isSelected = !it.isSelected) else it
        }
        _playlistState.value = PlaylistState.Success(current.copy(entries = updated))
    }

    fun selectAllPlaylistEntries(select: Boolean) {
        val current = (_playlistState.value as? PlaylistState.Success)?.playlist ?: return
        val updated = current.entries.map { it.copy(isSelected = select && it.isAvailable) }
        _playlistState.value = PlaylistState.Success(current.copy(entries = updated))
    }

    fun selectFirstNPlaylistEntries(n: Int) {
        val current = (_playlistState.value as? PlaylistState.Success)?.playlist ?: return
        val updated = current.entries.mapIndexed { idx, entry ->
            entry.copy(isSelected = idx < n && entry.isAvailable)
        }
        _playlistState.value = PlaylistState.Success(current.copy(entries = updated))
    }

    fun selectLastNPlaylistEntries(n: Int) {
        val current = (_playlistState.value as? PlaylistState.Success)?.playlist ?: return
        val threshold = (current.entries.size - n).coerceAtLeast(0)
        val updated = current.entries.mapIndexed { idx, entry ->
            entry.copy(isSelected = idx >= threshold && entry.isAvailable)
        }
        _playlistState.value = PlaylistState.Success(current.copy(entries = updated))
    }

    fun selectPlaylistRange(startOneBased: Int, endOneBased: Int) {
        val current = (_playlistState.value as? PlaylistState.Success)?.playlist ?: return
        val lo = minOf(startOneBased, endOneBased)
        val hi = maxOf(startOneBased, endOneBased)
        val updated = current.entries.map { entry ->
            entry.copy(isSelected = entry.index in lo..hi && entry.isAvailable)
        }
        _playlistState.value = PlaylistState.Success(current.copy(entries = updated))
    }

    fun queueSelectedPlaylistEntries(onlySelected: Boolean = true) {
        val current = (_playlistState.value as? PlaylistState.Success)?.playlist ?: return
        val targets = current.entries.filter {
            it.isAvailable && (!onlySelected || it.isSelected)
        }
        if (targets.isEmpty()) {
            showMessage("No available entries selected.")
            return
        }
        viewModelScope.launch {
            var queuedCount = 0
            var skippedCount = 0
            targets.forEach { entry ->
                val validation = UrlValidator.validate(entry.url)
                if (validation is UrlValidationResult.Valid) {
                    val info = app.mediaExtractor.extract(validation.normalizedUrl, validation.source).getOrNull()
                    val dlType = entry.overrideDownloadType ?: _playlistDownloadType.value
                    val directFmt = info?.formats?.firstOrNull { !it.url.isNullOrBlank() && if (dlType == DownloadType.AUDIO_ONLY) it.hasAudio && !it.hasVideo else it.hasVideo }
                        ?: info?.formats?.firstOrNull { !it.url.isNullOrBlank() }
                    if (directFmt?.url != null) {
                        app.downloadQueueManager.enqueue(
                            DownloadTask(
                                id = UUID.randomUUID().toString(),
                                sourceUrl = entry.url,
                                title = entry.title,
                                uploader = entry.uploader,
                                thumbnailUrl = entry.thumbnailUrl,
                                downloadType = dlType,
                                formatExt = directFmt.container,
                                quality = entry.overrideQuality ?: directFmt.quality,
                                downloadUrl = directFmt.url,
                                secondaryDownloadUrl = if (dlType == DownloadType.VIDEO_AUDIO) directFmt.secondaryAudioUrl else null,
                                requestUserAgent = directFmt.requestUserAgent,
                                requestReferer = directFmt.requestReferer,
                                requestCookie = directFmt.requestCookie,
                                totalBytes = directFmt.filesizeBytes ?: 0L,
                                state = DownloadState.QUEUED
                            )
                        )
                        queuedCount++
                    } else {
                        skippedCount++
                    }
                } else {
                    skippedCount++
                }
            }
            val msg = when {
                queuedCount > 0 && skippedCount == 0 -> "Queued $queuedCount playlist item(s)."
                queuedCount > 0 && skippedCount > 0 -> "Queued $queuedCount item(s). $skippedCount item(s) did not expose direct streams."
                else -> "None of the selected entries exposed direct streams. You can open them individually on Home."
            }
            showMessage(msg)
        }
    }

    // --- History actions ---
    fun deleteHistoryEntry(item: HistoryItem, alsoDeleteFile: Boolean) {
        viewModelScope.launch {
            if (alsoDeleteFile) {
                val deleted = app.storageManager.deleteFileOnly(item.filePath, item.fileUri)
                showMessage(if (deleted) "Deleted history entry and media file." else "History removed; file was already absent.")
            } else {
                showMessage("Removed history entry. Media file kept on device.")
            }
            app.historyRepository.deleteHistoryEntry(item.id)
            refreshStorageStats()
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            app.historyRepository.clearHistory()
            showMessage("Cleared download history (media files untouched).")
        }
    }

    fun openFile(filePath: String?, fileUri: String?, ext: String) {
        if (!app.storageManager.openFile(filePath, fileUri, ext)) {
            showMessage("No compatible app found or file was moved.")
        }
    }

    fun shareFile(filePath: String?, fileUri: String?, ext: String, title: String) {
        if (!app.storageManager.shareFile(filePath, fileUri, ext, title)) {
            showMessage("Unable to share this file.")
        }
    }

    fun openExternalUrl(url: String) {
        if (!app.storageManager.openUrlExternally(url)) {
            showMessage("Unable to open link.")
        }
    }

    // --- Settings & Onboarding ---
    fun updateSettings(transform: (UserSettings) -> UserSettings) {
        viewModelScope.launch {
            app.settingsDataStore.update(transform)
        }
    }

    fun setThemeMode(mode: ThemeMode) = updateSettings { it.copy(themeMode = mode) }

    fun completeOnboarding(
        goal: String,
        quality: String,
        subtitlePref: com.codesun.sungrab.domain.model.SubtitlePreference,
        wifiOnly: Boolean,
        themeMode: ThemeMode,
        notificationsEnabled: Boolean
    ) {
        viewModelScope.launch {
            app.settingsDataStore.update {
                it.copy(
                    onboardingCompleted = true,
                    onboardingGoal = goal,
                    defaultVideoQuality = quality,
                    defaultDownloadType = if (quality == "Audio Only") DownloadType.AUDIO_ONLY else DownloadType.VIDEO_AUDIO,
                    defaultSubtitlePreference = subtitlePref,
                    wifiOnly = wifiOnly,
                    themeMode = themeMode,
                    notificationsEnabled = notificationsEnabled
                )
            }
        }
    }

    fun onCustomFolderSelected(context: Context, uri: Uri) {
        runCatching {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            context.contentResolver.takePersistableUriPermission(uri, flags)
        }
        val displayName = app.storageManager.resolveFolderDisplayName(uri.toString())
        updateSettings { it.copy(customFolderUri = uri.toString(), customFolderName = displayName) }
        showMessage("Download folder set to $displayName.")
    }

    fun refreshStorageStats() {
        _storageStats.value = app.storageManager.computeStorageStats()
    }

    fun clearTempFiles() {
        val freed = app.storageManager.clearTempFiles()
        refreshStorageStats()
        showMessage("Cleared ${FormatUtils.formatBytes(freed)} of temporary files.")
    }

    fun clearImageCache() {
        val freed = app.storageManager.clearImageCache()
        refreshStorageStats()
        showMessage("Cleared ${FormatUtils.formatBytes(freed)} of thumbnail cache.")
    }

    fun resetSettings() {
        viewModelScope.launch {
            app.settingsDataStore.resetDefaults()
            showMessage("Preferences reset to defaults.")
        }
    }

    fun exportSettingsJson(): String = app.settingsDataStore.exportToJson(settings.value)

    fun importSettingsJson(rawJson: String) {
        viewModelScope.launch {
            val ok = app.settingsDataStore.importFromJson(rawJson)
            showMessage(if (ok) "Settings imported successfully." else "Invalid settings JSON.")
        }
    }

    // --- Engine Updates ---
    fun checkEngineUpdates() {
        val current = settings.value
        _engineInfo.update { it.copy(isChecking = true, statusMessage = "Checking official yt-dlp releases…") }
        viewModelScope.launch {
            val res = app.engineUpdateManager.checkLatestRelease(
                installedVersion = current.installedEngineVersion,
                channel = current.updateChannel
            )
            res.onSuccess { remote ->
                val now = System.currentTimeMillis()
                app.settingsDataStore.update {
                    it.copy(
                        latestDetectedEngineVersion = remote.versionTag,
                        lastEngineCheckTimestamp = now,
                        lastEngineChangelog = remote.changelog
                    )
                }
                val isNewer = app.engineUpdateManager.isNewerVersion(current.installedEngineVersion, remote.versionTag)
                app.historyRepository.logEngineUpdate(
                    version = remote.versionTag,
                    releaseDate = remote.publishedDate,
                    status = if (isNewer) "Update Available" else "Up to Date",
                    notes = if (remote.hasChecksumsAsset) "SHA2-256 manifest verified on GitHub" else "Release notes fetched"
                )
                _engineInfo.value = app.engineUpdateManager.buildEngineInfo(
                    installedVersion = current.installedEngineVersion,
                    latestVersion = remote.versionTag,
                    lastCheckedAt = now,
                    changelog = remote.changelog,
                    isChecking = false,
                    shaVerified = remote.hasChecksumsAsset
                )
                showMessage(if (isNewer) "yt-dlp ${remote.versionTag} available." else "Engine metadata is up to date.")
            }.onFailure { err ->
                _engineInfo.update {
                    it.copy(isChecking = false, statusMessage = "Offline · Using installed ${current.installedEngineVersion}")
                }
                app.historyRepository.logEngineUpdate(
                    version = current.installedEngineVersion,
                    releaseDate = FormatUtils.formatDate(System.currentTimeMillis()),
                    status = "Check Failed",
                    notes = err.message ?: "Network unavailable"
                )
                showMessage("Unable to check updates. Keeping installed version.")
            }
        }
    }

    fun applyEngineMetadataUpdate() {
        val latest = settings.value.latestDetectedEngineVersion ?: return
        val current = settings.value.installedEngineVersion
        viewModelScope.launch {
            app.settingsDataStore.update {
                it.copy(
                    previousEngineVersion = current,
                    installedEngineVersion = latest
                )
            }
            app.historyRepository.logEngineUpdate(
                version = latest,
                releaseDate = FormatUtils.formatDate(System.currentTimeMillis()),
                status = "Profile Updated",
                notes = "Switched extractor schema profile from $current to $latest (no remote native code executed)."
            )
            showMessage("Updated engine schema profile to $latest.")
        }
    }

    fun rollbackEngineVersion() {
        val prev = settings.value.previousEngineVersion ?: return
        viewModelScope.launch {
            app.settingsDataStore.update {
                it.copy(installedEngineVersion = prev, previousEngineVersion = null)
            }
            app.historyRepository.logEngineUpdate(
                version = prev,
                releaseDate = FormatUtils.formatDate(System.currentTimeMillis()),
                status = "Rolled Back",
                notes = "Reverted to previous compatible profile $prev"
            )
            showMessage("Rolled back to $prev.")
        }
    }

    // --- In-App GitHub Release Self-Update ---
    fun updateAppUpdateRepo(repo: String) {
        val cleaned = com.codesun.sungrab.core.engine.AppUpdateManager.sanitizeRepoSlug(repo) ?: repo.trim()
        updateSettings { it.copy(appUpdateRepo = cleaned.ifBlank { "CodeWithRafsun/SunGrab" }) }
    }

    fun checkAppUpdates(silent: Boolean = false, repoOverride: String? = null) {
        val repo = (repoOverride ?: settings.value.appUpdateRepo).trim().ifBlank { "CodeWithRafsun/SunGrab" }
        if (_appUpdateInfo.value.isChecking) return
        _appUpdateInfo.update {
            it.copy(
                currentVersion = BuildConfig.VERSION_NAME,
                isChecking = true,
                errorMessage = null,
                statusMessage = "Checking GitHub releases ($repo)…"
            )
        }
        viewModelScope.launch {
            val result = app.appUpdateManager.checkLatestRelease(repo, BuildConfig.VERSION_NAME)
            val now = System.currentTimeMillis()
            result.onSuccess { remote ->
                val isNewer = com.codesun.sungrab.core.engine.AppUpdateManager.isNewerRelease(
                    BuildConfig.VERSION_NAME,
                    remote.tagName
                )
                _appUpdateInfo.update {
                    it.copy(
                        currentVersion = BuildConfig.VERSION_NAME,
                        latestVersion = remote.tagName,
                        releaseTitle = remote.releaseTitle,
                        publishedDate = remote.publishedDate,
                        changelog = remote.changelog,
                        apkAssetName = remote.apkAsset?.name,
                        apkDownloadUrl = remote.apkAsset?.downloadUrl,
                        apkSizeBytes = remote.apkAsset?.sizeBytes ?: 0L,
                        releaseHtmlUrl = remote.htmlUrl,
                        updateAvailable = isNewer && remote.apkAsset != null,
                        isChecking = false,
                        lastCheckedAt = now,
                        downloadedApkPath = null,
                        errorMessage = null,
                        statusMessage = when {
                            isNewer && remote.apkAsset != null -> "New release ${remote.tagName} available!"
                            isNewer -> "Release ${remote.tagName} found (no APK attached yet)"
                            else -> "Up to date (v${BuildConfig.VERSION_NAME})"
                        }
                    )
                }
                if (!silent) {
                    showMessage(
                        when {
                            isNewer && remote.apkAsset != null -> "SunGrab ${remote.tagName} is ready to download."
                            isNewer -> "Found ${remote.tagName}, but no APK asset was uploaded."
                            else -> "SunGrab is already up to date."
                        }
                    )
                }
            }.onFailure { err ->
                _appUpdateInfo.update {
                    it.copy(
                        isChecking = false,
                        lastCheckedAt = now,
                        errorMessage = if (silent) null else (err.message ?: "Unable to check GitHub releases."),
                        statusMessage = if (silent) "Ready to check GitHub releases" else "Check failed"
                    )
                }
                if (!silent) {
                    showMessage(err.message ?: "Unable to check GitHub releases.")
                }
            }
        }
    }

    fun downloadAndInstallAppUpdate() {
        val current = _appUpdateInfo.value
        if (current.isDownloading) return
        if (!current.downloadedApkPath.isNullOrBlank()) {
            val file = java.io.File(current.downloadedApkPath)
            if (file.exists()) {
                installDownloadedAppUpdate()
                return
            }
        }
        if (current.apkDownloadUrl.isNullOrBlank()) {
            showMessage("No APK download link available for this release.")
            return
        }
        _appUpdateInfo.update {
            it.copy(
                isDownloading = true,
                downloadProgress = 0f,
                downloadedBytes = 0L,
                errorMessage = null,
                statusMessage = "Downloading ${current.apkAssetName ?: "update APK"}…"
            )
        }
        viewModelScope.launch {
            app.appUpdateManager.downloadUpdateApk(current) { downloaded, total, progress ->
                _appUpdateInfo.update {
                    it.copy(
                        downloadedBytes = downloaded,
                        apkSizeBytes = if (total > 0L) total else it.apkSizeBytes,
                        downloadProgress = progress,
                        statusMessage = if (total > 0L) {
                            "Downloading ${(progress * 100).toInt()}%…"
                        } else {
                            "Downloading ${FormatUtils.formatBytes(downloaded)}…"
                        }
                    )
                }
            }.onSuccess { apkFile ->
                _appUpdateInfo.update {
                    it.copy(
                        isDownloading = false,
                        downloadProgress = 1f,
                        downloadedApkPath = apkFile.absolutePath,
                        statusMessage = "Download complete · Ready to install"
                    )
                }
                installDownloadedAppUpdate()
            }.onFailure { err ->
                _appUpdateInfo.update {
                    it.copy(
                        isDownloading = false,
                        errorMessage = err.message ?: "Failed to download update APK.",
                        statusMessage = "Update download failed"
                    )
                }
                showMessage(err.message ?: "Failed to download update APK.")
            }
        }
    }

    fun installDownloadedAppUpdate() {
        val path = _appUpdateInfo.value.downloadedApkPath ?: return
        val apkFile = java.io.File(path)
        if (!apkFile.exists()) {
            _appUpdateInfo.update { it.copy(downloadedApkPath = null) }
            showMessage("Update file missing. Tap Download again.")
            return
        }
        if (!app.appUpdateManager.canInstallPackages()) {
            showMessage("Allow 'Install unknown apps' for SunGrab, then tap Install Update again.")
            app.appUpdateManager.openInstallUnknownAppsSettings()
            return
        }
        app.appUpdateManager.launchInPlaceInstaller(apkFile).onFailure { err ->
            showMessage("Could not launch installer: ${err.message}")
        }
    }

    // --- Diagnostics & Clipboard ---
    fun buildDiagnosticsText(includeLogs: Boolean): String {
        val s = settings.value
        val stats = _storageStats.value
        return buildString {
            appendLine("SunGrab Diagnostics (CodeSun)")
            appendLine("App Version: ${BuildConfig.VERSION_NAME} (code ${BuildConfig.VERSION_CODE})")
            appendLine("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("ABIs: ${Build.SUPPORTED_ABIS.joinToString(", ")}")
            appendLine("Engine Profile: yt-dlp ${s.installedEngineVersion} (${s.updateChannel.label})")
            appendLine("Storage Free: ${FormatUtils.formatBytes(stats.availableBytes)}")
            appendLine("Wi-Fi Only: ${s.wifiOnly} | Max Concurrent: ${s.maxConcurrentDownloads}")
            if (includeLogs) {
                appendLine()
                appendLine("--- Local Debug Log ---")
                appendLine(DiagnosticLogger.dump())
            }
        }
    }

    fun copyToClipboard(context: Context, label: String, text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
        showMessage("Copied $label to clipboard.")
    }

    private fun pickDefaultFormat(formats: List<MediaFormat>, type: DownloadType): MediaFormat? {
        if (formats.isEmpty()) return null
        return when (type) {
            DownloadType.VIDEO_AUDIO ->
                formats.firstOrNull { it.hasVideo && !it.url.isNullOrBlank() && (it.hasAudio || !it.secondaryAudioUrl.isNullOrBlank()) }
                    ?: formats.firstOrNull { it.hasVideo && !it.url.isNullOrBlank() }
                    ?: formats.firstOrNull { it.hasVideo && it.hasAudio }
                    ?: formats.firstOrNull()
            DownloadType.VIDEO_ONLY ->
                formats.firstOrNull { it.hasVideo && !it.hasAudio && !it.url.isNullOrBlank() }
                    ?: formats.firstOrNull { it.hasVideo && !it.url.isNullOrBlank() }
                    ?: formats.firstOrNull { it.hasVideo }
                    ?: formats.firstOrNull()
            DownloadType.AUDIO_ONLY ->
                formats.firstOrNull { it.hasAudio && !it.hasVideo && !it.url.isNullOrBlank() }
                    ?: formats.firstOrNull { it.hasAudio && !it.url.isNullOrBlank() }
                    ?: formats.firstOrNull { it.hasAudio }
                    ?: formats.firstOrNull()
        }
    }

    class Factory(private val app: SunGrabApplication) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SunGrabViewModel(app) as T
        }
    }
}
