package com.codesun.sungrab.presentation.screens.settings

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.codesun.sungrab.core.storage.StorageStats
import com.codesun.sungrab.domain.model.AppUpdateInfo
import com.codesun.sungrab.domain.model.AudioContainer
import com.codesun.sungrab.domain.model.DownloadType
import com.codesun.sungrab.domain.model.EngineInfo
import com.codesun.sungrab.domain.model.EngineUpdateRecord
import com.codesun.sungrab.domain.model.FilenamePolicy
import com.codesun.sungrab.domain.model.FontSizePreference
import com.codesun.sungrab.domain.model.ThemeMode
import com.codesun.sungrab.domain.model.UpdateChannel
import com.codesun.sungrab.domain.model.UserSettings
import com.codesun.sungrab.domain.model.VideoContainer
import com.codesun.sungrab.presentation.components.AnimatedSunGrabSwitch
import com.codesun.sungrab.presentation.components.BouncingDotsIndicator
import com.codesun.sungrab.presentation.components.EditorialDivider
import com.codesun.sungrab.presentation.components.EditorialSectionLabel
import com.codesun.sungrab.presentation.components.StatusPill
import com.codesun.sungrab.presentation.theme.JetBrainsMono
import com.codesun.sungrab.presentation.theme.LocalSunGrabColors
import com.codesun.sungrab.utils.FormatUtils

private enum class SettingsKey {
    APP_UPDATES,
    ENGINE_UPDATES,
    QUALITY_FORMATS,
    QUEUE_NETWORK,
    STORAGE,
    APPEARANCE,
    PRIVACY,
    ADVANCED
}

