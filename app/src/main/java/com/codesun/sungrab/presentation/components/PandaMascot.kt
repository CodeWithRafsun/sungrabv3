package com.codesun.sungrab.presentation.components

import android.content.ClipboardManager
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.codesun.sungrab.core.security.UrlValidator
import com.codesun.sungrab.domain.model.AppUpdateInfo
import com.codesun.sungrab.domain.model.DownloadState
import com.codesun.sungrab.domain.model.DownloadTask
import com.codesun.sungrab.domain.model.EngineInfo
import com.codesun.sungrab.domain.model.UrlValidationResult
import com.codesun.sungrab.presentation.theme.LocalReduceMotion
import com.codesun.sungrab.presentation.theme.LocalSunGrabColors
import com.codesun.sungrab.utils.FormatUtils
import kotlinx.coroutines.delay
import kotlin.math.roundToInt
import kotlin.math.sqrt

private val PANDA_TIPS = listOf(
    "Drag me anywhere along the left or right edge so I never block your view!",
    "Double-tap me or shake your phone for a playful reaction.",
    "YouTube, X/Twitter, TikTok, Instagram, Facebook & Reddit work on-device.",
    "HD MP4 streams auto-merge video + audio natively with zero external servers.",
    "Use Playlist tab to grab First N, Last N, or custom ranges like 5–20.",
    "No account, no cloud server, no telemetry — built by CodeSun in Gazipur."
)

/**
 * Advanced draggable, edge-snapping, sensor-reactive Panda Robot companion ("SunBot").
 * Reacts to device motion, shakes, double-taps, clipboard URLs, live analysis state,
 * active download progress (with Pause/Resume inside popup), and App/yt-dlp updates.
 */
