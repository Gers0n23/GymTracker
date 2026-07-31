package com.gcordero.gymtracker.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.gcordero.gymtracker.ui.theme.Primary
import com.gcordero.gymtracker.ui.theme.Secondary

/**
 * Dos series de tiempo dibujadas como tendencias paralelas, cada una
 * normalizada de forma INDEPENDIENTE a la altura del canvas.
 *
 * A diferencia de `CompositionDualLineChart` (BodyMetricsScreen, kg vs. kg —
 * comparten escala real), este componente existe para series con unidades
 * incompatibles (ej. peso corporal en kg vs. calorías en kcal). Normalizar
 * cada una por separado es la técnica correcta para mostrar "suben/bajan
 * juntas" sin implicar una relación numérica — el roadmap de negocio prohíbe
 * explícitamente mostrar un coeficiente de correlación (r) en esta pantalla.
 */
@Composable
fun DualTrendChart(
    seriesA: List<Float>,
    seriesB: List<Float>,
    modifier: Modifier = Modifier,
    colorA: Color = Primary,
    colorB: Color = Secondary,
    heightDp: Int = 64
) {
    Canvas(modifier = modifier.fillMaxWidth().height(heightDp.dp)) {
        val w = size.width
        val h = size.height
        val padV = h * 0.14f

        fun normalizedOffsets(values: List<Float>): List<Offset> {
            if (values.size < 2) return emptyList()
            val minV = values.min()
            val maxV = values.max()
            val range = (maxV - minV).coerceAtLeast(0.001f)
            val n = values.size
            return values.mapIndexed { i, v ->
                Offset(
                    x = i * w / (n - 1).toFloat(),
                    y = h - padV - ((v - minV) / range * (h - 2 * padV))
                )
            }
        }

        fun drawSeries(points: List<Offset>, color: Color) {
            if (points.isEmpty()) return
            val path = Path().apply {
                moveTo(points.first().x, points.first().y)
                points.drop(1).forEach { lineTo(it.x, it.y) }
            }
            drawPath(
                path = path,
                color = color,
                style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            drawCircle(color = color, radius = 3.5.dp.toPx(), center = points.last())
        }

        drawSeries(normalizedOffsets(seriesA), colorA)
        drawSeries(normalizedOffsets(seriesB), colorB)
    }
}
