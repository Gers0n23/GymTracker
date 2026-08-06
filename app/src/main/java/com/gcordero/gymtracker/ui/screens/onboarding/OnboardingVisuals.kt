package com.gcordero.gymtracker.ui.screens.onboarding

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.gcordero.gymtracker.ui.theme.AmberAccent
import com.gcordero.gymtracker.ui.theme.Primary
import com.gcordero.gymtracker.ui.theme.PrimaryLight
import com.gcordero.gymtracker.ui.theme.Secondary
import com.gcordero.gymtracker.ui.theme.diagonalTexture

/**
 * Piezas visuales del onboarding: fondo animado, ilustraciones de gimnasio/nutrición dibujadas
 * en Canvas y contenedores de ícono.
 *
 * Todo se dibuja con la paleta del design system (theme/Color.kt) en vez de emojis o assets
 * externos: los emojis se ven distinto en cada fabricante de Android y rompían la continuidad
 * visual con el resto de la app, que usa íconos de Material tintados sobre superficies "glass".
 */

// ── Fondo animado ─────────────────────────────────────────────────────────────
// Dos halos radiales que derivan lentamente + la textura diagonal de la tarjeta hero
// (theme/Modifiers.kt). El halo superior toma el color del paso actual, así que el fondo
// cambia de temperatura a medida que el usuario avanza sin necesidad de una transición dura.
@Composable
fun OnboardingBackdrop(accent: Color, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "backdrop")
    val drift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(16000, easing = LinearEasing), RepeatMode.Reverse),
        label = "drift"
    )
    val breathe by transition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(tween(6500, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "breathe"
    )
    val animatedAccent by animateColorAsState(accent, tween(700), label = "backdropAccent")

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .diagonalTexture(Color.White.copy(alpha = 0.022f), 34f)
    ) {
        val topCenter = Offset(size.width * (0.16f + 0.34f * drift), size.height * 0.10f)
        val topRadius = size.width * 0.95f * breathe
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(animatedAccent.copy(alpha = 0.20f), Color.Transparent),
                center = topCenter,
                radius = topRadius
            ),
            radius = topRadius,
            center = topCenter
        )

        val bottomCenter = Offset(size.width * (0.88f - 0.36f * drift), size.height * 0.84f)
        val bottomRadius = size.width * 0.80f * (2f - breathe)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Secondary.copy(alpha = 0.10f), Color.Transparent),
                center = bottomCenter,
                radius = bottomRadius
            ),
            radius = bottomRadius,
            center = bottomCenter
        )
    }
}

// ── Ilustración: barra olímpica ───────────────────────────────────────────────
// Se dibuja en vez de usar un PNG para que escale sin pixelarse y para que los discos
// tomen el color del paso. El "bob" vertical imita la respiración de una barra sostenida.
@Composable
fun BarbellArt(accent: Color, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "barbell")
    val bob by transition.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "bob"
    )
    val halo by transition.animateFloat(
        initialValue = 0.18f,
        targetValue = 0.40f,
        animationSpec = infiniteRepeatable(tween(2200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "halo"
    )
    val animatedAccent by animateColorAsState(accent, tween(500), label = "barbellAccent")

    Canvas(modifier = modifier.fillMaxWidth().height(104.dp)) {
        val cx = size.width / 2f
        val cy = size.height / 2f + bob * 3.dp.toPx()

        val haloRadius = size.height * 0.95f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(animatedAccent.copy(alpha = halo), Color.Transparent),
                center = Offset(cx, cy),
                radius = haloRadius
            ),
            radius = haloRadius,
            center = Offset(cx, cy)
        )

        val barHalf = (size.width * 0.30f).coerceAtMost(140.dp.toPx())
        val barHeight = 6.dp.toPx()
        drawRoundRect(
            brush = Brush.horizontalGradient(
                listOf(Color(0xFF8A8F9C), Color(0xFFE5E7EB), Color(0xFF8A8F9C))
            ),
            topLeft = Offset(cx - barHalf, cy - barHeight / 2f),
            size = Size(barHalf * 2f, barHeight),
            cornerRadius = CornerRadius(barHeight / 2f)
        )

        // Discos: el más alto pegado a la barra, decreciendo hacia el collarín.
        val plates = listOf(
            Triple(0.50f, 0.62f, animatedAccent),
            Triple(0.70f, 0.44f, animatedAccent.copy(alpha = 0.72f)),
            Triple(0.86f, 0.28f, Color(0xFFD8DBE2))
        )
        listOf(-1f, 1f).forEach { side ->
            plates.forEach { (position, heightFactor, color) ->
                val plateWidth = 9.dp.toPx()
                val plateHeight = size.height * heightFactor
                drawRoundRect(
                    color = color,
                    topLeft = Offset(cx + side * barHalf * position - plateWidth / 2f, cy - plateHeight / 2f),
                    size = Size(plateWidth, plateHeight),
                    cornerRadius = CornerRadius(3.dp.toPx())
                )
            }
        }
    }
}

