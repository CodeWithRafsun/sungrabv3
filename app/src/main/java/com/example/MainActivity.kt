package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PlaylistPlay
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Help
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.codesun.sungrab.SunGrabApplication
import com.codesun.sungrab.domain.model.DownloadState
import com.codesun.sungrab.presentation.AnalysisState
import com.codesun.sungrab.presentation.SunGrabViewModel
import com.codesun.sungrab.presentation.components.GlassBottomBar
import com.codesun.sungrab.presentation.components.GlassNavDestination
import com.codesun.sungrab.presentation.components.PandaRobotCompanion
import com.codesun.sungrab.presentation.components.SunGrabBouncingSplash
import com.codesun.sungrab.presentation.screens.help.HelpReportScreen
import com.codesun.sungrab.presentation.screens.history.HistoryScreen
import com.codesun.sungrab.presentation.screens.home.HomeScreen
import com.codesun.sungrab.presentation.screens.onboarding.OnboardingScreen
import com.codesun.sungrab.presentation.screens.playlist.PlaylistScreen
import com.codesun.sungrab.presentation.screens.settings.SettingsScreen
import com.codesun.sungrab.presentation.theme.SunGrabTheme

object SunGrabRoutes {
    const val HOME = "home"
    const val PLAYLIST = "playlist"
    const val HISTORY = "history"
    const val SETTINGS = "settings"
    const val HELP = "help"
}

class MainActivity : ComponentActivity() {

    private val viewModel: SunGrabViewModel by viewModels {
        SunGrabViewModel.Factory(application as SunGrabApplication)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Prevent MIUI/HyperOS/Android launcher from spawning a fresh copy on top of a minimized task
        if (!isTaskRoot &&
            intent?.hasCategory(Intent.CATEGORY_LAUNCHER) == true &&
            intent?.action == Intent.ACTION_MAIN
        ) {
            finish()
            return
        }
        enableEdgeToEdge()
        handleIncomingIntent(intent)

        setContent {
            val loadedSettings by viewModel.settingsState.collectAsStateWithLifecycle()
            val effectiveSettings = loadedSettings ?: com.codesun.sungrab.domain.model.UserSettings()

            SunGrabTheme(
                themeMode = effectiveSettings.themeMode,
                fontScaleMultiplier = effectiveSettings.fontSize.scale,
                compactLayout = effectiveSettings.compactLayout,
                reduceMotion = effectiveSettings.reduceMotion
            ) {
                val screenKey = when {
                    loadedSettings == null -> "loading"
                    !loadedSettings!!.onboardingCompleted -> "onboarding"
                    else -> "main"
                }
                Crossfade(
                    targetState = screenKey,
                    animationSpec = tween(durationMillis = 280),
                    label = "root_screen_crossfade"
                ) { target ->
                    when (target) {
                        "loading" -> SunGrabBouncingSplash()
                        "onboarding" -> OnboardingScreen(
                            onThemePreview = { viewModel.setThemeMode(it) },
                            onFinish = { goal, quality, subPref, wifiOnly, themeMode, notif ->
                                viewModel.completeOnboarding(goal, quality, subPref, wifiOnly, themeMode, notif)
                            }
                        )
                        else -> SunGrabMainShell(viewModel = viewModel, openHomeSignal = openHomeSignal)
                    }
                }
            }
        }
    }

    private val openHomeSignal = kotlinx.coroutines.flow.MutableStateFlow(0)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
            if (!sharedText.isNullOrBlank()) {
                viewModel.handleIncomingSharedUrl(sharedText)
                openHomeSignal.value += 1
            }
        }
    }
}

