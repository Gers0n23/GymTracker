package com.gcordero.gymtracker.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gcordero.gymtracker.R
import com.gcordero.gymtracker.ui.theme.PrimaryLight
import com.gcordero.gymtracker.ui.theme.Secondary
import com.gcordero.gymtracker.ui.theme.SpaceGrotesk

/**
 * Logo oficial de GymTracker + wordmark, apilados verticalmente. Reutilizado en
 * la pantalla de carga (Splash) y en Login para mantener una sola fuente de verdad
 * de la marca (tipografía SpaceGrotesk con degradado indigo -> cyan).
 */
@Composable
fun BrandWordmark(
    modifier: Modifier = Modifier,
    logoSize: Dp = 96.dp,
    wordmarkFontSize: TextUnit = 30.sp,
    spacing: Dp = 16.dp,
    showWordmark: Boolean = true
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(spacing)
    ) {
        Image(
            painter = painterResource(R.drawable.logo_gymtracker),
            contentDescription = "Logo de GymTracker",
            modifier = Modifier
                .size(logoSize)
                .clip(RoundedCornerShape(logoSize * 0.22f))
        )
        if (showWordmark) {
            Text(
                "GymTracker",
                fontFamily = SpaceGrotesk,
                fontWeight = FontWeight.Bold,
                fontSize = wordmarkFontSize,
                letterSpacing = (-0.3).sp,
                style = TextStyle(
                    brush = Brush.horizontalGradient(listOf(PrimaryLight, Secondary))
                )
            )
        }
    }
}
