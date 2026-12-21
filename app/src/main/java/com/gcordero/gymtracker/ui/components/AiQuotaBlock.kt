package com.gcordero.gymtracker.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gcordero.gymtracker.ui.theme.AmberAccent
import com.gcordero.gymtracker.ui.theme.Primary
import com.gcordero.gymtracker.ui.theme.SpaceGrotesk
import com.gcordero.gymtracker.ui.theme.TextPrimary
import com.gcordero.gymtracker.ui.theme.TextSecondary
import kotlin.math.roundToInt

/**
 * Momento "llegaste al límite de IA de este mes" (roadmap §3) — diseñado con product-design-expert
 * porque la primera versión (un párrafo en rojo con un botón pegado) leía como un error de sistema,
 * no como un estado de cuenta normal. Principio: es un medidor lleno, no una alerta.
 *
 * Se usa en 3 tipos de contenedor (diálogo, sheet, tarjeta inline) — cada pantalla arma su propio
 * chrome alrededor de [AiQuotaLimitContent], que es solo el contenido (icono, título, medidor,
 * fecha de renovación), nunca rojo: el rojo en esta app ya significa "algo se rompió".
 */

/** Medidor de segmentos — ámbar cuando está lleno (bloqueado), índigo cuando queda margen (aviso). */
@Composable
fun AiQuotaMeter(used: Int, total: Int, modifier: Modifier = Modifier) {
    val targetFraction = (used.toFloat() / total.coerceAtLeast(1)).coerceIn(0f, 1f)
    val filledFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = tween(450, easing = FastOutSlowInEasing),
        label = "aiQuotaMeter"
    )
    val filledCount = (filledFraction * total).roundToInt()
    val isFull = used >= total

    Row(
        modifier = modifier.fillMaxWidth().height(6.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        repeat(total) { index ->
            val segmentFilled = index < filledCount
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(3.dp))
                    .background(
                        when {
                            !segmentFilled -> Color.White.copy(alpha = 0.08f)
                            isFull -> AmberAccent
                            else -> Primary.copy(alpha = 0.85f)
                        }
                    )
            )
        }
    }
}

/**
 * Contenido del "medidor lleno" — icono + un único mensaje + medidor. Antes tenía título,
 * subtítulo contextual, fila de conteo y nota de confianza: cuatro frases que decían lo mismo
 * (que se acabó el cupo) con distintas palabras. Un mensaje, un dato de cuándo se renueva, listo.
 * [dense] reduce tamaños para la variante inline.
 */
@Composable
fun AiQuotaLimitContent(
    used: Int,
    limit: Int,
    resetDateLabel: String,
    dense: Boolean = false,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(if (dense) 10.dp else 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                modifier = Modifier
                    .size(if (dense) 36.dp else 44.dp)
                    .clip(RoundedCornerShape(if (dense) 11.dp else 14.dp))
                    .background(Brush.linearGradient(listOf(Primary.copy(alpha = 0.22f), AmberAccent.copy(alpha = 0.18f)))),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Outlined.AutoAwesome, contentDescription = null,
                    tint = AmberAccent, modifier = Modifier.size(if (dense) 18.dp else 22.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Llegaste a tu límite de IA este mes",
                    fontFamily = SpaceGrotesk,
                    fontSize = if (dense) 14.5.sp else 16.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    lineHeight = if (dense) 18.sp else 20.sp
                )
                Text("$used de $limit usados", fontSize = 12.sp, color = AmberAccent, fontWeight = FontWeight.Medium)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(11.dp))
                    Text("se renueva el $resetDateLabel", fontSize = 12.sp, color = TextSecondary)
                }
            }
        }

        AiQuotaMeter(used = used, total = limit)
    }
}

/**
 * Fila de acciones de mismo peso visual (roadmap §2: nunca "confirmshaming" — el botón de
 * rechazar no puede verse como un link fantasma). El primario lleva el icono de "plan" (mismo
 * que [AccountPlanCard][com.gcordero.gymtracker.ui.screens.metrics] en BodyMetricsScreen) para
 * conectar visualmente con la tarjeta de cuenta, no para subir el volumen.
 */
@Composable
fun QuotaLimitActions(
    primaryLabel: String,
    onPrimary: () -> Unit,
    secondaryLabel: String,
    onSecondary: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedButton(
            onClick = onSecondary,
            modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = TextPrimary)
        ) { Text(secondaryLabel, fontSize = 14.sp, fontWeight = FontWeight.Medium) }
        Button(
            onClick = onPrimary,
            modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Primary)
        ) {
            Icon(Icons.Outlined.WorkspacePremium, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(primaryLabel, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

/** Borde con gradiente sutil índigo→ámbar — el detalle "premium" barato para la variante de sheet/tarjeta. */
fun Modifier.aiQuotaBorder(cornerRadius: androidx.compose.ui.unit.Dp) = this.border(
    BorderStroke(1.dp, Brush.linearGradient(listOf(Primary.copy(alpha = 0.45f), AmberAccent.copy(alpha = 0.35f)))),
    RoundedCornerShape(cornerRadius)
)
