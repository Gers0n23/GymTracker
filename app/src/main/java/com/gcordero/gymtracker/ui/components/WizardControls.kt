package com.gcordero.gymtracker.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.gcordero.gymtracker.ui.theme.Background
import com.gcordero.gymtracker.ui.theme.GlassBorder
import com.gcordero.gymtracker.ui.theme.GymShapes
import com.gcordero.gymtracker.ui.theme.Outline
import com.gcordero.gymtracker.ui.theme.Spacing
import com.gcordero.gymtracker.ui.theme.Surface
import com.gcordero.gymtracker.ui.theme.TextPrimary
import com.gcordero.gymtracker.ui.theme.TextSecondary

/**
 * Controles de un paso de wizard. Nacieron en el onboarding y se comparten para que todos
 * los flujos de preguntas de la app se vean y se comporten igual.
 *
 * El wizard "Arma mi plan" tenía su propia fila de opción — una caja gris sin ícono, sin
 * estado de selección y sin animación — así que dos flujos que hacen exactamente lo mismo
 * (preguntar y ofrecer opciones) parecían de aplicaciones distintas.
 */

/** Título y bajada de un paso. Centrado, porque el paso es una pregunta, no un documento. */
@Composable
fun WizardStepHeader(title: String, subtitle: String?, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Text(
            title,
            style = MaterialTheme.typography.headlineLarge,
            color = TextPrimary,
            textAlign = TextAlign.Center
        )
        if (subtitle != null) {
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                textAlign = TextAlign.Center
            )
        }
    }
}

/**
 * Fila de opción: ícono tintado, texto y marca de selección animada.
 * `multiSelect = true` usa una marca cuadrada (varias respuestas posibles) en vez de circular.
 */
@Composable
fun WizardOptionRow(
    label: String,
    icon: ImageVector?,
    accent: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    multiSelect: Boolean = false,
    leading: (@Composable () -> Unit)? = null
) {
    val background by animateColorAsState(
        if (selected) accent.copy(alpha = 0.12f) else Surface,
        tween(220),
        label = "rowBg"
    )
    val border by animateColorAsState(
        if (selected) accent.copy(alpha = 0.75f) else GlassBorder,
        tween(220),
        label = "rowBorder"
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(background)
            .border(1.dp, border, MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = Spacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md)
    ) {
        when {
            leading != null -> leading()
            icon != null -> WizardOptionIcon(icon = icon, accent = accent, selected = selected)
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
        }
        WizardSelectionIndicator(selected = selected, accent = accent, multiSelect = multiSelect)
    }
}

@Composable
fun WizardSelectionIndicator(selected: Boolean, accent: Color, multiSelect: Boolean) {
    val shape = if (multiSelect) RoundedCornerShape(7.dp) else CircleShape
    val fill by animateColorAsState(
        if (selected) accent else Color.Transparent,
        tween(200),
        label = "indicatorFill"
    )
    val border by animateColorAsState(
        if (selected) accent else Outline,
        tween(200),
        label = "indicatorBorder"
    )
    Box(
        modifier = Modifier
            .size(22.dp)
            .clip(shape)
            .background(fill)
            .border(1.5.dp, border, shape),
        contentAlignment = Alignment.Center
    ) {
        if (selected) {
            Icon(
                Icons.Default.Check,
                contentDescription = null,
                tint = Background,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

/** Contenedor cuadrado del ícono de una fila de opción. */
@Composable
fun WizardOptionIcon(icon: ImageVector, accent: Color, selected: Boolean) {
    val background by animateColorAsState(
        if (selected) accent.copy(alpha = 0.22f) else Color(0x0FFFFFFF),
        tween(220),
        label = "tileBg"
    )
    val tint by animateColorAsState(
        if (selected) accent else TextSecondary,
        tween(220),
        label = "tileTint"
    )
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(GymShapes.icon)
            .background(background),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(19.dp))
    }
}

/** Ícono del paso sobre una placa con degradado, envuelto en un halo que late. */
@Composable
fun WizardStepBadge(
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
    size: Dp = 84.dp
) {
    val transition = rememberInfiniteTransition(label = "pulseBadge")
    val pulse by transition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.14f,
        animationSpec = infiniteRepeatable(tween(1900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "pulse"
    )
    val animatedAccent by animateColorAsState(accent, tween(500), label = "badgeAccent")
    val plateShape = RoundedCornerShape(size * 0.24f)

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .scale(pulse)
                .background(
                    Brush.radialGradient(listOf(animatedAccent.copy(alpha = 0.26f), Color.Transparent)),
                    CircleShape
                )
        )
        Box(
            modifier = Modifier
                .size(size * 0.64f)
                .clip(plateShape)
                .background(
                    Brush.linearGradient(
                        listOf(animatedAccent.copy(alpha = 0.30f), animatedAccent.copy(alpha = 0.08f))
                    )
                )
                .border(1.dp, animatedAccent.copy(alpha = 0.38f), plateShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = animatedAccent,
                modifier = Modifier.size(size * 0.32f)
            )
        }
    }
}
