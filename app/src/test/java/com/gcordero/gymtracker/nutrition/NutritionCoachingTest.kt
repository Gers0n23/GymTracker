package com.gcordero.gymtracker.nutrition

import com.gcordero.gymtracker.domain.model.MealType
import com.gcordero.gymtracker.ui.screens.nutrition.DayContext
import com.gcordero.gymtracker.ui.screens.nutrition.InsightMacro
import com.gcordero.gymtracker.ui.screens.nutrition.InsightTone
import com.gcordero.gymtracker.ui.screens.nutrition.WeeklyMacroAverages
import com.gcordero.gymtracker.ui.screens.nutrition.buildNutritionInsight
import com.gcordero.gymtracker.ui.screens.nutrition.buildWeeklyInsight
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Los avisos nutricionales viven o mueren por sus GUARDAS, no por sus reglas: un falso
 * positivo a las 8 de la mañana entrena al usuario a ignorar el badge para siempre. Estos
 * tests fijan esas guardas.
 */
class NutritionCoachingTest {

    // Objetivos de referencia usados en todos los casos.
    private val targetProt = 160
    private val targetCarb = 220
    private val targetFat = 70
    private val targetCal = 2100

    private fun insight(
        cal: Int, prot: Double, carb: Double, fat: Double,
        hour: Int,
        meals: Set<MealType>,
        logCount: Int,
        daysWithData: Int = 5,
        trained: Boolean = false,
        suppressExcess: Boolean = false
    ) = buildNutritionInsight(
        totalCal = cal, targetCal = targetCal,
        totalProt = prot, targetProt = targetProt,
        totalCarb = carb, targetCarb = targetCarb,
        totalFat = fat, targetFat = targetFat,
        ctx = DayContext(
            hourOfDay = hour,
            loggedMeals = meals,
            logCount = logCount,
            daysWithData = daysWithData,
            trainedToday = trained,
            suppressExcess = suppressExcess
        )
    )

    @Test
    fun `un desayuno alto en grasa no dispara aviso a las 8 de la manana`() {
        // Huevos con palta: 62 g de grasa es perfectamente normal a esa hora. Si esto
        // avisara, el sistema quedaría desacreditado el primer día.
        val result = insight(
            cal = 700, prot = 30.0, carb = 25.0, fat = 62.0,
            hour = 8, meals = setOf(MealType.BREAKFAST), logCount = 1
        )
        assertNull(result)
    }

    @Test
    fun `con una sola comida registrada no hay aviso de ritmo`() {
        val result = insight(
            cal = 1600, prot = 40.0, carb = 120.0, fat = 62.0,
            hour = 15, meals = setOf(MealType.LUNCH), logCount = 1
        )
        assertNull(result)
    }

    @Test
    fun `grasa alta con la cena por delante avisa sobre el anillo de grasas`() {
        val result = insight(
            cal = 1600, prot = 70.0, carb = 130.0, fat = 60.0,
            hour = 15, meals = setOf(MealType.BREAKFAST, MealType.LUNCH), logCount = 2
        )!!
        assertEquals("FAT_PACING", result.ruleId)
        assertEquals(InsightMacro.FAT, result.macro)
        assertEquals(InsightTone.WARN, result.tone)
        assertTrue("debe nombrar la comida que queda", result.title.contains("la cena"))
    }

    @Test
    fun `haber entrenado cambia el consejo de grasa por uno de rendimiento`() {
        val result = insight(
            cal = 1600, prot = 70.0, carb = 130.0, fat = 60.0,
            hour = 15, meals = setOf(MealType.BREAKFAST, MealType.LUNCH), logCount = 2,
            trained = true
        )!!
        assertEquals("FAT_PACING", result.ruleId)
        assertTrue(result.body.contains("entrenaste"))
    }

    @Test
    fun `los avisos de exceso se silencian cuando el objetivo toco el piso de seguridad`() {
        val result = insight(
            cal = 1600, prot = 70.0, carb = 130.0, fat = 60.0,
            hour = 15, meals = setOf(MealType.BREAKFAST, MealType.LUNCH), logCount = 2,
            suppressExcess = true
        )
        assertNull(result)
    }

