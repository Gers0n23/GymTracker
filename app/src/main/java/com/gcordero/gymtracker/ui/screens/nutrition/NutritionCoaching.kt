package com.gcordero.gymtracker.ui.screens.nutrition

import com.gcordero.gymtracker.domain.model.MealType
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Motor de avisos nutricionales.
 *
 * La diferencia con un contador es el MOMENTO: el resto de las apps te dice cómo te fue
 * al cerrar el día; esto avisa mientras todavía queda una comida por decidir. Todo es
 * determinista y local — no hay llamada a IA, no gasta cuota y no cuesta nada servirlo.
 *
 * Reglas de redacción (fijadas con marketing-expert, ver docs/business/):
 * - El sujeto de la frase es el DÍA o el DATO, nunca la persona ("el día va cargado de
 *   grasa", no "comiste mucha grasa"). Es el mecanismo anti-culpa central.
 * - Toda acción propuesta es SUSTITUIR o AGREGAR, jamás restar. Nunca se sugiere comer menos.
 * - Nada de framing compensatorio ("quemar", "compensar"), lenguaje médico, moralización de
 *   alimentos, ni futuro determinista.
 * - Números redondeados (proteína a múltiplos de 5 g, calorías a 50 kcal): la estimación por
 *   foto tiene un error real del orden del 30%, dar cifras exactas sería precisión falsa.
 */

/** Tono del consejo, mapeado a color/icono en la UI. */
enum class InsightTone { GOOD, WARN, OVER, INFO }

/** Macro al que apunta el aviso — la UI dibuja el "!" sobre ese anillo. */
enum class InsightMacro { NONE, CALORIES, PROTEIN, CARBS, FAT }

/**
 * Un aviso listo para pintar. [ruleId] es lo que se persiste al descartar, así que debe ser
 * estable entre versiones; [macro] es lo que decide sobre qué anillo aparece el badge.
 */
data class NutritionInsight(
    val ruleId: String,
    val title: String,
    val body: String,
    val tone: InsightTone,
    val macro: InsightMacro = InsightMacro.NONE,
    val actionLabel: String? = null
)

/** Todo lo que el motor necesita saber del día más allá de los totales. */
data class DayContext(
    val hourOfDay: Int,
    val loggedMeals: Set<MealType>,
    val logCount: Int,
    /** Días de los últimos 7 con al menos 2 registros — mide si la app ya conoce al usuario. */
    val daysWithData: Int,
    val trainedToday: Boolean,
    /**
     * Silencia TODA regla de exceso. Se activa si el objetivo tocó el piso de seguridad
     * calórica o si la semana viene por debajo de la meta: en esos casos advertir por
     * "exceso" empuja en la dirección equivocada.
     */
    val suppressExcess: Boolean
)

// Ventanas horarias: hora a la que se considera cerrada cada comida principal.
private val MAIN_MEAL_WINDOWS = listOf(
    MealType.BREAKFAST to 11,
    MealType.LUNCH to 16,
    MealType.DINNER to 23
)

// Un aviso correctivo solo aparece dentro de una ventana en la que TODAVÍA se puede
// actuar: ni tan temprano que un desayuno normal dispare una alarma, ni tan tarde que
// no quede ninguna comida por decidir.
private const val FIRST_ACTIONABLE_HOUR = 11
private const val LAST_ACTIONABLE_HOUR = 20
private const val MIN_MEALS_FOR_PACING = 2
private const val MIN_DAYS_WITH_DATA = 3

private fun roundTo5(v: Double) = (v / 5.0).roundToInt() * 5
private fun roundTo50(v: Int) = (v / 50.0).roundToInt() * 50

/** "la cena", "el almuerzo" — para que la frase suene escrita y no generada. */
private val MealType.withArticle: String
    get() = when (this) {
        MealType.BREAKFAST -> "el desayuno"
        MealType.LUNCH     -> "el almuerzo"
        MealType.DINNER    -> "la cena"
        MealType.SNACK     -> "el snack"
    }

private fun pendingMainMeals(hour: Int, logged: Set<MealType>): List<MealType> =
    MAIN_MEAL_WINDOWS.filter { (meal, closesAt) -> meal !in logged && hour < closesAt }.map { it.first }

/**
 * Devuelve el aviso del día, o null si no hay nada útil que decir — y entonces la tarjeta
 * simplemente no se dibuja. Un coach que habla siempre deja de ser escuchado.
 *
 * Se devuelve UN solo aviso: la regla de mayor prioridad. Cuatro anillos con tres signos de
 * admiración le dicen al usuario "todo está mal", que es como se pierde a alguien.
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
    ctx: DayContext
): NutritionInsight? {

    // ── Día vacío: esto es un prompt, no un consejo ──────────────────────────
    if (ctx.logCount == 0) {
        val meal = pendingMainMeals(ctx.hourOfDay, emptySet()).firstOrNull() ?: MealType.SNACK
        return NutritionInsight(
            ruleId = "DAY_EMPTY",
            title = "Todavía no hay nada anotado hoy",
            body = "Registra ${meal.withArticle} y te aviso si conviene ajustar lo que viene después.",
            tone = InsightTone.INFO,
            actionLabel = "Agregar comida"
        )
    }

    // ── Primeros días: el trabajo es que registrar se vuelva automático, no afinar
    // macros. Corregir a alguien que aún no formó el hábito es la forma más rápida
    // de perderlo, así que aquí solo se fija la expectativa.
    if (ctx.daysWithData < MIN_DAYS_WITH_DATA) {
        return NutritionInsight(
            ruleId = "WARMING_UP",
            title = "Estamos conociendo tu semana",
            body = "Los avisos del día aparecen cuando haya con qué compararlos. Mientras tanto, registra a tu ritmo.",
            tone = InsightTone.INFO
        )
    }

    val calPct  = if (targetCal  > 0) totalCal.toDouble() / targetCal else 0.0
    val protPct = if (targetProt > 0) totalProt / targetProt else 1.0
    val carbPct = if (targetCarb > 0) totalCarb / targetCarb else 0.0
    val fatPct  = if (targetFat  > 0) totalFat / targetFat else 0.0

    val pending  = pendingMainMeals(ctx.hourOfDay, ctx.loggedMeals)
    val nextMeal = pending.firstOrNull()

    val actionable = ctx.hourOfDay in FIRST_ACTIONABLE_HOUR..LAST_ACTIONABLE_HOUR &&
        ctx.logCount >= MIN_MEALS_FOR_PACING

    // ── 1. Exceso calórico consumado ─────────────────────────────────────────
    // No es accionable (no se puede deshacer) y por eso no propone nada: solo evita
    // que el usuario lo descubra por su cuenta y lo convierta en un abandono.
    if (!ctx.suppressExcess && calPct > 1.10 && ctx.logCount >= MIN_MEALS_FOR_PACING) {
        val over = roundTo50(totalCal - targetCal)
        return NutritionInsight(
            ruleId = "CAL_OVER",
            title = "El día cerró por encima de tus calorías",
            body = "Vas unas $over kcal sobre tu objetivo. Un día no define la semana — mañana retomas donde ibas.",
            tone = InsightTone.OVER,
            macro = InsightMacro.CALORIES
        )
    }

    // ── 2. Grasa alta con comida principal aún por delante ───────────────────
    // El caso que originó toda esta feature. La condición calPct <= 0.80 es la que
    // lo hace útil: si ya casi no quedan calorías, el problema no es la grasa.
    if (actionable && !ctx.suppressExcess && nextMeal != null && fatPct >= 0.85 && calPct <= 0.80) {
        val body = if (ctx.trainedToday) {
            "Hoy entrenaste, así que los carbos de ${nextMeal.withArticle} te rinden más que la grasa. " +
                "Arroz o papas con una porción de proteína y cierras bien."
        } else {
            "Ya estás cerca de tu grasa del día. Si ${nextMeal.withArticle} va por el lado de proteína " +
                "magra —pollo, pescado, huevo o legumbres— el día cierra donde querías."
        }
        return NutritionInsight(
            ruleId = "FAT_PACING",
            title = "El día va cargado de grasa y aún queda ${nextMeal.withArticle}",
            body = body,
            tone = InsightTone.WARN,
            macro = InsightMacro.FAT
        )
    }

    // ── 3. Proteína rezagada entrando a la tarde ─────────────────────────────
    if (actionable && ctx.hourOfDay >= 16 && protPct < 0.70) {
        val faltan = roundTo5(targetProt - totalProt).coerceAtLeast(5)
        return if (nextMeal != null) {
            NutritionInsight(
                ruleId = "PROT_RISK",
                title = if (ctx.trainedToday) "Entrenaste hoy y la proteína va corta"
                        else "La proteína va lenta y todavía queda ${nextMeal.withArticle}",
                body = if (ctx.trainedToday) {
                    "Es el día en que más te rinde. Faltan unos $faltan g: con ${nextMeal.withArticle} " +
                        "y un yogur o un par de huevos más tarde, llegas."
                } else {
                    "Faltan unos $faltan g. Una porción de carne, pollo o pescado del tamaño de tu " +
                        "palma te deja muy cerca."
                },
                tone = InsightTone.WARN,
                macro = InsightMacro.PROTEIN
            )
        } else {
            NutritionInsight(
                ruleId = "PROT_LATE",
                title = "Queda poco día y unos $faltan g de proteína",
                body = "Un yogur griego, un puñado de maní o dos huevos duros cierran la diferencia sin " +
                    "mover mucho las calorías.",
                tone = InsightTone.WARN,
                macro = InsightMacro.PROTEIN
            )
        }
    }

    // ── 4. Carbos casi al tope con la proteína atrasada ──────────────────────
    if (actionable && !ctx.suppressExcess && nextMeal != null && carbPct >= 0.90 && protPct < 0.60) {
        return NutritionInsight(
            ruleId = "CARB_PACING",
            title = "Los carbos ya están casi en su meta y queda ${nextMeal.withArticle}",
            body = "Deja ${nextMeal.withArticle} centrada en proteína y verduras y llegas a tu objetivo " +
                "sin apretar las calorías.",
            tone = InsightTone.WARN,
            macro = InsightMacro.CARBS
        )
    }

    // ── 5. Día bien cerrado ──────────────────────────────────────────────────
    if (ctx.logCount >= 3 && (pending.isEmpty() || ctx.hourOfDay >= 21) &&
        calPct in 0.90..1.10 && protPct >= 0.90
    ) {
        return NutritionInsight(
            ruleId = "ON_TRACK",
            title = "Día cerrado en objetivo",
            body = "${totalProt.roundToInt()} de $targetProt g de proteína y dentro de tus calorías. " +
                "Así se ve un día bien armado.",
            tone = InsightTone.GOOD
        )
    }

    // Nada que aportar: la tarjeta no se dibuja. El fallback anterior repetía en texto
    // lo que los cuatro anillos ya muestran en gráfico — un contador leyéndose a sí
    // mismo en voz alta, disfrazado de coach.
    return null
}

// ── Tendencia semanal ──────────────────────────────────────────────────────────

/** Promedios de los últimos 7 días, calculados solo sobre los días con registro real. */
data class WeeklyMacroAverages(
    /** Días de los últimos 7 con al menos 2 registros. Menos de 4 no es un patrón, es ruido. */
    val validDays: Int = 0,
    val avgCalories: Int = 0,
    val avgProtein: Double = 0.0,
    val avgCarbs: Double = 0.0,
    val avgFat: Double = 0.0,
    val avgFiber: Double = 0.0
)

data class WeeklyInsight(val title: String, val body: String, val tone: InsightTone)

private const val MIN_VALID_DAYS_FOR_TREND = 4

/**
 * Lee el patrón de la semana. Vive al pie del gráfico de 7 días a propósito: un insight sin
 * su dato al lado es una afirmación sin evidencia.
 */
fun buildWeeklyInsight(
    avg: WeeklyMacroAverages,
    targetProt: Int,
    targetCarb: Int,
    targetCal: Int,
    targetFiber: Int
): WeeklyInsight? {
    if (avg.validDays < MIN_VALID_DAYS_FOR_TREND) {
        if (avg.validDays == 0) return null
        return WeeklyInsight(
            title = "Aún no hay semana suficiente para ver un patrón",
            body = "Con 4 días registrados de los últimos 7 el patrón es real y no ruido. " +
                "Llevas ${avg.validDays}.",
            tone = InsightTone.INFO
        )
    }

    val protPct = if (targetProt > 0) avg.avgProtein / targetProt else 1.0
    val carbPct = if (targetCarb > 0) avg.avgCarbs / targetCarb else 1.0
    val fiberPct = if (targetFiber > 0) avg.avgFiber / targetFiber else 1.0

    if (protPct < 0.85) {
        val prot = roundTo5(avg.avgProtein)
        return if (carbPct > 1.05) {
            WeeklyInsight(
                title = "Esta semana: mucho carbo, poca proteína",
                body = "En tus ${avg.validDays} días registrados promediaste $prot g de proteína frente " +
                    "a tu objetivo de $targetProt, y los carbos quedaron por encima. La proteína es la " +
                    "que sostiene el trabajo que ya estás haciendo en el gimnasio.",
                tone = InsightTone.WARN
            )
        } else {
            WeeklyInsight(
                title = "La proteína viene quedando corta",
                body = "En tus ${avg.validDays} días registrados promediaste $prot g frente a tu objetivo " +
                    "de $targetProt. Súbela donde te resulte más fácil: desayuno o la colación de la tarde.",
                tone = InsightTone.WARN
            )
        }
    }

    if (fiberPct < 0.70) {
        return WeeklyInsight(
            title = "La fibra va baja esta semana",
            body = "Promediaste ${roundTo5(avg.avgFiber)} g de $targetFiber. Fruta con cáscara, legumbres " +
                "o avena es la vía más rápida sin mover casi nada tus calorías.",
            tone = InsightTone.WARN
        )
    }

    val calGap = if (targetCal > 0) abs(avg.avgCalories - targetCal).toDouble() / targetCal else 1.0
    if (calGap <= 0.08) {
        return WeeklyInsight(
            title = "Semana pareja, sin sobresaltos",
            body = "Promediaste ${roundTo50(avg.avgCalories)} kcal y ${roundTo5(avg.avgProtein)} g de " +
                "proteína en ${avg.validDays} días. Esa estabilidad es lo que hace que tu progreso signifique algo.",
            tone = InsightTone.GOOD
        )
    }

    return WeeklyInsight(
        title = "Tu semana en una línea",
        body = "${roundTo50(avg.avgCalories)} kcal y ${roundTo5(avg.avgProtein)} g de proteína en promedio, " +
            "sobre ${avg.validDays} días registrados.",
        tone = InsightTone.INFO
    )
}
