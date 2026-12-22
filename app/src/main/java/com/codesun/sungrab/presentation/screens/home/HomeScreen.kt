package com.codesun.sungrab.presentation.screens.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ClosedCaption
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.codesun.sungrab.domain.model.AudioContainer
import com.codesun.sungrab.domain.model.DownloadState
import com.codesun.sungrab.domain.model.DownloadTask
import com.codesun.sungrab.domain.model.DownloadType
import com.codesun.sungrab.domain.model.EngineInfo
import com.codesun.sungrab.domain.model.MediaFormat
import com.codesun.sungrab.domain.model.MediaInfo
import com.codesun.sungrab.domain.model.SubtitleFormat
import com.codesun.sungrab.domain.model.SupportedSource
import com.codesun.sungrab.domain.model.TranscriptFormat
import com.codesun.sungrab.domain.model.VideoContainer
import com.codesun.sungrab.presentation.AnalysisState
import com.codesun.sungrab.presentation.SubtitlePreviewState
import com.codesun.sungrab.presentation.components.BouncingDotsLoadingBlock
import com.codesun.sungrab.presentation.components.EditorialCard
import com.codesun.sungrab.presentation.components.EditorialDivider
import com.codesun.sungrab.presentation.components.EditorialEmptyState
import com.codesun.sungrab.presentation.components.EditorialSectionLabel
import com.codesun.sungrab.presentation.components.ExpandableErrorCard
import com.codesun.sungrab.presentation.components.StatusPill
import com.codesun.sungrab.presentation.components.SunGrabLogoBadge
import com.codesun.sungrab.presentation.theme.JetBrainsMono
import com.codesun.sungrab.presentation.theme.LocalSunGrabColors
import com.codesun.sungrab.utils.FormatUtils
import com.example.R

