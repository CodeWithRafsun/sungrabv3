package com.codesun.sungrab.data.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.codesun.sungrab.domain.model.AudioContainer
import com.codesun.sungrab.domain.model.DownloadType
import com.codesun.sungrab.domain.model.FilenamePolicy
import com.codesun.sungrab.domain.model.FontSizePreference
import com.codesun.sungrab.domain.model.SubtitleFormat
import com.codesun.sungrab.domain.model.SubtitlePreference
import com.codesun.sungrab.domain.model.ThemeMode
import com.codesun.sungrab.domain.model.TranscriptFormat
import com.codesun.sungrab.domain.model.UpdateChannel
import com.codesun.sungrab.domain.model.UserSettings
import com.codesun.sungrab.domain.model.VideoContainer
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONObject

private val Context.sunGrabDataStore: DataStore<Preferences> by preferencesDataStore(name = "sungrab_settings")

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val ONBOARDING_GOAL = stringPreferencesKey("onboarding_goal")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val FONT_SIZE = stringPreferencesKey("font_size")
        val COMPACT_LAYOUT = booleanPreferencesKey("compact_layout")
        val REDUCE_MOTION = booleanPreferencesKey("reduce_motion")
        val DEFAULT_DOWNLOAD_TYPE = stringPreferencesKey("default_download_type")
        val DEFAULT_VIDEO_QUALITY = stringPreferencesKey("default_video_quality")
        val DEFAULT_AUDIO_QUALITY = stringPreferencesKey("default_audio_quality")
        val DEFAULT_VIDEO_FORMAT = stringPreferencesKey("default_video_format")
        val DEFAULT_AUDIO_FORMAT = stringPreferencesKey("default_audio_format")
        val DEFAULT_SUB_PREF = stringPreferencesKey("default_sub_pref")
        val DEFAULT_SUB_FORMAT = stringPreferencesKey("default_sub_format")
        val DEFAULT_TRANSCRIPT_FORMAT = stringPreferencesKey("default_transcript_format")
        val DL_THUMBNAIL = booleanPreferencesKey("dl_thumbnail")
        val DL_DESCRIPTION = booleanPreferencesKey("dl_description")
        val DL_METADATA = booleanPreferencesKey("dl_metadata")
        val EMBED_METADATA = booleanPreferencesKey("embed_metadata")
        val EMBED_THUMBNAIL = booleanPreferencesKey("embed_thumbnail")
        val FILENAME_POLICY = stringPreferencesKey("filename_policy")
        val CUSTOM_FOLDER_URI = stringPreferencesKey("custom_folder_uri")
        val CUSTOM_FOLDER_NAME = stringPreferencesKey("custom_folder_name")
        val MAX_CONCURRENT = intPreferencesKey("max_concurrent")
        val AUTO_START_QUEUE = booleanPreferencesKey("auto_start_queue")
        val RETRY_FAILED = booleanPreferencesKey("retry_failed")
        val MAX_RETRY = intPreferencesKey("max_retry")
        val WIFI_ONLY = booleanPreferencesKey("wifi_only")
        val ASK_LARGE = booleanPreferencesKey("ask_large")
        val LARGE_THRESHOLD_MB = intPreferencesKey("large_threshold_mb")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val AUTO_CHECK_UPDATES = booleanPreferencesKey("auto_check_updates")
        val AUTO_INSTALL_UPDATES = booleanPreferencesKey("auto_install_updates")
        val NOTIFY_UPDATES = booleanPreferencesKey("notify_updates")
        val MANUAL_UPDATE_ONLY = booleanPreferencesKey("manual_update_only")
        val UPDATE_CHANNEL = stringPreferencesKey("update_channel")
        val DEBUG_LOGGING = booleanPreferencesKey("debug_logging")
        val INSTALLED_ENGINE_VERSION = stringPreferencesKey("installed_engine_version")
        val PREVIOUS_ENGINE_VERSION = stringPreferencesKey("previous_engine_version")
        val LATEST_ENGINE_VERSION = stringPreferencesKey("latest_engine_version")
        val LAST_ENGINE_CHECK = longPreferencesKey("last_engine_check")
        val LAST_ENGINE_CHANGELOG = stringPreferencesKey("last_engine_changelog")
        val SHOW_PANDA_MASCOT = booleanPreferencesKey("show_panda_mascot")
        val APP_UPDATE_REPO = stringPreferencesKey("app_update_repo")
    }

    val settingsFlow: Flow<UserSettings> = context.sunGrabDataStore.data.map { prefs ->
        UserSettings(
            onboardingCompleted = prefs[Keys.ONBOARDING_DONE] ?: false,
            onboardingGoal = prefs[Keys.ONBOARDING_GOAL] ?: "Videos & Shorts",
            themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM,
            fontSize = prefs[Keys.FONT_SIZE]?.let { runCatching { FontSizePreference.valueOf(it) }.getOrNull() } ?: FontSizePreference.DEFAULT,
            compactLayout = prefs[Keys.COMPACT_LAYOUT] ?: false,
            reduceMotion = prefs[Keys.REDUCE_MOTION] ?: false,
            defaultDownloadType = prefs[Keys.DEFAULT_DOWNLOAD_TYPE]?.let { runCatching { DownloadType.valueOf(it) }.getOrNull() } ?: DownloadType.VIDEO_AUDIO,
            defaultVideoQuality = prefs[Keys.DEFAULT_VIDEO_QUALITY] ?: "1080p",
            defaultAudioQuality = prefs[Keys.DEFAULT_AUDIO_QUALITY] ?: "Best Available",
            defaultVideoFormat = prefs[Keys.DEFAULT_VIDEO_FORMAT]?.let { runCatching { VideoContainer.valueOf(it) }.getOrNull() } ?: VideoContainer.MP4,
            defaultAudioFormat = prefs[Keys.DEFAULT_AUDIO_FORMAT]?.let { runCatching { AudioContainer.valueOf(it) }.getOrNull() } ?: AudioContainer.M4A,
            defaultSubtitlePreference = prefs[Keys.DEFAULT_SUB_PREF]?.let { runCatching { SubtitlePreference.valueOf(it) }.getOrNull() } ?: SubtitlePreference.ASK,
            defaultSubtitleFormat = prefs[Keys.DEFAULT_SUB_FORMAT]?.let { runCatching { SubtitleFormat.valueOf(it) }.getOrNull() } ?: SubtitleFormat.SRT,
            defaultTranscriptFormat = prefs[Keys.DEFAULT_TRANSCRIPT_FORMAT]?.let { runCatching { TranscriptFormat.valueOf(it) }.getOrNull() } ?: TranscriptFormat.TXT,
            downloadThumbnail = prefs[Keys.DL_THUMBNAIL] ?: false,
            downloadDescription = prefs[Keys.DL_DESCRIPTION] ?: false,
            downloadMetadata = prefs[Keys.DL_METADATA] ?: true,
            embedMetadata = prefs[Keys.EMBED_METADATA] ?: true,
            embedThumbnail = prefs[Keys.EMBED_THUMBNAIL] ?: false,
            filenamePolicy = prefs[Keys.FILENAME_POLICY]?.let { runCatching { FilenamePolicy.valueOf(it) }.getOrNull() } ?: FilenamePolicy.TITLE_QUALITY,
            customFolderUri = prefs[Keys.CUSTOM_FOLDER_URI],
            customFolderName = prefs[Keys.CUSTOM_FOLDER_NAME] ?: "App Downloads/SunGrab",
            maxConcurrentDownloads = (prefs[Keys.MAX_CONCURRENT] ?: 2).coerceIn(1, 5),
            autoStartQueue = prefs[Keys.AUTO_START_QUEUE] ?: true,
            retryFailedDownloads = prefs[Keys.RETRY_FAILED] ?: true,
            maxRetryCount = (prefs[Keys.MAX_RETRY] ?: 2).coerceIn(0, 5),
            wifiOnly = prefs[Keys.WIFI_ONLY] ?: false,
            askBeforeLargeDownloads = prefs[Keys.ASK_LARGE] ?: true,
            largeDownloadThresholdMb = prefs[Keys.LARGE_THRESHOLD_MB] ?: 150,
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
            autoCheckEngineUpdates = prefs[Keys.AUTO_CHECK_UPDATES] ?: true,
            autoInstallCompatibleUpdates = prefs[Keys.AUTO_INSTALL_UPDATES] ?: false,
            notifyEngineUpdates = prefs[Keys.NOTIFY_UPDATES] ?: true,
            manualUpdateOnly = prefs[Keys.MANUAL_UPDATE_ONLY] ?: false,
            updateChannel = prefs[Keys.UPDATE_CHANNEL]?.let { runCatching { UpdateChannel.valueOf(it) }.getOrNull() } ?: UpdateChannel.STABLE,
            debugLogging = prefs[Keys.DEBUG_LOGGING] ?: false,
            installedEngineVersion = prefs[Keys.INSTALLED_ENGINE_VERSION] ?: "2026.03.17",
            previousEngineVersion = prefs[Keys.PREVIOUS_ENGINE_VERSION],
            latestDetectedEngineVersion = prefs[Keys.LATEST_ENGINE_VERSION],
            lastEngineCheckTimestamp = prefs[Keys.LAST_ENGINE_CHECK] ?: 0L,
            lastEngineChangelog = prefs[Keys.LAST_ENGINE_CHANGELOG] ?: "",
            showPandaMascot = prefs[Keys.SHOW_PANDA_MASCOT] ?: true,
            appUpdateRepo = prefs[Keys.APP_UPDATE_REPO] ?: "CodeWithRafsun/SunGrab"
        )
    }

    suspend fun update(transform: (UserSettings) -> UserSettings) {
        context.sunGrabDataStore.edit { prefs ->
            val current = UserSettings(
                onboardingCompleted = prefs[Keys.ONBOARDING_DONE] ?: false,
                onboardingGoal = prefs[Keys.ONBOARDING_GOAL] ?: "Videos & Shorts",
                themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM,
                fontSize = prefs[Keys.FONT_SIZE]?.let { runCatching { FontSizePreference.valueOf(it) }.getOrNull() } ?: FontSizePreference.DEFAULT,
                compactLayout = prefs[Keys.COMPACT_LAYOUT] ?: false,
                reduceMotion = prefs[Keys.REDUCE_MOTION] ?: false,
                defaultDownloadType = prefs[Keys.DEFAULT_DOWNLOAD_TYPE]?.let { runCatching { DownloadType.valueOf(it) }.getOrNull() } ?: DownloadType.VIDEO_AUDIO,
                defaultVideoQuality = prefs[Keys.DEFAULT_VIDEO_QUALITY] ?: "1080p",
                defaultAudioQuality = prefs[Keys.DEFAULT_AUDIO_QUALITY] ?: "Best Available",
                defaultVideoFormat = prefs[Keys.DEFAULT_VIDEO_FORMAT]?.let { runCatching { VideoContainer.valueOf(it) }.getOrNull() } ?: VideoContainer.MP4,
                defaultAudioFormat = prefs[Keys.DEFAULT_AUDIO_FORMAT]?.let { runCatching { AudioContainer.valueOf(it) }.getOrNull() } ?: AudioContainer.M4A,
                defaultSubtitlePreference = prefs[Keys.DEFAULT_SUB_PREF]?.let { runCatching { SubtitlePreference.valueOf(it) }.getOrNull() } ?: SubtitlePreference.ASK,
                defaultSubtitleFormat = prefs[Keys.DEFAULT_SUB_FORMAT]?.let { runCatching { SubtitleFormat.valueOf(it) }.getOrNull() } ?: SubtitleFormat.SRT,
                defaultTranscriptFormat = prefs[Keys.DEFAULT_TRANSCRIPT_FORMAT]?.let { runCatching { TranscriptFormat.valueOf(it) }.getOrNull() } ?: TranscriptFormat.TXT,
                downloadThumbnail = prefs[Keys.DL_THUMBNAIL] ?: false,
                downloadDescription = prefs[Keys.DL_DESCRIPTION] ?: false,
                downloadMetadata = prefs[Keys.DL_METADATA] ?: true,
                embedMetadata = prefs[Keys.EMBED_METADATA] ?: true,
                embedThumbnail = prefs[Keys.EMBED_THUMBNAIL] ?: false,
                filenamePolicy = prefs[Keys.FILENAME_POLICY]?.let { runCatching { FilenamePolicy.valueOf(it) }.getOrNull() } ?: FilenamePolicy.TITLE_QUALITY,
                customFolderUri = prefs[Keys.CUSTOM_FOLDER_URI],
                customFolderName = prefs[Keys.CUSTOM_FOLDER_NAME] ?: "App Downloads/SunGrab",
                maxConcurrentDownloads = (prefs[Keys.MAX_CONCURRENT] ?: 2).coerceIn(1, 5),
                autoStartQueue = prefs[Keys.AUTO_START_QUEUE] ?: true,
                retryFailedDownloads = prefs[Keys.RETRY_FAILED] ?: true,
                maxRetryCount = (prefs[Keys.MAX_RETRY] ?: 2).coerceIn(0, 5),
                wifiOnly = prefs[Keys.WIFI_ONLY] ?: false,
                askBeforeLargeDownloads = prefs[Keys.ASK_LARGE] ?: true,
                largeDownloadThresholdMb = prefs[Keys.LARGE_THRESHOLD_MB] ?: 150,
                notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
                autoCheckEngineUpdates = prefs[Keys.AUTO_CHECK_UPDATES] ?: true,
                autoInstallCompatibleUpdates = prefs[Keys.AUTO_INSTALL_UPDATES] ?: false,
                notifyEngineUpdates = prefs[Keys.NOTIFY_UPDATES] ?: true,
                manualUpdateOnly = prefs[Keys.MANUAL_UPDATE_ONLY] ?: false,
                updateChannel = prefs[Keys.UPDATE_CHANNEL]?.let { runCatching { UpdateChannel.valueOf(it) }.getOrNull() } ?: UpdateChannel.STABLE,
                debugLogging = prefs[Keys.DEBUG_LOGGING] ?: false,
                installedEngineVersion = prefs[Keys.INSTALLED_ENGINE_VERSION] ?: "2026.03.17",
                previousEngineVersion = prefs[Keys.PREVIOUS_ENGINE_VERSION],
                latestDetectedEngineVersion = prefs[Keys.LATEST_ENGINE_VERSION],
                lastEngineCheckTimestamp = prefs[Keys.LAST_ENGINE_CHECK] ?: 0L,
                lastEngineChangelog = prefs[Keys.LAST_ENGINE_CHANGELOG] ?: "",
                showPandaMascot = prefs[Keys.SHOW_PANDA_MASCOT] ?: true,
                appUpdateRepo = prefs[Keys.APP_UPDATE_REPO] ?: "CodeWithRafsun/SunGrab"
            )
            val next = transform(current)
            prefs[Keys.ONBOARDING_DONE] = next.onboardingCompleted
            prefs[Keys.ONBOARDING_GOAL] = next.onboardingGoal
            prefs[Keys.THEME_MODE] = next.themeMode.name
            prefs[Keys.FONT_SIZE] = next.fontSize.name
            prefs[Keys.COMPACT_LAYOUT] = next.compactLayout
            prefs[Keys.REDUCE_MOTION] = next.reduceMotion
            prefs[Keys.DEFAULT_DOWNLOAD_TYPE] = next.defaultDownloadType.name
            prefs[Keys.DEFAULT_VIDEO_QUALITY] = next.defaultVideoQuality
            prefs[Keys.DEFAULT_AUDIO_QUALITY] = next.defaultAudioQuality
            prefs[Keys.DEFAULT_VIDEO_FORMAT] = next.defaultVideoFormat.name
            prefs[Keys.DEFAULT_AUDIO_FORMAT] = next.defaultAudioFormat.name
            prefs[Keys.DEFAULT_SUB_PREF] = next.defaultSubtitlePreference.name
            prefs[Keys.DEFAULT_SUB_FORMAT] = next.defaultSubtitleFormat.name
            prefs[Keys.DEFAULT_TRANSCRIPT_FORMAT] = next.defaultTranscriptFormat.name
            prefs[Keys.DL_THUMBNAIL] = next.downloadThumbnail
            prefs[Keys.DL_DESCRIPTION] = next.downloadDescription
            prefs[Keys.DL_METADATA] = next.downloadMetadata
            prefs[Keys.EMBED_METADATA] = next.embedMetadata
            prefs[Keys.EMBED_THUMBNAIL] = next.embedThumbnail
            prefs[Keys.FILENAME_POLICY] = next.filenamePolicy.name
            if (next.customFolderUri != null) {
                prefs[Keys.CUSTOM_FOLDER_URI] = next.customFolderUri
            } else {
                prefs.remove(Keys.CUSTOM_FOLDER_URI)
            }
            prefs[Keys.CUSTOM_FOLDER_NAME] = next.customFolderName
            prefs[Keys.MAX_CONCURRENT] = next.maxConcurrentDownloads.coerceIn(1, 5)
            prefs[Keys.AUTO_START_QUEUE] = next.autoStartQueue
            prefs[Keys.RETRY_FAILED] = next.retryFailedDownloads
            prefs[Keys.MAX_RETRY] = next.maxRetryCount.coerceIn(0, 5)
            prefs[Keys.WIFI_ONLY] = next.wifiOnly
            prefs[Keys.ASK_LARGE] = next.askBeforeLargeDownloads
            prefs[Keys.LARGE_THRESHOLD_MB] = next.largeDownloadThresholdMb
            prefs[Keys.NOTIFICATIONS_ENABLED] = next.notificationsEnabled
            prefs[Keys.AUTO_CHECK_UPDATES] = next.autoCheckEngineUpdates
            prefs[Keys.AUTO_INSTALL_UPDATES] = next.autoInstallCompatibleUpdates
            prefs[Keys.NOTIFY_UPDATES] = next.notifyEngineUpdates
            prefs[Keys.MANUAL_UPDATE_ONLY] = next.manualUpdateOnly
            prefs[Keys.UPDATE_CHANNEL] = next.updateChannel.name
            prefs[Keys.DEBUG_LOGGING] = next.debugLogging
            prefs[Keys.INSTALLED_ENGINE_VERSION] = next.installedEngineVersion
            if (next.previousEngineVersion != null) {
                prefs[Keys.PREVIOUS_ENGINE_VERSION] = next.previousEngineVersion
            } else {
                prefs.remove(Keys.PREVIOUS_ENGINE_VERSION)
            }
            if (next.latestDetectedEngineVersion != null) {
                prefs[Keys.LATEST_ENGINE_VERSION] = next.latestDetectedEngineVersion
            } else {
                prefs.remove(Keys.LATEST_ENGINE_VERSION)
            }
            prefs[Keys.LAST_ENGINE_CHECK] = next.lastEngineCheckTimestamp
            prefs[Keys.LAST_ENGINE_CHANGELOG] = next.lastEngineChangelog
            prefs[Keys.SHOW_PANDA_MASCOT] = next.showPandaMascot
            prefs[Keys.APP_UPDATE_REPO] = next.appUpdateRepo.trim().ifBlank { "CodeWithRafsun/SunGrab" }
        }
    }

    suspend fun resetDefaults() {
        context.sunGrabDataStore.edit { prefs ->
            val onboarded = prefs[Keys.ONBOARDING_DONE] ?: true
            prefs.clear()
            prefs[Keys.ONBOARDING_DONE] = onboarded
        }
    }

    fun exportToJson(settings: UserSettings): String {
        return JSONObject().apply {
            put("app", "SunGrab")
            put("themeMode", settings.themeMode.name)
            put("fontSize", settings.fontSize.name)
            put("compactLayout", settings.compactLayout)
            put("reduceMotion", settings.reduceMotion)
            put("defaultDownloadType", settings.defaultDownloadType.name)
            put("defaultVideoQuality", settings.defaultVideoQuality)
            put("defaultVideoFormat", settings.defaultVideoFormat.name)
            put("defaultAudioFormat", settings.defaultAudioFormat.name)
            put("defaultSubtitlePreference", settings.defaultSubtitlePreference.name)
            put("defaultSubtitleFormat", settings.defaultSubtitleFormat.name)
            put("defaultTranscriptFormat", settings.defaultTranscriptFormat.name)
            put("filenamePolicy", settings.filenamePolicy.name)
            put("maxConcurrentDownloads", settings.maxConcurrentDownloads)
            put("wifiOnly", settings.wifiOnly)
            put("askBeforeLargeDownloads", settings.askBeforeLargeDownloads)
            put("retryFailedDownloads", settings.retryFailedDownloads)
            put("maxRetryCount", settings.maxRetryCount)
        }.toString(2)
    }

    suspend fun importFromJson(rawJson: String): Boolean {
        return runCatching {
            val obj = JSONObject(rawJson)
            update { current ->
                current.copy(
                    themeMode = obj.optString("themeMode").let { s -> ThemeMode.entries.find { it.name == s } } ?: current.themeMode,
                    fontSize = obj.optString("fontSize").let { s -> FontSizePreference.entries.find { it.name == s } } ?: current.fontSize,
                    compactLayout = obj.optBoolean("compactLayout", current.compactLayout),
                    reduceMotion = obj.optBoolean("reduceMotion", current.reduceMotion),
                    defaultDownloadType = obj.optString("defaultDownloadType").let { s -> DownloadType.entries.find { it.name == s } } ?: current.defaultDownloadType,
                    defaultVideoQuality = obj.optString("defaultVideoQuality", current.defaultVideoQuality),
                    defaultVideoFormat = obj.optString("defaultVideoFormat").let { s -> VideoContainer.entries.find { it.name == s } } ?: current.defaultVideoFormat,
                    defaultAudioFormat = obj.optString("defaultAudioFormat").let { s -> AudioContainer.entries.find { it.name == s } } ?: current.defaultAudioFormat,
                    defaultSubtitlePreference = obj.optString("defaultSubtitlePreference").let { s -> SubtitlePreference.entries.find { it.name == s } } ?: current.defaultSubtitlePreference,
                    defaultSubtitleFormat = obj.optString("defaultSubtitleFormat").let { s -> SubtitleFormat.entries.find { it.name == s } } ?: current.defaultSubtitleFormat,
                    defaultTranscriptFormat = obj.optString("defaultTranscriptFormat").let { s -> TranscriptFormat.entries.find { it.name == s } } ?: current.defaultTranscriptFormat,
                    filenamePolicy = obj.optString("filenamePolicy").let { s -> FilenamePolicy.entries.find { it.name == s } } ?: current.filenamePolicy,
                    maxConcurrentDownloads = obj.optInt("maxConcurrentDownloads", current.maxConcurrentDownloads).coerceIn(1, 5),
                    wifiOnly = obj.optBoolean("wifiOnly", current.wifiOnly),
                    askBeforeLargeDownloads = obj.optBoolean("askBeforeLargeDownloads", current.askBeforeLargeDownloads),
                    retryFailedDownloads = obj.optBoolean("retryFailedDownloads", current.retryFailedDownloads),
                    maxRetryCount = obj.optInt("maxRetryCount", current.maxRetryCount).coerceIn(0, 5)
                )
            }
            true
        }.getOrDefault(false)
    }
}
