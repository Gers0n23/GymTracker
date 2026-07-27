package com.gcordero.gymtracker.ui.screens.nutrition

import kotlin.math.abs
import kotlin.math.roundToInt

/** Tono del consejo del día, mapeado a color/icono en la UI. */
enum class InsightTone { GOOD, WARN, OVER, INFO }

/** Consejo nutricional accionable a partir del estado del día. */
data class NutritionInsight(val headline: String, val tone: InsightTone)

/**
 * Convierte totales crudos en un consejo priorizado — la parte que faltaba para pasar de
 * "aquí tienes números" a "esto es lo que te conviene hacer ahora".
 *
 * Prioridad: día vacío → exceso de calorías → déficit del macro más rezagado → todo en orden.
 */
fun buildNutritionInsight(
    totalCal: Int,
    targetCal: Int,
    totalProt: Double,
    targetProt: Int,
    totalCarb: Double,
    targetCarb: Int,
    totalFat: Double,
    targetFat: Int,
): NutritionInsight {
    if (totalCal == 0) {
        return NutritionInsight("Registra tu primera comida para empezar el día", InsightTone.INFO)
    }

    // 1) Exceso claro de calorías (>10% por encima).
    if (targetCal > 0 && totalCal > targetCal * 1.1) {
        val over = totalCal - targetCal
        return NutritionInsight("Vas $over kcal por encima de tu objetivo de hoy", InsightTone.OVER)
    }

    val protLeft = (targetProt - totalProt).roundToInt()
    val carbLeft = (targetCarb - totalCarb).roundToInt()
    val fatLeft  = (targetFat - totalFat).roundToInt()

    // 2) La proteína es prioritaria para el objetivo de músculo: si va rezagada, avísalo.
    val protPct = if (targetProt > 0) totalProt / targetProt else 1.0
    if (protPct < 0.85 && protLeft > 0) {
        return NutritionInsight("Te faltan ${protLeft}g de proteína para tu meta", InsightTone.WARN)
    }

    // 3) Grasa por encima del objetivo mientras aún caben calorías.
    if (targetFat > 0 && totalFat > targetFat * 1.15) {
        val over = abs(fatLeft)
        return NutritionInsight("Grasa alta: ${over}g por encima. Prioriza proteína magra", InsightTone.WARN)
    }

    // 4) Cerca del objetivo por todos lados.
    val calPct = if (targetCal > 0) totalCal.toDouble() / targetCal else 0.0
    if (calPct in 0.9..1.1 && protPct >= 0.9) {
        return NutritionInsight("Vas muy bien: macros equilibrados y en objetivo", InsightTone.GOOD)
    }

    // 5) Todavía queda margen: destaca qué falta.
    val remainingCal = (targetCal - totalCal).coerceAtLeast(0)
    return NutritionInsight(
        "Te quedan $remainingCal kcal · ${protLeft.coerceAtLeast(0)}g proteína · " +
            "${carbLeft.coerceAtLeast(0)}g carbos",
        InsightTone.INFO
    )
}
