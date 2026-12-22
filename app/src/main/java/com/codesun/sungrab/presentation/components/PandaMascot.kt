package com.codesun.sungrab.presentation.components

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
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.codesun.sungrab.domain.model.AppUpdateInfo
import com.codesun.sungrab.domain.model.EngineInfo
import com.codesun.sungrab.presentation.theme.LocalReduceMotion
import com.codesun.sungrab.presentation.theme.LocalSunGrabColors
import com.codesun.sungrab.utils.FormatUtils
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

private val PANDA_TIPS = listOf(
    "YouTube, Vimeo, Reddit, Dailymotion & X links work directly on-device!",
    "HD MP4 streams auto-merge video + audio natively with zero external servers.",
    "Tilt or shake your phone — I react to your device motion sensor!",
    "Tap Settings → Storage to pick any custom folder using Android SAF.",
    "Use the Playlist tab to grab First 10, Last 10, or a custom range like 5–20.",
    "No account, no cloud server, no telemetry — built by CodeSun in Gazipur."
)

/**
 * Interactive, accelerometer-reactive Panda companion robot ("SunBot").
 * Uses the transparent purple panda artwork and responds to device tilt, shake gestures,
 * taps, yt-dlp update availability, active download status, and free storage info.
 */
@Composable
fun PandaRobotCompanion(
    engineInfo: EngineInfo,
    appUpdateInfo: AppUpdateInfo = AppUpdateInfo(),
    activeDownloadsCount: Int,
    failedDownloadsCount: Int,
    availableStorageBytes: Long,
    onCheckUpdates: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAbout: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val extra = LocalSunGrabColors.current
    val reduceMotion = LocalReduceMotion.current

    var expanded by remember { mutableStateOf(false) }
    var tipIndex by remember { mutableIntStateOf(0) }
    var infoMode by remember { mutableStateOf<String?>(null) }
    var shakeTriggered by remember { mutableStateOf(false) }
    var isWaving by remember { mutableStateOf(true) }

    // Greet with a friendly wave on appear, then wave periodically
    LaunchedEffect(reduceMotion) {
        if (reduceMotion) {
            isWaving = false
            return@LaunchedEffect
        }
        delay(2400L)
        isWaving = false
        while (true) {
            delay(9000L)
            isWaving = true
            delay(2200L)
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
                    shakeTriggered = true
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

    LaunchedEffect(shakeTriggered) {
        if (shakeTriggered) {
            delay(1800L)
            shakeTriggered = false
        }
    }

    val smoothTiltX by animateFloatAsState(
        targetValue = if (reduceMotion) 0f else targetTiltX,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "panda_tilt_x"
    )
    val smoothTiltY by animateFloatAsState(
        targetValue = if (reduceMotion) 0f else targetTiltY,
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
            animation = tween(90, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "panda_shake"
    )
    val pulseScale by idleTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "panda_pulse"
    )

    val hasAlert = appUpdateInfo.updateAvailable || engineInfo.updateAvailable || failedDownloadsCount > 0

    val moodMessage = when {
        shakeTriggered -> "Whoa! You shook me! Everything's ready — drop a link and I'll grab it."
        infoMode == "app" -> "SunGrab v${appUpdateInfo.currentVersion} · API 36 universal APK by CodeSun. Founded 2025 by Mahedi Hasan Rafsun, Gazipur, Bangladesh."
        infoMode == "storage" -> "Free space on device: ${FormatUtils.formatBytes(availableStorageBytes)}. Downloads stay strictly local!"
        appUpdateInfo.updateAvailable -> "New SunGrab ${appUpdateInfo.latestVersion ?: ""} release is ready on GitHub! Tap Update to download & install."
        engineInfo.updateAvailable -> "yt-dlp ${engineInfo.latestVersion ?: "update"} is available! Tap Update to inspect release notes."
        activeDownloadsCount > 0 -> "Watching $activeDownloadsCount active download(s)! I'll notify you as soon as they finish."
        failedDownloadsCount > 0 -> "$failedDownloadsCount download(s) paused or failed. Check connection or retry in the queue."
        else -> PANDA_TIPS[tipIndex % PANDA_TIPS.size]
    }

    val auraColor = when {
        appUpdateInfo.updateAvailable || engineInfo.updateAvailable -> extra.warning
        failedDownloadsCount > 0 -> MaterialTheme.colorScheme.error
        activeDownloadsCount > 0 -> extra.success
        else -> MaterialTheme.colorScheme.primary
    }

    val emotion = when {
        shakeTriggered -> PandaEmotion.EXCITED
        appUpdateInfo.updateAvailable || engineInfo.updateAvailable -> PandaEmotion.ALERT
        activeDownloadsCount > 0 -> PandaEmotion.WORKING
        failedDownloadsCount > 0 -> PandaEmotion.SAD
        isWaving || expanded -> PandaEmotion.WAVING
        else -> PandaEmotion.HAPPY
    }

    val lookX = (smoothTiltX / 6f).coerceIn(-1f, 1f)
    val lookY = (smoothTiltY / 4f).coerceIn(-1f, 1f)

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.End
    ) {
        // Expandable helper speech card
        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn(tween(180)) + expandVertically(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + scaleIn(initialScale = 0.9f),
            exit = fadeOut(tween(150)) + shrinkVertically() + scaleOut(targetScale = 0.9f)
        ) {
            Surface(
                modifier = Modifier
                    .widthIn(max = 310.dp)
                    .padding(bottom = 10.dp)
                    .shadow(
                        elevation = 14.dp,
                        shape = RoundedCornerShape(22.dp),
                        ambientColor = auraColor.copy(alpha = 0.25f)
                    ),
                shape = RoundedCornerShape(22.dp),
                color = if (extra.isDark) Color(0xF0161122) else Color(0xF7FFFFFF),
                border = BorderStroke(1.dp, auraColor.copy(alpha = if (extra.isDark) 0.42f else 0.28f))
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AnimatedPandaRobotAvatar(
                                emotion = emotion,
                                moodColor = auraColor,
                                lookX = lookX,
                                lookY = lookY,
                                modifier = Modifier
                                    .size(44.dp)
                                    .rotate(if (shakeTriggered && !reduceMotion) shakeWiggle * 0.6f else smoothTiltX * 1.1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "SunBot",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (appUpdateInfo.updateAvailable) "NEW RELEASE" else if (engineInfo.updateAvailable) "UPDATE ALERT" else if (shakeTriggered) "PLAYFUL MODE" else "SMART COMPANION",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = auraColor
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = {
                                expanded = false
                                onOpenSettings()
                            }) {
                                Icon(
                                    imageVector = Icons.Outlined.Settings,
                                    contentDescription = "Open settings",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(onClick = { expanded = false }) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = "Collapse companion",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    AnimatedContent(
                        targetState = moodMessage,
                        transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(150)) },
                        label = "panda_message_swap"
                    ) { msg ->
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Quick action chips
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AssistChip(
                            onClick = {
                                infoMode = null
                                onCheckUpdates()
                            },
                            label = { Text(if (appUpdateInfo.updateAvailable || engineInfo.updateAvailable) "Update" else "Updates", style = MaterialTheme.typography.labelSmall) },
                            leadingIcon = { Icon(Icons.Outlined.SystemUpdate, contentDescription = null, modifier = Modifier.size(14.dp)) },
                            colors = AssistChipDefaults.assistChipColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        AssistChip(
                            onClick = {
                                infoMode = null
                                tipIndex++
                            },
                            label = { Text("Tip", style = MaterialTheme.typography.labelSmall) },
                            leadingIcon = { Icon(Icons.Outlined.Lightbulb, contentDescription = null, modifier = Modifier.size(14.dp)) },
                            colors = AssistChipDefaults.assistChipColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant
                            ),
                            modifier = Modifier.weight(0.85f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AssistChip(
                            onClick = { infoMode = if (infoMode == "storage") null else "storage" },
                            label = { Text("Storage", style = MaterialTheme.typography.labelSmall) },
                            leadingIcon = { Icon(Icons.Outlined.Storage, contentDescription = null, modifier = Modifier.size(14.dp)) },
                            modifier = Modifier.weight(1f)
                        )
                        AssistChip(
                            onClick = {
                                infoMode = if (infoMode == "app") null else "app"
                                if (infoMode == "app") onOpenAbout()
                            },
                            label = { Text("App Info", style = MaterialTheme.typography.labelSmall) },
                            leadingIcon = { Icon(Icons.Outlined.Info, contentDescription = null, modifier = Modifier.size(14.dp)) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Floating sensor-reactive Panda button
        val bobY = if (reduceMotion) 0f else floatOffset
        val rotationDeg = when {
            shakeTriggered && !reduceMotion -> shakeWiggle
            else -> smoothTiltX * 1.8f
        }
        val activeScale = if ((hasAlert || activeDownloadsCount > 0) && !reduceMotion) pulseScale else 1f

        Box(
            modifier = Modifier
                .offset {
                    IntOffset(
                        x = (smoothTiltX * 1.8f).roundToInt(),
                        y = (bobY + smoothTiltY * 1.2f).roundToInt()
                    )
                }
                .scale(activeScale)
                .size(64.dp)
                .clickable(
                    interactionSource = null,
                    indication = null
                ) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    expanded = !expanded
                    isWaving = true
                    if (expanded && abs(smoothTiltX) > 3f) {
                        infoMode = null
                    }
                }
                .testTag("panda_companion_button"),
            contentAlignment = Alignment.Center
        ) {
            AnimatedPandaRobotAvatar(
                emotion = emotion,
                moodColor = auraColor,
                lookX = lookX,
                lookY = lookY,
                modifier = Modifier
                    .size(62.dp)
                    .rotate(rotationDeg * 0.65f)
            )
            if (hasAlert) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .size(10.dp)
                        .background(auraColor, CircleShape)
                        .border(1.5.dp, MaterialTheme.colorScheme.background, CircleShape)
                )
            }
        }
    }
}
