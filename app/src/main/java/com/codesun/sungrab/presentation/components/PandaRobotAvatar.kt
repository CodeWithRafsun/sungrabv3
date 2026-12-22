package com.codesun.sungrab.presentation.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import com.codesun.sungrab.presentation.theme.LocalReduceMotion
import kotlinx.coroutines.delay
import kotlin.math.sin
import kotlin.random.Random

enum class PandaEmotion {
    HAPPY,
    WAVING,
    EXCITED,
    ALERT,
    WORKING,
    SAD
}

/**
 * Built-in animated Panda Robot ("SunBot") rendered with Jetpack Compose Canvas.
 * Supports automatic blinking, waving arms/paws, expressive emotions, glowing mood antenna,
 * and accelerometer-driven eye tracking.
 */
@Composable
fun AnimatedPandaRobotAvatar(
    emotion: PandaEmotion,
    moodColor: Color,
    lookX: Float = 0f,
    lookY: Float = 0f,
    modifier: Modifier = Modifier
) {
    val reduceMotion = LocalReduceMotion.current

    // Natural periodic eye blink (occasional cute double-blink)
    var blinkTarget by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(reduceMotion, emotion) {
        if (reduceMotion) {
            blinkTarget = 0f
            return@LaunchedEffect
        }
        while (true) {
            delay(Random.nextLong(2400L, 4200L))
            blinkTarget = 1f
            delay(115L)
            blinkTarget = 0f
            if (Random.nextFloat() < 0.25f) {
                delay(150L)
                blinkTarget = 1f
                delay(100L)
                blinkTarget = 0f
            }
        }
    }
    val blink by animateFloatAsState(
        targetValue = if (reduceMotion) 0f else blinkTarget,
        animationSpec = tween(durationMillis = 75),
        label = "robot_blink"
    )

    val loop = rememberInfiniteTransition(label = "panda_robot_motion")
    val waveCycle by loop.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 360, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "robot_wave"
    )
    val fastWaveCycle by loop.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 190, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "robot_fast_wave"
    )
    val scanCycle by loop.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "robot_scan"
    )
    val antennaGlow by loop.animateFloat(
        initialValue = 0.55f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "robot_antenna_glow"
    )

    val smoothLookX by animateFloatAsState(
        targetValue = lookX.coerceIn(-1f, 1f),
        animationSpec = spring(stiffness = 180f),
        label = "robot_look_x"
    )
    val smoothLookY by animateFloatAsState(
        targetValue = lookY.coerceIn(-1f, 1f),
        animationSpec = spring(stiffness = 180f),
        label = "robot_look_y"
    )

    val activeWave = if (reduceMotion) 0f else waveCycle
    val activeFastWave = if (reduceMotion) 0f else fastWaveCycle
    val activeScan = if (reduceMotion) 0f else scanCycle
    val glowAlpha = if (reduceMotion) 0.9f else antennaGlow

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f

        val purpleDark = Color(0xFF5D33D9)
        val purpleLight = Color(0xFFA782FF)
        val earBrush = Brush.verticalGradient(listOf(purpleLight, purpleDark))
        val bodyShellLight = Color(0xFFFAF8FF)
        val bodyShellShade = Color(0xFFE7E0F6)
        val shellBrush = Brush.verticalGradient(listOf(bodyShellLight, bodyShellShade))
        val visorColor = Color(0xFF140F24)
        val rimStroke = Color(0x385D33D9)
        val cheekColor = Color(0x99FF82B2)

        // Subtle head/ear tilt on emotions
        val earDroop = if (emotion == PandaEmotion.SAD) h * 0.03f else 0f
        val earWiggle = when (emotion) {
            PandaEmotion.EXCITED -> activeFastWave * 6f
            PandaEmotion.WAVING -> activeWave * 3f
            else -> 0f
        }

        // Ground shadow
        drawOval(
            color = Color(0x28000000),
            topLeft = Offset(cx - w * 0.25f, h * 0.90f),
            size = Size(w * 0.50f, h * 0.08f)
        )

        // --- Antenna ---
        val antennaBaseY = h * 0.21f
        val antennaTopY = h * 0.085f
        val antennaSway = when (emotion) {
            PandaEmotion.EXCITED -> activeFastWave * w * 0.045f
            PandaEmotion.WAVING -> activeWave * w * 0.025f
            else -> smoothLookX * w * 0.015f
        }
        drawLine(
            color = Color(0xFF7B57E8),
            start = Offset(cx, antennaBaseY),
            end = Offset(cx + antennaSway, antennaTopY),
            strokeWidth = w * 0.034f,
            cap = StrokeCap.Round
        )
        // Outer glow halo
        drawCircle(
            color = moodColor.copy(alpha = 0.34f * glowAlpha),
            radius = w * 0.082f,
            center = Offset(cx + antennaSway, antennaTopY)
        )
        // Tip orb
        drawCircle(
            color = moodColor,
            radius = w * 0.048f,
            center = Offset(cx + antennaSway, antennaTopY)
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.85f),
            radius = w * 0.018f,
            center = Offset(cx + antennaSway - w * 0.014f, antennaTopY - w * 0.014f)
        )

        // --- Ears (behind head) ---
        val earRadius = w * 0.135f
        val leftEarCenter = Offset(cx - w * 0.255f, h * 0.25f + earDroop)
        val rightEarCenter = Offset(cx + w * 0.255f, h * 0.25f + earDroop)
        rotate(degrees = earWiggle, pivot = leftEarCenter) {
            drawCircle(brush = earBrush, radius = earRadius, center = leftEarCenter)
            drawCircle(color = Color(0xFF2B1C54), radius = earRadius * 0.56f, center = leftEarCenter)
        }
        rotate(degrees = -earWiggle, pivot = rightEarCenter) {
            drawCircle(brush = earBrush, radius = earRadius, center = rightEarCenter)
            drawCircle(color = Color(0xFF2B1C54), radius = earRadius * 0.56f, center = rightEarCenter)
        }

        // --- Articulated Arms / Paws (behind torso rim) ---
        val shoulderY = h * 0.72f
        val pawW = w * 0.135f
        val pawH = h * 0.21f

        // Left arm
        val leftShoulder = Offset(cx - w * 0.22f, shoulderY)
        val leftAngle = when (emotion) {
            PandaEmotion.EXCITED -> 132f + activeFastWave * 28f
            PandaEmotion.SAD -> -10f
            else -> 18f + activeWave * 5f
        }
        rotate(degrees = leftAngle, pivot = leftShoulder) {
            drawRoundRect(
                brush = earBrush,
                topLeft = Offset(leftShoulder.x - pawW * 0.7f, leftShoulder.y - pawH * 0.18f),
                size = Size(pawW, pawH),
                cornerRadius = CornerRadius(pawW * 0.5f, pawW * 0.5f)
            )
            // Paw highlight pad
            drawCircle(
                color = Color(0x55FFFFFF),
                radius = pawW * 0.22f,
                center = Offset(leftShoulder.x - pawW * 0.2f, leftShoulder.y + pawH * 0.62f)
            )
        }

        // Right arm (main waving hand!)
        val rightShoulder = Offset(cx + w * 0.22f, shoulderY)
        val rightAngle = when (emotion) {
            PandaEmotion.WAVING -> -128f + activeWave * 28f
            PandaEmotion.EXCITED -> -132f - activeFastWave * 28f
            PandaEmotion.ALERT -> -116f + activeWave * 16f
            PandaEmotion.SAD -> 12f
            PandaEmotion.WORKING -> -26f + activeWave * 6f
            PandaEmotion.HAPPY -> -22f + activeWave * 7f
        }
        rotate(degrees = rightAngle, pivot = rightShoulder) {
            drawRoundRect(
                brush = earBrush,
                topLeft = Offset(rightShoulder.x - pawW * 0.3f, rightShoulder.y - pawH * 0.18f),
                size = Size(pawW, pawH),
                cornerRadius = CornerRadius(pawW * 0.5f, pawW * 0.5f)
            )
            drawCircle(
                color = Color(0x55FFFFFF),
                radius = pawW * 0.22f,
                center = Offset(rightShoulder.x + pawW * 0.2f, rightShoulder.y + pawH * 0.62f)
            )
        }

        // --- Torso ---
        val torsoW = w * 0.44f
        val torsoH = h * 0.26f
        val torsoTop = h * 0.655f
        drawRoundRect(
            brush = shellBrush,
            topLeft = Offset(cx - torsoW * 0.5f, torsoTop),
            size = Size(torsoW, torsoH),
            cornerRadius = CornerRadius(torsoW * 0.42f, torsoW * 0.42f)
        )
        drawRoundRect(
            color = rimStroke,
            topLeft = Offset(cx - torsoW * 0.5f, torsoTop),
            size = Size(torsoW, torsoH),
            cornerRadius = CornerRadius(torsoW * 0.42f, torsoW * 0.42f),
            style = Stroke(width = w * 0.018f)
        )
        // Little belly screen / chest status LED
        drawCircle(
            color = moodColor.copy(alpha = 0.25f * glowAlpha),
            radius = w * 0.07f,
            center = Offset(cx, torsoTop + torsoH * 0.54f)
        )
        drawCircle(
            color = moodColor,
            radius = w * 0.036f,
            center = Offset(cx, torsoTop + torsoH * 0.54f)
        )

        // --- Panda Head ---
        val headW = w * 0.68f
        val headH = h * 0.50f
        val headLeft = cx - headW * 0.5f
        val headTop = h * 0.205f
        drawRoundRect(
            brush = shellBrush,
            topLeft = Offset(headLeft, headTop),
            size = Size(headW, headH),
            cornerRadius = CornerRadius(headH * 0.50f, headH * 0.50f)
        )
        drawRoundRect(
            color = rimStroke,
            topLeft = Offset(headLeft, headTop),
            size = Size(headW, headH),
            cornerRadius = CornerRadius(headH * 0.50f, headH * 0.50f),
            style = Stroke(width = w * 0.02f)
        )

        // Soft glossy head highlight
        drawOval(
            color = Color.White.copy(alpha = 0.7f),
            topLeft = Offset(headLeft + headW * 0.16f, headTop + headH * 0.06f),
            size = Size(headW * 0.36f, headH * 0.12f)
        )

        // --- Dark OLED Robot Visor ---
        val visorW = headW * 0.80f
        val visorH = headH * 0.62f
        val visorLeft = cx - visorW * 0.5f
        val visorTop = headTop + headH * 0.20f
        drawRoundRect(
            color = visorColor,
            topLeft = Offset(visorLeft, visorTop),
            size = Size(visorW, visorH),
            cornerRadius = CornerRadius(visorH * 0.44f, visorH * 0.44f)
        )
        // Subtle inner purple rim glow on visor
        drawRoundRect(
            color = moodColor.copy(alpha = 0.28f),
            topLeft = Offset(visorLeft, visorTop),
            size = Size(visorW, visorH),
            cornerRadius = CornerRadius(visorH * 0.44f, visorH * 0.44f),
            style = Stroke(width = w * 0.015f)
        )

        // --- Eyes & Emotions (with sensor parallax + blinking) ---
        val lookOffsetX = when (emotion) {
            PandaEmotion.WORKING -> activeScan * visorW * 0.07f
            else -> smoothLookX * visorW * 0.065f
        }
        val lookOffsetY = smoothLookY * visorH * 0.055f

        val eyeY = visorTop + visorH * 0.46f + lookOffsetY
        val eyeSpacing = visorW * 0.23f
        val leftEyeCenter = Offset(cx - eyeSpacing + lookOffsetX, eyeY)
        val rightEyeCenter = Offset(cx + eyeSpacing + lookOffsetX, eyeY)
        val eyeColor = when (emotion) {
            PandaEmotion.ALERT -> Color(0xFFFFC15E)
            PandaEmotion.WORKING -> Color(0xFF6EF2B5)
            PandaEmotion.SAD -> Color(0xFFFF9098)
            PandaEmotion.EXCITED -> Color(0xFFE7CCFF)
            else -> Color(0xFFD9C7FF)
        }

        val eyeOpenScale = (1f - blink).coerceIn(0.08f, 1f)

        when (emotion) {
            PandaEmotion.WAVING -> {
                // Joyful arched ^ ^ eyes
                drawHappyArchEye(leftEyeCenter, visorW * 0.11f, eyeColor, w * 0.032f)
                drawHappyArchEye(rightEyeCenter, visorW * 0.11f, eyeColor, w * 0.032f)
            }
            PandaEmotion.EXCITED -> {
                // Sparkly 4-point star eyes
                drawStarEye(leftEyeCenter, visorW * 0.105f, eyeColor)
                drawStarEye(rightEyeCenter, visorW * 0.105f, eyeColor)
            }
            PandaEmotion.SAD -> {
                // Soft droopy eyes + sad eyebrows
                drawBlinkingOvalEye(leftEyeCenter, visorW * 0.078f, visorH * 0.16f * eyeOpenScale, eyeColor)
                drawBlinkingOvalEye(rightEyeCenter, visorW * 0.078f, visorH * 0.16f * eyeOpenScale, eyeColor)
                drawLine(
                    color = eyeColor.copy(alpha = 0.85f),
                    start = Offset(leftEyeCenter.x - visorW * 0.08f, leftEyeCenter.y - visorH * 0.15f),
                    end = Offset(leftEyeCenter.x + visorW * 0.06f, leftEyeCenter.y - visorH * 0.22f),
                    strokeWidth = w * 0.022f,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = eyeColor.copy(alpha = 0.85f),
                    start = Offset(rightEyeCenter.x - visorW * 0.06f, rightEyeCenter.y - visorH * 0.22f),
                    end = Offset(rightEyeCenter.x + visorW * 0.08f, rightEyeCenter.y - visorH * 0.15f),
                    strokeWidth = w * 0.022f,
                    cap = StrokeCap.Round
                )
            }
            PandaEmotion.ALERT -> {
                // Alert round eyes + raised brows
                drawBlinkingOvalEye(leftEyeCenter, visorW * 0.088f, visorH * 0.20f * eyeOpenScale, eyeColor)
                drawBlinkingOvalEye(rightEyeCenter, visorW * 0.088f, visorH * 0.20f * eyeOpenScale, eyeColor)
                drawLine(
                    color = eyeColor,
                    start = Offset(leftEyeCenter.x - visorW * 0.08f, leftEyeCenter.y - visorH * 0.24f),
                    end = Offset(leftEyeCenter.x + visorW * 0.06f, rightEyeCenter.y - visorH * 0.18f),
                    strokeWidth = w * 0.022f,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = eyeColor,
                    start = Offset(rightEyeCenter.x - visorW * 0.06f, rightEyeCenter.y - visorH * 0.18f),
                    end = Offset(rightEyeCenter.x + visorW * 0.08f, rightEyeCenter.y - visorH * 0.24f),
                    strokeWidth = w * 0.022f,
                    cap = StrokeCap.Round
                )
            }
            PandaEmotion.WORKING -> {
                // Focused glowing scanner pill eyes
                val pillW = visorW * 0.145f
                val pillH = visorH * 0.18f * eyeOpenScale
                drawRoundRect(
                    color = eyeColor,
                    topLeft = Offset(leftEyeCenter.x - pillW * 0.5f, leftEyeCenter.y - pillH * 0.5f),
                    size = Size(pillW, pillH),
                    cornerRadius = CornerRadius(pillH * 0.5f, pillH * 0.5f)
                )
                drawRoundRect(
                    color = eyeColor,
                    topLeft = Offset(rightEyeCenter.x - pillW * 0.5f, rightEyeCenter.y - pillH * 0.5f),
                    size = Size(pillW, pillH),
                    cornerRadius = CornerRadius(pillH * 0.5f, pillH * 0.5f)
                )
            }
            PandaEmotion.HAPPY -> {
                // Classic adorable blinking glowing panda-robot eyes
                drawBlinkingOvalEye(leftEyeCenter, visorW * 0.088f, visorH * 0.19f * eyeOpenScale, eyeColor)
                drawBlinkingOvalEye(rightEyeCenter, visorW * 0.088f, visorH * 0.19f * eyeOpenScale, eyeColor)
            }
        }

        // Cute pink blush cheeks (hidden only when sad)
        if (emotion != PandaEmotion.SAD) {
            val cheekY = visorTop + visorH * 0.72f
            drawOval(
                color = cheekColor,
                topLeft = Offset(cx - visorW * 0.36f, cheekY - visorH * 0.06f),
                size = Size(visorW * 0.14f, visorH * 0.11f)
            )
            drawOval(
                color = cheekColor,
                topLeft = Offset(cx + visorW * 0.22f, cheekY - visorH * 0.06f),
                size = Size(visorW * 0.14f, visorH * 0.11f)
            )
        }

        // Mouth matching emotion
        val mouthY = visorTop + visorH * 0.76f
        val mouthPath = Path()
        when (emotion) {
            PandaEmotion.EXCITED -> {
                // Open happy D-smile
                mouthPath.moveTo(cx - visorW * 0.09f + lookOffsetX * 0.4f, mouthY - visorH * 0.02f)
                mouthPath.quadraticTo(
                    cx + lookOffsetX * 0.4f,
                    mouthY + visorH * 0.17f,
                    cx + visorW * 0.09f + lookOffsetX * 0.4f,
                    mouthY - visorH * 0.02f
                )
                mouthPath.close()
                drawPath(path = mouthPath, color = eyeColor)
            }
            PandaEmotion.SAD -> {
                mouthPath.moveTo(cx - visorW * 0.08f, mouthY + visorH * 0.05f)
                mouthPath.quadraticTo(cx, mouthY - visorH * 0.06f, cx + visorW * 0.08f, mouthY + visorH * 0.05f)
                drawPath(
                    path = mouthPath,
                    color = eyeColor,
                    style = Stroke(width = w * 0.024f, cap = StrokeCap.Round)
                )
            }
            PandaEmotion.ALERT -> {
                drawCircle(
                    color = eyeColor,
                    radius = w * 0.025f,
                    center = Offset(cx + lookOffsetX * 0.4f, mouthY + visorH * 0.02f)
                )
            }
            else -> {
                val smileDepth = if (emotion == PandaEmotion.WAVING) visorH * 0.12f else visorH * 0.08f
                mouthPath.moveTo(cx - visorW * 0.085f + lookOffsetX * 0.4f, mouthY)
                mouthPath.quadraticTo(
                    cx + lookOffsetX * 0.4f,
                    mouthY + smileDepth + (if (emotion == PandaEmotion.WORKING) sin(activeScan * 1.5f) * 1.5f else 0f),
                    cx + visorW * 0.085f + lookOffsetX * 0.4f,
                    mouthY
                )
                drawPath(
                    path = mouthPath,
                    color = eyeColor,
                    style = Stroke(width = w * 0.024f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
        }
    }
}

private fun DrawScope.drawBlinkingOvalEye(
    center: Offset,
    radiusX: Float,
    radiusY: Float,
    color: Color
) {
    drawOval(
        color = color,
        topLeft = Offset(center.x - radiusX, center.y - radiusY),
        size = Size(radiusX * 2f, radiusY * 2f)
    )
    // Cute white eye sparkle when eye is open
    if (radiusY > radiusX * 0.55f) {
        drawCircle(
            color = Color.White,
            radius = radiusX * 0.34f,
            center = Offset(center.x - radiusX * 0.28f, center.y - radiusY * 0.28f)
        )
    }
}

private fun DrawScope.drawHappyArchEye(
    center: Offset,
    halfWidth: Float,
    color: Color,
    strokeWidth: Float
) {
    val path = Path().apply {
        moveTo(center.x - halfWidth, center.y + halfWidth * 0.25f)
        quadraticTo(center.x, center.y - halfWidth * 0.95f, center.x + halfWidth, center.y + halfWidth * 0.25f)
    }
    drawPath(
        path = path,
        color = color,
        style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
}

private fun DrawScope.drawStarEye(
    center: Offset,
    radius: Float,
    color: Color
) {
    val inner = radius * 0.36f
    val path = Path().apply {
        moveTo(center.x, center.y - radius)
        lineTo(center.x + inner, center.y - inner)
        lineTo(center.x + radius, center.y)
        lineTo(center.x + inner, center.y + inner)
        lineTo(center.x, center.y + radius)
        lineTo(center.x - inner, center.y + inner)
        lineTo(center.x - radius, center.y)
        lineTo(center.x - inner, center.y - inner)
        close()
    }
    drawPath(path = path, color = color)
    drawCircle(color = Color.White, radius = inner * 0.65f, center = center)
}
