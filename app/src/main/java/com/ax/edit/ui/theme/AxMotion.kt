package com.ax.edit.ui.theme

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import com.ax.edit.data.AnimationIntensity

/**
 * Lightweight motion configuration for Ax-Edit Smooth Mode.
 *
 * Respects:
 * - User's Smooth Mode ON/OFF toggle
 * - Animation intensity (SUBTLE / BALANCED)
 * - Android system Reduce Motion (Settings.Global.ANIMATOR_DURATION_SCALE == 0f)
 *
 * Typing, cursor movement, and IME input are NEVER delayed by motion specs.
 */
data class AxMotionConfig(
    val enabled: Boolean,
    val intensity: AnimationIntensity,
    val systemReducedMotion: Boolean,
) {
    val active: Boolean get() = enabled && !systemReducedMotion

    val shortMs: Int
        get() = when {
            !active -> 0
            intensity == AnimationIntensity.SUBTLE -> 110
            else -> 160
        }

    val mediumMs: Int
        get() = when {
            !active -> 0
            intensity == AnimationIntensity.SUBTLE -> 150
            else -> 230
        }

    val slideFraction: Float
        get() = when {
            !active -> 0f
            intensity == AnimationIntensity.SUBTLE -> 0.03f
            else -> 0.06f
        }

    fun <T> shortTween(): TweenSpec<T> = if (active) {
        tween(durationMillis = shortMs, easing = FastOutSlowInEasing)
    } else {
        tween(durationMillis = 0)
    }

    fun <T> mediumSpec() = if (active) {
        tween<T>(durationMillis = mediumMs, easing = FastOutSlowInEasing)
    } else {
        snap<T>()
    }

    companion object {
        fun compute(
            smoothModeEnabled: Boolean,
            intensity: AnimationIntensity,
            animatorDurationScale: Float,
        ): AxMotionConfig = AxMotionConfig(
            enabled = smoothModeEnabled,
            intensity = intensity,
            systemReducedMotion = animatorDurationScale <= 0f,
        )
    }
}

val LocalAxMotion = staticCompositionLocalOf {
    AxMotionConfig(enabled = true, intensity = AnimationIntensity.BALANCED, systemReducedMotion = false)
}

@Composable
fun rememberAxMotionConfig(
    smoothModeEnabled: Boolean,
    intensity: AnimationIntensity,
): AxMotionConfig {
    val context = LocalContext.current
    val scale = remember(context) { readAnimatorDurationScale(context) }
    return remember(smoothModeEnabled, intensity, scale) {
        AxMotionConfig.compute(smoothModeEnabled, intensity, scale)
    }
}

private fun readAnimatorDurationScale(context: Context): Float {
    return runCatching {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        )
    }.getOrDefault(1f)
}
