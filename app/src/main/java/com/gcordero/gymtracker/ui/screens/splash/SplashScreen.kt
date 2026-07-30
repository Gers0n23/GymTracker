package com.gcordero.gymtracker.ui.screens.splash

import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gcordero.gymtracker.ui.components.BrandWordmark
import com.gcordero.gymtracker.ui.theme.Background
import com.gcordero.gymtracker.ui.theme.PrimaryLight
import kotlinx.coroutines.delay

private const val MIN_DISPLAY_MS = 750L

@Composable
fun SplashScreen(onFinished: () -> Unit) {
    var visible by remember { mutableStateOf(false) }
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = 420, easing = EaseOutCubic),
        label = "splash_alpha"
    )
    val scale by animateFloatAsState(
        targetValue = if (visible) 1f else 0.92f,
        animationSpec = tween(durationMillis = 420, easing = EaseOutCubic),
        label = "splash_scale"
    )

    LaunchedEffect(Unit) {
        visible = true
        delay(MIN_DISPLAY_MS)
        onFinished()
    }

    Box(
        modifier = Modifier.fillMaxSize().background(Background),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.alpha(alpha).scale(scale),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            BrandWordmark(logoSize = 120.dp, wordmarkFontSize = 34.sp)
        }

        CircularProgressIndicator(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 56.dp)
                .size(22.dp)
                .alpha(alpha),
            color = PrimaryLight,
            strokeWidth = 2.dp
        )
    }
}
