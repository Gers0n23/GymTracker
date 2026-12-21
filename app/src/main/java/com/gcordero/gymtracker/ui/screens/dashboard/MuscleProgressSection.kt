package com.gcordero.gymtracker.ui.screens.dashboard

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.outlined.HorizontalRule
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.PriorityHigh
import androidx.compose.material.icons.outlined.TrendingDown
import androidx.compose.material.icons.outlined.TrendingFlat
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gcordero.gymtracker.ui.theme.AmberAccent
import com.gcordero.gymtracker.ui.theme.GlassBorder
import com.gcordero.gymtracker.ui.theme.GreenAccent
import com.gcordero.gymtracker.ui.theme.Primary
import com.gcordero.gymtracker.ui.theme.PrimaryLight
import com.gcordero.gymtracker.ui.theme.TrendDown
import com.gcordero.gymtracker.ui.theme.TrendUp
import com.gcordero.gymtracker.ui.theme.Secondary
import com.gcordero.gymtracker.ui.theme.SpaceGrotesk
import com.gcordero.gymtracker.ui.theme.Surface
import com.gcordero.gymtracker.ui.theme.TextMuted
import com.gcordero.gymtracker.ui.theme.TextPrimary
import com.gcordero.gymtracker.ui.theme.TextSecondary

// ── Sección: progreso por grupo muscular ──────────────────────────────────────
@Composable
fun MuscleProgressSection(regions: List<MuscleRegionProgress>) {
    if (regions.isEmpty()) return
    Column(modifier = Modifier.padding(horizontal = 16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(width = 16.dp, height = 2.dp)
                    .rotate(-12f)
                    .clip(RoundedCornerShape(1.dp))
                    .background(Brush.horizontalGradient(listOf(Primary, Secondary)))
            )
            Spacer(Modifier.width(8.dp))
            Text(
                "PROGRESO POR GRUPO MUSCULAR",
                fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
                color = TextSecondary, letterSpacing = 0.8.sp
            )
            Spacer(Modifier.weight(1f))
            Text("Últimas 4 semanas", fontSize = 11.sp, color = TextMuted)
        }
        // Sólo las regiones con datos llevan tarjeta. Con una cuenta nueva eran cuatro tarjetas
        // idénticas "Sin datos — Sin entrenamientos en 4 semanas": ruido que tapaba lo útil.
        val (withData, noData) = regions.partition { it.trend != RegionTrend.NO_DATA }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            withData.forEach { region -> MuscleRegionCard(region) }
            if (noData.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(16.dp))
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Outlined.HorizontalRule, contentDescription = null, tint = TextMuted, modifier = Modifier.size(18.dp))
                    Column {
                        Text("Sin entrenar en 4 semanas", fontSize = 12.sp, color = TextSecondary)
                        Text(
                            noData.joinToString(" · ") { it.name },
                            fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary
                        )
                    }
                }
            }
        }
    }
}

