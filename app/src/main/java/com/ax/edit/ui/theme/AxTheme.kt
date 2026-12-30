package com.ax.edit.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.ax.edit.data.AnimationIntensity
import com.ax.edit.data.SyntaxTheme

private val AxDarkColorScheme = darkColorScheme(
    primary = AxDarkTextPrimary,
    onPrimary = AxDarkBackground,
    primaryContainer = AxDarkSurfaceSecondary,
    onPrimaryContainer = AxDarkTextPrimary,
    secondary = AxDarkTextSecondary,
    onSecondary = AxDarkBackground,
    secondaryContainer = AxDarkSurfaceSecondary,
    onSecondaryContainer = AxDarkTextPrimary,
    tertiary = AxDarkTextPrimary,
    onTertiary = AxDarkBackground,
    background = AxDarkBackground,
    onBackground = AxDarkTextPrimary,
    surface = AxDarkSurfacePrimary,
    onSurface = AxDarkTextPrimary,
    surfaceVariant = AxDarkSurfaceSecondary,
    onSurfaceVariant = AxDarkTextSecondary,
    surfaceContainerLowest = AxPureBlack,
    surfaceContainerLow = AxDarkBackground,
    surfaceContainer = AxDarkSurfacePrimary,
    surfaceContainerHigh = AxDarkSurfaceSecondary,
    surfaceContainerHighest = Color(0xFF262626),
    outline = AxDarkBorder,
    outlineVariant = Color(0xFF232323),
    error = AxDarkTextPrimary,
    onError = AxDarkBackground,
)

private val AxLightColorScheme = lightColorScheme(
    primary = AxLightTextPrimary,
    onPrimary = AxLightBackground,
    primaryContainer = AxLightSurfaceSecondary,
    onPrimaryContainer = AxLightTextPrimary,
    secondary = AxLightTextSecondary,
    onSecondary = AxLightBackground,
    secondaryContainer = AxLightSurfaceSecondary,
    onSecondaryContainer = AxLightTextPrimary,
    tertiary = AxLightTextPrimary,
    onTertiary = AxLightBackground,
    background = AxLightBackground,
    onBackground = AxLightTextPrimary,
    surface = AxLightSurfacePrimary,
    onSurface = AxLightTextPrimary,
    surfaceVariant = AxLightSurfaceSecondary,
    onSurfaceVariant = AxLightTextSecondary,
    surfaceContainerLowest = AxLightBackground,
    surfaceContainerLow = AxLightSurfacePrimary,
    surfaceContainer = AxLightSurfacePrimary,
    surfaceContainerHigh = AxLightSurfaceSecondary,
    surfaceContainerHighest = Color(0xFFE0E0E0),
    outline = AxLightBorder,
    outlineVariant = Color(0xFFE5E5E5),
    error = AxLightTextPrimary,
    onError = AxLightBackground,
)

data class AxExtraColors(
    val isDark: Boolean,
    val border: Color,
    val disabled: Color,
    val syntax: AxSyntaxColors,
)

val LocalAxColors = staticCompositionLocalOf {
    AxExtraColors(
        isDark = true,
        border = AxDarkBorder,
        disabled = AxDarkDisabled,
        syntax = DarkSyntaxColors,
    )
}

val AxShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(10.dp),
    large = RoundedCornerShape(14.dp),
    extraLarge = RoundedCornerShape(20.dp),
)

@Composable
fun AxEditTheme(
    darkTheme: Boolean = true,
    syntaxTheme: SyntaxTheme = SyntaxTheme.AX_VIBRANT,
    smoothModeEnabled: Boolean = true,
    animationIntensity: AnimationIntensity = AnimationIntensity.BALANCED,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) AxDarkColorScheme else AxLightColorScheme
    val syntax = syntaxColorsFor(darkTheme, syntaxTheme)
    val extraColors = if (darkTheme) {
        AxExtraColors(true, AxDarkBorder, AxDarkDisabled, syntax)
    } else {
        AxExtraColors(false, AxLightBorder, AxLightDisabled, syntax)
    }
    val motion = rememberAxMotionConfig(smoothModeEnabled, animationIntensity)

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(
        LocalAxColors provides extraColors,
        LocalAxMotion provides motion,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AxTypography,
            shapes = AxShapes,
            content = content,
        )
    }
}
