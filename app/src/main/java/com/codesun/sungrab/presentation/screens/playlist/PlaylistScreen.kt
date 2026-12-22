package com.codesun.sungrab.presentation.screens.playlist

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.PlaylistPlay
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.codesun.sungrab.domain.model.DownloadType
import com.codesun.sungrab.domain.model.PlaylistEntry
import com.codesun.sungrab.presentation.PlaylistState
import com.codesun.sungrab.presentation.components.BouncingDotsLoadingBlock
import com.codesun.sungrab.presentation.components.EditorialCard
import com.codesun.sungrab.presentation.components.EditorialDivider
import com.codesun.sungrab.presentation.components.EditorialEmptyState
import com.codesun.sungrab.presentation.components.EditorialSectionLabel
import com.codesun.sungrab.presentation.components.ExpandableErrorCard
import com.codesun.sungrab.presentation.components.StatusPill
import com.codesun.sungrab.presentation.theme.LocalSunGrabColors
import com.codesun.sungrab.utils.FormatUtils

@Composable
fun PlaylistScreen(
    input: String,
    state: PlaylistState,
    selectedDownloadType: DownloadType,
    selectedQuality: String,
    onInputChange: (String) -> Unit,
    onPaste: () -> Unit,
    onAnalyze: () -> Unit,
    onSelectDownloadType: (DownloadType) -> Unit,
    onSelectQuality: (String) -> Unit,
    onToggleEntry: (String) -> Unit,
    onSelectAll: (Boolean) -> Unit,
    onSelectFirstN: (Int) -> Unit,
    onSelectLastN: (Int) -> Unit,
    onSelectRange: (Int, Int) -> Unit,
    onDownloadSelected: () -> Unit,
    onDownloadAll: () -> Unit,
    bottomContentPadding: Dp = 104.dp
) {
    val extra = LocalSunGrabColors.current
    var showRangeDialog by remember { mutableStateOf(false) }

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
                    EditorialSectionLabel(text = "Batch Workspace")
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Playlists & Bulk URLs",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Paste a public playlist link or multiple media URLs (one per line) to pick exactly which entries to download.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item {
                EditorialCard(elevated = true) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        OutlinedTextField(
                            value = input,
                            onValueChange = onInputChange,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(112.dp)
                                .testTag("playlist_input_field"),
                            placeholder = {
                                Text("https://youtube.com/playlist?list=...\nor paste multiple URLs, one per line")
                            },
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
                                    .height(48.dp),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, extra.border)
                            ) {
                                Icon(Icons.Outlined.ContentPaste, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Paste")
                            }
                            Button(
                                onClick = onAnalyze,
                                enabled = input.isNotBlank() && state !is PlaylistState.Loading,
                                modifier = Modifier
                                    .weight(1.4f)
                                    .height(48.dp)
                                    .testTag("analyze_playlist_button"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(if (state is PlaylistState.Loading) "Loading…" else "Load Playlist")
                            }
                        }
                    }
                }
            }

            when (state) {
                is PlaylistState.Idle -> {
                    item {
                        EditorialEmptyState(
                            icon = Icons.Outlined.PlaylistPlay,
                            title = "Selective downloads, your pace",
                            subtitle = "Pick all items, first N, last N, custom ranges like 10–30, or toggle individual videos before queueing."
                        )
                    }
                }
                is PlaylistState.Loading -> {
                    item {
                        EditorialCard {
                            BouncingDotsLoadingBlock(
                                title = "Parsing playlist entries",
                                subtitle = "Checking availability, titles, and durations locally…",
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
                is PlaylistState.Error -> {
                    item {
                        ExpandableErrorCard(
                            title = state.title,
                            message = state.message,
                            technicalDetails = state.techDetails,
                            retryLabel = "Retry",
                            onRetry = onAnalyze
                        )
                    }
                }
                is PlaylistState.Success -> {
                    val playlist = state.playlist
                    val selectedCount = playlist.entries.count { it.isSelected }
                    val estimatedBytes = playlist.entries.filter { it.isSelected }.mapNotNull { it.estimatedSizeBytes }.sum()

                    item {
                        EditorialCard(elevated = true) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = playlist.title,
                                    style = MaterialTheme.typography.titleLarge
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "${playlist.owner} · ${playlist.availableCount} available · ${playlist.unavailableCount} unavailable",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    StatusPill(
                                        label = "Selected: $selectedCount / ${playlist.totalCount}",
                                        color = MaterialTheme.colorScheme.primary,
                                        containerColor = MaterialTheme.colorScheme.primaryContainer
                                    )
                                    if (estimatedBytes > 0L) {
                                        Text(
                                            text = "~${FormatUtils.formatBytes(estimatedBytes)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                EditorialDivider(modifier = Modifier.padding(vertical = 12.dp))

                                // Quick selection toolbar
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(onClick = { onSelectAll(true) }) { Text("All") }
                                    OutlinedButton(onClick = { onSelectAll(false) }) { Text("None") }
                                    OutlinedButton(onClick = { onSelectFirstN(10) }) { Text("First 10") }
                                    OutlinedButton(onClick = { onSelectFirstN(20) }) { Text("First 20") }
                                    OutlinedButton(onClick = { onSelectLastN(10) }) { Text("Last 10") }
                                    OutlinedButton(onClick = { showRangeDialog = true }) { Text("Range…") }
                                }

                                Spacer(modifier = Modifier.height(12.dp))

                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    DownloadType.entries.forEach { t ->
                                        FilterChip(
                                            selected = t == selectedDownloadType,
                                            onClick = { onSelectDownloadType(t) },
                                            label = { Text(t.label) }
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(6.dp))

                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    listOf("Best", "1080p", "720p", "480p").forEach { q ->
                                        FilterChip(
                                            selected = q == selectedQuality,
                                            onClick = { onSelectQuality(q) },
                                            label = { Text(q) }
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(12.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Button(
                                        onClick = onDownloadSelected,
                                        enabled = selectedCount > 0,
                                        modifier = Modifier
                                            .weight(1.3f)
                                            .height(48.dp)
                                            .testTag("download_selected_button"),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Selected ($selectedCount)")
                                    }
                                    OutlinedButton(
                                        onClick = onDownloadAll,
                                        enabled = playlist.availableCount > 0,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp),
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, extra.border)
                                    ) {
                                        Text("All (${playlist.availableCount})")
                                    }
                                }
                            }
                        }
                    }

                    items(playlist.entries, key = { "${it.index}_${it.id}" }) { entry ->
                        PlaylistEntryRow(
                            entry = entry,
                            onToggle = { onToggleEntry(entry.id) }
                        )
                    }
                }
            }
        }
    }

    if (showRangeDialog) {
        val total = (state as? PlaylistState.Success)?.playlist?.totalCount ?: 1
        RangeSelectionDialog(
            maxCount = total,
            onConfirm = { from, to ->
                onSelectRange(from, to)
                showRangeDialog = false
            },
            onDismiss = { showRangeDialog = false }
        )
    }
}

@Composable
private fun PlaylistEntryRow(
    entry: PlaylistEntry,
    onToggle: () -> Unit
) {
    val extra = LocalSunGrabColors.current
    EditorialCard(elevated = entry.isSelected && entry.isAvailable) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = entry.isAvailable, onClick = onToggle)
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = entry.isSelected,
                onCheckedChange = { if (entry.isAvailable) onToggle() },
                enabled = entry.isAvailable
            )
            Box(
                modifier = Modifier
                    .size(width = 64.dp, height = 42.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                if (!entry.thumbnailUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = entry.thumbnailUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.Videocam,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${entry.index}. ${entry.title}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                    color = if (entry.isAvailable) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (entry.isAvailable) {
                        "${entry.uploader} · ${FormatUtils.formatDuration(entry.durationSeconds)}"
                    } else {
                        entry.unavailableReason ?: "Unavailable"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (entry.isAvailable) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun RangeSelectionDialog(
    maxCount: Int,
    onConfirm: (Int, Int) -> Unit,
    onDismiss: () -> Unit
) {
    var startText by remember { mutableStateOf("1") }
    var endText by remember { mutableStateOf(minOf(10, maxCount).toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Select custom range") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Choose starting and ending video index (1 to $maxCount).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = startText,
                        onValueChange = { startText = it.filter(Char::isDigit) },
                        label = { Text("From") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = endText,
                        onValueChange = { endText = it.filter(Char::isDigit) },
                        label = { Text("To") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val start = (startText.toIntOrNull() ?: 1).coerceIn(1, maxCount)
                val end = (endText.toIntOrNull() ?: maxCount).coerceIn(1, maxCount)
                onConfirm(start, end)
            }) {
                Text("Apply")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
