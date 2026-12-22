package com.codesun.sungrab.presentation.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.codesun.sungrab.domain.model.ThemeMode

@Immutable
data class SunGrabExtraColors(
    val border: Color,
    val success: Color,
    val successContainer: Color,
    val warning: Color,
    val errorContainer: Color,
    val glassSurface: Color,
    val glassBorder: Color,
    val glassHighlight: Color,
    val glassActivePill: Color,
    val surfaceElevated: Color,
    val isDark: Boolean
)

val LocalSunGrabColors = staticCompositionLocalOf {
    SunGrabExtraColors(
        border = LightBorder,
        success = LightSuccess,
        successContainer = LightSuccessContainer,
        warning = LightWarning,
        errorContainer = LightErrorContainer,
        glassSurface = Color(0xCCFFFFFF),
        glassBorder = Color(0x80FFFFFF),
        glassHighlight = Color(0xFFEAE6F2),
        glassActivePill = Color(0x227047E8),
        surfaceElevated = LightSurfaceElevated,
        isDark = false
    )
}

val LocalCompactMode = staticCompositionLocalOf { false }
val LocalReduceMotion = staticCompositionLocalOf { false }

private val LightColorScheme = lightColorScheme(
    primary = LightAccentPrimary,
    onPrimary = Color.White,
    primaryContainer = LightAccentContainer,
    onPrimaryContainer = LightAccentPrimary,
    secondary = LightAccentSecondary,
    onSecondary = Color.White,
    secondaryContainer = LightSurfaceSecondary,
    onSecondaryContainer = LightTextPrimary,
    background = LightBackground,
    onBackground = LightTextPrimary,
    surface = LightBackground,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceSecondary,
    onSurfaceVariant = LightTextSecondary,
    surfaceContainerLowest = LightBackground,
    surfaceContainerLow = LightSurfaceSecondary,
    surfaceContainer = LightSurfaceSecondary,
    surfaceContainerHigh = Color(0xFFF1EEF8),
    surfaceContainerHighest = Color(0xFFEAE6F2),
    outline = LightBorder,
    outlineVariant = LightBorder,
    error = LightError,
    onError = Color.White,
    errorContainer = LightErrorContainer,
    onErrorContainer = LightError
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkAccentPrimary,
    onPrimary = Color(0xFF140B29),
    primaryContainer = DarkAccentContainer,
    onPrimaryContainer = DarkAccentPrimary,
    secondary = DarkAccentSecondary,
    onSecondary = Color.White,
    secondaryContainer = DarkSurfaceSecondary,
    onSecondaryContainer = DarkTextPrimary,
    background = DarkBackground,
    onBackground = DarkTextPrimary,
    surface = DarkBackground,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceSecondary,
    onSurfaceVariant = DarkTextSecondary,
    surfaceContainerLowest = DarkBackground,
    surfaceContainerLow = DarkSurfaceSecondary,
    surfaceContainer = DarkSurfaceSecondary,
    surfaceContainerHigh = DarkSurfaceElevated,
    surfaceContainerHighest = Color(0xFF211A2E),
    outline = DarkBorder,
    outlineVariant = DarkBorder,
    error = DarkError,
    onError = Color(0xFF2B070B),
    errorContainer = DarkErrorContainer,
    onErrorContainer = DarkError
)

val SunGrabShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun SunGrabTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    fontScaleMultiplier: Float = 1.0f,
    compactLayout: Boolean = false,
    reduceMotion: Boolean = false,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> systemDark
    }

    val colorScheme = if (useDark) DarkColorScheme else LightColorScheme
    val extraColors = if (useDark) {
        SunGrabExtraColors(
            border = DarkBorder,
            success = DarkSuccess,
            successContainer = DarkSuccessContainer,
            warning = DarkWarning,
            errorContainer = DarkErrorContainer,
            glassSurface = Color(0xB814101E),
            glassBorder = Color(0x38FFFFFF),
            glassHighlight = Color(0x1EFFFFFF),
            glassActivePill = Color(0x339875FF),
            surfaceElevated = DarkSurfaceElevated,
            isDark = true
        )
    } else {
        SunGrabExtraColors(
            border = LightBorder,
            success = LightSuccess,
            successContainer = LightSuccessContainer,
            warning = LightWarning,
            errorContainer = LightErrorContainer,
            glassSurface = Color(0xD8FBF9FF),
            glassBorder = Color(0xE6FFFFFF),
            glassHighlight = Color(0xFFE5DFEE),
            glassActivePill = Color(0x1E7047E8),
            surfaceElevated = LightSurfaceElevated,
            isDark = false
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !useDark
                    isAppearanceLightNavigationBars = !useDark
                }
            }
        }
    }

    CompositionLocalProvider(
        LocalSunGrabColors provides extraColors,
        LocalCompactMode provides compactLayout,
        LocalReduceMotion provides reduceMotion
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = buildSunGrabTypography(fontScaleMultiplier),
            shapes = SunGrabShapes,
            content = content
        )
    }
}
