package com.codesun.sungrab.presentation.screens.settings

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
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
import com.codesun.sungrab.presentation.components.EditorialCard
import com.codesun.sungrab.presentation.components.EditorialDivider
import com.codesun.sungrab.presentation.components.EditorialSectionLabel
import com.codesun.sungrab.presentation.components.StatusPill
import com.codesun.sungrab.presentation.theme.JetBrainsMono
import com.codesun.sungrab.presentation.theme.LocalSunGrabColors
import com.codesun.sungrab.utils.FormatUtils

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
            item {
                Column {
                    EditorialSectionLabel(text = "Configuration")
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Settings",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }

            // A. Appearance
            item {
                SettingsSection(icon = Icons.Outlined.Palette, title = "Appearance") {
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

                    Spacer(modifier = Modifier.height(12.dp))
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

                    EditorialDivider(modifier = Modifier.padding(vertical = 10.dp))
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
                    SettingSwitchRow(
                        title = "Panda companion (SunBot)",
                        subtitle = "Interactive sensor-reactive assistant for updates & tips",
                        checked = settings.showPandaMascot,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(showPandaMascot = v) } }
                    )
                }
            }

            // B. Download Preferences
            item {
                SettingsSection(icon = Icons.Outlined.Download, title = "Download Preferences") {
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
                    Text("Video Container & Audio Format", style = MaterialTheme.typography.titleSmall)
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
                    EditorialDivider(modifier = Modifier.padding(vertical = 10.dp))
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

            // C. Download Management
            item {
                SettingsSection(icon = Icons.Outlined.Tune, title = "Download Management") {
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

            // D. Storage Management (SAF)
            item {
                SettingsSection(icon = Icons.Outlined.Storage, title = "Storage Management") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Download Folder", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = settings.customFolderName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(
                            onClick = { folderPicker.launch(null) },
                            border = BorderStroke(1.dp, extra.border),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("pick_folder_button")
                        ) {
                            Icon(Icons.Outlined.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Change")
                        }
                    }
                    EditorialDivider(modifier = Modifier.padding(vertical = 12.dp))
                    KeyValueLine("Available device storage", FormatUtils.formatBytes(storageStats.availableBytes))
                    KeyValueLine("SunGrab downloads", FormatUtils.formatBytes(storageStats.downloadsUsedBytes))
                    KeyValueLine("Temp & partial files", "${FormatUtils.formatBytes(storageStats.tempUsedBytes)} (${storageStats.incompleteCount})")
                    KeyValueLine("Cached thumbnails", FormatUtils.formatBytes(storageStats.cacheUsedBytes))
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = onClearTemp,
                            modifier = Modifier.weight(1f),
                            border = BorderStroke(1.dp, extra.border)
                        ) {
                            Text("Clear Temp")
                        }
                        OutlinedButton(
                            onClick = onClearCache,
                            modifier = Modifier.weight(1f),
                            border = BorderStroke(1.dp, extra.border)
                        ) {
                            Text("Clear Cache")
                        }
                    }
                }
            }

            // E0. SunGrab App Updates (In-Place GitHub Release APK)
            item {
                SettingsSection(icon = Icons.Outlined.SystemUpdate, title = "SunGrab App Updates") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text("Installed: v${appUpdateInfo.currentVersion}", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = appUpdateInfo.statusMessage,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (appUpdateInfo.errorMessage != null) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                        if (appUpdateInfo.isChecking) {
                            BouncingDotsIndicator(dotSize = 6.dp, dotSpacing = 4.dp, bounceHeight = 5.dp)
                        } else {
                            StatusPill(
                                label = when {
                                    appUpdateInfo.downloadedApkPath != null -> "INSTALL"
                                    appUpdateInfo.updateAvailable -> "NEW"
                                    appUpdateInfo.latestVersion != null -> "LATEST"
                                    else -> "READY"
                                },
                                color = if (appUpdateInfo.updateAvailable || appUpdateInfo.downloadedApkPath != null) extra.warning else extra.success,
                                containerColor = if (appUpdateInfo.updateAvailable || appUpdateInfo.downloadedApkPath != null) extra.warning.copy(alpha = 0.14f) else extra.successContainer
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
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
                        shape = RoundedCornerShape(10.dp),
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
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Check")
                        }
                        if (appUpdateInfo.downloadedApkPath != null) {
                            Button(
                                onClick = onInstallAppUpdate,
                                modifier = Modifier.weight(1.2f).testTag("install_app_update_button"),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("Install Update")
                            }
                        } else if (appUpdateInfo.updateAvailable && !appUpdateInfo.apkDownloadUrl.isNullOrBlank()) {
                            Button(
                                onClick = onDownloadAppUpdate,
                                enabled = !appUpdateInfo.isDownloading,
                                modifier = Modifier.weight(1.2f).testTag("download_app_update_button"),
                                shape = RoundedCornerShape(10.dp)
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
                        text = "In-place updates keep your history & settings when the new release APK uses the same signing key and a higher versionCode.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // E. yt-dlp Engine Management
            item {
                SettingsSection(icon = Icons.Outlined.SystemUpdate, title = "yt-dlp Engine Management") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Installed: ${engineInfo.installedVersion}", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = engineInfo.statusMessage,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (engineInfo.isChecking) {
                            BouncingDotsIndicator(dotSize = 6.dp, dotSpacing = 4.dp, bounceHeight = 5.dp)
                        } else {
                            StatusPill(
                                label = if (engineInfo.updateAvailable) "UPDATE" else "READY",
                                color = if (engineInfo.updateAvailable) extra.warning else extra.success,
                                containerColor = if (engineInfo.updateAvailable) extra.warning.copy(alpha = 0.14f) else extra.successContainer
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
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
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Check")
                        }
                        if (engineInfo.updateAvailable) {
                            OutlinedButton(
                                onClick = onApplyEngineUpdate,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp)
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

            // F. Privacy & Permissions
            item {
                SettingsSection(icon = Icons.Outlined.Security, title = "Privacy & Permissions") {
                    KeyValueLine("Account requirement", "None (100% local)")
                    KeyValueLine("External download server", "None")
                    KeyValueLine("Notification permission", if (notifGranted) "Granted" else "Not granted")
                    if (!notifGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedButton(
                            onClick = { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                            border = BorderStroke(1.dp, extra.border)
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
                            border = BorderStroke(1.dp, extra.border)
                        ) {
                            Icon(Icons.Outlined.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Clear History")
                        }
                        OutlinedButton(
                            onClick = { onOpenUrl("https://codesunorg.vercel.app") },
                            modifier = Modifier.weight(1f),
                            border = BorderStroke(1.dp, extra.border)
                        ) {
                            Text("Privacy Policy")
                        }
                    }
                }
            }

            // G. Advanced
            item {
                SettingsSection(icon = Icons.Outlined.BugReport, title = "Advanced") {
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
                            border = BorderStroke(1.dp, extra.border)
                        ) { Text("Export JSON") }
                        OutlinedButton(
                            onClick = {
                                importBuffer = ""
                                showImportDialog = true
                            },
                            modifier = Modifier.weight(1f),
                            border = BorderStroke(1.dp, extra.border)
                        ) { Text("Import JSON") }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = onCopyDiagnostics,
                            modifier = Modifier.weight(1f),
                            border = BorderStroke(1.dp, extra.border)
                        ) { Text("Copy Diagnostics") }
                        OutlinedButton(
                            onClick = { showResetDialog = true },
                            modifier = Modifier.weight(1f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f))
                        ) {
                            Text("Reset All", color = MaterialTheme.colorScheme.error)
                        }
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
private fun SettingsSection(
    icon: ImageVector,
    title: String,
    content: @Composable () -> Unit
) {
    EditorialCard {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                EditorialSectionLabel(text = title)
            }
            Spacer(modifier = Modifier.height(12.dp))
            content()
        }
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
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onBackground)
    }
}
