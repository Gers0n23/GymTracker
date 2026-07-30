package com.gcordero.gymtracker.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.gcordero.gymtracker.ui.theme.Glass
import com.gcordero.gymtracker.ui.theme.GlassBorder

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    padding: Dp = 20.dp,
    cornerRadius: Dp = 16.dp,
    containerColor: Color = Glass,
    borderColor: Color = GlassBorder,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(containerColor)
            .border(1.dp, borderColor, RoundedCornerShape(cornerRadius))
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .padding(padding)
    ) {
        content()
    }
}

// Tarjeta "hero": gradiente diagonal oscuro + textura + glows radiales,
// como .hero/.energycard/.sumcard en
// design-system/explorations/home-redesign-icon-exploration.html. Se usa
// para el CTA de entrenamiento de hoy, el resumen de historial, la tarjeta
// de energía de nutrición y el hero de composición corporal.
@Composable
fun GradientHeroCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
    gradientColors: List<Color> = listOf(Color(0xFF1C1A3A), Color(0xFF141230), Color(0xFF100F22)),
    topEndGlow: Color = Color(0x2622D3EE),
    bottomStartGlow: Color = Color(0x2E6366F1),
    borderColor: Color = Color(0x1FFFFFFF),
    padding: Dp = 18.dp,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(Brush.linearGradient(gradientColors))
            .border(1.dp, borderColor, RoundedCornerShape(cornerRadius))
    ) {
        // Glow cian arriba-derecha
        Box(
            modifier = Modifier
                .size(150.dp)
                .align(Alignment.TopEnd)
                .offset(x = 50.dp, y = (-55).dp)
                .background(Brush.radialGradient(listOf(topEndGlow, Color.Transparent)), CircleShape)
        )
        // Glow indigo abajo-izquierda
        Box(
            modifier = Modifier
                .size(160.dp)
                .align(Alignment.BottomStart)
                .offset(x = (-55).dp, y = 60.dp)
                .background(Brush.radialGradient(listOf(bottomStartGlow, Color.Transparent)), CircleShape)
        )
        Box(modifier = Modifier.padding(padding)) {
            content()
        }
    }
}
