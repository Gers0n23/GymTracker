package com.gcordero.gymtracker.ui.screens.routines

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gcordero.gymtracker.domain.model.MuscleGroups
import com.gcordero.gymtracker.domain.model.ProgramTemplate
import com.gcordero.gymtracker.domain.model.TrainingGoal
import com.gcordero.gymtracker.ui.components.BodyFigure
import com.gcordero.gymtracker.ui.components.BodySide
import com.gcordero.gymtracker.ui.components.Ember
import com.gcordero.gymtracker.ui.components.MuscleGlow
import com.gcordero.gymtracker.ui.theme.SpaceGrotesk
import com.gcordero.gymtracker.ui.theme.TextMuted
import com.gcordero.gymtracker.ui.theme.TextPrimary
import com.gcordero.gymtracker.ui.theme.TextSecondary

/**
 * Lenguaje visual de los programas: cada objetivo tiene su color y cada programa su "retrato"
 * anatómico (frente y espalda con la brasa en los músculos que más series reciben). Así dos
 * programas se distinguen de un vistazo, sin depender de leer el nombre.
 */
internal data class GoalPalette(val accent: Color, val deep: Color, val glow: Color)

internal fun goalPalette(goal: TrainingGoal): GoalPalette = when (goal) {
    TrainingGoal.HYPERTROPHY -> GoalPalette(Color(0xFF818CF8), Color(0xFF1B1840), Color(0x556366F1))
    TrainingGoal.STRENGTH -> GoalPalette(Color(0xFFF59E0B), Color(0xFF2A1A06), Color(0x55F59E0B))
    TrainingGoal.FAT_LOSS -> GoalPalette(Color(0xFF22D3EE), Color(0xFF07242B), Color(0x5522D3EE))
    TrainingGoal.GENERAL_HEALTH -> GoalPalette(Color(0xFF34D399), Color(0xFF082419), Color(0x5534D399))
}

/** Series semanales por región del mapa corporal (id → series). */
internal fun programRegionSets(template: ProgramTemplate): Map<String, Float> {
    val source: Map<String, Int> = template.weeklySetsPerMuscle.ifEmpty {
        template.days.flatMap { it.exercises }
            .groupBy { it.muscleGroupSnapshot }
            .mapValues { (_, list) -> list.sumOf { it.targetSets } }
    }
    val out = mutableMapOf<String, Float>()
    source.forEach { (label, sets) ->
        MuscleGroups.normalize(label)?.bodyMapId?.let { out[it] = (out[it] ?: 0f) + sets }
    }
    return out
}

private val DimEmberGlow = MuscleGlow(
    hi = Color(0xFF8A4318),
    lo = Color(0xFF2A1208),
    mid = Color(0xFF5A280D),
    outline = Color(0xFF1A0702),
    fibers = true
)

internal fun programGlowOf(regionSets: Map<String, Float>): (String, Boolean) -> MuscleGlow? {
    val top = regionSets.values.maxOrNull() ?: 1f
    return { id, pressed ->
        val n = regionSets[id] ?: 0f
        when {
            n <= 0f -> null
            pressed || n >= top * 0.6f -> Ember.glow(pressed)
            else -> DimEmberGlow
        }
    }
}

/**
 * Banda de arte del programa: degradado del color del objetivo, anillos concéntricos tenues
 * (como un dial) y el cuerpo de frente y espalda a la derecha.
 */
@Composable
internal fun ProgramArt(
    template: ProgramTemplate,
    modifier: Modifier = Modifier,
    figureHeight: Dp = 110.dp,
    content: @Composable BoxScope.() -> Unit = {}
) {
    val palette = goalPalette(template.goalEnum)
    val regions = remember(template.id) { programRegionSets(template) }
    val glowOf = remember(regions) { programGlowOf(regions) }
    Box(
        modifier = modifier
            .clipToBounds()
            .background(
                Brush.linearGradient(
                    listOf(palette.deep, Color(0xFF111114)),
                    start = Offset(0f, 0f),
                    end = Offset(900f, 700f)
                )
            )
    ) {
        Canvas(Modifier.matchParentSize()) {
            val c = Offset(size.width * 0.78f, size.height * 0.55f)
            drawCircle(
                Brush.radialGradient(listOf(palette.glow, Color.Transparent), center = c, radius = size.height * 1.1f),
                radius = size.height * 1.1f,
                center = c
            )
            for (i in 1..4) {
                drawCircle(
                    Color.White.copy(alpha = 0.035f),
                    radius = size.height * 0.28f * i,
                    center = c,
                    style = Stroke(1.dp.toPx())
                )
            }
        }
        Row(
            Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            val w = figureHeight * 0.46f
            BodyFigure(BodySide.FRONT, glowOf, Modifier.size(width = w, height = figureHeight), restStyle = Ember.Rest)
            BodyFigure(BodySide.BACK, glowOf, Modifier.size(width = w, height = figureHeight), restStyle = Ember.Rest)
        }
        content()
    }
}

