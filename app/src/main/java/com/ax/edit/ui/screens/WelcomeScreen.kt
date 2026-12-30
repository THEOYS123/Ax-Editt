package com.ax.edit.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ax.edit.ui.components.AxLogo
import com.ax.edit.ui.theme.InterFontFamily
import com.ax.edit.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Opening screen shown on every fresh app launch (not replayed on rotation/recomposition).
 * - Pitch black #000000 background
 * - Crisp white original Ax-Edit logo with subtle fade-in + scale
 * - "Ax-Edit" + "Welcome To Ax-Edit"
 * - Exact 2000ms display duration, no fake progress bar or spinner
 * - Never resets user data, saved tabs, or preferences
 */
@Composable
fun WelcomeScreen(
    animate: Boolean = true,
    onComplete: () -> Unit,
) {
    val logoAlpha = remember { Animatable(if (animate) 0f else 1f) }
    val logoScale = remember { Animatable(if (animate) 0.88f else 1f) }
    val textAlpha = remember { Animatable(if (animate) 0f else 1f) }

    LaunchedEffect(Unit) {
        if (animate) {
            launch {
                logoAlpha.animateTo(1f, tween(durationMillis = 550, easing = FastOutSlowInEasing))
            }
            launch {
                logoScale.animateTo(1f, tween(durationMillis = 650, easing = FastOutSlowInEasing))
            }
            launch {
                delay(250)
                textAlpha.animateTo(1f, tween(durationMillis = 500, easing = FastOutSlowInEasing))
            }
            delay(2000L)
        } else {
            delay(650L)
        }
        onComplete()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF000000))
            .testTag("welcome_screen"),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(32.dp),
        ) {
            AxLogo(
                width = 128.dp,
                height = 68.dp,
                tint = Color(0xFFFFFFFF),
                modifier = Modifier
                    .scale(logoScale.value)
                    .alpha(logoAlpha.value),
            )
            Spacer(Modifier.height(22.dp))
            Text(
                text = "Ax-Edit",
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 30.sp,
                letterSpacing = (-0.5).sp,
                color = Color(0xFFFFFFFF),
                modifier = Modifier.alpha(textAlpha.value),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Welcome To Ax-Edit",
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 13.sp,
                letterSpacing = 0.8.sp,
                color = Color(0xFFA6A6A6),
                modifier = Modifier.alpha(textAlpha.value),
            )
        }
    }
}