@Composable
fun HomeScreen(
    urlInput: String,
    detectedSource: SupportedSource?,
    analysisState: AnalysisState,
    engineInfo: EngineInfo,
    selectedDownloadType: DownloadType,
    selectedVideoContainer: VideoContainer,
    selectedAudioContainer: AudioContainer,
    selectedFormatId: String?,
    downloadSubtitlesWithVideo: Boolean,
    selectedSubtitleCodes: Set<String>,
    selectedSubtitleFormat: SubtitleFormat,
    selectedTranscriptFormat: TranscriptFormat,
    subtitlePreview: SubtitlePreviewState?,
    downloads: List<DownloadTask>,
    onUrlChange: (String) -> Unit,
    onPaste: () -> Unit,
    onClear: () -> Unit,
    onAnalyze: () -> Unit,
    onSelectDownloadType: (DownloadType) -> Unit,
    onSelectVideoContainer: (VideoContainer) -> Unit,
    onSelectAudioContainer: (AudioContainer) -> Unit,
    onSelectFormat: (String) -> Unit,
    onToggleSubWithVideo: (Boolean) -> Unit,
    onToggleSubLang: (String) -> Unit,
    onSelectSubFormat: (SubtitleFormat) -> Unit,
    onSelectTranscriptFormat: (TranscriptFormat) -> Unit,
    onDownloadSelected: () -> Unit,
    onDownloadSubtitles: (MediaInfo) -> Unit,
    onPreviewTrack: (com.codesun.sungrab.domain.model.SubtitleTrack, Boolean) -> Unit,
    onSavePreview: (MediaInfo) -> Unit,
    onCopyText: (String, String) -> Unit,
    onDismissPreview: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onPauseTask: (String) -> Unit,
    onResumeTask: (String) -> Unit,
    onRetryTask: (String) -> Unit,
    onCancelTask: (String) -> Unit,
    onRemoveTask: (String) -> Unit,
    onClearFinished: () -> Unit,
    onOpenFile: (String?, String?, String) -> Unit,
    onShareFile: (String?, String?, String, String) -> Unit,
    onNavigateSettings: () -> Unit,
    bottomContentPadding: androidx.compose.ui.unit.Dp = 104.dp
) {
    val extra = LocalSunGrabColors.current
    var expandedThumbUrl by remember { mutableStateOf<String?>(null) }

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
                top = 12.dp,
                bottom = bottomContentPadding
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SunGrabLogoBadge(size = 40.dp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "SunGrab",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "CODESUN · ON-DEVICE",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StatusPill(
                            label = "yt-dlp ${engineInfo.installedVersion}",
                            color = if (engineInfo.updateAvailable) extra.warning else extra.success,
                            containerColor = if (engineInfo.updateAvailable) {
                                extra.warning.copy(alpha = 0.14f)
                            } else {
                                extra.successContainer
                            }
                        )
                        IconButton(
                            onClick = onNavigateSettings,
                            modifier = Modifier.testTag("home_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = "Open Settings",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Editorial headline
            item {
                Column(modifier = Modifier.padding(top = 4.dp)) {
                    Text(
                        text = "Download media.\nYour way.",
                        style = MaterialTheme.typography.displayLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Paste a video, audio, or direct media link to inspect formats, captions, and transcripts directly on your device.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // URL Input Card
            item {
                EditorialCard(elevated = true) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            EditorialSectionLabel(text = "Media URL")
                            if (detectedSource != null) {
                                StatusPill(
                                    label = detectedSource.displayName,
                                    color = MaterialTheme.colorScheme.primary,
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    dot = false
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        OutlinedTextField(
                            value = urlInput,
                            onValueChange = onUrlChange,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("url_input_field"),
                            placeholder = {
                                Text(
                                    text = "https://youtube.com/watch?v=... or .mp4/.mp3 URL",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.Link,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            },
                            trailingIcon = {
                                if (urlInput.isNotEmpty()) {
                                    IconButton(
                                        onClick = onClear,
                                        modifier = Modifier.testTag("clear_url_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Close,
                                            contentDescription = stringResource(R.string.content_desc_clear_url)
                                        )
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                unfocusedBorderColor = extra.border,
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = onPaste,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("paste_url_button"),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, extra.border)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ContentPaste,
                                    contentDescription = stringResource(R.string.content_desc_paste_url),
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Paste")
                            }

                            Button(
                                onClick = onAnalyze,
                                enabled = urlInput.isNotBlank() && analysisState !is AnalysisState.Loading,
                                modifier = Modifier
                                    .weight(1.4f)
                                    .height(48.dp)
                                    .testTag("analyze_url_button"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(
                                    text = if (analysisState is AnalysisState.Loading) "Analyzing…" else "Analyze",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                }
            }

            // Analysis result state
            when (analysisState) {
                is AnalysisState.Idle -> Unit
                is AnalysisState.Loading -> {
                    item {
                        EditorialCard {
                            BouncingDotsLoadingBlock(
                                title = "Inspecting media source",
                                subtitle = "Extracting title, available qualities, subtitles, and transcripts locally…",
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
                is AnalysisState.Error -> {
                    item {
                        ExpandableErrorCard(
                            title = analysisState.title,
                            message = analysisState.message,
                            technicalDetails = analysisState.techDetails,
                            retryLabel = "Try Again",
                            onRetry = onAnalyze
                        )
                    }
                }
                is AnalysisState.Success -> {
                    val media = analysisState.media
                    item {
                        MediaDetailsCard(
                            media = media,
                            selectedDownloadType = selectedDownloadType,
                            selectedVideoContainer = selectedVideoContainer,
                            selectedAudioContainer = selectedAudioContainer,
                            selectedFormatId = selectedFormatId,
                            downloadSubtitlesWithVideo = downloadSubtitlesWithVideo,
                            selectedSubtitleCodes = selectedSubtitleCodes,
                            selectedSubtitleFormat = selectedSubtitleFormat,
                            selectedTranscriptFormat = selectedTranscriptFormat,
                            onExpandThumbnail = { expandedThumbUrl = media.thumbnailUrl },
                            onOpenSource = { onOpenUrl(media.sourceUrl) },
                            onSelectDownloadType = onSelectDownloadType,
                            onSelectVideoContainer = onSelectVideoContainer,
                            onSelectAudioContainer = onSelectAudioContainer,
                            onSelectFormat = onSelectFormat,
                            onToggleSubWithVideo = onToggleSubWithVideo,
                            onToggleSubLang = onToggleSubLang,
                            onSelectSubFormat = onSelectSubFormat,
                            onSelectTranscriptFormat = onSelectTranscriptFormat,
                            onDownloadSelected = onDownloadSelected,
                            onDownloadSubtitles = { onDownloadSubtitles(media) },
                            onPreviewTrack = onPreviewTrack
                        )
                    }
                }
            }

            // Download Manager Queue section
            item {
                EditorialDivider(modifier = Modifier.padding(top = 4.dp))
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    EditorialSectionLabel(text = "Download Queue (${downloads.size})")
                    if (downloads.any { it.state == DownloadState.COMPLETED || it.state == DownloadState.CANCELLED }) {
                        TextButton(onClick = onClearFinished) {
                            Text("Clear finished", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }

            if (downloads.isEmpty()) {
                item {
                    EditorialEmptyState(
                        icon = Icons.Outlined.Download,
                        title = "Queue is clear",
                        subtitle = "Analyzed media and playlist selections appear here with live progress, pause/resume, and retry controls."
                    )
                }
            } else {
                items(downloads, key = { it.id }) { task ->
                    DownloadTaskCard(
                        task = task,
                        onPause = { onPauseTask(task.id) },
                        onResume = { onResumeTask(task.id) },
                        onRetry = { onRetryTask(task.id) },
                        onCancel = { onCancelTask(task.id) },
                        onRemove = { onRemoveTask(task.id) },
                        onOpenFile = { onOpenFile(task.outputPath, task.outputUri, task.formatExt) },
                        onShareFile = { onShareFile(task.outputPath, task.outputUri, task.formatExt, task.title) }
                    )
                }
            }
        }
    }

    // Expanded thumbnail dialog
    if (expandedThumbUrl != null) {
        Dialog(onDismissRequest = { expandedThumbUrl = null }) {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.background,
                border = BorderStroke(1.dp, extra.border)
            ) {
                Column {
                    AsyncImage(
                        model = expandedThumbUrl,
                        contentDescription = "Expanded thumbnail",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                    )
                    TextButton(
                        onClick = { expandedThumbUrl = null },
                        modifier = Modifier.align(Alignment.End).padding(8.dp)
                    ) {
                        Text("Close")
                    }
                }
            }
        }
    }

    // Subtitle / Transcript preview dialog
    val successMedia = (analysisState as? AnalysisState.Success)?.media
    if (subtitlePreview != null && successMedia != null) {
        SubtitlePreviewDialog(
            preview = subtitlePreview,
            onCopy = { onCopyText(if (subtitlePreview.isTranscript) "transcript" else "subtitles", subtitlePreview.formattedText) },
            onSave = { onSavePreview(successMedia) },
            onDismiss = onDismissPreview
        )
    }
}

@Composable
private fun MediaDetailsCard(
    media: MediaInfo,
    selectedDownloadType: DownloadType,
    selectedVideoContainer: VideoContainer,
    selectedAudioContainer: AudioContainer,
    selectedFormatId: String?,
    downloadSubtitlesWithVideo: Boolean,
    selectedSubtitleCodes: Set<String>,
    selectedSubtitleFormat: SubtitleFormat,
    selectedTranscriptFormat: TranscriptFormat,
    onExpandThumbnail: () -> Unit,
    onOpenSource: () -> Unit,
    onSelectDownloadType: (DownloadType) -> Unit,
    onSelectVideoContainer: (VideoContainer) -> Unit,
    onSelectAudioContainer: (AudioContainer) -> Unit,
    onSelectFormat: (String) -> Unit,
    onToggleSubWithVideo: (Boolean) -> Unit,
    onToggleSubLang: (String) -> Unit,
    onSelectSubFormat: (SubtitleFormat) -> Unit,
    onSelectTranscriptFormat: (TranscriptFormat) -> Unit,
    onDownloadSelected: () -> Unit,
    onDownloadSubtitles: () -> Unit,
    onPreviewTrack: (com.codesun.sungrab.domain.model.SubtitleTrack, Boolean) -> Unit
) {
    val extra = LocalSunGrabColors.current
    var showDescription by remember { mutableStateOf(false) }

    val filteredFormats = remember(media.formats, selectedDownloadType) {
        when (selectedDownloadType) {
            DownloadType.VIDEO_AUDIO -> media.formats.filter { it.hasVideo }
            DownloadType.VIDEO_ONLY -> media.formats.filter { it.hasVideo }
            DownloadType.AUDIO_ONLY -> media.formats.filter { it.hasAudio }
        }.ifEmpty { media.formats }
    }
    val chosenFormat = filteredFormats.find { it.formatId == selectedFormatId } ?: filteredFormats.firstOrNull()

    EditorialCard(elevated = true) {
        Column {
            // Thumbnail banner
            if (!media.thumbnailUrl.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clickable { onExpandThumbnail() }
                ) {
                    AsyncImage(
                        model = media.thumbnailUrl,
                        contentDescription = stringResource(R.string.content_desc_expand_thumbnail),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    if (media.durationSeconds != null && media.durationSeconds > 0L) {
                        Surface(
                            color = MaterialTheme.colorScheme.background.copy(alpha = 0.85f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(10.dp)
                        ) {
                            Text(
                                text = FormatUtils.formatDuration(media.durationSeconds),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusPill(
                        label = media.sourceName.uppercase(),
                        color = MaterialTheme.colorScheme.primary,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        dot = false
                    )
                    IconButton(
                        onClick = onOpenSource,
                        modifier = Modifier.testTag("open_source_url_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = stringResource(R.string.content_desc_open_source),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = media.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = buildList {
                        add(media.uploader)
                        media.viewCount?.let { add(FormatUtils.formatViews(it)) }
                        FormatUtils.formatShortDate(media.uploadDate)?.let { add(it) }
                    }.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (media.description.isNotBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = media.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = if (showDescription) 16 else 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable { showDescription = !showDescription }
                    )
                }

                // Engine honesty note if any
                if (!media.engineNote.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, extra.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp).padding(top = 1.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = media.engineNote,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                EditorialDivider(modifier = Modifier.padding(vertical = 16.dp))

                // Download Type selector
                EditorialSectionLabel(text = "Download Mode")
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DownloadType.entries.forEach { type ->
                        val selected = type == selectedDownloadType
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectDownloadType(type) },
                            label = {
                                Text(
                                    text = type.label,
                                    maxLines = 1,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                )
                            },
                            modifier = Modifier.weight(1f).testTag("type_chip_${type.name}"),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.primary
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Container chips
                EditorialSectionLabel(
                    text = if (selectedDownloadType == DownloadType.AUDIO_ONLY) "Audio Format" else "Container"
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (selectedDownloadType == DownloadType.AUDIO_ONLY) {
                        AudioContainer.entries.forEach { c ->
                            FilterChip(
                                selected = c == selectedAudioContainer,
                                onClick = { onSelectAudioContainer(c) },
                                label = { Text(c.label) }
                            )
                        }
                    } else {
                        VideoContainer.entries.forEach { c ->
                            FilterChip(
                                selected = c == selectedVideoContainer,
                                onClick = { onSelectVideoContainer(c) },
                                label = { Text(c.label) }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Available Formats list
                EditorialSectionLabel(text = "Available Qualities (${filteredFormats.size})")
                Spacer(modifier = Modifier.height(8.dp))
                if (filteredFormats.isEmpty()) {
                    Text(
                        text = "No downloadable streams were exposed for this link.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        filteredFormats.take(10).forEach { fmt ->
                            FormatRow(
                                format = fmt,
                                isSelected = fmt.formatId == chosenFormat?.formatId,
                                onClick = { onSelectFormat(fmt.formatId) }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                val directReady = chosenFormat?.url != null
                Button(
                    onClick = onDownloadSelected,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("start_download_button"),
                    shape = RoundedCornerShape(14.dp),
                    enabled = chosenFormat != null
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    val sizeHint = chosenFormat?.filesizeBytes?.let { " · ${FormatUtils.formatBytes(it)}" }.orEmpty()
                    Text(
                        text = if (directReady) "Download ${chosenFormat?.quality}$sizeHint" else "Check Stream Availability",
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                // Subtitles & Transcripts section (when available)
                if (media.subtitles.isNotEmpty()) {
                    EditorialDivider(modifier = Modifier.padding(vertical = 18.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.ClosedCaption,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        EditorialSectionLabel(text = "Subtitles (${media.subtitles.size})")
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SubtitleFormat.entries.forEach { sf ->
                            FilterChip(
                                selected = sf == selectedSubtitleFormat,
                                onClick = { onSelectSubFormat(sf) },
                                label = { Text(sf.label) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    media.subtitles.take(8).forEach { track ->
                        val checked = track.languageCode in selectedSubtitleCodes
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onToggleSubLang(track.languageCode) }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(checked = checked, onCheckedChange = { onToggleSubLang(track.languageCode) })
                            Column(modifier = Modifier.weight(1f)) {
                                Text(track.languageName, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    text = if (track.isAutoGenerated) "Automatic caption · ${track.languageCode}" else "Manual upload · ${track.languageCode}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { onPreviewTrack(track, false) }) {
                                Icon(
                                    imageVector = Icons.Outlined.Visibility,
                                    contentDescription = "Preview subtitle",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onToggleSubWithVideo(!downloadSubtitlesWithVideo) },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = downloadSubtitlesWithVideo,
                            onCheckedChange = onToggleSubWithVideo
                        )
                        Text("Download subtitles with video", style = MaterialTheme.typography.bodySmall)
                    }
                    OutlinedButton(
                        onClick = onDownloadSubtitles,
                        enabled = selectedSubtitleCodes.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth().height(46.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, extra.border)
                    ) {
                        Icon(Icons.Outlined.Subtitles, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save Selected Subtitles (${selectedSubtitleFormat.label})")
                    }

                    // Transcript section (kept distinctly labeled)
                    EditorialDivider(modifier = Modifier.padding(vertical = 16.dp))
                    EditorialSectionLabel(text = "Source Transcripts")
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TranscriptFormat.entries.forEach { tf ->
                            FilterChip(
                                selected = tf == selectedTranscriptFormat,
                                onClick = { onSelectTranscriptFormat(tf) },
                                label = { Text(tf.label) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    val firstTrack = media.subtitles.first()
                    OutlinedButton(
                        onClick = { onPreviewTrack(firstTrack, true) },
                        modifier = Modifier.fillMaxWidth().height(46.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, extra.border)
                    ) {
                        Icon(Icons.Outlined.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Preview & Export Transcript (${firstTrack.languageName})")
                    }
                }
            }
        }
    }
}

@Composable
private fun FormatRow(
    format: MediaFormat,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val extra = LocalSunGrabColors.current
    val bgColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
        animationSpec = tween(200),
        label = "format_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.primary else extra.border,
        animationSpec = tween(200),
        label = "format_border_color"
    )
    val borderWidth by animateDpAsState(
        targetValue = if (isSelected) 1.5.dp else 1.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "format_border_width"
    )
    val iconScale by animateFloatAsState(
        targetValue = if (isSelected) 1.12f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "format_icon_scale"
    )
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = bgColor,
        border = BorderStroke(
            width = borderWidth,
            color = borderColor
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(
                    imageVector = if (format.hasVideo) Icons.Outlined.Videocam else Icons.Outlined.AudioFile,
                    contentDescription = null,
                    tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp).scale(iconScale)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = format.label,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    val note = buildList {
                        when {
                            !format.url.isNullOrBlank() && !format.secondaryAudioUrl.isNullOrBlank() ->
                                add("Direct · Auto-merge audio")
                            !format.url.isNullOrBlank() ->
                                add("Direct · Ready")
                            format.isCiphered ->
                                add("Signature-protected")
                            else ->
                                add("Stream URL unavailable")
                        }
                        format.codecNote?.take(24)?.let { add(it) }
                    }.joinToString(" · ")
                    if (note.isNotBlank()) {
                        val noteColor = if (!format.url.isNullOrBlank()) extra.success else MaterialTheme.colorScheme.onSurfaceVariant
                        Text(
                            text = note,
                            style = MaterialTheme.typography.labelSmall,
                            color = noteColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            Text(
                text = format.filesizeBytes?.let { FormatUtils.formatBytes(it) } ?: "—",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun DownloadTaskCard(
    task: DownloadTask,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRetry: () -> Unit,
    onCancel: () -> Unit,
    onRemove: () -> Unit,
    onOpenFile: () -> Unit,
    onShareFile: () -> Unit
) {
    val extra = LocalSunGrabColors.current
    val stateColor = when (task.state) {
        DownloadState.COMPLETED -> extra.success
        DownloadState.FAILED, DownloadState.CANCELLED -> MaterialTheme.colorScheme.error
        DownloadState.PAUSED -> extra.warning
        else -> MaterialTheme.colorScheme.primary
    }

    EditorialCard(elevated = task.state == DownloadState.DOWNLOADING) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    if (!task.thumbnailUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = task.thumbnailUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = if (task.downloadType == DownloadType.AUDIO_ONLY) Icons.Outlined.AudioFile else Icons.Outlined.Videocam,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = task.title,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${task.formatExt.uppercase()} · ${task.quality} · ${task.state.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = stateColor
                    )
                }
                if (task.state == DownloadState.COMPLETED) {
                    Icon(
                        imageVector = Icons.Outlined.CheckCircle,
                        contentDescription = "Completed",
                        tint = extra.success,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            if (task.state == DownloadState.DOWNLOADING || task.state == DownloadState.PREPARING || task.state == DownloadState.CONVERTING || task.state == DownloadState.PAUSED) {
                Spacer(modifier = Modifier.height(10.dp))
                if (task.totalBytes > 0L) {
                    LinearProgressIndicator(
                        progress = { task.progress.coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(50)),
                        color = stateColor,
                        trackColor = extra.border
                    )
                } else {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(50)),
                        color = stateColor,
                        trackColor = extra.border
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${FormatUtils.formatBytes(task.downloadedBytes)} / ${if (task.totalBytes > 0) FormatUtils.formatBytes(task.totalBytes) else "Unknown"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${FormatUtils.formatSpeed(task.speedBytesPerSec)} · ${FormatUtils.formatEta(task.etaSeconds)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            AnimatedVisibility(visible = !task.errorMessage.isNullOrBlank()) {
                Text(
                    text = task.errorMessage.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                when (task.state) {
                    DownloadState.DOWNLOADING, DownloadState.PREPARING, DownloadState.QUEUED -> {
                        IconButton(onClick = onPause) {
                            Icon(Icons.Outlined.Pause, contentDescription = stringResource(R.string.content_desc_pause_download), modifier = Modifier.size(20.dp))
                        }
                        IconButton(onClick = onCancel) {
                            Icon(Icons.Outlined.Cancel, contentDescription = stringResource(R.string.content_desc_cancel_download), modifier = Modifier.size(20.dp))
                        }
                    }
                    DownloadState.PAUSED -> {
                        IconButton(onClick = onResume) {
                            Icon(Icons.Outlined.PlayArrow, contentDescription = stringResource(R.string.content_desc_resume_download), modifier = Modifier.size(20.dp))
                        }
                        IconButton(onClick = onCancel) {
                            Icon(Icons.Outlined.Cancel, contentDescription = stringResource(R.string.content_desc_cancel_download), modifier = Modifier.size(20.dp))
                        }
                    }
                    DownloadState.FAILED, DownloadState.CANCELLED -> {
                        IconButton(onClick = onRetry) {
                            Icon(Icons.Outlined.Refresh, contentDescription = stringResource(R.string.content_desc_retry_download), modifier = Modifier.size(20.dp))
                        }
                        IconButton(onClick = onRemove) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove task", modifier = Modifier.size(20.dp))
                        }
                    }
                    DownloadState.COMPLETED -> {
                        IconButton(onClick = onOpenFile) {
                            Icon(Icons.Outlined.FolderOpen, contentDescription = stringResource(R.string.content_desc_open_file), modifier = Modifier.size(20.dp))
                        }
                        IconButton(onClick = onShareFile) {
                            Icon(Icons.Outlined.Share, contentDescription = stringResource(R.string.content_desc_share_file), modifier = Modifier.size(20.dp))
                        }
                        IconButton(onClick = onRemove) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove from queue", modifier = Modifier.size(20.dp))
                        }
                    }
                    else -> Unit
                }
            }
        }
    }
}

@Composable
private fun SubtitlePreviewDialog(
    preview: SubtitlePreviewState,
    onCopy: () -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit
) {
    val extra = LocalSunGrabColors.current
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.background,
            border = BorderStroke(1.dp, extra.border)
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text(
                    text = "${if (preview.isTranscript) "Transcript" else "Subtitles"} · ${preview.track.languageName}",
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = if (preview.track.isAutoGenerated) "Source-provided auto-captions" else "Source-provided manual captions",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(14.dp))
                when {
                    preview.isLoading -> {
                        BouncingDotsLoadingBlock(
                            title = "Loading captions…",
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    preview.error != null -> {
                        Text(
                            text = preview.error,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    else -> {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(260.dp),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, extra.border)
                        ) {
                            Text(
                                text = preview.formattedText,
                                fontFamily = JetBrainsMono,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier
                                    .verticalScroll(rememberScrollState())
                                    .padding(12.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TextButton(onClick = onDismiss) { Text("Close") }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = onCopy,
                            enabled = preview.formattedText.isNotBlank()
                        ) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Copy")
                        }
                        Button(
                            onClick = onSave,
                            enabled = preview.formattedText.isNotBlank()
                        ) {
                            Text("Save")
                        }
                    }
                }
            }
        }
    }
}
