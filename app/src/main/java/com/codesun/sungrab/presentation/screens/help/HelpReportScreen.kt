package com.codesun.sungrab.presentation.screens.help

import android.content.Intent
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Send
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.codesun.sungrab.presentation.components.EditorialCard
import com.codesun.sungrab.presentation.components.EditorialDivider
import com.codesun.sungrab.presentation.components.EditorialSectionLabel
import com.codesun.sungrab.presentation.components.SunGrabLogoBadge
import com.codesun.sungrab.presentation.theme.LocalSunGrabColors

private data class FaqItem(val question: String, val answer: String)

private val HELP_FAQS = listOf(
    FaqItem(
        "How to download a video or audio file",
        "Paste any public video, audio, or direct media URL on the Home screen and tap Analyze. Choose Video + Audio, Video Only, or Audio Only, pick an available format, and tap Download."
    ),
    FaqItem(
        "How to download playlists selectively",
        "Open the Playlist tab, paste a public playlist link or multiple URLs (one per line), and load entries. Use All, None, First 10, Last 10, Range…, or individual checkboxes before queueing."
    ),
    FaqItem(
        "How subtitles and transcripts differ",
        "Subtitles preserve timing blocks (SRT, VTT, ASS) for players. Transcripts provide readable text (TXT) or timestamped exports directly from source-provided captions."
    ),
    FaqItem(
        "Why do some videos say signature-protected?",
        "Some platforms protect adaptive streams with rotating player signatures or DRM. SunGrab never bypasses DRM or paywalls; it honestly exposes direct streams and available metadata/captions."
    ),
    FaqItem(
        "How to change the download location",
        "Go to Settings → Storage Management → Change to pick any folder via Android's Storage Access Framework without granting broad storage permissions."
    ),
    FaqItem(
        "How yt-dlp engine updates work",
        "SunGrab checks official GitHub Releases metadata and SHA2-256 manifests. It never downloads or runs unverified native binaries inside the Android sandbox."
    ),
    FaqItem(
        "Troubleshooting interrupted downloads",
        "Check Settings → Wi-Fi only mode, ensure sufficient free storage, and use Retry on failed queue items. Servers supporting HTTP Range resume seamlessly."
    )
)

private val REPORT_CATEGORIES = listOf(
    "Download Failed",
    "URL Not Supported",
    "Engine Error",
    "Playlist Problem",
    "Subtitle Problem",
    "Performance Issue",
    "UI Bug",
    "Feature Request",
    "Other"
)

