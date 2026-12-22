package com.codesun.sungrab.presentation.components

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codesun.sungrab.presentation.theme.LocalSunGrabColors

data class GlassNavDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val contentDescription: String,
    val testTag: String,
    val badgeCount: Int = 0
)

/**
 * iOS-inspired floating frosted glass bottom navigation bar.
 * Layers a translucent tinted surface, top-to-bottom specular highlight,
 * crisp 1.dp rim stroke, ambient shadow, and spring-animated active pill.
 * Respects system navigation bar insets on gesture and 3-button Android devices.
 */
@Composable
fun GlassBottomBar(
    destinations: List<GlassNavDestination>,
    currentRoute: String,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val extra = LocalSunGrabColors.current
    val pillShape = RoundedCornerShape(32.dp)

    val glassBrush = if (extra.isDark) {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xD9201930),
                Color(0xCC110D1B)
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xEBFFFFFF),
                Color(0xDCF6F3FC)
            )
        )
    }

    val rimBrush = if (extra.isDark) {
        Brush.verticalGradient(
            colors = listOf(
                Color(0x47FFFFFF),
                Color(0x14FFFFFF),
                Color(0x2E9875FF)
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xFFFFFFFF),
                Color(0xCCDDD6EA),
                Color(0xFFE7E2F2)
            )
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        val shadowElevation = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) 16.dp else 8.dp
        Box(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .shadow(
                    elevation = shadowElevation,
                    shape = pillShape,
                    ambientColor = if (extra.isDark) Color(0x99000000) else Color(0x337047E8),
                    spotColor = if (extra.isDark) Color(0xCC000000) else Color(0x267047E8)
                )
                .clip(pillShape)
                .background(brush = glassBrush, shape = pillShape)
                .border(width = 1.dp, brush = rimBrush, shape = pillShape)
                .padding(horizontal = 6.dp, vertical = 6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                destinations.forEach { dest ->
                    val isSelected = currentRoute == dest.route
                    GlassBarItem(
                        destination = dest,
                        isSelected = isSelected,
                        onClick = { onNavigate(dest.route) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun GlassBarItem(
    destination: GlassNavDestination,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extra = LocalSunGrabColors.current
    val itemShape = RoundedCornerShape(24.dp)

    val containerColor by animateColorAsState(
        targetValue = if (isSelected) extra.glassActivePill else Color.Transparent,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "nav_pill_bg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (isSelected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "nav_pill_fg"
    )
    val iconScale by animateFloatAsState(
        targetValue = if (isSelected) 1.08f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "nav_icon_scale"
    )

    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .height(54.dp)
            .clip(itemShape)
            .background(color = containerColor, shape = itemShape)
            .border(
                width = if (isSelected) 0.75.dp else 0.dp,
                color = if (isSelected) {
                    MaterialTheme.colorScheme.primary.copy(alpha = if (extra.isDark) 0.35f else 0.22f)
                } else {
                    Color.Transparent
                },
                shape = itemShape
            )
            .semantics { selected = isSelected }
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = MaterialTheme.colorScheme.primary),
                role = Role.Tab,
                onClick = onClick
            )
            .testTag(destination.testTag),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 4.dp)
        ) {
            Box(contentAlignment = Alignment.TopEnd) {
                Icon(
                    imageVector = if (isSelected) destination.selectedIcon else destination.unselectedIcon,
                    contentDescription = destination.contentDescription,
                    tint = contentColor,
                    modifier = Modifier
                        .size(21.dp)
                        .scale(iconScale)
                )
                if (destination.badgeCount > 0) {
                    Surface(
                        color = MaterialTheme.colorScheme.primary,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.padding(start = 14.dp)
                    ) {
                        Text(
                            text = if (destination.badgeCount > 9) "9+" else "${destination.badgeCount}",
                            color = MaterialTheme.colorScheme.onPrimary,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 3.5.dp, vertical = 0.5.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = destination.label,
                color = contentColor,
                fontSize = 10.sp,
                lineHeight = 12.sp,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
