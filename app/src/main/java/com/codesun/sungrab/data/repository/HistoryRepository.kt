package com.codesun.sungrab.data.repository

import com.codesun.sungrab.data.database.DownloadTaskDao
import com.codesun.sungrab.data.database.DownloadTaskEntity
import com.codesun.sungrab.data.database.EngineUpdateDao
import com.codesun.sungrab.data.database.EngineUpdateEntity
import com.codesun.sungrab.data.database.HistoryDao
import com.codesun.sungrab.data.database.HistoryEntity
import com.codesun.sungrab.domain.model.DownloadState
import com.codesun.sungrab.domain.model.DownloadTask
import com.codesun.sungrab.domain.model.DownloadType
import com.codesun.sungrab.domain.model.EngineUpdateRecord
import com.codesun.sungrab.domain.model.HistoryItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class HistoryRepository(
    private val historyDao: HistoryDao,
    private val taskDao: DownloadTaskDao,
    private val updateDao: EngineUpdateDao
) {
    val historyItems: Flow<List<HistoryItem>> = historyDao.observeAll().map { list ->
        list.map { it.toDomain() }
    }

    val persistedTasks: Flow<List<DownloadTask>> = taskDao.observeAll().map { list ->
        list.map { it.toDomain() }
    }

    val engineUpdateLogs: Flow<List<EngineUpdateRecord>> = updateDao.observeLogs().map { list ->
        list.map { it.toDomain() }
    }

    suspend fun addHistory(item: HistoryItem): Long {
        return historyDao.insert(item.toEntity())
    }

    suspend fun deleteHistoryEntry(id: Long) {
        historyDao.deleteById(id)
    }

    suspend fun clearHistory() {
        historyDao.clearAll()
    }

    suspend fun saveTask(task: DownloadTask) {
        taskDao.upsert(task.toEntity())
    }

    suspend fun deleteTask(id: String) {
        taskDao.deleteById(id)
    }

    suspend fun clearFinishedTasks() {
        taskDao.clearFinished()
    }

    suspend fun logEngineUpdate(version: String, releaseDate: String, status: String, notes: String) {
        updateDao.insert(
            EngineUpdateEntity(
                version = version,
                releaseDate = releaseDate,
                status = status,
                notes = notes,
                checkedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun getAllTasksOnce(): List<DownloadTask> {
        return taskDao.getAllOnce().map { it.toDomain() }
    }

    private fun HistoryEntity.toDomain() = HistoryItem(
        id = id,
        taskId = taskId,
        title = title,
        uploader = uploader,
        sourceUrl = sourceUrl,
        thumbnailUrl = thumbnailUrl,
        downloadType = downloadType,
        formatExt = formatExt,
        quality = quality,
        fileSizeBytes = fileSizeBytes,
        filePath = filePath,
        fileUri = fileUri,
        status = status,
        timestamp = timestamp
    )

    private fun HistoryItem.toEntity() = HistoryEntity(
        id = id,
        taskId = taskId,
        title = title,
        uploader = uploader,
        sourceUrl = sourceUrl,
        thumbnailUrl = thumbnailUrl,
        downloadType = downloadType,
        formatExt = formatExt,
        quality = quality,
        fileSizeBytes = fileSizeBytes,
        filePath = filePath,
        fileUri = fileUri,
        status = status,
        timestamp = timestamp
    )

    private fun DownloadTaskEntity.toDomain() = DownloadTask(
        id = id,
        sourceUrl = sourceUrl,
        title = title,
        uploader = uploader,
        thumbnailUrl = thumbnailUrl,
        downloadType = runCatching { DownloadType.valueOf(downloadType) }.getOrDefault(DownloadType.VIDEO_AUDIO),
        formatExt = formatExt,
        quality = quality,
        downloadUrl = downloadUrl,
        secondaryDownloadUrl = secondaryDownloadUrl,
        requestUserAgent = requestUserAgent,
        requestReferer = requestReferer,
        requestCookie = requestCookie,
        totalBytes = totalBytes,
        downloadedBytes = downloadedBytes,
        state = runCatching { DownloadState.valueOf(state) }.getOrDefault(DownloadState.QUEUED),
        progress = if (totalBytes > 0L) (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f,
        outputPath = outputPath,
        outputUri = outputUri,
        errorMessage = errorMessage,
        technicalError = technicalError,
        retryCount = retryCount,
        supportsResume = supportsResume,
        priority = priority,
        createdAt = createdAt,
        updatedAt = updatedAt
    )

    private fun DownloadTask.toEntity() = DownloadTaskEntity(
        id = id,
        sourceUrl = sourceUrl,
        title = title,
        uploader = uploader,
        thumbnailUrl = thumbnailUrl,
        downloadType = downloadType.name,
        formatExt = formatExt,
        quality = quality,
        downloadUrl = downloadUrl,
        secondaryDownloadUrl = secondaryDownloadUrl,
        requestUserAgent = requestUserAgent,
        requestReferer = requestReferer,
        requestCookie = requestCookie,
        totalBytes = totalBytes,
        downloadedBytes = downloadedBytes,
        state = state.name,
        outputPath = outputPath,
        outputUri = outputUri,
        errorMessage = errorMessage,
        technicalError = technicalError,
        retryCount = retryCount,
        supportsResume = supportsResume,
        priority = priority,
        createdAt = createdAt,
        updatedAt = updatedAt
    )

    private fun EngineUpdateEntity.toDomain() = EngineUpdateRecord(
        id = id,
        version = version,
        releaseDate = releaseDate,
        status = status,
        notes = notes,
        checkedAt = checkedAt
    )
}