/**
 * Días de la semana sugeridos para N días de entrenamiento, con descanso intercalado. Es una
 * guía visual del ritmo del programa, no un calendario impuesto.
 */
internal fun suggestedWeek(daysPerWeek: Int): Set<Int> = when (daysPerWeek) {
    1 -> setOf(0)
    2 -> setOf(0, 3)
    3 -> setOf(0, 2, 4)
    4 -> setOf(0, 1, 3, 4)
    5 -> setOf(0, 1, 2, 3, 4)
    6 -> setOf(0, 1, 2, 3, 4, 5)
    else -> (0..6).toSet()
}

@Composable
internal fun WeekStrip(daysPerWeek: Int, accent: Color, modifier: Modifier = Modifier, compact: Boolean = false) {
    val on = suggestedWeek(daysPerWeek)
    val letters = listOf("L", "M", "X", "J", "V", "S", "D")
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp)) {
        letters.forEachIndexed { i, l ->
            val active = i in on
            Box(
                Modifier
                    .size(if (compact) 20.dp else 34.dp)
                    .clip(RoundedCornerShape(if (compact) 6.dp else 10.dp))
                    .background(if (active) accent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.04f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    l,
                    fontSize = if (compact) 10.sp else 12.sp,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                    color = if (active) accent else TextMuted
                )
            }
        }
    }
}

/**
 * Series semanales por músculo contra la franja de referencia de 10–20 (la misma que usa el
 * Dashboard): deja ver si el programa es equilibrado antes de adoptarlo.
 */
@Composable
internal fun WeeklyVolumeChart(template: ProgramTemplate, accent: Color) {
    val rows = remember(template.id) {
        template.weeklySetsPerMuscle.ifEmpty {
            template.days.flatMap { it.exercises }
                .groupBy { it.muscleGroupSnapshot }
                .mapValues { (_, l) -> l.sumOf { it.targetSets } }
        }.filterKeys { it.isNotBlank() }.entries.sortedByDescending { it.value }
    }
    if (rows.isEmpty()) return
    val scaleMax = maxOf(22, rows.maxOf { it.value } + 2).toFloat()
    val grow = remember { Animatable(0f) }
    LaunchedEffect(template.id) { grow.animateTo(1f, tween(1000, easing = FastOutSlowInEasing)) }

    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        rows.forEachIndexed { i, (label, sets) ->
            val local = ((grow.value - i * 0.05f) / 0.7f).coerceIn(0f, 1f)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(label, fontSize = 12.sp, color = TextSecondary, modifier = Modifier.width(96.dp), maxLines = 1)
                Box(
                    Modifier
                        .weight(1f)
                        .height(10.dp)
                ) {
                    Canvas(Modifier.matchParentSize()) {
                        val zx0 = size.width * (10f / scaleMax)
                        val zx1 = size.width * (20f / scaleMax)
                        // Pista y franja recomendada
                        drawRoundRect(Color.White.copy(alpha = 0.05f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height / 2))
                        drawRect(Color.White.copy(alpha = 0.06f), topLeft = Offset(zx0, 0f), size = androidx.compose.ui.geometry.Size(zx1 - zx0, size.height))
                        val w = size.width * (sets / scaleMax) * local
                        drawRoundRect(
                            Brush.horizontalGradient(listOf(accent.copy(alpha = 0.55f), accent)),
                            size = androidx.compose.ui.geometry.Size(w.coerceAtLeast(size.height), size.height),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height / 2)
                        )
                    }
                }
                Text(
                    "$sets",
                    fontFamily = SpaceGrotesk,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = if (sets in 10..20) TextPrimary else TextSecondary,
                    modifier = Modifier.width(30.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.End
                )
            }
        }
        Text(
            "Series por semana. La franja clara marca 10–20, el rango con mejor evidencia para crecer.",
            fontSize = 11.sp,
            color = TextMuted,
            lineHeight = 15.sp
        )
    }
}