@Composable
private fun SunGrabMainShell(
    viewModel: SunGrabViewModel,
    openHomeSignal: kotlinx.coroutines.flow.StateFlow<Int>
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val openHomeCount by openHomeSignal.collectAsStateWithLifecycle()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: SunGrabRoutes.HOME
    val snackbarHostState = remember { SnackbarHostState() }

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val urlInput by viewModel.urlInput.collectAsStateWithLifecycle()
    val detectedSource by viewModel.detectedSource.collectAsStateWithLifecycle()
    val analysisState by viewModel.analysisState.collectAsStateWithLifecycle()
    val selectedDownloadType by viewModel.selectedDownloadType.collectAsStateWithLifecycle()
    val selectedVideoContainer by viewModel.selectedVideoContainer.collectAsStateWithLifecycle()
    val selectedAudioContainer by viewModel.selectedAudioContainer.collectAsStateWithLifecycle()
    val selectedFormatId by viewModel.selectedFormatId.collectAsStateWithLifecycle()
    val subWithVideo by viewModel.downloadSubtitlesWithVideo.collectAsStateWithLifecycle()
    val subCodes by viewModel.selectedSubtitleCodes.collectAsStateWithLifecycle()
    val subFormat by viewModel.selectedSubtitleFormat.collectAsStateWithLifecycle()
    val transcriptFormat by viewModel.selectedTranscriptFormat.collectAsStateWithLifecycle()
    val subPreview by viewModel.subtitlePreview.collectAsStateWithLifecycle()
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    val playlistInput by viewModel.playlistInput.collectAsStateWithLifecycle()
    val playlistState by viewModel.playlistState.collectAsStateWithLifecycle()
    val playlistType by viewModel.playlistDownloadType.collectAsStateWithLifecycle()
    val playlistQuality by viewModel.playlistQuality.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val storageStats by viewModel.storageStats.collectAsStateWithLifecycle()
    val engineInfo by viewModel.engineInfo.collectAsStateWithLifecycle()
    val appUpdateInfo by viewModel.appUpdateInfo.collectAsStateWithLifecycle()
    val updateLogs by viewModel.engineUpdateLogs.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()

    LaunchedEffect(statusMessage) {
        val msg = statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearStatusMessage()
    }

    val activeDownloadCount = downloads.count {
        it.state == DownloadState.DOWNLOADING || it.state == DownloadState.PREPARING || it.state == DownloadState.QUEUED
    }

    val navDestinations = listOf(
        GlassNavDestination(
            route = SunGrabRoutes.HOME,
            label = "Home",
            selectedIcon = Icons.Rounded.Home,
            unselectedIcon = Icons.Outlined.Home,
            contentDescription = stringResource(R.string.content_desc_nav_home),
            testTag = "nav_home",
            badgeCount = activeDownloadCount
        ),
        GlassNavDestination(
            route = SunGrabRoutes.PLAYLIST,
            label = "Playlist",
            selectedIcon = Icons.Rounded.PlaylistPlay,
            unselectedIcon = Icons.Outlined.PlaylistPlay,
            contentDescription = stringResource(R.string.content_desc_nav_playlist),
            testTag = "nav_playlist"
        ),
        GlassNavDestination(
            route = SunGrabRoutes.HISTORY,
            label = "History",
            selectedIcon = Icons.Rounded.History,
            unselectedIcon = Icons.Outlined.History,
            contentDescription = stringResource(R.string.content_desc_nav_history),
            testTag = "nav_history"
        ),
        GlassNavDestination(
            route = SunGrabRoutes.SETTINGS,
            label = "Settings",
            selectedIcon = Icons.Rounded.Settings,
            unselectedIcon = Icons.Outlined.Settings,
            contentDescription = stringResource(R.string.content_desc_nav_settings),
            testTag = "nav_settings"
        ),
        GlassNavDestination(
            route = SunGrabRoutes.HELP,
            label = "Help",
            selectedIcon = Icons.Rounded.Help,
            unselectedIcon = Icons.Outlined.HelpOutline,
            contentDescription = stringResource(R.string.content_desc_nav_help),
            testTag = "nav_help"
        )
    )

    val navigateTo: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    LaunchedEffect(openHomeCount) {
        if (openHomeCount > 0 && currentRoute != SunGrabRoutes.HOME) {
            navigateTo(SunGrabRoutes.HOME)
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            NavHost(
                navController = navController,
                startDestination = SunGrabRoutes.HOME,
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
            ) {
                composable(SunGrabRoutes.HOME) {
                    HomeScreen(
                        urlInput = urlInput,
                        detectedSource = detectedSource,
                        analysisState = analysisState,
                        engineInfo = engineInfo,
                        selectedDownloadType = selectedDownloadType,
                        selectedVideoContainer = selectedVideoContainer,
                        selectedAudioContainer = selectedAudioContainer,
                        selectedFormatId = selectedFormatId,
                        downloadSubtitlesWithVideo = subWithVideo,
                        selectedSubtitleCodes = subCodes,
                        selectedSubtitleFormat = subFormat,
                        selectedTranscriptFormat = transcriptFormat,
                        subtitlePreview = subPreview,
                        downloads = downloads,
                        onUrlChange = viewModel::updateUrlInput,
                        onPaste = { viewModel.pasteUrlFromClipboard(context) },
                        onClear = viewModel::clearUrl,
                        onAnalyze = viewModel::analyzeCurrentUrl,
                        onSelectDownloadType = viewModel::setDownloadType,
                        onSelectVideoContainer = viewModel::setVideoContainer,
                        onSelectAudioContainer = viewModel::setAudioContainer,
                        onSelectFormat = viewModel::selectFormat,
                        onToggleSubWithVideo = viewModel::toggleDownloadSubtitlesWithVideo,
                        onToggleSubLang = viewModel::toggleSubtitleLanguage,
                        onSelectSubFormat = viewModel::setSubtitleFormat,
                        onSelectTranscriptFormat = viewModel::setTranscriptFormat,
                        onDownloadSelected = viewModel::startSelectedDownload,
                        onDownloadSubtitles = viewModel::downloadSelectedSubtitles,
                        onPreviewTrack = viewModel::previewTrack,
                        onSavePreview = { media ->
                            viewModel.savePreviewedTrack(
                                mediaTitle = media.title,
                                uploader = media.uploader,
                                sourceUrl = media.sourceUrl,
                                thumb = media.thumbnailUrl
                            )
                        },
                        onCopyText = { label, text -> viewModel.copyToClipboard(context, label, text) },
                        onDismissPreview = viewModel::dismissSubtitlePreview,
                        onOpenUrl = viewModel::openExternalUrl,
                        onPauseTask = viewModel::pauseDownload,
                        onResumeTask = viewModel::resumeDownload,
                        onRetryTask = viewModel::retryDownload,
                        onCancelTask = viewModel::cancelDownload,
                        onRemoveTask = viewModel::removeDownload,
                        onClearFinished = viewModel::clearFinishedDownloads,
                        onOpenFile = viewModel::openFile,
                        onShareFile = viewModel::shareFile,
                        onNavigateSettings = { navigateTo(SunGrabRoutes.SETTINGS) },
                        bottomContentPadding = 112.dp
                    )
                }

                composable(SunGrabRoutes.PLAYLIST) {
                    PlaylistScreen(
                        input = playlistInput,
                        state = playlistState,
                        selectedDownloadType = playlistType,
                        selectedQuality = playlistQuality,
                        onInputChange = viewModel::updatePlaylistInput,
                        onPaste = {
                            val cb = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                            val clip = cb?.primaryClip?.getItemAt(0)?.text?.toString().orEmpty()
                            if (clip.isNotBlank()) viewModel.updatePlaylistInput(clip)
                        },
                        onAnalyze = viewModel::analyzePlaylist,
                        onSelectDownloadType = viewModel::setPlaylistDownloadType,
                        onSelectQuality = viewModel::setPlaylistQuality,
                        onToggleEntry = viewModel::togglePlaylistEntry,
                        onSelectAll = viewModel::selectAllPlaylistEntries,
                        onSelectFirstN = viewModel::selectFirstNPlaylistEntries,
                        onSelectLastN = viewModel::selectLastNPlaylistEntries,
                        onSelectRange = viewModel::selectPlaylistRange,
                        onDownloadSelected = { viewModel.queueSelectedPlaylistEntries(onlySelected = true) },
                        onDownloadAll = { viewModel.queueSelectedPlaylistEntries(onlySelected = false) },
                        bottomContentPadding = 112.dp
                    )
                }

                composable(SunGrabRoutes.HISTORY) {
                    HistoryScreen(
                        history = history,
                        onOpenFile = { viewModel.openFile(it.filePath, it.fileUri, it.formatExt) },
                        onShareFile = { viewModel.shareFile(it.filePath, it.fileUri, it.formatExt, it.title) },
                        onDeleteItem = viewModel::deleteHistoryEntry,
                        onClearAll = viewModel::clearAllHistory,
                        bottomContentPadding = 112.dp
                    )
                }

                composable(SunGrabRoutes.SETTINGS) {
                    SettingsScreen(
                        settings = settings,
                        storageStats = storageStats,
                        engineInfo = engineInfo,
                        appUpdateInfo = appUpdateInfo,
                        updateLogs = updateLogs,
                        onUpdateSettings = viewModel::updateSettings,
                        onFolderSelected = { uri -> viewModel.onCustomFolderSelected(context, uri) },
                        onClearTemp = viewModel::clearTempFiles,
                        onClearCache = viewModel::clearImageCache,
                        onClearHistory = viewModel::clearAllHistory,
                        onCheckEngineUpdates = viewModel::checkEngineUpdates,
                        onApplyEngineUpdate = viewModel::applyEngineMetadataUpdate,
                        onRollbackEngine = viewModel::rollbackEngineVersion,
                        onCheckAppUpdates = { repo -> viewModel.checkAppUpdates(silent = false, repoOverride = repo) },
                        onDownloadAppUpdate = viewModel::downloadAndInstallAppUpdate,
                        onInstallAppUpdate = viewModel::installDownloadedAppUpdate,
                        onUpdateAppRepo = viewModel::updateAppUpdateRepo,
                        onExportJson = viewModel::exportSettingsJson,
                        onImportJson = viewModel::importSettingsJson,
                        onCopyDiagnostics = {
                            viewModel.copyToClipboard(context, "diagnostics", viewModel.buildDiagnosticsText(true))
                        },
                        onResetSettings = viewModel::resetSettings,
                        onOpenUrl = viewModel::openExternalUrl,
                        bottomContentPadding = 112.dp
                    )
                }

                composable(SunGrabRoutes.HELP) {
                    HelpReportScreen(
                        installedEngineVersion = settings.installedEngineVersion,
                        buildDiagnostics = { includeLogs -> viewModel.buildDiagnosticsText(includeLogs) },
                        onCopyDiagnostics = { text -> viewModel.copyToClipboard(context, "report", text) },
                        onOpenUrl = viewModel::openExternalUrl,
                        bottomContentPadding = 112.dp
                    )
                }
            }

            // Interactive draggable sensor-reactive Panda companion ("SunBot")
            if (settings.showPandaMascot) {
                val failedDownloadCount = downloads.count { it.state == DownloadState.FAILED }
                val activeDownload = downloads.firstOrNull {
                    it.state == DownloadState.DOWNLOADING ||
                        it.state == DownloadState.MERGING ||
                        it.state == DownloadState.PAUSED
                }
                PandaRobotCompanion(
                    engineInfo = engineInfo,
                    appUpdateInfo = appUpdateInfo,
                    activeDownloadsCount = activeDownloadCount,
                    failedDownloadsCount = failedDownloadCount,
                    availableStorageBytes = storageStats.availableBytes,
                    totalStorageBytes = storageStats.totalBytes,
                    isAnalyzing = analysisState is AnalysisState.Loading,
                    activeDownload = activeDownload,
                    currentUrlInput = urlInput,
                    onPasteAndAnalyze = { url ->
                        viewModel.updateUrlInput(url)
                        navigateTo(SunGrabRoutes.HOME)
                        viewModel.analyzeCurrentUrl()
                    },
                    onPauseDownload = viewModel::pauseDownload,
                    onResumeDownload = viewModel::resumeDownload,
                    onRetryFailed = {
                        downloads.firstOrNull { it.state == DownloadState.FAILED }?.let {
                            viewModel.retryDownload(it.id)
                        }
                        navigateTo(SunGrabRoutes.HOME)
                    },
                    onCheckUpdates = {
                        viewModel.checkAppUpdates(silent = false)
                        viewModel.checkEngineUpdates()
                        navigateTo(SunGrabRoutes.SETTINGS)
                    },
                    onOpenSettings = { navigateTo(SunGrabRoutes.SETTINGS) },
                    onOpenAbout = { navigateTo(SunGrabRoutes.HELP) },
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.navigationBars)
                )
            }

            // Floating Snackbar above glass bar
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 86.dp, start = 16.dp, end = 16.dp)
            )

            // Persistent iOS-inspired floating frosted glass bottom navigation bar
            GlassBottomBar(
                destinations = navDestinations,
                currentRoute = currentRoute,
                onNavigate = navigateTo,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }
}