// ── Tarjeta colapsable de una región ──────────────────────────────────────────
@Composable
private fun MuscleRegionCard(region: MuscleRegionProgress) {
    var expanded by rememberSaveable(region.id) { mutableStateOf(false) }
    val chevronAngle by animateFloatAsState(if (expanded) 180f else 0f, label = "chevron")

    val (icon, badgeLabel, accent) = when (region.trend) {
        RegionTrend.IMPROVING -> Triple(Icons.Outlined.TrendingUp,     "Mejorando", GreenAccent)
        RegionTrend.STABLE    -> Triple(Icons.Outlined.TrendingFlat,   "Estable",   PrimaryLight)
        RegionTrend.STAGNANT  -> Triple(Icons.Outlined.PriorityHigh,   "Estancado", AmberAccent)
        RegionTrend.DECLINING -> Triple(Icons.Outlined.TrendingDown,   "Bajando",   TrendDown)
        RegionTrend.NO_DATA   -> Triple(Icons.Outlined.HorizontalRule, "Sin datos", TextMuted)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Surface)
            .border(1.dp, GlassBorder, RoundedCornerShape(16.dp))
            .clickable { expanded = !expanded }
            .animateContentSize()
            .padding(14.dp)
    ) {
        // ── Cabecera (siempre visible) ────────────────────────────────────────
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
            }
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(region.name, fontFamily = SpaceGrotesk, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(accent.copy(alpha = 0.14f))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(badgeLabel, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = accent)
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(region.headline, fontSize = 11.sp, color = TextSecondary)
            }
            Icon(
                Icons.Default.KeyboardArrowDown,
                contentDescription = if (expanded) "Colapsar" else "Expandir",
                tint = TextMuted,
                modifier = Modifier.rotate(chevronAngle)
            )
        }

        // ── Detalle (expandido) ───────────────────────────────────────────────
        if (expanded) {
            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = GlassBorder)

            if (region.trend == RegionTrend.NO_DATA) {
                Spacer(Modifier.height(12.dp))
                Text(
                    "Entrena este grupo y registra tus series para ver aquí tu evolución.",
                    fontSize = 11.sp, color = TextSecondary, lineHeight = 16.sp
                )
            } else {
                region.exercises.forEach { exercise ->
                    Spacer(Modifier.height(12.dp))
                    ExerciseProgressRow(exercise)
                }

                if (region.measurements.isNotEmpty()) {
                    Spacer(Modifier.height(14.dp))
                    Text(
                        "MEDIDAS CORPORALES",
                        fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
                        color = TextMuted, letterSpacing = 0.8.sp
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        region.measurements.forEach { m -> MeasurementChip(m) }
                    }
                }

                region.suggestion?.let { suggestion ->
                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(AmberAccent.copy(alpha = 0.10f))
                            .border(1.dp, AmberAccent.copy(alpha = 0.25f), RoundedCornerShape(10.dp))
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Outlined.Lightbulb, contentDescription = null, tint = AmberAccent, modifier = Modifier.size(15.dp))
                        Text(suggestion, fontSize = 11.sp, color = TextSecondary, lineHeight = 16.sp)
                    }
                }

                Spacer(Modifier.height(10.dp))
                Text(
                    "${region.sessionsCount} ${if (region.sessionsCount == 1) "sesión" else "sesiones"} en las últimas 4 semanas",
                    fontSize = 11.sp, color = TextMuted
                )
            }
        }
    }
}

// ── Fila de progreso de un ejercicio ──────────────────────────────────────────
@Composable
private fun ExerciseProgressRow(exercise: ExerciseProgress) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(exercise.name, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
            Spacer(Modifier.height(2.dp))
            val evolution = if (exercise.sessionsCount >= 2 && exercise.firstDetail != exercise.lastDetail)
                "${exercise.firstDetail}  →  ${exercise.lastDetail}"
            else
                exercise.lastDetail
            Text(
                "$evolution · ${exercise.metricLabel}",
                fontSize = 11.sp, color = TextSecondary
            )
        }
        when {
            exercise.changePercent != null -> {
                val positive = exercise.changePercent >= 0
                val color = if (positive) TrendUp else TrendDown
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(color.copy(alpha = 0.14f))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        "${if (positive) "+" else ""}${"%.0f".format(exercise.changePercent)}%",
                        fontSize = 11.sp, fontWeight = FontWeight.Bold, color = color
                    )
                }
            }
            else -> Text("pocos datos", fontSize = 11.sp, color = TextMuted)
        }
    }
}

// ── Chip de medida corporal ───────────────────────────────────────────────────
@Composable
private fun MeasurementChip(measurement: MeasurementTrend) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0x10FFFFFF))
            .border(1.dp, GlassBorder, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(measurement.label, fontSize = 11.sp, color = TextMuted, letterSpacing = 0.4.sp)
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                "%.1f cm".format(measurement.latestCm),
                fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TextPrimary
            )
            measurement.deltaCm?.let { delta ->
                Spacer(Modifier.width(4.dp))
                Text(
                    "${if (delta >= 0) "+" else ""}${"%.1f".format(delta)}",
                    fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
                    color = TextSecondary
                )
            }
        }
    }
}