@Composable
fun SettingsScreen(
    settings: UserSettings,
    storageStats: StorageStats,
    engineInfo: EngineInfo,
    appUpdateInfo: AppUpdateInfo = AppUpdateInfo(),
    updateLogs: List<EngineUpdateRecord>,
    onUpdateSettings: ((UserSettings) -> UserSettings) -> Unit,
    onFolderSelected: (Uri) -> Unit,
    onClearTemp: () -> Unit,
    onClearCache: () -> Unit,
    onClearHistory: () -> Unit,
    onCheckEngineUpdates: () -> Unit,
    onApplyEngineUpdate: () -> Unit,
    onRollbackEngine: () -> Unit,
    onCheckAppUpdates: (String?) -> Unit = {},
    onDownloadAppUpdate: () -> Unit = {},
    onInstallAppUpdate: () -> Unit = {},
    onUpdateAppRepo: (String) -> Unit = {},
    onExportJson: () -> String,
    onImportJson: (String) -> Unit,
    onCopyDiagnostics: () -> Unit,
    onResetSettings: () -> Unit,
    onOpenUrl: (String) -> Unit,
    bottomContentPadding: Dp = 104.dp
) {
    val context = LocalContext.current
    val extra = LocalSunGrabColors.current

    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) onFolderSelected(uri)
    }

    var notifGranted by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                    PackageManager.PERMISSION_GRANTED
            } else true
        )
    }
    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        notifGranted = granted
        onUpdateSettings { it.copy(notificationsEnabled = granted) }
    }

    var showChangelogDialog by remember { mutableStateOf(false) }
    var showAppNotesDialog by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var importBuffer by remember { mutableStateOf("") }
    var showResetDialog by remember { mutableStateOf(false) }
    var repoInput by remember(settings.appUpdateRepo) { mutableStateOf(settings.appUpdateRepo) }
    var searchQuery by remember { mutableStateOf("") }

    val hasAppActionNeeded = appUpdateInfo.updateAvailable ||
        appUpdateInfo.isDownloading ||
        appUpdateInfo.downloadedApkPath != null

    var expandedKey by remember {
        mutableStateOf(if (hasAppActionNeeded) SettingsKey.APP_UPDATES else null)
    }

    LaunchedEffect(hasAppActionNeeded) {
        if (hasAppActionNeeded && expandedKey == null) {
            expandedKey = SettingsKey.APP_UPDATES
        }
    }

    val normalizedQuery = searchQuery.trim().lowercase()
    fun matches(vararg terms: String): Boolean {
        if (normalizedQuery.isEmpty()) return true
        return terms.any { it.lowercase().contains(normalizedQuery) }
    }

    fun isRowExpanded(key: SettingsKey, vararg terms: String): Boolean {
        if (normalizedQuery.isNotEmpty()) return matches(*terms)
        return expandedKey == key
    }

    fun toggleRow(key: SettingsKey) {
        expandedKey = if (expandedKey == key) null else key
    }

    val showAppRow = matches("app", "update", "github", "apk", "release", "version", "install", "check")
    val showEngineRow = matches("yt-dlp", "ytdlp", "engine", "update", "channel", "rollback", "changelog", "sha256")
    val showQualityRow = matches("quality", "format", "video", "audio", "mp4", "mkv", "webm", "mp3", "m4a", "filename", "metadata", "description")
    val showQueueRow = matches("queue", "network", "concurrent", "parallel", "wifi", "wi-fi", "retry", "large", "download")
    val showStorageRow = matches("storage", "folder", "saf", "space", "temp", "cache", "partial", "thumbnail")
    val showAppearanceRow = matches("appearance", "theme", "dark", "light", "system", "font", "scale", "compact", "animation", "motion")
    val showSunBotRow = matches("sunbot", "panda", "robot", "companion", "mascot", "assistant")
    val showPrivacyRow = matches("privacy", "permission", "notification", "alert", "history", "policy", "local")
    val showAdvancedRow = matches("advanced", "diagnostics", "debug", "log", "export", "import", "json", "backup", "reset")

    val anyVisible = showAppRow || showEngineRow || showQualityRow || showQueueRow ||
        showStorageRow || showAppearanceRow || showSunBotRow || showPrivacyRow || showAdvancedRow

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(
                start = 18.dp,
                end = 18.dp,
                top = 16.dp,
                bottom = bottomContentPadding
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header
            item {
                Column {
                    EditorialSectionLabel(text = "Configuration")
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Settings",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Clean grouped controls — tap any item to customize",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Compact Search Bar
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search settings…", style = MaterialTheme.typography.bodyMedium) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = "Clear search",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
                        unfocusedBorderColor = extra.border
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_search_input")
                )
            }

            // Top Version & Status Summary Card
            if (normalizedQuery.isEmpty()) {
                item {
                    SettingsSummaryCard(
                        appUpdateInfo = appUpdateInfo,
                        engineInfo = engineInfo,
                        onAppBadgeClick = { expandedKey = SettingsKey.APP_UPDATES },
                        onEngineBadgeClick = { expandedKey = SettingsKey.ENGINE_UPDATES }
                    )
                }
            }

            // Group 1: Updates
            if (showAppRow || showEngineRow) {
                item {
                    SettingsGroupCard(title = "Updates") {
                        if (showAppRow) {
                            val appSummary = when {
                                appUpdateInfo.isDownloading -> "Downloading ${(appUpdateInfo.downloadProgress * 100).toInt()}%"
                                appUpdateInfo.downloadedApkPath != null -> "Update ready to install"
                                appUpdateInfo.updateAvailable -> "v${appUpdateInfo.latestVersion ?: "new"} available on GitHub"
                                appUpdateInfo.isChecking -> "Checking GitHub releases…"
                                appUpdateInfo.latestVersion != null -> "v${appUpdateInfo.currentVersion} · Up to date"
                                else -> "v${appUpdateInfo.currentVersion} · Tap to check"
                            }
                            val appBadge = when {
                                appUpdateInfo.downloadedApkPath != null -> "INSTALL" to extra.warning
                                appUpdateInfo.updateAvailable -> "NEW" to extra.warning
                                else -> null
                            }
                            ExpandableSettingRow(
                                icon = Icons.Outlined.SystemUpdate,
                                iconTint = if (hasAppActionNeeded) extra.warning else MaterialTheme.colorScheme.primary,
                                title = "App Updates",
                                subtitle = appSummary,
                                badge = appBadge,
                                isBusy = appUpdateInfo.isChecking,
                                expanded = isRowExpanded(SettingsKey.APP_UPDATES, "app", "update", "github", "apk", "release", "version", "install", "check"),
                                onToggle = { toggleRow(SettingsKey.APP_UPDATES) },
                                rowTestTag = "settings_row_app_updates"
                            ) {
                                Text(
                                    text = appUpdateInfo.statusMessage,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (appUpdateInfo.errorMessage != null) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                KeyValueLine("Installed version", "v${appUpdateInfo.currentVersion}")
                                KeyValueLine("Latest release", appUpdateInfo.latestVersion ?: "Not checked yet")
                                if (appUpdateInfo.apkAssetName != null) {
                                    KeyValueLine(
                                        "APK package",
                                        "${appUpdateInfo.apkAssetName}${if (appUpdateInfo.apkSizeBytes > 0L) " (${FormatUtils.formatBytes(appUpdateInfo.apkSizeBytes)})" else ""}"
                                    )
                                }
                                appUpdateInfo.errorMessage?.let { err ->
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = err,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                OutlinedTextField(
                                    value = repoInput,
                                    onValueChange = { repoInput = it },
                                    label = { Text("GitHub Repository (owner/repo)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("app_update_repo_input"),
                                    shape = RoundedCornerShape(12.dp),
                                    trailingIcon = {
                                        if (repoInput.trim() != settings.appUpdateRepo) {
                                            TextButton(onClick = { onUpdateAppRepo(repoInput) }) {
                                                Text("Save")
                                            }
                                        }
                                    }
                                )
                                if (appUpdateInfo.isDownloading) {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    LinearProgressIndicator(
                                        progress = { appUpdateInfo.downloadProgress.coerceIn(0f, 1f) },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "${FormatUtils.formatBytes(appUpdateInfo.downloadedBytes)}" +
                                            if (appUpdateInfo.apkSizeBytes > 0L) " / ${FormatUtils.formatBytes(appUpdateInfo.apkSizeBytes)}" else "",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            val trimmed = repoInput.trim()
                                            if (trimmed != settings.appUpdateRepo) {
                                                onUpdateAppRepo(trimmed)
                                            }
                                            onCheckAppUpdates(trimmed)
                                        },
                                        enabled = !appUpdateInfo.isChecking && !appUpdateInfo.isDownloading,
                                        modifier = Modifier.weight(1f).testTag("check_app_updates_button"),
                                        border = BorderStroke(1.dp, extra.border),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Check")
                                    }
                                    if (appUpdateInfo.downloadedApkPath != null) {
                                        Button(
                                            onClick = onInstallAppUpdate,
                                            modifier = Modifier.weight(1.2f).testTag("install_app_update_button"),
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Text("Install Update")
                                        }
                                    } else if (appUpdateInfo.updateAvailable && !appUpdateInfo.apkDownloadUrl.isNullOrBlank()) {
                                        Button(
                                            onClick = onDownloadAppUpdate,
                                            enabled = !appUpdateInfo.isDownloading,
                                            modifier = Modifier.weight(1.2f).testTag("download_app_update_button"),
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(if (appUpdateInfo.isDownloading) "Downloading…" else "Update App")
                                        }
                                    }
                                }
                                if (!appUpdateInfo.changelog.isNullOrBlank()) {
                                    TextButton(onClick = { showAppNotesDialog = true }) {
                                        Text("View release notes")
                                    }
                                }
                                Text(
                                    text = "In-place updates keep your history & settings when signed with the same key and a higher versionCode.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (showAppRow && showEngineRow) {
                            EditorialDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        }

                        if (showEngineRow) {
                            ExpandableSettingRow(
                                icon = Icons.Outlined.Terminal,
                                iconTint = if (engineInfo.updateAvailable) extra.warning else extra.success,
                                title = "yt-dlp Engine",
                                subtitle = "${engineInfo.installedVersion} · ${settings.updateChannel.label}",
                                badge = if (engineInfo.updateAvailable) "UPDATE" to extra.warning else null,
                                isBusy = engineInfo.isChecking,
                                expanded = isRowExpanded(SettingsKey.ENGINE_UPDATES, "yt-dlp", "ytdlp", "engine", "update", "channel", "rollback", "changelog", "sha256"),
                                onToggle = { toggleRow(SettingsKey.ENGINE_UPDATES) },
                                rowTestTag = "settings_row_engine_updates"
                            ) {
                                KeyValueLine("Latest detected", engineInfo.latestVersion ?: "Not checked yet")
                                KeyValueLine("Last checked", engineInfo.lastCheckedAt?.let { FormatUtils.formatDate(it) } ?: "Never")
                                KeyValueLine("SHA2-256 manifest", if (engineInfo.sha256Verified) "Verified on GitHub" else "Pending check")
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    UpdateChannel.entries.forEach { ch ->
                                        FilterChip(
                                            selected = settings.updateChannel == ch,
                                            onClick = { onUpdateSettings { it.copy(updateChannel = ch) } },
                                            label = { Text(ch.label) }
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = onCheckEngineUpdates,
                                        enabled = !engineInfo.isChecking,
                                        modifier = Modifier.weight(1f).testTag("check_engine_updates_button"),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Check")
                                    }
                                    if (engineInfo.updateAvailable) {
                                        OutlinedButton(
                                            onClick = onApplyEngineUpdate,
                                            modifier = Modifier.weight(1f),
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Text("Update Profile")
                                        }
                                    }
                                }
                                if (!engineInfo.changelog.isNullOrBlank()) {
                                    TextButton(onClick = { showChangelogDialog = true }) {
                                        Text("View release changelog")
                                    }
                                }
                                if (!settings.previousEngineVersion.isNullOrBlank()) {
                                    TextButton(onClick = onRollbackEngine) {
                                        Icon(Icons.Outlined.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Rollback to ${settings.previousEngineVersion}")
                                    }
                                }
                                EditorialDivider(modifier = Modifier.padding(vertical = 8.dp))
                                SettingSwitchRow(
                                    title = "Auto-check for updates",
                                    subtitle = "Verify official yt-dlp releases safely",
                                    checked = settings.autoCheckEngineUpdates,
                                    onCheckedChange = { v -> onUpdateSettings { it.copy(autoCheckEngineUpdates = v) } }
                                )
                                SettingSwitchRow(
                                    title = "Manual update only",
                                    subtitle = "Wait for explicit approval before applying",
                                    checked = settings.manualUpdateOnly,
                                    onCheckedChange = { v -> onUpdateSettings { it.copy(manualUpdateOnly = v) } }
                                )
                                if (updateLogs.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    EditorialSectionLabel(text = "Recent Engine Checks")
                                    Spacer(modifier = Modifier.height(4.dp))
                                    updateLogs.take(3).forEach { log ->
                                        Text(
                                            text = "• ${log.version} — ${log.status} (${log.releaseDate})",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Group 2: Downloads & Storage
            if (showQualityRow || showQueueRow || showStorageRow) {
                item {
                    SettingsGroupCard(title = "Downloads & Storage") {
                        if (showQualityRow) {
                            ExpandableSettingRow(
                                icon = Icons.Outlined.Download,
                                iconTint = MaterialTheme.colorScheme.primary,
                                title = "Quality & Formats",
                                subtitle = "${settings.defaultDownloadType.label} · ${settings.defaultVideoFormat.label} / ${settings.defaultAudioFormat.label}",
                                expanded = isRowExpanded(SettingsKey.QUALITY_FORMATS, "quality", "format", "video", "audio", "mp4", "mkv", "webm", "mp3", "m4a", "filename", "metadata", "description"),
                                onToggle = { toggleRow(SettingsKey.QUALITY_FORMATS) }
                            ) {
                                Text("Default Mode", style = MaterialTheme.typography.titleSmall)
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    DownloadType.entries.forEach { t ->
                                        FilterChip(
                                            selected = settings.defaultDownloadType == t,
                                            onClick = { onUpdateSettings { it.copy(defaultDownloadType = t) } },
                                            label = { Text(t.label) }
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                Text("Video & Audio Containers", style = MaterialTheme.typography.titleSmall)
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    VideoContainer.entries.forEach { c ->
                                        FilterChip(
                                            selected = settings.defaultVideoFormat == c,
                                            onClick = { onUpdateSettings { it.copy(defaultVideoFormat = c) } },
                                            label = { Text(c.label) }
                                        )
                                    }
                                    AudioContainer.entries.take(3).forEach { a ->
                                        FilterChip(
                                            selected = settings.defaultAudioFormat == a,
                                            onClick = { onUpdateSettings { it.copy(defaultAudioFormat = a) } },
                                            label = { Text(a.label) }
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                Text("Filename Template", style = MaterialTheme.typography.titleSmall)
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    FilenamePolicy.entries.forEach { policy ->
                                        FilterChip(
                                            selected = settings.filenamePolicy == policy,
                                            onClick = { onUpdateSettings { it.copy(filenamePolicy = policy) } },
                                            label = { Text(policy.label) }
                                        )
                                    }
                                }
                                EditorialDivider(modifier = Modifier.padding(vertical = 8.dp))
                                SettingSwitchRow(
                                    title = "Embed metadata",
                                    subtitle = "Keep uploader & title tags when container allows",
                                    checked = settings.embedMetadata,
                                    onCheckedChange = { v -> onUpdateSettings { it.copy(embedMetadata = v) } }
                                )
                                SettingSwitchRow(
                                    title = "Save description note",
                                    subtitle = "Store media description alongside downloads",
                                    checked = settings.downloadDescription,
                                    onCheckedChange = { v -> onUpdateSettings { it.copy(downloadDescription = v) } }
                                )
                            }
                        }

                        if (showQualityRow && (showQueueRow || showStorageRow)) {
                            EditorialDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        }

                        if (showQueueRow) {
                            ExpandableSettingRow(
                                icon = Icons.Outlined.Tune,
                                iconTint = MaterialTheme.colorScheme.secondary,
                                title = "Queue & Network",
                                subtitle = "${settings.maxConcurrentDownloads} parallel · ${if (settings.wifiOnly) "Wi-Fi only" else "All networks"}",
                                expanded = isRowExpanded(SettingsKey.QUEUE_NETWORK, "queue", "network", "concurrent", "parallel", "wifi", "wi-fi", "retry", "large", "download"),
                                onToggle = { toggleRow(SettingsKey.QUEUE_NETWORK) }
                            ) {
                                Text(
                                    text = "Max concurrent downloads: ${settings.maxConcurrentDownloads}",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Slider(
                                    value = settings.maxConcurrentDownloads.toFloat(),
                                    onValueChange = { v -> onUpdateSettings { it.copy(maxConcurrentDownloads = v.toInt()) } },
                                    valueRange = 1f..5f,
                                    steps = 3
                                )
                                EditorialDivider(modifier = Modifier.padding(vertical = 6.dp))
                                SettingSwitchRow(
                                    title = "Wi-Fi only downloads",
                                    subtitle = "Pause transfers on metered cellular networks",
                                    checked = settings.wifiOnly,
                                    onCheckedChange = { v -> onUpdateSettings { it.copy(wifiOnly = v) } }
                                )
                                SettingSwitchRow(
                                    title = "Retry failed downloads",
                                    subtitle = "Automatically retry up to ${settings.maxRetryCount} time(s)",
                                    checked = settings.retryFailedDownloads,
                                    onCheckedChange = { v -> onUpdateSettings { it.copy(retryFailedDownloads = v) } }
                                )
                                SettingSwitchRow(
                                    title = "Ask before large files",
                                    subtitle = "Warn when estimated size exceeds ${settings.largeDownloadThresholdMb} MB",
                                    checked = settings.askBeforeLargeDownloads,
                                    onCheckedChange = { v -> onUpdateSettings { it.copy(askBeforeLargeDownloads = v) } }
                                )
                            }
                        }

                        if (showQueueRow && showStorageRow) {
                            EditorialDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        }

                        if (showStorageRow) {
                            ExpandableSettingRow(
                                icon = Icons.Outlined.Storage,
                                iconTint = extra.success,
                                title = "Storage & Folder",
                                subtitle = "${FormatUtils.formatBytes(storageStats.availableBytes)} free · ${settings.customFolderName}",
                                expanded = isRowExpanded(SettingsKey.STORAGE, "storage", "folder", "saf", "space", "temp", "cache", "partial", "thumbnail"),
                                onToggle = { toggleRow(SettingsKey.STORAGE) }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                        Text("Download Folder", style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            text = settings.customFolderName,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = { folderPicker.launch(null) },
                                        border = BorderStroke(1.dp, extra.border),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.testTag("pick_folder_button")
                                    ) {
                                        Icon(Icons.Outlined.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Change")
                                    }
                                }
                                EditorialDivider(modifier = Modifier.padding(vertical = 10.dp))
                                KeyValueLine("Available device storage", FormatUtils.formatBytes(storageStats.availableBytes))
                                KeyValueLine("SunGrab downloads", FormatUtils.formatBytes(storageStats.downloadsUsedBytes))
                                KeyValueLine("Temp & partial files", "${FormatUtils.formatBytes(storageStats.tempUsedBytes)} (${storageStats.incompleteCount})")
                                KeyValueLine("Cached thumbnails", FormatUtils.formatBytes(storageStats.cacheUsedBytes))
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = onClearTemp,
                                        modifier = Modifier.weight(1f),
                                        border = BorderStroke(1.dp, extra.border),
                                        shape = RoundedCornerShape(12.dp)
                                    ) { Text("Clear Temp") }
                                    OutlinedButton(
                                        onClick = onClearCache,
                                        modifier = Modifier.weight(1f),
                                        border = BorderStroke(1.dp, extra.border),
                                        shape = RoundedCornerShape(12.dp)
                                    ) { Text("Clear Cache") }
                                }
                            }
                        }
                    }
                }
            }

            // Group 3: Personalization
            if (showAppearanceRow || showSunBotRow) {
                item {
                    SettingsGroupCard(title = "Personalization") {
                        if (showAppearanceRow) {
                            ExpandableSettingRow(
                                icon = Icons.Outlined.Palette,
                                iconTint = MaterialTheme.colorScheme.primary,
                                title = "Appearance",
                                subtitle = "${settings.themeMode.label.removePrefix("Follow ")} · ${settings.fontSize.label}",
                                expanded = isRowExpanded(SettingsKey.APPEARANCE, "appearance", "theme", "dark", "light", "system", "font", "scale", "compact", "animation", "motion"),
                                onToggle = { toggleRow(SettingsKey.APPEARANCE) }
                            ) {
                                Text("Theme", style = MaterialTheme.typography.titleSmall)
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    ThemeMode.entries.forEach { mode ->
                                        FilterChip(
                                            selected = settings.themeMode == mode,
                                            onClick = { onUpdateSettings { it.copy(themeMode = mode) } },
                                            label = { Text(mode.label.removePrefix("Follow "), maxLines = 1) },
                                            modifier = Modifier.weight(1f).testTag("theme_chip_${mode.name}")
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                Text("Font Scale", style = MaterialTheme.typography.titleSmall)
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FontSizePreference.entries.forEach { pref ->
                                        FilterChip(
                                            selected = settings.fontSize == pref,
                                            onClick = { onUpdateSettings { it.copy(fontSize = pref) } },
                                            label = { Text(pref.label) }
                                        )
                                    }
                                }
                                EditorialDivider(modifier = Modifier.padding(vertical = 8.dp))
                                SettingSwitchRow(
                                    title = "Compact layout",
                                    subtitle = "Tighter vertical density on list items",
                                    checked = settings.compactLayout,
                                    onCheckedChange = { v -> onUpdateSettings { it.copy(compactLayout = v) } }
                                )
                                SettingSwitchRow(
                                    title = "Reduce animations",
                                    subtitle = "Use static dots instead of bouncing motion",
                                    checked = settings.reduceMotion,
                                    onCheckedChange = { v -> onUpdateSettings { it.copy(reduceMotion = v) } }
                                )
                            }
                        }

                        if (showAppearanceRow && showSunBotRow) {
                            EditorialDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        }

                        if (showSunBotRow) {
                            InlineToggleSettingRow(
                                icon = Icons.Outlined.AutoAwesome,
                                iconTint = MaterialTheme.colorScheme.primary,
                                title = "SunBot Companion",
                                subtitle = "Draggable panda helper for links, tips & alerts",
                                checked = settings.showPandaMascot,
                                onCheckedChange = { v -> onUpdateSettings { it.copy(showPandaMascot = v) } }
                            )
                        }
                    }
                }
            }

            // Group 4: Privacy & System
            if (showPrivacyRow || showAdvancedRow) {
                item {
                    SettingsGroupCard(title = "Privacy & System") {
                        if (showPrivacyRow) {
                            ExpandableSettingRow(
                                icon = Icons.Outlined.Security,
                                iconTint = extra.success,
                                title = "Privacy & Notifications",
                                subtitle = "100% local · ${if (notifGranted) "Alerts on" else "Alerts off"}",
                                expanded = isRowExpanded(SettingsKey.PRIVACY, "privacy", "permission", "notification", "alert", "history", "policy", "local"),
                                onToggle = { toggleRow(SettingsKey.PRIVACY) }
                            ) {
                                KeyValueLine("Account requirement", "None (100% local)")
                                KeyValueLine("External download server", "None")
                                KeyValueLine("Notification permission", if (notifGranted) "Granted" else "Not granted")
                                if (!notifGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    OutlinedButton(
                                        onClick = { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                                        border = BorderStroke(1.dp, extra.border),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Icon(Icons.Outlined.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Allow Progress Notifications")
                                    }
                                }
                                EditorialDivider(modifier = Modifier.padding(vertical = 10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = onClearHistory,
                                        modifier = Modifier.weight(1f),
                                        border = BorderStroke(1.dp, extra.border),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Icon(Icons.Outlined.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Clear History")
                                    }
                                    OutlinedButton(
                                        onClick = { onOpenUrl("https://codesunorg.vercel.app") },
                                        modifier = Modifier.weight(1f),
                                        border = BorderStroke(1.dp, extra.border),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text("Privacy Policy")
                                    }
                                }
                            }
                        }

                        if (showPrivacyRow && showAdvancedRow) {
                            EditorialDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        }

                        if (showAdvancedRow) {
                            ExpandableSettingRow(
                                icon = Icons.Outlined.BugReport,
                                iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                                title = "Advanced & Diagnostics",
                                subtitle = "Debug log ${if (settings.debugLogging) "on" else "off"} · Backup JSON",
                                expanded = isRowExpanded(SettingsKey.ADVANCED, "advanced", "diagnostics", "debug", "log", "export", "import", "json", "backup", "reset"),
                                onToggle = { toggleRow(SettingsKey.ADVANCED) }
                            ) {
                                SettingSwitchRow(
                                    title = "Debug logging",
                                    subtitle = "Keep a local ring-buffer log for bug reports",
                                    checked = settings.debugLogging,
                                    onCheckedChange = { v -> onUpdateSettings { it.copy(debugLogging = v) } }
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = { showExportDialog = true },
                                        modifier = Modifier.weight(1f),
                                        border = BorderStroke(1.dp, extra.border),
                                        shape = RoundedCornerShape(12.dp)
                                    ) { Text("Export JSON") }
                                    OutlinedButton(
                                        onClick = {
                                            importBuffer = ""
                                            showImportDialog = true
                                        },
                                        modifier = Modifier.weight(1f),
                                        border = BorderStroke(1.dp, extra.border),
                                        shape = RoundedCornerShape(12.dp)
                                    ) { Text("Import JSON") }
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = onCopyDiagnostics,
                                        modifier = Modifier.weight(1f),
                                        border = BorderStroke(1.dp, extra.border),
                                        shape = RoundedCornerShape(12.dp)
                                    ) { Text("Copy Diagnostics") }
                                    OutlinedButton(
                                        onClick = { showResetDialog = true },
                                        modifier = Modifier.weight(1f),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text("Reset All", color = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (!anyVisible) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 40.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = null,
                            modifier = Modifier.size(36.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "No matching settings",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Try searching for update, folder, theme, or wifi",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    if (showAppNotesDialog) {
        AlertDialog(
            onDismissRequest = { showAppNotesDialog = false },
            title = { Text(appUpdateInfo.releaseTitle ?: "SunGrab ${appUpdateInfo.latestVersion ?: ""}") },
            text = {
                Text(
                    text = appUpdateInfo.changelog.orEmpty(),
                    fontFamily = JetBrainsMono,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.verticalScroll(rememberScrollState())
                )
            },
            confirmButton = {
                if (appUpdateInfo.downloadedApkPath != null) {
                    Button(onClick = {
                        showAppNotesDialog = false
                        onInstallAppUpdate()
                    }) { Text("Install") }
                } else if (appUpdateInfo.updateAvailable) {
                    Button(onClick = {
                        showAppNotesDialog = false
                        onDownloadAppUpdate()
                    }) { Text("Download") }
                } else {
                    TextButton(onClick = { showAppNotesDialog = false }) { Text("Close") }
                }
            },
            dismissButton = {
                TextButton(onClick = { showAppNotesDialog = false }) { Text("Close") }
            }
        )
    }

    if (showChangelogDialog) {
        AlertDialog(
            onDismissRequest = { showChangelogDialog = false },
            title = { Text("yt-dlp ${engineInfo.latestVersion ?: ""} Notes") },
            text = {
                Text(
                    text = engineInfo.changelog.orEmpty(),
                    fontFamily = JetBrainsMono,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.verticalScroll(rememberScrollState())
                )
            },
            confirmButton = { TextButton(onClick = { showChangelogDialog = false }) { Text("Close") } }
        )
    }

    if (showExportDialog) {
        val json = remember { onExportJson() }
        AlertDialog(
            onDismissRequest = { showExportDialog = false },
            title = { Text("Exported Settings JSON") },
            text = {
                Text(
                    text = json,
                    fontFamily = JetBrainsMono,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.verticalScroll(rememberScrollState())
                )
            },
            confirmButton = { TextButton(onClick = { showExportDialog = false }) { Text("Done") } }
        )
    }

    if (showImportDialog) {
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            title = { Text("Import Settings JSON") },
            text = {
                OutlinedTextField(
                    value = importBuffer,
                    onValueChange = { importBuffer = it },
                    placeholder = { Text("Paste exported SunGrab JSON here") },
                    modifier = Modifier.fillMaxWidth().height(150.dp)
                )
            },
            confirmButton = {
                Button(onClick = {
                    onImportJson(importBuffer)
                    showImportDialog = false
                }) { Text("Import") }
            },
            dismissButton = {
                TextButton(onClick = { showImportDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text("Reset preferences?") },
            text = { Text("All SunGrab preferences will return to defaults. Saved media files stay untouched.") },
            confirmButton = {
                Button(onClick = {
                    onResetSettings()
                    showResetDialog = false
                }) { Text("Reset") }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun SettingsSummaryCard(
    appUpdateInfo: AppUpdateInfo,
    engineInfo: EngineInfo,
    onAppBadgeClick: () -> Unit,
    onEngineBadgeClick: () -> Unit
) {
    val extra = LocalSunGrabColors.current
    val hasAnyUpdate = appUpdateInfo.updateAvailable || appUpdateInfo.downloadedApkPath != null || engineInfo.updateAvailable
    val accent = if (hasAnyUpdate) extra.warning else MaterialTheme.colorScheme.primary

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = if (hasAnyUpdate) accent.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, if (hasAnyUpdate) accent.copy(alpha = 0.35f) else extra.border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onAppBadgeClick)
                    .padding(vertical = 4.dp, horizontal = 4.dp)
            ) {
                Column {
                    Text(
                        text = "SUNGRAB",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "v${appUpdateInfo.currentVersion}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        if (appUpdateInfo.updateAvailable || appUpdateInfo.downloadedApkPath != null) {
                            StatusPill(
                                label = if (appUpdateInfo.downloadedApkPath != null) "INSTALL" else "NEW",
                                color = extra.warning,
                                containerColor = extra.warning.copy(alpha = 0.16f)
                            )
                        }
                    }
                }
            }
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(32.dp)
                    .background(extra.border)
            )
            Box(
                modifier = Modifier
                    .weight(1.2f)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onEngineBadgeClick)
                    .padding(vertical = 4.dp, horizontal = 4.dp)
            ) {
                Column {
                    Text(
                        text = "YT-DLP ENGINE",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = engineInfo.installedVersion,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (engineInfo.updateAvailable) {
                            StatusPill(
                                label = "NEW",
                                color = extra.warning,
                                containerColor = extra.warning.copy(alpha = 0.16f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsGroupCard(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    val extra = LocalSunGrabColors.current
    Column {
        EditorialSectionLabel(
            text = title,
            modifier = Modifier.padding(start = 6.dp, bottom = 8.dp)
        )
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, extra.border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(content = content)
        }
    }
}

@Composable
private fun ExpandableSettingRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    badge: Pair<String, Color>? = null,
    isBusy: Boolean = false,
    rowTestTag: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(220, easing = FastOutSlowInEasing),
        label = "settings_chevron_rotation"
    )

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 66.dp)
                .clickable(onClick = onToggle)
                .then(if (rowTestTag != null) Modifier.testTag(rowTestTag) else Modifier)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .background(iconTint.copy(alpha = 0.12f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(1.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (isBusy) {
                BouncingDotsIndicator(dotSize = 5.dp, dotSpacing = 3.dp, bounceHeight = 4.dp)
                Spacer(modifier = Modifier.width(8.dp))
            } else if (badge != null) {
                StatusPill(
                    label = badge.first,
                    color = badge.second,
                    containerColor = badge.second.copy(alpha = 0.14f)
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Icon(
                imageVector = Icons.Outlined.ExpandMore,
                contentDescription = if (expanded) "Collapse $title" else "Expand $title",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .size(22.dp)
                    .rotate(chevronRotation)
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(tween(240, easing = FastOutSlowInEasing)) + fadeIn(tween(180)),
            exit = shrinkVertically(tween(200, easing = FastOutSlowInEasing)) + fadeOut(tween(120))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                content = content
            )
        }
    }
}

@Composable
private fun InlineToggleSettingRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 66.dp)
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .background(iconTint.copy(alpha = 0.12f), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(1.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        AnimatedSunGrabSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        AnimatedSunGrabSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}

@Composable
private fun KeyValueLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(end = 8.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