    @Test
    fun `el aviso de proteina sobrevive a la supresion de excesos`() {
        // Nunca se sugiere comer menos, pero sí agregar: por eso la proteína no se silencia.
        val result = insight(
            cal = 1400, prot = 55.0, carb = 150.0, fat = 45.0,
            hour = 17, meals = setOf(MealType.BREAKFAST, MealType.LUNCH), logCount = 3,
            suppressExcess = true
        )!!
        assertEquals("PROT_RISK", result.ruleId)
        assertEquals(InsightMacro.PROTEIN, result.macro)
    }

    @Test
    fun `los primeros dias solo fijan la expectativa, no corrigen`() {
        val result = insight(
            cal = 2600, prot = 40.0, carb = 300.0, fat = 95.0,
            hour = 15, meals = setOf(MealType.BREAKFAST, MealType.LUNCH), logCount = 3,
            daysWithData = 2
        )!!
        assertEquals("WARMING_UP", result.ruleId)
        assertEquals(InsightTone.INFO, result.tone)
        assertEquals(InsightMacro.NONE, result.macro)
    }

    @Test
    fun `el dia vacio es un prompt con accion, no un consejo`() {
        val result = insight(
            cal = 0, prot = 0.0, carb = 0.0, fat = 0.0,
            hour = 9, meals = emptySet(), logCount = 0
        )!!
        assertEquals("DAY_EMPTY", result.ruleId)
        assertEquals("Agregar comida", result.actionLabel)
        assertEquals(InsightMacro.NONE, result.macro)
    }

    @Test
    fun `el exceso calorico apunta al anillo de calorias y no propone recortar`() {
        val result = insight(
            cal = 2400, prot = 140.0, carb = 260.0, fat = 80.0,
            hour = 20, meals = setOf(MealType.BREAKFAST, MealType.LUNCH, MealType.DINNER), logCount = 4
        )!!
        assertEquals("CAL_OVER", result.ruleId)
        assertEquals(InsightMacro.CALORIES, result.macro)
        listOf("reduce", "menos", "quemar", "compensar").forEach {
            assertTrue("el copy no puede empujar a comer menos ni a compensar",
                !result.body.lowercase().contains(it))
        }
    }

    @Test
    fun `un dia bien cerrado recibe refuerzo positivo`() {
        val result = insight(
            cal = 2000, prot = 150.0, carb = 210.0, fat = 65.0,
            hour = 21, meals = setOf(MealType.BREAKFAST, MealType.LUNCH, MealType.DINNER), logCount = 4
        )!!
        assertEquals("ON_TRACK", result.ruleId)
        assertEquals(InsightTone.GOOD, result.tone)
    }

    @Test
    fun `sin nada util que decir la tarjeta no se dibuja`() {
        val result = insight(
            cal = 900, prot = 60.0, carb = 90.0, fat = 30.0,
            hour = 13, meals = setOf(MealType.BREAKFAST, MealType.LUNCH), logCount = 2
        )
        assertNull(result)
    }

    // ── Tendencia semanal ──────────────────────────────────────────────────────

    private fun weekly(avg: WeeklyMacroAverages) =
        buildWeeklyInsight(avg, targetProt, targetCarb, targetCal, targetFiber = 30)

    @Test
    fun `sin ningun dia registrado no hay tendencia`() {
        assertNull(weekly(WeeklyMacroAverages()))
    }

    @Test
    fun `menos de cuatro dias validos se declara como datos insuficientes`() {
        val result = weekly(
            WeeklyMacroAverages(validDays = 2, avgCalories = 1800, avgProtein = 90.0, avgCarbs = 200.0)
        )!!
        assertTrue(result.title.contains("Aún no hay semana suficiente"))
        assertTrue("debe decir cuántos días lleva", result.body.contains("2"))
    }

    @Test
    fun `mucho carbo y poca proteina se nombra como patron de la semana`() {
        val result = weekly(
            WeeklyMacroAverages(
                validDays = 5, avgCalories = 2050,
                avgProtein = 110.0, avgCarbs = 240.0, avgFat = 65.0, avgFiber = 28.0
            )
        )!!
        assertTrue(result.title.contains("mucho carbo"))
        assertEquals(InsightTone.WARN, result.tone)
        assertTrue("debe anclar el patrón a los días reales", result.body.contains("5 días"))
    }

    @Test
    fun `una semana pareja recibe refuerzo`() {
        val result = weekly(
            WeeklyMacroAverages(
                validDays = 6, avgCalories = 2080,
                avgProtein = 155.0, avgCarbs = 215.0, avgFat = 68.0, avgFiber = 29.0
            )
        )!!
        assertEquals(InsightTone.GOOD, result.tone)
    }
}
