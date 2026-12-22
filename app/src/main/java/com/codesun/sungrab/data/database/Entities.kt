package com.codesun.sungrab.data.database

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "download_history")
data class HistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val taskId: String,
    val title: String,
    val uploader: String,
    val sourceUrl: String,
    val thumbnailUrl: String?,
    val downloadType: String,
    val formatExt: String,
    val quality: String,
    val fileSizeBytes: Long,
    val filePath: String,
    val fileUri: String?,
    val status: String,
    val timestamp: Long
)

@Entity(tableName = "download_tasks")
data class DownloadTaskEntity(
    @PrimaryKey val id: String,
    val sourceUrl: String,
    val title: String,
    val uploader: String,
    val thumbnailUrl: String?,
    val downloadType: String,
    val formatExt: String,
    val quality: String,
    val downloadUrl: String?,
    val secondaryDownloadUrl: String? = null,
    val requestUserAgent: String? = null,
    val requestReferer: String? = null,
    val requestCookie: String? = null,
    val totalBytes: Long,
    val downloadedBytes: Long,
    val state: String,
    val outputPath: String?,
    val outputUri: String?,
    val errorMessage: String?,
    val technicalError: String?,
    val retryCount: Int,
    val supportsResume: Boolean,
    val priority: Int,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(tableName = "engine_updates")
data class EngineUpdateEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val version: String,
    val releaseDate: String,
    val status: String,
    val notes: String,
    val checkedAt: Long
)
