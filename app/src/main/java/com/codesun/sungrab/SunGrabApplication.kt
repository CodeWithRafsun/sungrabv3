package com.codesun.sungrab

import android.app.Application
import com.codesun.sungrab.core.download.DownloadQueueManager
import com.codesun.sungrab.core.engine.AppUpdateManager
import com.codesun.sungrab.core.engine.EngineUpdateManager
import com.codesun.sungrab.core.engine.MediaExtractor
import com.codesun.sungrab.core.engine.PlaylistManager
import com.codesun.sungrab.core.engine.SubtitleManager
import com.codesun.sungrab.core.storage.StorageManager
import com.codesun.sungrab.data.database.SunGrabDatabase
import com.codesun.sungrab.data.datastore.SettingsDataStore
import com.codesun.sungrab.data.repository.HistoryRepository
import com.codesun.sungrab.service.DownloadForegroundService
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class SunGrabApplication : Application() {

    lateinit var httpClient: OkHttpClient
        private set
    lateinit var database: SunGrabDatabase
        private set
    lateinit var settingsDataStore: SettingsDataStore
        private set
    lateinit var historyRepository: HistoryRepository
        private set
    lateinit var storageManager: StorageManager
        private set
    lateinit var mediaExtractor: MediaExtractor
        private set
    lateinit var subtitleManager: SubtitleManager
        private set
    lateinit var playlistManager: PlaylistManager
        private set
    lateinit var engineUpdateManager: EngineUpdateManager
        private set
    lateinit var appUpdateManager: AppUpdateManager
        private set
    lateinit var downloadQueueManager: DownloadQueueManager
        private set

    override fun onCreate() {
        super.onCreate()
        DownloadForegroundService.ensureChannel(this)

        httpClient = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()

        database = SunGrabDatabase.getInstance(this)
        settingsDataStore = SettingsDataStore(this)
        historyRepository = HistoryRepository(
            historyDao = database.historyDao(),
            taskDao = database.downloadTaskDao(),
            updateDao = database.engineUpdateDao()
        )
        storageManager = StorageManager(this)
        mediaExtractor = MediaExtractor(httpClient)
        subtitleManager = SubtitleManager(httpClient)
        playlistManager = PlaylistManager(httpClient, mediaExtractor)
        engineUpdateManager = EngineUpdateManager(httpClient)
        appUpdateManager = AppUpdateManager(this, httpClient)
        downloadQueueManager = DownloadQueueManager(
            context = this,
            client = httpClient,
            storageManager = storageManager,
            historyRepository = historyRepository,
            settingsDataStore = settingsDataStore,
            mediaExtractor = mediaExtractor
        )
    }
}
