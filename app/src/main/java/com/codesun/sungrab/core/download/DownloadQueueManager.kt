package com.codesun.sungrab.core.download

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.codesun.sungrab.core.engine.MediaExtractor
import com.codesun.sungrab.core.engine.NativeMediaMuxer
import com.codesun.sungrab.core.security.DiagnosticLogger
import com.codesun.sungrab.core.security.UrlValidator
import com.codesun.sungrab.core.storage.StorageManager
import com.codesun.sungrab.data.datastore.SettingsDataStore
import com.codesun.sungrab.data.repository.HistoryRepository
import com.codesun.sungrab.domain.model.DownloadState
import com.codesun.sungrab.domain.model.DownloadTask
import com.codesun.sungrab.domain.model.DownloadType
import com.codesun.sungrab.domain.model.HistoryItem
import com.codesun.sungrab.domain.model.MediaFormat
import com.codesun.sungrab.domain.model.UrlValidationResult
import com.codesun.sungrab.domain.model.UserSettings
import com.codesun.sungrab.service.DownloadForegroundService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap

private class HttpStatusException(val code: Int, override val message: String) : RuntimeException(message)

/**
 * Manages concurrent real HTTP byte-stream downloads with pause/resume (when server supports
 * HTTP Range), automatic URL refresh on expired HTTP 403/410 links, throttled Room persistence,
 * Wi-Fi-only guard, and Android 14-16 safe foreground notifications.
 */