// ── Ilustración: anillos de macros ────────────────────────────────────────────
// Mismos colores que los medidores de la pantalla de Nutrición (proteína indigo,
// carbohidratos cian, grasa ámbar) para que el usuario reconozca el código de color
// cuando llegue a la app real.
@Composable
fun MacroRingsArt(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "macroRings")
    val sweep by transition.animateFloat(
        initialValue = 0.05f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2800, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "sweep"
    )

    Box(modifier = modifier.fillMaxWidth().height(104.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val stroke = 7.dp.toPx()
            val gap = 5.dp.toPx()
            val rings = listOf(
                PrimaryLight to 0.80f,
                Secondary to 0.62f,
                AmberAccent to 0.44f
            )
            rings.forEachIndexed { index, (color, fill) ->
                val radius = size.height * 0.42f - index * (stroke + gap)
                if (radius <= stroke) return@forEachIndexed
                val topLeft = Offset(center.x - radius, center.y - radius)
                val arcSize = Size(radius * 2f, radius * 2f)
                drawArc(
                    color = color.copy(alpha = 0.13f),
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
                drawArc(
                    color = color,
                    startAngle = -90f,
                    sweepAngle = 360f * fill * sweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
            }
        }
        Icon(
            Icons.Outlined.Restaurant,
            contentDescription = null,
            tint = PrimaryLight,
            modifier = Modifier.size(20.dp)
        )
    }
}

// ── Insignia con pulso ────────────────────────────────────────────────────────
// Ícono del paso sobre una placa con degradado, envuelto en un halo que late.
@Composable
fun PulseBadge(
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

// ── Contenedor de ícono para las filas de opción ──────────────────────────────
@Composable
fun OptionIconTile(icon: ImageVector, accent: Color, selected: Boolean) {
    val background by animateColorAsState(
        if (selected) accent.copy(alpha = 0.22f) else Color(0x0FFFFFFF),
        tween(220),
        label = "tileBg"
    )
    val tint by animateColorAsState(
        if (selected) accent else Color(0xFF9AA0AE),
        tween(220),
        label = "tileTint"
    )
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(background),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(19.dp))
    }
}

// ── Medidor de nivel (pasos de experiencia) ───────────────────────────────────
// Tres barras crecientes: comunica "cuánto llevas" de un vistazo, sin depender del texto.
@Composable
fun LevelBars(level: Int, selected: Boolean, modifier: Modifier = Modifier) {
    val activeColor by animateColorAsState(
        if (selected) Primary else Color(0xFF6B7280),
        tween(220),
        label = "levelColor"
    )
    Row(
        modifier = modifier.size(width = 26.dp, height = 20.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        listOf(9.dp, 14.dp, 20.dp).forEachIndexed { index, barHeight ->
            val filled = index < level
            Box(
                modifier = Modifier
                    .width(6.dp)
                    .height(barHeight)
                    .clip(RoundedCornerShape(2.dp))
                    .background(if (filled) activeColor else Color(0x1AFFFFFF))
            )
        }
    }
}

// ── Barra de progreso segmentada ──────────────────────────────────────────────
// Un segmento por paso (en vez de una barra continua): deja ver de inmediato que el
// onboarding es corto y finito, que es lo que sostiene la tasa de finalización.
@Composable
fun SegmentedProgress(current: Int, total: Int, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        repeat(total) { index ->
            val done = index < current
            val isCurrent = index == current
            val color by animateColorAsState(
                if (done) Primary.copy(alpha = 0.55f) else Color(0xFF262626),
                tween(400),
                label = "segment"
            )
            val alpha by animateFloatAsState(if (isCurrent) 1f else 0.9f, tween(400), label = "segmentAlpha")
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(
                        if (isCurrent) {
                            Brush.horizontalGradient(listOf(Primary, PrimaryLight))
                        } else {
                            SolidColor(color.copy(alpha = color.alpha * alpha))
                        }
                    )
            )
        }
    }
}
