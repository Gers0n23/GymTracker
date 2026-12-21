package com.gcordero.gymtracker.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * Primitivas de movimiento del design system. Todo nativo (Compose + Canvas): sin WebView ni
 * motor JS, a la tasa de refresco del panel y alimentado por datos reales.
 */

/**
 * Número que cuenta desde 0 hasta [value] la primera vez que aparece, y entre valores después.
 * El count-up es lo que hace que un dato "se sienta ganado" (Apple Fitness, Whoop): un 2.318
 * estático se lee, uno que sube se celebra.
 */
@Composable
fun AnimatedCounter(
    value: Int,
    modifier: Modifier = Modifier,
    format: (Int) -> String = { it.toString() },
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontFamily: FontFamily? = null,
    fontWeight: FontWeight? = null,
    textAlign: TextAlign? = null,
    style: TextStyle = TextStyle.Default,
    durationMillis: Int = 900,
    delayMillis: Int = 0
) {
    val anim = remember { Animatable(0f) }
    LaunchedEffect(value) {
        anim.animateTo(
            value.toFloat(),
            tween(durationMillis, delayMillis = if (anim.value == 0f) delayMillis else 0, easing = FastOutSlowInEasing)
        )
    }
    Text(
        text = format(anim.value.roundToInt()),
        modifier = modifier,
        color = color,
        fontSize = fontSize,
        fontFamily = fontFamily,
        fontWeight = fontWeight,
        textAlign = textAlign,
        style = style
    )
}

private class ConfettiPiece(
    val x0: Float,          // 0..1 del ancho
    val angle: Float,       // radianes, dirección de salida
    val speed: Float,       // fracción de la altura por unidad de tiempo
    val spin: Float,        // grados por unidad de tiempo
    val w: Float,
    val h: Float,
    val color: Color,
    val delay: Float        // 0..0.25 del total, para que no salgan todos en el mismo frame
)

/**
 * Lluvia de confeti de una sola vez: dos cañones desde las esquinas superiores, gravedad y giro.
 * Se dibuja encima del contenido y no intercepta toques. Se reproduce cuando [key] cambia.
 */
@Composable
fun ConfettiBurst(
    modifier: Modifier = Modifier,
    key: Any = Unit,
    colors: List<Color> = listOf(
        Color(0xFF6366F1), Color(0xFF818CF8), Color(0xFF22D3EE),
        Color(0xFFFBBF24), Color(0xFF34D399), Color(0xFFF0F0F0)
    ),
    count: Int = 90,
    durationMillis: Int = 2600,
    startDelayMillis: Int = 450
) {
    val pieces = remember(key) {
        val rnd = Random(key.hashCode())
        List(count) { i ->
            val fromLeft = i % 2 == 0
            // Ángulo hacia el centro y hacia arriba: -60°..-85° desde la izquierda, espejado a la derecha.
            val deg = rnd.nextFloat() * 35f + 50f
            val rad = (if (fromLeft) -deg else -(180f - deg)) * (PI / 180f).toFloat()
            ConfettiPiece(
                x0 = if (fromLeft) 0.02f else 0.98f,
                angle = rad,
                speed = rnd.nextFloat() * 0.9f + 0.9f,
                spin = rnd.nextFloat() * 720f - 360f,
                w = rnd.nextFloat() * 6f + 6f,
                h = rnd.nextFloat() * 8f + 8f,
                color = colors[rnd.nextInt(colors.size)],
                delay = rnd.nextFloat() * 0.18f
            )
        }
    }
    val t = remember(key) { Animatable(0f) }
    // Retardo: sin él la ráfaga ocurría durante la transición de navegación y no se veía.
    LaunchedEffect(key) { t.animateTo(1f, tween(durationMillis, delayMillis = startDelayMillis, easing = LinearEasing)) }

    Canvas(modifier) {
        val time = t.value
        if (time <= 0f || time >= 1f) return@Canvas
        val density = this.density
        pieces.forEach { p ->
            val local = ((time - p.delay) / (1f - p.delay)).coerceIn(0f, 1f)
            if (local <= 0f) return@forEach
            // Tiro parabólico en coordenadas relativas a la altura: sale rápido, la gravedad lo baja.
            val tt = local * 1.6f
            val dx = cos(p.angle) * p.speed * tt * size.height * 0.55f
            val dy = sin(p.angle) * p.speed * tt * size.height * 0.75f + 0.9f * tt * tt * size.height * 0.5f
            val x = p.x0 * size.width + dx
            val y = size.height * 0.32f + dy
            val alpha = if (local > 0.75f) (1f - local) / 0.25f else 1f
            rotate(degrees = p.spin * tt, pivot = Offset(x, y)) {
                drawRect(
                    color = p.color.copy(alpha = alpha.coerceIn(0f, 1f)),
                    topLeft = Offset(x - p.w * density / 4f, y - p.h * density / 4f),
                    size = Size(p.w * density / 2f, p.h * density / 2f)
                )
            }
        }
    }
}
