package com.codesun.sungrab.presentation.screens.onboarding

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ClosedCaption
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.HighQuality
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.PlaylistPlay
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.SettingsBrightness
import androidx.compose.material.icons.outlined.SmartDisplay
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.codesun.sungrab.domain.model.SubtitlePreference
import com.codesun.sungrab.domain.model.ThemeMode
import com.codesun.sungrab.presentation.components.AnimatedSunGrabSwitch
import com.codesun.sungrab.presentation.components.EditorialDivider
import com.codesun.sungrab.presentation.components.EditorialSectionLabel
import com.codesun.sungrab.presentation.components.SunGrabLogoBadge
import com.codesun.sungrab.presentation.theme.LocalSunGrabColors

private data class OnboardingOption<T>(
    val value: T,
    val title: String,
    val subtitle: String,
    val icon: ImageVector
)

/**
 * 6-step first-launch onboarding experience that asks practical personalization
 * questions while introducing SunGrab's on-device privacy model.
 */
@Composable
fun OnboardingScreen(
    onThemePreview: (ThemeMode) -> Unit,
    onFinish: (
        goal: String,
        quality: String,
        subtitlePref: SubtitlePreference,
        wifiOnly: Boolean,
        themeMode: ThemeMode,
        notificationsEnabled: Boolean
    ) -> Unit
) {
    val context = LocalContext.current
    val extra = LocalSunGrabColors.current
    val totalSteps = 6
    var step by remember { mutableIntStateOf(0) }

    var selectedGoal by remember { mutableStateOf("Videos & Shorts") }
    var selectedQuality by remember { mutableStateOf("1080p") }
    var selectedSubPref by remember { mutableStateOf(SubtitlePreference.ASK) }
    var wifiOnly by remember { mutableStateOf(false) }
    var selectedTheme by remember { mutableStateOf(ThemeMode.SYSTEM) }
    var notificationsEnabled by remember {
        val granted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else true
        mutableStateOf(granted)
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        notificationsEnabled = granted
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
            ) {
                // Top bar with logo + step counter + skip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (step > 0) {
                            IconButton(
                                onClick = { step-- },
                                modifier = Modifier.testTag("onboarding_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Previous step"
                                )
                            }
                        } else {
                            SunGrabLogoBadge(size = 34.dp)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "SunGrab",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }

                    TextButton(
                        onClick = {
                            onFinish(
                                selectedGoal,
                                selectedQuality,
                                selectedSubPref,
                                wifiOnly,
                                selectedTheme,
                                notificationsEnabled
                            )
                        },
                        modifier = Modifier.testTag("onboarding_skip_button")
                    ) {
                        Text(
                            text = "Skip",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Minimal progress bars
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    repeat(totalSteps) { index ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(3.dp)
                                .clip(RoundedCornerShape(50))
                                .background(
                                    if (index <= step) MaterialTheme.colorScheme.primary
                                    else extra.border
                                )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                AnimatedContent(
                    targetState = step,
                    transitionSpec = {
                        val dir = if (targetState > initialState) 1 else -1
                        (fadeIn(tween(240)) + slideInHorizontally(tween(260)) { it / 5 * dir }) togetherWith
                            (fadeOut(tween(180)) + slideOutHorizontally(tween(220)) { -it / 6 * dir })
                    },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    label = "onboarding_step_anim"
                ) { currentStep ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                    ) {
                        EditorialSectionLabel(text = "Question ${currentStep + 1} of $totalSteps")
                        Spacer(modifier = Modifier.height(8.dp))

                        when (currentStep) {
                            0 -> {
                                QuestionHeader(
                                    title = "What will you download most?",
                                    subtitle = "SunGrab tailors your workspace and default tabs around your media habits."
                                )
                                val options = listOf(
                                    OnboardingOption("Videos & Shorts", "Videos & Shorts", "Individual clips, tutorials, and high-res video", Icons.Outlined.SmartDisplay),
                                    OnboardingOption("Music & Podcasts", "Music & Podcasts", "Audio-only extraction in MP3, M4A, or OPUS", Icons.Outlined.AudioFile),
                                    OnboardingOption("Playlists & Courses", "Playlists & Courses", "Selective batch downloads with range tools", Icons.Outlined.PlaylistPlay),
                                    OnboardingOption("Subtitles & Transcripts", "Subtitles & Transcripts", "Export SRT, VTT, ASS, or clean TXT notes", Icons.Outlined.ClosedCaption)
                                )
                                OptionList(options, selectedGoal) { selectedGoal = it }
                            }
                            1 -> {
                                QuestionHeader(
                                    title = "Choose your preferred quality",
                                    subtitle = "You can always override quality per download after analyzing a URL."
                                )
                                val options = listOf(
                                    OnboardingOption("Best Available", "Best Available", "Highest resolution exposed by the source", Icons.Outlined.HighQuality),
                                    OnboardingOption("1080p", "1080p Full HD", "Balanced clarity and storage footprint", Icons.Outlined.SmartDisplay),
                                    OnboardingOption("720p", "720p HD", "Faster downloads, ideal for mobile screens", Icons.Outlined.SmartDisplay),
                                    OnboardingOption("Audio Only", "Audio Only", "Skip video tracks and save space", Icons.Outlined.AudioFile)
                                )
                                OptionList(options, selectedQuality) { selectedQuality = it }
                            }
                            2 -> {
                                QuestionHeader(
                                    title = "How do you handle captions?",
                                    subtitle = "Source-provided subtitles and transcripts are kept completely distinct."
                                )
                                val options = listOf(
                                    OnboardingOption(SubtitlePreference.ASK, "Ask every time", "Inspect available tracks inside media details", Icons.Outlined.ClosedCaption),
                                    OnboardingOption(SubtitlePreference.AUTO_SRT, "Download SRT with video", "Prefer widely compatible SubRip captions", Icons.Outlined.ClosedCaption),
                                    OnboardingOption(SubtitlePreference.INCLUDE_TRANSCRIPT, "Include plain transcripts", "Ideal for reading, studying, or quoting", Icons.Outlined.ClosedCaption),
                                    OnboardingOption(SubtitlePreference.NONE, "Skip by default", "Keep downloads minimal and media-only", Icons.Outlined.ClosedCaption)
                                )
                                OptionList(options, selectedSubPref) { selectedSubPref = it }
                            }
                            3 -> {
                                QuestionHeader(
                                    title = "When should downloads run?",
                                    subtitle = "Protect your mobile data plan while downloading playlists or large media."
                                )
                                val options = listOf(
                                    OnboardingOption(true, "Wi-Fi Only", "Wait for Wi-Fi before starting queued transfers", Icons.Outlined.Wifi),
                                    OnboardingOption(false, "Wi-Fi & Mobile Data", "Download immediately on any active connection", Icons.Outlined.SmartDisplay)
                                )
                                OptionList(options, wifiOnly) { wifiOnly = it }
                            }
                            4 -> {
                                QuestionHeader(
                                    title = "Pick your SunGrab look",
                                    subtitle = "True-black dark mode (#000000) or CodeSun editorial light mode."
                                )
                                val options = listOf(
                                    OnboardingOption(ThemeMode.SYSTEM, "Follow System", "Automatically match your Android appearance", Icons.Outlined.SettingsBrightness),
                                    OnboardingOption(ThemeMode.DARK, "True Black Dark", "OLED-ready #000000 canvas with soft violet accents", Icons.Outlined.DarkMode),
                                    OnboardingOption(ThemeMode.LIGHT, "Editorial Light", "Crisp #FFFFFF surface with thin hairline borders", Icons.Outlined.LightMode)
                                )
                                OptionList(options, selectedTheme) {
                                    selectedTheme = it
                                    onThemePreview(it)
                                }
                            }
                            else -> {
                                QuestionHeader(
                                    title = "Your downloads stay on your device",
                                    subtitle = "SunGrab runs locally with zero mandatory accounts, cloud servers, or telemetry."
                                )
                                Surface(
                                    shape = MaterialTheme.shapes.large,
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    border = BorderStroke(1.dp, extra.border),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(18.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Outlined.Security,
                                                contentDescription = null,
                                                tint = extra.success,
                                                modifier = Modifier.size(22.dp)
                                            )
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Text(
                                                text = "Privacy-first by architecture",
                                                style = MaterialTheme.typography.titleSmall
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Text(
                                            text = "No sign-in required. No external download server. All media history stays in your local Room database, and folder selection uses Android Storage Access Framework.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        EditorialDivider(modifier = Modifier.padding(vertical = 14.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.NotificationsActive,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                                Spacer(modifier = Modifier.width(10.dp))
                                                Column {
                                                    Text(
                                                        text = "Download notifications",
                                                        style = MaterialTheme.typography.titleSmall
                                                    )
                                                    Text(
                                                        text = "Show live progress while running in background",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                            Spacer(modifier = Modifier.width(8.dp))
                                            AnimatedSunGrabSwitch(
                                                checked = notificationsEnabled,
                                                onCheckedChange = { enable ->
                                                    if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                                        notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                                    } else {
                                                        notificationsEnabled = enable
                                                    }
                                                },
                                                modifier = Modifier.testTag("onboarding_notifications_switch")
                                            )
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(14.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.padding(horizontal = 4.dp)
                                ) {
                                    SunGrabLogoBadge(size = 42.dp)
                                    Column {
                                        Text(
                                            text = "SunGrab by CodeSun",
                                            style = MaterialTheme.typography.titleSmall
                                        )
                                        Text(
                                            text = "Download media. Your way.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(20.dp))
                    }
                }

                // Bottom action button
                val isLast = step == totalSteps - 1
                Button(
                    onClick = {
                        if (isLast) {
                            onFinish(
                                selectedGoal,
                                selectedQuality,
                                selectedSubPref,
                                wifiOnly,
                                selectedTheme,
                                notificationsEnabled
                            )
                        } else {
                            step++
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag(if (isLast) "onboarding_finish_button" else "onboarding_next_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(
                        text = if (isLast) "Get Started" else "Continue",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = if (isLast) Icons.Outlined.Check else Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun QuestionHeader(title: String, subtitle: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.headlineLarge,
        color = MaterialTheme.colorScheme.onBackground
    )
    Spacer(modifier = Modifier.height(8.dp))
    Text(
        text = subtitle,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Spacer(modifier = Modifier.height(22.dp))
}

@Composable
private fun <T> OptionList(
    options: List<OnboardingOption<T>>,
    selected: T,
    onSelect: (T) -> Unit
) {
    val extra = LocalSunGrabColors.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        options.forEach { option ->
            val isSelected = option.value == selected
            val bgColor by animateColorAsState(
                targetValue = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                animationSpec = tween(200),
                label = "onboard_bg"
            )
            val borderColor by animateColorAsState(
                targetValue = if (isSelected) MaterialTheme.colorScheme.primary else extra.border,
                animationSpec = tween(200),
                label = "onboard_border_color"
            )
            val borderWidth by animateDpAsState(
                targetValue = if (isSelected) 1.5.dp else 1.dp,
                animationSpec = spring(stiffness = Spring.StiffnessMedium),
                label = "onboard_border_width"
            )
            val badgeScale by animateFloatAsState(
                targetValue = if (isSelected) 1.06f else 1f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                label = "onboard_icon_scale"
            )
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.large)
                    .clickable { onSelect(option.value) }
                    .testTag("onboarding_opt_${option.title.lowercase().replace(" ", "_")}"),
                shape = MaterialTheme.shapes.large,
                color = bgColor,
                border = BorderStroke(
                    width = borderWidth,
                    color = borderColor
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 15.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        modifier = Modifier.size(40.dp).scale(badgeScale),
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.background,
                        border = BorderStroke(1.dp, if (isSelected) MaterialTheme.colorScheme.primary else extra.border)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = option.icon,
                                contentDescription = null,
                                tint = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = option.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = option.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (isSelected) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .background(MaterialTheme.colorScheme.primary, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Check,
                                contentDescription = "Selected",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