@Composable
fun HelpReportScreen(
    installedEngineVersion: String,
    buildDiagnostics: (Boolean) -> String,
    onCopyDiagnostics: (String) -> Unit,
    onOpenUrl: (String) -> Unit,
    bottomContentPadding: Dp = 104.dp
) {
    val context = LocalContext.current
    val extra = LocalSunGrabColors.current

    var expandedFaqIndex by remember { mutableStateOf<Int?>(0) }
    var selectedCategory by remember { mutableStateOf(REPORT_CATEGORIES.first()) }
    var reportTitle by remember { mutableStateOf("") }
    var reportDesc by remember { mutableStateOf("") }
    var includeLogs by remember { mutableStateOf(false) }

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
                    EditorialSectionLabel(text = "Support & Organization")
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Help & Report",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }

            // Help Center FAQ
            item {
                EditorialCard {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.HelpOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            EditorialSectionLabel(text = "Help Center")
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        HELP_FAQS.forEachIndexed { idx, faq ->
                            val isOpen = expandedFaqIndex == idx
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { expandedFaqIndex = if (isOpen) null else idx }
                                    .padding(vertical = 10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = faq.question,
                                        style = MaterialTheme.typography.titleSmall,
                                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                                    )
                                    val chevronAngle by animateFloatAsState(
                                        targetValue = if (isOpen) 180f else 0f,
                                        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                                        label = "faq_chevron_$idx"
                                    )
                                    Icon(
                                        imageVector = Icons.Outlined.ExpandMore,
                                        contentDescription = null,
                                        tint = if (isOpen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp).rotate(chevronAngle)
                                    )
                                }
                                AnimatedVisibility(visible = isOpen) {
                                    Text(
                                        text = faq.answer,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(top = 6.dp)
                                    )
                                }
                            }
                            if (idx < HELP_FAQS.lastIndex) EditorialDivider()
                        }
                    }
                }
            }

            // Report a Problem
            item {
                EditorialCard(elevated = true) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.BugReport,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            EditorialSectionLabel(text = "Report a Problem")
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "App v1.0.0 · Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) · yt-dlp $installedEngineVersion",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            REPORT_CATEGORIES.forEach { cat ->
                                FilterChip(
                                    selected = selectedCategory == cat,
                                    onClick = { selectedCategory = cat },
                                    label = { Text(cat) }
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = reportTitle,
                            onValueChange = { reportTitle = it },
                            label = { Text("Issue Title") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                unfocusedBorderColor = extra.border,
                                focusedBorderColor = MaterialTheme.colorScheme.primary
                            )
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = reportDesc,
                            onValueChange = { reportDesc = it },
                            label = { Text("Description & steps to reproduce") },
                            modifier = Modifier.fillMaxWidth().height(96.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                unfocusedBorderColor = extra.border,
                                focusedBorderColor = MaterialTheme.colorScheme.primary
                            )
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { includeLogs = !includeLogs }
                                .padding(top = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(checked = includeLogs, onCheckedChange = { includeLogs = it })
                            Text("Attach local diagnostic log (never auto-uploaded)", style = MaterialTheme.typography.bodySmall)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val report = buildFullReport(selectedCategory, reportTitle, reportDesc, buildDiagnostics(includeLogs))
                                    onCopyDiagnostics(report)
                                },
                                modifier = Modifier.weight(1f).height(48.dp),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, extra.border)
                            ) {
                                Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Copy")
                            }
                            Button(
                                onClick = {
                                    val report = buildFullReport(selectedCategory, reportTitle, reportDesc, buildDiagnostics(includeLogs))
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, "SunGrab Report: $selectedCategory")
                                        putExtra(Intent.EXTRA_TEXT, report)
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, "Share diagnostic report"))
                                },
                                modifier = Modifier.weight(1.2f).height(48.dp).testTag("share_report_button"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Outlined.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Share Report")
                            }
                        }
                    }
                }
            }

            // About SunGrab
            item {
                EditorialCard {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SunGrabLogoBadge(size = 48.dp)
                            Spacer(modifier = Modifier.width(14.dp))
                            Column {
                                Text("SunGrab", style = MaterialTheme.typography.headlineMedium)
                                Text(
                                    text = "A CodeSun Product · v1.0.0",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Download media. Your way.",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Engineered around Privacy, Open Source, Performance, Accessibility, Reliability, and Quality First.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // About CodeSun (Editorial organization showcase)
            item {
                EditorialCard(elevated = true) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        EditorialSectionLabel(text = "About CodeSun")
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Excellence in Every Line.",
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "CodeSun is an independent software collective building thoughtful, privacy-respecting open-source software, developer tools, AI utilities, and educational resources.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        EditorialDivider(modifier = Modifier.padding(vertical = 16.dp))

                        OrgMetaRow(Icons.Outlined.PersonOutline, "Founder", "Mahedi Hasan Rafsun")
                        OrgMetaRow(Icons.Outlined.Code, "Founded", "2025")
                        OrgMetaRow(Icons.Outlined.LocationOn, "Location", "Gazipur, Bangladesh")

                        EditorialDivider(modifier = Modifier.padding(vertical = 16.dp))

                        Text("Philosophy", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Open Source · Innovation · Privacy · Education · Developer Tools",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onOpenUrl("https://codesunorg.vercel.app") }
                                    .testTag("codesun_website_link"),
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(1.dp, extra.border)
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Outlined.Language, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Website", style = MaterialTheme.typography.labelLarge)
                                    }
                                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(14.dp))
                                }
                            }
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onOpenUrl("https://github.com/CodeWithRafsun") }
                                    .testTag("codesun_github_link"),
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(1.dp, extra.border)
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Outlined.Code, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("GitHub", style = MaterialTheme.typography.labelLarge)
                                    }
                                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(14.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OrgMetaRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.width(8.dp))
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(value, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onBackground)
    }
}

private fun buildFullReport(
    category: String,
    title: String,
    description: String,
    diagnostics: String
): String {
    return buildString {
        appendLine("Category: $category")
        if (title.isNotBlank()) appendLine("Title: $title")
        if (description.isNotBlank()) {
            appendLine("Description:")
            appendLine(description)
        }
        appendLine()
        appendLine(diagnostics)
    }
}
