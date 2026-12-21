package com.gcordero.gymtracker.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Anillo de progreso animado.
 *
 * Vivía como `internal` dentro del paquete de nutrición, así que el resto de la app no podía
 * usarlo: el descanso de la sesión activa mostraba solo un número (sin lectura periférica del
 * tiempo restante) y los ejercicios cronometrados no tenían con qué representar el avance contra
 * su objetivo. Es una primitiva del design system, no una pieza de nutrición.
 */
@Composable
fun ProgressRing(
    progress: Float,
    color: Color,
    modifier: Modifier = Modifier,
    strokeWidth: Dp = 10.dp,
    trackColor: Color = Color.White.copy(alpha = 0.06f),
    animated: Boolean = true,
    content: @Composable () -> Unit = {}
) {
    val target = progress.coerceIn(0f, 1f)
    // La cuenta atrás del descanso ya se actualiza cada 200 ms: animar entre valores encadenaría
    // interpolaciones y el anillo iría por detrás del número.
    // Animado: se llena desde 0 al aparecer (y luego entre valores) — el anillo "se carga" en
    // vez de aparecer ya pintado. Sin animar (cuenta atrás) parte directo del valor.
    val anim = remember { Animatable(if (animated) 0f else target) }
    LaunchedEffect(target, animated) {
        if (animated) anim.animateTo(target, spring(dampingRatio = 0.9f, stiffness = 60f))
        else anim.snapTo(target)
    }
    val sweep = anim.value
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = strokeWidth.toPx()
            val inset = stroke / 2f
            val arc = Size(size.width - stroke, size.height - stroke)
            drawArc(
                color = trackColor, startAngle = -90f, sweepAngle = 360f, useCenter = false,
                topLeft = Offset(inset, inset), size = arc,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            drawArc(
                color = color, startAngle = -90f, sweepAngle = 360f * sweep, useCenter = false,
                topLeft = Offset(inset, inset), size = arc,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
        }
        content()
    }
}

/** Borde punteado — marca algo pendiente sin usar rojo ni sugerir error. */
fun Modifier.dashedBorder(
    color: Color,
    cornerRadius: Dp,
    strokeWidth: Dp = 1.dp
): Modifier = this.drawBehind {
    drawRoundRect(
        color = color,
        cornerRadius = CornerRadius(cornerRadius.toPx()),
        style = Stroke(
            width = strokeWidth.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(7f, 6f))
        )
    )
}