class DownloadQueueManager(
    private val context: Context,
    private val client: OkHttpClient,
    private val storageManager: StorageManager,
    private val historyRepository: HistoryRepository,
    private val settingsDataStore: SettingsDataStore,
    private val mediaExtractor: MediaExtractor
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeJobs = ConcurrentHashMap<String, Job>()
    private val lastPersistMs = ConcurrentHashMap<String, Long>()

    private val _tasks = MutableStateFlow<List<DownloadTask>>(emptyList())
    val tasks: StateFlow<List<DownloadTask>> = _tasks.asStateFlow()

    init {
        scope.launch {
            val saved = historyRepository.getAllTasksOnce().map { task ->
                if (task.state == DownloadState.DOWNLOADING ||
                    task.state == DownloadState.PREPARING ||
                    task.state == DownloadState.MERGING ||
                    task.state == DownloadState.CONVERTING
                ) {
                    task.copy(state = DownloadState.PAUSED)
                } else {
                    task
                }
            }
            _tasks.value = saved
        }
    }

    fun enqueue(task: DownloadTask) {
        scope.launch {
            _tasks.update { list -> listOf(task) + list.filterNot { it.id == task.id } }
            historyRepository.saveTask(task)
            lastPersistMs[task.id] = System.currentTimeMillis()
            DiagnosticLogger.log("ENGINE", "Queued download: ${task.title} (${task.formatExt})")
            processQueue()
        }
    }

    fun pause(taskId: String) {
        activeJobs.remove(taskId)?.cancel()
        updateTask(taskId, persistNow = true) {
            it.copy(state = DownloadState.PAUSED, speedBytesPerSec = 0L, etaSeconds = null)
        }
        updateServiceState()
    }

    fun resume(taskId: String) {
        updateTask(taskId, persistNow = true) { it.copy(state = DownloadState.QUEUED, errorMessage = null) }
        scope.launch { processQueue() }
    }

    fun retry(taskId: String) {
        updateTask(taskId, persistNow = true) {
            it.copy(
                state = DownloadState.QUEUED,
                errorMessage = null,
                technicalError = null,
                speedBytesPerSec = 0L,
                etaSeconds = null,
                retryCount = 0
            )
        }
        scope.launch { processQueue() }
    }

    fun cancel(taskId: String) {
        activeJobs.remove(taskId)?.cancel()
        cleanupPartFile(taskId)
        updateTask(taskId, persistNow = true) {
            it.copy(state = DownloadState.CANCELLED, speedBytesPerSec = 0L, etaSeconds = null)
        }
        updateServiceState()
    }

    fun remove(taskId: String) {
        activeJobs.remove(taskId)?.cancel()
        cleanupPartFile(taskId)
        lastPersistMs.remove(taskId)
        _tasks.update { list -> list.filterNot { it.id == taskId } }
        scope.launch { historyRepository.deleteTask(taskId) }
        updateServiceState()
    }

    fun clearFinished() {
        _tasks.update { list ->
            list.filterNot { it.state == DownloadState.COMPLETED || it.state == DownloadState.CANCELLED }
        }
        scope.launch { historyRepository.clearFinishedTasks() }
    }

    private suspend fun processQueue() {
        val settings = settingsDataStore.settingsFlow.first()
        val runningCount = activeJobs.size
        val allowedSlots = (settings.maxConcurrentDownloads - runningCount).coerceAtLeast(0)
        if (allowedSlots == 0) return

        val candidates = _tasks.value
            .filter { it.state == DownloadState.QUEUED }
            .sortedWith(compareByDescending<DownloadTask> { it.priority }.thenBy { it.createdAt })
            .take(allowedSlots)

        candidates.forEach { task ->
            if (!activeJobs.containsKey(task.id)) {
                val job = scope.launch { executeDownload(task, settings) }
                activeJobs[task.id] = job
            }
        }
    }

    private suspend fun executeDownload(initialTask: DownloadTask, settings: UserSettings) {
        val myJob = currentCoroutineContext()[Job]
        var currentTask = initialTask

        if (settings.wifiOnly && !isOnWifi()) {
            failTask(
                currentTask.id,
                userMessage = "Paused: Wi-Fi Only download mode is enabled.",
                techError = "Active network is metered or not Wi-Fi."
            )
            return
        }

        // If a persisted task lost its direct URL or headers, try refreshing right away.
        if (currentTask.downloadUrl.isNullOrBlank()) {
            val refreshed = refreshTaskUrls(currentTask)
            if (refreshed != null) {
                currentTask = refreshed
            } else {
                failTask(
                    currentTask.id,
                    userMessage = "No direct downloadable stream is exposed for this format.",
                    techError = "Source format URL is null or signature-protected."
                )
                return
            }
        }

        updateTask(currentTask.id, persistNow = true) {
            it.copy(state = DownloadState.PREPARING, errorMessage = null, technicalError = null)
        }
        if (settings.notificationsEnabled) {
            DownloadForegroundService.startOrUpdate(
                context,
                currentTask.title,
                "Preparing download…",
                -1
            )
        }

        var refreshedOnce = false
        try {
            while (true) {
                val videoPartFile = File(storageManager.tempDir(), "${currentTask.id}.part")
                val audioPartFile = if (!currentTask.secondaryDownloadUrl.isNullOrBlank()) {
                    File(storageManager.tempDir(), "${currentTask.id}_audio.part")
                } else null
                val userAgent = currentTask.requestUserAgent
                    ?: "Mozilla/5.0 (Linux; Android 15; Pixel 9) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Mobile Safari/537.36"

                try {
                    val primaryUrl = currentTask.downloadUrl ?: error("Missing primary download URL")
                    val primarySize = streamToFile(
                        task = currentTask,
                        url = primaryUrl,
                        targetFile = videoPartFile,
                        userAgent = userAgent,
                        baseDownloaded = 0L,
                        knownCombinedTotal = currentTask.totalBytes,
                        settings = settings
                    )

                    val finalTempFile: File
                    if (audioPartFile != null && !currentTask.secondaryDownloadUrl.isNullOrBlank()) {
                        val audioSize = streamToFile(
                            task = currentTask,
                            url = currentTask.secondaryDownloadUrl!!,
                            targetFile = audioPartFile,
                            userAgent = userAgent,
                            baseDownloaded = primarySize,
                            knownCombinedTotal = currentTask.totalBytes.coerceAtLeast(primarySize),
                            settings = settings
                        )
                        updateTask(currentTask.id, persistNow = true) {
                            it.copy(
                                state = DownloadState.MERGING,
                                progress = 0.96f,
                                speedBytesPerSec = 0L,
                                etaSeconds = null
                            )
                        }
                        if (settings.notificationsEnabled) {
                            DownloadForegroundService.updateProgress(
                                context,
                                currentTask.title,
                                "Merging video + audio…",
                                96
                            )
                        }
                        val mergedTemp = File(storageManager.tempDir(), "${currentTask.id}_merged.${currentTask.formatExt}")
                        val isWebm = currentTask.formatExt.equals("webm", ignoreCase = true)
                        val muxResult = NativeMediaMuxer.mux(
                            videoFile = videoPartFile,
                            audioFile = audioPartFile,
                            outputFile = mergedTemp,
                            isWebm = isWebm
                        )
                        finalTempFile = muxResult.getOrElse { muxErr ->
                            DiagnosticLogger.log("ERROR", "NativeMediaMuxer failed (${muxErr.message})")
                            throw muxErr
                        }
                        videoPartFile.delete()
                        audioPartFile.delete()
                        DiagnosticLogger.log("ENGINE", "Muxed video ($primarySize B) + audio ($audioSize B) natively")
                    } else {
                        finalTempFile = videoPartFile
                    }

                    // Move temp file into final SAF or Downloads destination
                    updateTask(currentTask.id, persistNow = true) {
                        it.copy(state = DownloadState.CONVERTING, progress = 0.99f)
                    }
                    val fileName = UrlValidator.buildFilename(
                        policy = settings.filenamePolicy,
                        title = currentTask.title,
                        uploader = currentTask.uploader,
                        quality = currentTask.quality,
                        date = null,
                        ext = currentTask.formatExt
                    )
                    val mime = storageManager.mimeTypeForExt(currentTask.formatExt)
                    val target = storageManager.createOutputTarget(fileName, mime, settings.customFolderUri)
                    target.outputStream.use { out ->
                        finalTempFile.inputStream().use { inp -> inp.copyTo(out) }
                    }
                    val finalSize = finalTempFile.length()
                    finalTempFile.delete()

                    val completedTask = currentTask.copy(
                        state = DownloadState.COMPLETED,
                        downloadedBytes = finalSize,
                        totalBytes = finalSize,
                        progress = 1f,
                        speedBytesPerSec = 0L,
                        etaSeconds = 0L,
                        outputPath = target.displayPath,
                        outputUri = target.uri?.toString(),
                        errorMessage = null,
                        technicalError = null,
                        updatedAt = System.currentTimeMillis()
                    )
                    updateTask(currentTask.id, persistNow = true) { completedTask }
                    historyRepository.addHistory(
                        HistoryItem(
                            taskId = completedTask.id,
                            title = completedTask.title,
                            uploader = completedTask.uploader,
                            sourceUrl = completedTask.sourceUrl,
                            thumbnailUrl = completedTask.thumbnailUrl,
                            downloadType = completedTask.downloadType.label,
                            formatExt = completedTask.formatExt,
                            quality = completedTask.quality,
                            fileSizeBytes = finalSize,
                            filePath = completedTask.outputPath.orEmpty(),
                            fileUri = completedTask.outputUri,
                            status = DownloadState.COMPLETED.label
                        )
                    )
                    DiagnosticLogger.log("ENGINE", "Completed download: $fileName ($finalSize bytes)")
                    break
                } catch (httpErr: HttpStatusException) {
                    if ((httpErr.code == 403 || httpErr.code == 410) && !refreshedOnce) {
                        refreshedOnce = true
                        DiagnosticLogger.log("ENGINE", "HTTP ${httpErr.code} on ${currentTask.title}; refreshing signed stream URL…")
                        updateTask(currentTask.id, persistNow = true) {
                            it.copy(
                                state = DownloadState.PREPARING,
                                errorMessage = "Refreshing expired stream link…",
                                speedBytesPerSec = 0L,
                                etaSeconds = null
                            )
                        }
                        val refreshed = refreshTaskUrls(currentTask)
                        if (refreshed != null) {
                            // Clear stale partial files because refreshed signed URLs may map to a new format/itag
                            cleanupPartFile(currentTask.id)
                            currentTask = refreshed
                            updateTask(currentTask.id, persistNow = true) {
                                refreshed.copy(
                                    state = DownloadState.PREPARING,
                                    downloadedBytes = 0L,
                                    progress = 0f,
                                    errorMessage = null,
                                    technicalError = null
                                )
                            }
                            continue
                        }
                    }
                    throw httpErr
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (err: Throwable) {
            DiagnosticLogger.log("ERROR", "Download failed for ${currentTask.title}: ${err.message}")
            val current = _tasks.value.find { it.id == currentTask.id }
            val isAccessDenied = (err as? HttpStatusException)?.code in setOf(403, 404, 410)
            if (!isAccessDenied && settings.retryFailedDownloads && (current?.retryCount ?: 0) < settings.maxRetryCount) {
                val nextRetry = (current?.retryCount ?: 0) + 1
                updateTask(currentTask.id, persistNow = true) {
                    it.copy(
                        retryCount = nextRetry,
                        state = DownloadState.QUEUED,
                        errorMessage = "Retrying ($nextRetry/${settings.maxRetryCount})…"
                    )
                }
            } else {
                failTask(
                    currentTask.id,
                    userMessage = friendlyErrorMessage(err),
                    techError = "${err::class.java.simpleName}: ${err.message}"
                )
            }
        } finally {
            if (myJob != null) {
                activeJobs.remove(currentTask.id, myJob)
            } else {
                activeJobs.remove(currentTask.id)
            }
            updateServiceState()
            processQueue()
        }
    }

    private suspend fun refreshTaskUrls(task: DownloadTask): DownloadTask? {
        val valid = UrlValidator.validate(task.sourceUrl) as? UrlValidationResult.Valid ?: return null
        val media = mediaExtractor.extract(valid.normalizedUrl, valid.source).getOrNull() ?: return null
        val match = pickMatchingFormat(media.formats, task) ?: return null
        val newUrl = match.url ?: return null
        return task.copy(
            downloadUrl = newUrl,
            secondaryDownloadUrl = if (task.downloadType == DownloadType.VIDEO_AUDIO) match.secondaryAudioUrl else null,
            requestUserAgent = match.requestUserAgent,
            requestReferer = match.requestReferer,
            requestCookie = match.requestCookie,
            totalBytes = match.filesizeBytes ?: task.totalBytes
        )
    }

    private fun pickMatchingFormat(formats: List<MediaFormat>, task: DownloadTask): MediaFormat? {
        val usable = formats.filter { !it.url.isNullOrBlank() }
        if (usable.isEmpty()) return null
        return when (task.downloadType) {
            DownloadType.AUDIO_ONLY -> {
                usable.firstOrNull { it.hasAudio && !it.hasVideo && it.container.equals(task.formatExt, true) }
                    ?: usable.firstOrNull { it.hasAudio && !it.hasVideo }
                    ?: usable.firstOrNull { it.hasAudio }
            }
            DownloadType.VIDEO_ONLY -> {
                usable.firstOrNull { it.hasVideo && it.quality.equals(task.quality, true) && it.container.equals(task.formatExt, true) }
                    ?: usable.firstOrNull { it.hasVideo && it.quality.equals(task.quality, true) }
                    ?: usable.firstOrNull { it.hasVideo && !it.hasAudio }
                    ?: usable.firstOrNull { it.hasVideo }
            }
            DownloadType.VIDEO_AUDIO -> {
                usable.firstOrNull {
                    it.hasVideo && (it.hasAudio || !it.secondaryAudioUrl.isNullOrBlank()) &&
                        it.quality.equals(task.quality, true) &&
                        it.container.equals(task.formatExt, true)
                }
                    ?: usable.firstOrNull {
                        it.hasVideo && (it.hasAudio || !it.secondaryAudioUrl.isNullOrBlank()) &&
                            it.quality.equals(task.quality, true)
                    }
                    ?: usable.firstOrNull { it.hasVideo && (it.hasAudio || !it.secondaryAudioUrl.isNullOrBlank()) }
                    ?: usable.firstOrNull { it.hasVideo }
            }
        }
    }

    private fun streamToFile(
        task: DownloadTask,
        url: String,
        targetFile: File,
        userAgent: String,
        baseDownloaded: Long,
        knownCombinedTotal: Long,
        settings: UserSettings,
        allowRangeReset: Boolean = true
    ): Long {
        var downloaded = if (targetFile.exists()) targetFile.length() else 0L
        val reqBuilder = Request.Builder()
            .url(url)
            .header("User-Agent", userAgent)
            .header("Accept", "*/*")
        if (!task.requestReferer.isNullOrBlank()) {
            reqBuilder.header("Referer", task.requestReferer)
        }
        if (!task.requestCookie.isNullOrBlank()) {
            reqBuilder.header("Cookie", task.requestCookie)
        }
        if (downloaded > 0L) {
            reqBuilder.header("Range", "bytes=$downloaded-")
        }

        client.newCall(reqBuilder.build()).execute().use { resp ->
            if (resp.code == 416 && allowRangeReset) {
                val rangeTotal = resp.header("Content-Range")
                    ?.substringAfter('/', "")
                    ?.toLongOrNull()
                if (rangeTotal != null && rangeTotal == downloaded && downloaded > 0L) {
                    return downloaded
                }
                targetFile.delete()
                return streamToFile(
                    task = task,
                    url = url,
                    targetFile = targetFile,
                    userAgent = userAgent,
                    baseDownloaded = baseDownloaded,
                    knownCombinedTotal = knownCombinedTotal,
                    settings = settings,
                    allowRangeReset = false
                )
            }
            if (!resp.isSuccessful && resp.code != 206) {
                throw HttpStatusException(resp.code, "Server returned HTTP ${resp.code} (${resp.message})")
            }
            val isResumed = resp.code == 206
            if (!isResumed) downloaded = 0L

            val supportsRange = isResumed ||
                resp.header("Accept-Ranges")?.contains("bytes", ignoreCase = true) == true
            val remainingLength = resp.body?.contentLength() ?: -1L
            val partTotal = if (remainingLength > 0L) downloaded + remainingLength else 0L
            val combinedTotal = maxOf(knownCombinedTotal, baseDownloaded + partTotal)

            val body = resp.body ?: error("Empty response body from media server")
            body.byteStream().use { input ->
                FileOutputStream(targetFile, isResumed).use { output ->
                    val buffer = ByteArray(32 * 1024)
                    var lastReportTime = System.currentTimeMillis()
                    var bytesSinceReport = 0L

                    updateTask(task.id, persistNow = true) {
                        it.copy(
                            state = DownloadState.DOWNLOADING,
                            totalBytes = combinedTotal,
                            downloadedBytes = baseDownloaded + downloaded,
                            supportsResume = supportsRange
                        )
                    }

                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        bytesSinceReport += read

                        val now = System.currentTimeMillis()
                        if (now - lastReportTime >= 350L) {
                            val elapsedSec = ((now - lastReportTime) / 1000.0).coerceAtLeast(0.05)
                            val speed = (bytesSinceReport / elapsedSec).toLong()
                            val combinedDownloaded = baseDownloaded + downloaded
                            val progress = if (combinedTotal > 0L) {
                                (combinedDownloaded.toFloat() / combinedTotal.toFloat()).coerceIn(0f, 0.95f)
                            } else 0f
                            val eta = if (combinedTotal > combinedDownloaded && speed > 0L) {
                                (combinedTotal - combinedDownloaded) / speed
                            } else null

                            updateTask(task.id, persistNow = false) {
                                it.copy(
                                    downloadedBytes = combinedDownloaded,
                                    totalBytes = combinedTotal.coerceAtLeast(combinedDownloaded),
                                    speedBytesPerSec = speed,
                                    etaSeconds = eta,
                                    progress = progress
                                )
                            }
                            if (settings.notificationsEnabled) {
                                val pct = if (combinedTotal > 0L) (progress * 100).toInt() else -1
                                DownloadForegroundService.updateProgress(
                                    context,
                                    task.title,
                                    if (pct >= 0) "$pct% · Downloading…" else "Downloading…",
                                    pct
                                )
                            }
                            lastReportTime = now
                            bytesSinceReport = 0L
                        }
                    }
                    output.flush()
                }
            }
        }
        return downloaded
    }

    private fun failTask(taskId: String, userMessage: String, techError: String) {
        updateTask(taskId, persistNow = true) {
            it.copy(
                state = DownloadState.FAILED,
                speedBytesPerSec = 0L,
                etaSeconds = null,
                errorMessage = userMessage,
                technicalError = techError
            )
        }
    }

    private fun friendlyErrorMessage(err: Throwable): String {
        val code = (err as? HttpStatusException)?.code
        val msg = err.message.orEmpty().lowercase()
        return when {
            msg.contains("unable to resolve host") || msg.contains("no address") ->
                "Network unavailable. Check your connection and retry."
            code == 403 || code == 410 || msg.contains("403") || msg.contains("410") ->
                "Access denied or link expired. Tap retry to re-fetch a fresh stream."
            code == 404 || msg.contains("404") ->
                "Media file was removed or is no longer available."
            msg.contains("timeout") ->
                "Connection timed out. Check your internet and retry."
            msg.contains("enospc") || msg.contains("space") ->
                "Insufficient device storage. Free up space and retry."
            else -> "Download interrupted. You can retry safely."
        }
    }

    private fun updateTask(
        taskId: String,
        persistNow: Boolean = false,
        transform: (DownloadTask) -> DownloadTask
    ) {
        val now = System.currentTimeMillis()
        _tasks.update { list ->
            list.map { item ->
                if (item.id == taskId) {
                    val updated = transform(item).copy(updatedAt = now)
                    val last = lastPersistMs[taskId] ?: 0L
                    if (persistNow || updated.state != item.state || (now - last) >= 2000L) {
                        lastPersistMs[taskId] = now
                        scope.launch { historyRepository.saveTask(updated) }
                    }
                    updated
                } else {
                    item
                }
            }
        }
    }

    private fun cleanupPartFile(taskId: String) {
        runCatching {
            val dir = storageManager.tempDir()
            dir.listFiles()?.filter { it.name.startsWith(taskId) }?.forEach { it.delete() }
        }
    }

    private fun updateServiceState() {
        if (activeJobs.isEmpty()) {
            DownloadForegroundService.stop(context)
        }
    }

    private fun isOnWifi(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    }
}
