package com.codesun.sungrab.presentation.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.StartOffsetType
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codesun.sungrab.presentation.theme.LocalReduceMotion
import com.codesun.sungrab.presentation.theme.PlusJakartaSans

/**
 * Signature SunGrab bouncing-dots loading indicator used across URL analysis,
 * playlist parsing, engine update checks, and initialization states.
 */
@Composable
fun BouncingDotsIndicator(
    modifier: Modifier = Modifier,
    dotSize: Dp = 8.dp,
    dotSpacing: Dp = 6.dp,
    bounceHeight: Dp = 7.dp,
    color: Color = MaterialTheme.colorScheme.primary
) {
    val reduceMotion = LocalReduceMotion.current
    val dotCount = 3

    if (reduceMotion) {
        Row(
            modifier = modifier.testTag("bouncing_dots_loader"),
            horizontalArrangement = Arrangement.spacedBy(dotSpacing),
            verticalAlignment = Alignment.CenterVertically
        ) {
            repeat(dotCount) {
                Box(
                    modifier = Modifier
                        .size(dotSize)
                        .background(color = color, shape = CircleShape)
                )
            }
        }
        return
    }

    val transition = rememberInfiniteTransition(label = "bouncing_dots_transition")

    Row(
        modifier = modifier.testTag("bouncing_dots_loader"),
        horizontalArrangement = Arrangement.spacedBy(dotSpacing),
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(dotCount) { index ->
            val phase by transition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(
                        durationMillis = 520,
                        delayMillis = index * 140,
                        easing = FastOutSlowInEasing
                    ),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "dot_phase_$index"
            )
            val yOffset = -(bounceHeight.value * phase).dp
            val scale = 0.85f + (0.28f * phase)
            val alpha = 0.45f + (0.55f * phase)

            Box(
                modifier = Modifier
                    .offset(y = yOffset)
                    .scale(scale)
                    .alpha(alpha)
                    .size(dotSize)
                    .background(color = color, shape = CircleShape)
            )
        }
    }
}

@Composable
fun BouncingDotsLoadingBlock(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(vertical = 24.dp, horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        BouncingDotsIndicator(
            dotSize = 10.dp,
            dotSpacing = 8.dp,
            bounceHeight = 9.dp
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onBackground
        )
        if (!subtitle.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * Full-screen startup loader displaying wave-bouncing "S U N G R A B" typography
 * while DataStore loads persisted preferences (prevents flashing onboarding on launch).
 */
@Composable
fun SunGrabBouncingSplash(
    modifier: Modifier = Modifier
) {
    val letters = listOf('S', 'U', 'N', 'G', 'R', 'A', 'B')
    val transition = rememberInfiniteTransition(label = "sungrab_splash_wave")
    val baseTextColor = MaterialTheme.colorScheme.onBackground
    val accentColor = MaterialTheme.colorScheme.primary

    Surface(
        modifier = modifier
            .fillMaxSize()
            .testTag("sungrab_splash_loader"),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                letters.forEachIndexed { index, ch ->
                    val phase by transition.animateFloat(
                        initialValue = 0f,
                        targetValue = 1f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(
                                durationMillis = 560,
                                easing = FastOutSlowInEasing
                            ),
                            repeatMode = RepeatMode.Reverse,
                            initialStartOffset = StartOffset(
                                offsetMillis = index * 95,
                                offsetType = StartOffsetType.FastForward
                            )
                        ),
                        label = "splash_letter_$index"
                    )
                    val yOffset = (-12f * phase).dp
                    val letterScale = 0.94f + (0.14f * phase)
                    val letterColor = lerp(baseTextColor, accentColor, phase * 0.85f)

                    Text(
                        text = ch.toString(),
                        fontFamily = PlusJakartaSans,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 36.sp,
                        letterSpacing = 2.sp,
                        color = letterColor,
                        modifier = Modifier
                            .offset(y = yOffset)
                            .scale(letterScale)
                            .alpha(0.62f + 0.38f * phase)
                    )
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "Download media. Your way.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                letterSpacing = 0.4.sp
            )
            Spacer(modifier = Modifier.height(26.dp))
            BouncingDotsIndicator(
                dotSize = 7.dp,
                dotSpacing = 7.dp,
                bounceHeight = 6.dp
            )
        }
    }
}