@Composable
fun PandaRobotCompanion(
    engineInfo: EngineInfo,
    appUpdateInfo: AppUpdateInfo = AppUpdateInfo(),
    activeDownloadsCount: Int,
    failedDownloadsCount: Int,
    availableStorageBytes: Long,
    totalStorageBytes: Long = 0L,
    isAnalyzing: Boolean = false,
    activeDownload: DownloadTask? = null,
    currentUrlInput: String = "",
    onPasteAndAnalyze: (String) -> Unit = {},
    onPauseDownload: (String) -> Unit = {},
    onResumeDownload: (String) -> Unit = {},
    onRetryFailed: () -> Unit = {},
    onCheckUpdates: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAbout: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val extra = LocalSunGrabColors.current
    val reduceMotion = LocalReduceMotion.current
    val density = LocalDensity.current

    var expanded by remember { mutableStateOf(false) }
    var tipIndex by remember { mutableIntStateOf(0) }
    var infoMode by remember { mutableStateOf<String?>(null) }
    var excitedTriggered by remember { mutableStateOf(false) }
    var isWaving by remember { mutableStateOf(true) }
    var clipboardSuggestion by remember { mutableStateOf<Pair<String, String>?>(null) }

    // Drag & edge-snap state
    var dockedRight by remember { mutableStateOf(true) }
    var isDragging by remember { mutableStateOf(false) }
    var dragX by remember { mutableFloatStateOf(0f) }
    var dragY by remember { mutableFloatStateOf(0f) }
    var dockedOffsetY by remember { mutableFloatStateOf(0f) }

    // Inspect clipboard safely when opened (no background polling spam)
    fun refreshClipboardSuggestion() {
        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val raw = runCatching { cb?.primaryClip?.getItemAt(0)?.text?.toString().orEmpty() }.getOrDefault("")
        val firstUrl = UrlValidator.extractMultipleUrls(raw).firstOrNull()
        val valid = firstUrl?.let { UrlValidator.validate(it) as? UrlValidationResult.Valid }
        clipboardSuggestion = if (valid != null && valid.normalizedUrl != currentUrlInput.trim()) {
            valid.normalizedUrl to valid.source.displayName
        } else {
            null
        }
    }

    LaunchedEffect(expanded, currentUrlInput) {
        if (expanded) refreshClipboardSuggestion()
    }

    // Periodic friendly wave
    LaunchedEffect(reduceMotion) {
        if (reduceMotion) {
            isWaving = false
            return@LaunchedEffect
        }
        delay(2200L)
        isWaving = false
        while (true) {
            delay(10500L)
            isWaving = true
            delay(2000L)
            isWaving = false
        }
    }

    // Live device accelerometer sensor tilt + shake detection
    var targetTiltX by remember { mutableFloatStateOf(0f) }
    var targetTiltY by remember { mutableFloatStateOf(0f) }

    DisposableEffect(context) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val accelerometer = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        var lastShakeMs = 0L

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                val values = event?.values ?: return
                val x = values.getOrNull(0) ?: 0f
                val y = values.getOrNull(1) ?: 0f
                val z = values.getOrNull(2) ?: 0f

                targetTiltX = (-x).coerceIn(-6f, 6f)
                targetTiltY = (y - 4.5f).coerceIn(-4f, 4f)

                val gForce = sqrt((x * x + y * y + z * z).toDouble()) / SensorManager.GRAVITY_EARTH
                val now = System.currentTimeMillis()
                if (gForce > 2.25 && now - lastShakeMs > 1800L) {
                    lastShakeMs = now
                    excitedTriggered = true
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        if (accelerometer != null && sensorManager != null) {
            sensorManager.registerListener(listener, accelerometer, SensorManager.SENSOR_DELAY_UI)
        }
        onDispose {
            sensorManager?.unregisterListener(listener)
        }
    }

    LaunchedEffect(excitedTriggered) {
        if (excitedTriggered) {
            delay(1750L)
            excitedTriggered = false
        }
    }

    val smoothTiltX by animateFloatAsState(
        targetValue = if (reduceMotion || isDragging) 0f else targetTiltX,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "panda_tilt_x"
    )
    val smoothTiltY by animateFloatAsState(
        targetValue = if (reduceMotion || isDragging) 0f else targetTiltY,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "panda_tilt_y"
    )

    val idleTransition = rememberInfiniteTransition(label = "panda_idle")
    val floatOffset by idleTransition.animateFloat(
        initialValue = -3f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(
            animation = tween(1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "panda_float"
    )
    val shakeWiggle by idleTransition.animateFloat(
        initialValue = -14f,
        targetValue = 14f,
        animationSpec = infiniteRepeatable(
            animation = tween(85, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "panda_shake"
    )
    val jumpOffset by animateFloatAsState(
        targetValue = if (excitedTriggered && !reduceMotion) -14f else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMedium),
        label = "panda_jump"
    )
    val pulseScale by idleTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(1050, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "panda_pulse"
    )

    val hasAlert = appUpdateInfo.updateAvailable || engineInfo.updateAvailable || failedDownloadsCount > 0 || clipboardSuggestion != null
    val activeProgress = activeDownload?.progress?.coerceIn(0f, 1f) ?: 0f

    val statusTag = when {
        excitedTriggered -> "SUPER HAPPY"
        isAnalyzing -> "ANALYZING LINK"
        activeDownload?.state == DownloadState.DOWNLOADING -> "DOWNLOADING ${(activeProgress * 100).toInt()}%"
        activeDownload?.state == DownloadState.MERGING -> "MERGING HD"
        appUpdateInfo.updateAvailable -> "NEW RELEASE ${appUpdateInfo.latestVersion ?: ""}"
        engineInfo.updateAvailable -> "ENGINE UPDATE"
        failedDownloadsCount > 0 -> "NEEDS ATTENTION"
        clipboardSuggestion != null -> "LINK DETECTED"
        else -> "SMART COMPANION"
    }

    val moodMessage = when {
        excitedTriggered -> "Woohoo! I'm charged up and ready — paste or share any public link!"
        isAnalyzing -> "Scanning metadata, qualities & captions directly on your device…"
        infoMode == "app" -> "SunGrab v${appUpdateInfo.currentVersion} · API 36 universal APK by CodeSun. Built by Mahedi Hasan Rafsun, Gazipur."
        infoMode == "storage" -> {
            val free = FormatUtils.formatBytes(availableStorageBytes)
            if (totalStorageBytes > 0L) "$free free of ${FormatUtils.formatBytes(totalStorageBytes)}. Everything stays local on device."
            else "Free space: $free. Downloads never touch any cloud server."
        }
        clipboardSuggestion != null -> "Spotted a ${clipboardSuggestion!!.second} link in your clipboard. Tap below to inspect it!"
        appUpdateInfo.updateAvailable -> "SunGrab ${appUpdateInfo.latestVersion ?: ""} is ready on GitHub! Update in-place from Settings."
        engineInfo.updateAvailable -> "yt-dlp ${engineInfo.latestVersion ?: "update"} metadata is available! Tap Updates to review."
        activeDownloadsCount > 0 -> "Tracking $activeDownloadsCount active transfer(s) in the background."
        failedDownloadsCount > 0 -> "$failedDownloadsCount transfer(s) failed or paused. Tap Retry to re-fetch fresh stream links."
        else -> PANDA_TIPS[tipIndex % PANDA_TIPS.size]
    }

    val auraColor = when {
        appUpdateInfo.updateAvailable || engineInfo.updateAvailable -> extra.warning
        failedDownloadsCount > 0 -> MaterialTheme.colorScheme.error
        isAnalyzing || activeDownloadsCount > 0 -> extra.success
        else -> MaterialTheme.colorScheme.primary
    }

    val emotion = when {
        excitedTriggered -> PandaEmotion.EXCITED
        isAnalyzing || activeDownloadsCount > 0 -> PandaEmotion.WORKING
        appUpdateInfo.updateAvailable || engineInfo.updateAvailable -> PandaEmotion.ALERT
        failedDownloadsCount > 0 -> PandaEmotion.SAD
        isWaving || expanded -> PandaEmotion.WAVING
        else -> PandaEmotion.HAPPY
    }

    val lookX = (smoothTiltX / 6f).coerceIn(-1f, 1f)
    val lookY = (smoothTiltY / 4f).coerceIn(-1f, 1f)

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val maxWidthPx = with(density) { maxWidth.toPx() }
        val maxHeightPx = with(density) { maxHeight.toPx() }
        val robotSizePx = with(density) { 64.dp.toPx() }
        val edgePadPx = with(density) { 14.dp.toPx() }
        val bottomPadPx = with(density) { 92.dp.toPx() }
        val topMinPx = with(density) { 96.dp.toPx() }

        val targetX = if (isDragging) {
            dragX.coerceIn(edgePadPx, (maxWidthPx - robotSizePx - edgePadPx).coerceAtLeast(edgePadPx))
        } else if (dockedRight) {
            (maxWidthPx - robotSizePx - edgePadPx).coerceAtLeast(edgePadPx)
        } else {
            edgePadPx
        }
        val minY = topMinPx
        val maxY = (maxHeightPx - robotSizePx - bottomPadPx).coerceAtLeast(minY)
        val rawY = if (isDragging) dragY else (maxY + dockedOffsetY)
        val targetY = rawY.coerceIn(minY, maxY)

        val animatedX by animateFloatAsState(
            targetValue = targetX,
            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
            label = "sunbot_snap_x"
        )
        val animatedY by animateFloatAsState(
            targetValue = targetY,
            animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
            label = "sunbot_snap_y"
        )

        val currentX = if (isDragging) targetX else animatedX
        val currentY = if (isDragging) targetY else animatedY

        // Expanded smart command popup aligned safely near the robot
        val showAbove = currentY > maxHeightPx * 0.44f
        val estPopupPx = with(density) { 330.dp.toPx() }
        val topSafePx = with(density) { 56.dp.toPx() }
        val popupOffsetY = if (showAbove) {
            (currentY - estPopupPx).coerceAtLeast(topSafePx)
        } else {
            (currentY + robotSizePx + with(density) { 8.dp.toPx() })
                .coerceAtMost((maxHeightPx - estPopupPx - with(density) { 84.dp.toPx() }).coerceAtLeast(topSafePx))
        }

        AnimatedVisibility(
            visible = expanded && !isDragging,
            enter = fadeIn(tween(170)) + expandVertically(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + scaleIn(initialScale = 0.92f),
            exit = fadeOut(tween(130)) + shrinkVertically() + scaleOut(targetScale = 0.92f),
            modifier = Modifier
                .align(if (dockedRight) Alignment.TopEnd else Alignment.TopStart)
                .padding(horizontal = 14.dp)
                .offset { IntOffset(x = 0, y = popupOffsetY.roundToInt()) }
        ) {
            Surface(
                modifier = Modifier
                    .widthIn(max = 318.dp)
                    .shadow(
                        elevation = 16.dp,
                        shape = RoundedCornerShape(24.dp),
                        ambientColor = auraColor.copy(alpha = 0.25f)
                    ),
                shape = RoundedCornerShape(24.dp),
                color = if (extra.isDark) Color(0xF5151024) else Color(0xFAFFFFFF),
                border = BorderStroke(1.dp, auraColor.copy(alpha = if (extra.isDark) 0.42f else 0.25f))
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    // Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            AnimatedPandaRobotAvatar(
                                emotion = emotion,
                                moodColor = auraColor,
                                lookX = lookX,
                                lookY = lookY,
                                modifier = Modifier.size(40.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "SunBot",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = statusTag,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = auraColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    expanded = false
                                    onOpenSettings()
                                }
                            ) {
                                Icon(Icons.Outlined.Settings, contentDescription = "Open settings", modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { expanded = false }) {
                                Icon(Icons.Outlined.Close, contentDescription = "Collapse SunBot", modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    AnimatedContent(
                        targetState = moodMessage,
                        transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                        label = "sunbot_message_swap"
                    ) { msg ->
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    // Live download mini controller
                    if (activeDownload != null && (activeDownload.state == DownloadState.DOWNLOADING || activeDownload.state == DownloadState.PAUSED || activeDownload.state == DownloadState.MERGING)) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = activeDownload.title,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f).padding(end = 6.dp)
                                    )
                                    IconButton(
                                        onClick = {
                                            if (activeDownload.state == DownloadState.PAUSED) {
                                                onResumeDownload(activeDownload.id)
                                            } else {
                                                onPauseDownload(activeDownload.id)
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (activeDownload.state == DownloadState.PAUSED) Icons.Outlined.PlayArrow else Icons.Outlined.Pause,
                                            contentDescription = if (activeDownload.state == DownloadState.PAUSED) "Resume download" else "Pause download",
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                LinearProgressIndicator(
                                    progress = { activeDownload.progress.coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = "${(activeDownload.progress * 100).toInt()}% · ${FormatUtils.formatSpeed(activeDownload.speedBytesPerSec)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Storage visual bar
                    if (infoMode == "storage" && totalStorageBytes > 0L) {
                        Spacer(modifier = Modifier.height(8.dp))
                        val usedFraction = (1f - availableStorageBytes.toFloat() / totalStorageBytes.toFloat()).coerceIn(0f, 1f)
                        LinearProgressIndicator(
                            progress = { usedFraction },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    // Clipboard one-tap suggestion
                    clipboardSuggestion?.let { (url, sourceLabel) ->
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = {
                                expanded = false
                                onPasteAndAnalyze(url)
                            },
                            modifier = Modifier.fillMaxWidth().testTag("sunbot_paste_analyze_button"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                        ) {
                            Icon(Icons.Outlined.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Analyze $sourceLabel Link", style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    if (failedDownloadsCount > 0 && clipboardSuggestion == null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = {
                                expanded = false
                                onRetryFailed()
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                        ) {
                            Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Retry Failed Download", style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Clean 2x2 quick action tiles
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SunBotActionTile(
                            icon = Icons.Outlined.SystemUpdate,
                            label = if (appUpdateInfo.updateAvailable || engineInfo.updateAvailable) "Update!" else "Updates",
                            highlighted = appUpdateInfo.updateAvailable || engineInfo.updateAvailable,
                            accent = extra.warning,
                            onClick = {
                                infoMode = null
                                expanded = false
                                onCheckUpdates()
                            },
                            modifier = Modifier.weight(1f)
                        )
                        SunBotActionTile(
                            icon = Icons.Outlined.Lightbulb,
                            label = "Tip",
                            onClick = {
                                infoMode = null
                                tipIndex++
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SunBotActionTile(
                            icon = Icons.Outlined.Storage,
                            label = "Storage",
                            highlighted = infoMode == "storage",
                            onClick = { infoMode = if (infoMode == "storage") null else "storage" },
                            modifier = Modifier.weight(1f)
                        )
                        SunBotActionTile(
                            icon = Icons.Outlined.Info,
                            label = "About",
                            highlighted = infoMode == "app",
                            onClick = {
                                infoMode = if (infoMode == "app") null else "app"
                                if (infoMode == "app") {
                                    expanded = false
                                    onOpenAbout()
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Draggable borderless floating Panda Robot
        val bobY = if (reduceMotion || isDragging) 0f else floatOffset
        val rotationDeg = when {
            excitedTriggered && !reduceMotion -> shakeWiggle
            else -> smoothTiltX * 1.8f
        }
        val activeScale = when {
            isDragging -> 1.08f
            (hasAlert || activeDownloadsCount > 0 || isAnalyzing) && !reduceMotion -> pulseScale
            else -> 1f
        }

        Box(
            modifier = Modifier
                .offset {
                    IntOffset(
                        x = (currentX + smoothTiltX * 1.4f).roundToInt(),
                        y = (currentY + bobY + jumpOffset + smoothTiltY * 1.1f).roundToInt()
                    )
                }
                .scale(activeScale)
                .size(64.dp)
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            refreshClipboardSuggestion()
                            expanded = !expanded
                            isWaving = true
                        },
                        onDoubleTap = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            excitedTriggered = true
                            tipIndex++
                        }
                    )
                }
                .pointerInput(maxWidthPx, maxHeightPx) {
                    detectDragGestures(
                        onDragStart = {
                            isDragging = true
                            expanded = false
                            dragX = currentX
                            dragY = currentY
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            dragX += dragAmount.x
                            dragY += dragAmount.y
                        },
                        onDragEnd = {
                            isDragging = false
                            val center = dragX + robotSizePx * 0.5f
                            dockedRight = center >= maxWidthPx * 0.5f
                            dockedOffsetY = (dragY - maxY).coerceIn(minY - maxY, 0f)
                        },
                        onDragCancel = {
                            isDragging = false
                        }
                    )
                }
                .testTag("panda_companion_button"),
            contentAlignment = Alignment.Center
        ) {
            // Subtle thin progress arc ONLY while actively downloading (never a permanent circle border)
            if (activeDownloadsCount > 0 && activeDownload != null && activeDownload.state == DownloadState.DOWNLOADING) {
                Canvas(modifier = Modifier.size(64.dp)) {
                    drawArc(
                        color = extra.success.copy(alpha = 0.22f),
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = extra.success,
                        startAngle = -90f,
                        sweepAngle = (activeProgress * 360f).coerceAtLeast(18f),
                        useCenter = false,
                        style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }

            AnimatedPandaRobotAvatar(
                emotion = emotion,
                moodColor = auraColor,
                lookX = lookX,
                lookY = lookY,
                modifier = Modifier
                    .size(58.dp)
                    .rotate(rotationDeg * 0.65f)
            )

            // Compact alert dot near antenna for updates / errors / detected clipboard link
            if (hasAlert && activeDownloadsCount == 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .size(10.dp)
                        .background(auraColor, CircleShape)
                        .border(1.5.dp, MaterialTheme.colorScheme.background, CircleShape)
                )
            }

            // Tiny live % badge while downloading
            if (activeDownloadsCount > 0 && activeDownload != null && activeDownload.state == DownloadState.DOWNLOADING) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = extra.success,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .offset(y = 6.dp)
                ) {
                    Text(
                        text = "${(activeProgress * 100).toInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.Black,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
            }

            // Tiny sparkle icon on excited double-tap/shake
            if (excitedTriggered) {
                Icon(
                    imageVector = Icons.Outlined.AutoAwesome,
                    contentDescription = null,
                    tint = extra.warning,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun SunBotActionTile(
    icon: ImageVector,
    label: String,
    highlighted: Boolean = false,
    accent: Color = MaterialTheme.colorScheme.primary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg = if (highlighted) accent.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
    val contentTint = if (highlighted) accent else MaterialTheme.colorScheme.onSurface
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = bg,
        border = if (highlighted) BorderStroke(1.dp, accent.copy(alpha = 0.4f)) else null,
        modifier = modifier.height(48.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = null, tint = contentTint, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = contentTint,
                fontWeight = if (highlighted) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}
