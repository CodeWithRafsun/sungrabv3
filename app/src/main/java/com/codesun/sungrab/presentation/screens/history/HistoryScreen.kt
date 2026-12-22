package com.codesun.sungrab.presentation.screens.history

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.codesun.sungrab.domain.model.HistoryItem
import com.codesun.sungrab.presentation.components.EditorialCard
import com.codesun.sungrab.presentation.components.EditorialEmptyState
import com.codesun.sungrab.presentation.components.EditorialSectionLabel
import com.codesun.sungrab.presentation.theme.LocalSunGrabColors
import com.codesun.sungrab.utils.FormatUtils
import com.example.R

@Composable
fun HistoryScreen(
    history: List<HistoryItem>,
    onOpenFile: (HistoryItem) -> Unit,
    onShareFile: (HistoryItem) -> Unit,
    onDeleteItem: (HistoryItem, Boolean) -> Unit,
    onClearAll: () -> Unit,
    bottomContentPadding: Dp = 104.dp
) {
    val extra = LocalSunGrabColors.current
    var searchQuery by remember { mutableStateOf("") }
    var filterType by remember { mutableStateOf("All") }
    var newestFirst by remember { mutableStateOf(true) }
    var itemToDelete by remember { mutableStateOf<HistoryItem?>(null) }
    var alsoDeleteFile by remember { mutableStateOf(false) }
    var showClearAllDialog by remember { mutableStateOf(false) }

    val filtered = remember(history, searchQuery, filterType, newestFirst) {
        history.filter { item ->
            val matchesQuery = searchQuery.isBlank() ||
                item.title.contains(searchQuery, ignoreCase = true) ||
                item.uploader.contains(searchQuery, ignoreCase = true) ||
                item.formatExt.contains(searchQuery, ignoreCase = true)
            val matchesType = when (filterType) {
                "Video" -> item.downloadType.contains("Video", ignoreCase = true)
                "Audio" -> item.downloadType.contains("Audio", ignoreCase = true)
                "Captions" -> item.downloadType.contains("Sub", ignoreCase = true) ||
                    item.downloadType.contains("Transcript", ignoreCase = true)
                else -> true
            }
            matchesQuery && matchesType
        }.let { list ->
            if (newestFirst) list.sortedByDescending { it.timestamp }
            else list.sortedBy { it.timestamp }
        }
    }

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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column {
                        EditorialSectionLabel(text = "Local Archive")
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "History",
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    if (history.isNotEmpty()) {
                        TextButton(
                            onClick = { showClearAllDialog = true },
                            modifier = Modifier.testTag("clear_history_button")
                        ) {
                            Text("Clear all", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("history_search_input"),
                    placeholder = { Text("Search downloads by title, creator, or format") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Outlined.Close, contentDescription = "Clear search")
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
            }

            item {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("All", "Video", "Audio", "Captions").forEach { label ->
                        FilterChip(
                            selected = filterType == label,
                            onClick = { filterType = label },
                            label = { Text(label) }
                        )
                    }
                    FilterChip(
                        selected = !newestFirst,
                        onClick = { newestFirst = !newestFirst },
                        label = { Text(if (newestFirst) "Newest" else "Oldest") }
                    )
                }
            }

            if (filtered.isEmpty()) {
                item {
                    EditorialEmptyState(
                        icon = Icons.Outlined.History,
                        title = if (history.isEmpty()) "No downloads yet" else "No matching records",
                        subtitle = if (history.isEmpty()) {
                            "Completed videos, audio tracks, subtitles, and transcripts are stored locally in Room."
                        } else {
                            "Try clearing your search or switching category filters."
                        }
                    )
                }
            } else {
                items(filtered, key = { it.id }) { item ->
                    EditorialCard {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.background),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (!item.thumbnailUrl.isNullOrBlank()) {
                                        AsyncImage(
                                            model = item.thumbnailUrl,
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        val icon = when {
                                            item.downloadType.contains("Audio", true) -> Icons.Outlined.AudioFile
                                            item.downloadType.contains("Sub", true) || item.downloadType.contains("Transcript", true) -> Icons.Outlined.Subtitles
                                            else -> Icons.Outlined.Videocam
                                        }
                                        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "${item.formatExt.uppercase()} · ${item.quality} · ${FormatUtils.formatBytes(item.fileSizeBytes)} · ${FormatUtils.formatDate(item.timestamp)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                IconButton(onClick = { onOpenFile(item) }) {
                                    Icon(Icons.Outlined.FolderOpen, contentDescription = stringResource(R.string.content_desc_open_file), modifier = Modifier.size(20.dp))
                                }
                                IconButton(onClick = { onShareFile(item) }) {
                                    Icon(Icons.Outlined.Share, contentDescription = stringResource(R.string.content_desc_share_file), modifier = Modifier.size(20.dp))
                                }
                                IconButton(onClick = {
                                    alsoDeleteFile = false
                                    itemToDelete = item
                                }) {
                                    Icon(
                                        Icons.Outlined.DeleteOutline,
                                        contentDescription = stringResource(R.string.content_desc_delete_entry),
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (itemToDelete != null) {
        val target = itemToDelete!!
        AlertDialog(
            onDismissRequest = { itemToDelete = null },
            title = { Text("Remove history entry?") },
            text = {
                Column {
                    Text(
                        text = "Deleting this record will not delete your saved file unless you explicitly choose to.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { alsoDeleteFile = !alsoDeleteFile },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = alsoDeleteFile, onCheckedChange = { alsoDeleteFile = it })
                        Text("Also delete file from device", style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteItem(target, alsoDeleteFile)
                        itemToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Remove")
                }
            },
            dismissButton = {
                TextButton(onClick = { itemToDelete = null }) { Text("Cancel") }
            }
        )
    }

    if (showClearAllDialog) {
        AlertDialog(
            onDismissRequest = { showClearAllDialog = false },
            title = { Text("Clear all history?") },
            text = {
                Text("This clears SunGrab's local log only. Your actual media files remain untouched on disk.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onClearAll()
                        showClearAllDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Clear")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearAllDialog = false }) { Text("Cancel") }
            }
        )
    }
}
