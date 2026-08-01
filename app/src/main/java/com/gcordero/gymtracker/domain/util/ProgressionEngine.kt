package com.gcordero.gymtracker.domain.util

import com.gcordero.gymtracker.domain.model.Exercise
import com.gcordero.gymtracker.domain.model.SetRecord
import com.gcordero.gymtracker.domain.model.TrainingLevel
import java.util.Calendar

/**
 * Sets efectivos (sin calentamiento) que el usuario registró para un ejercicio en una sesión
 * pasada — entrada del motor de progresión (roadmap §6). El caller es responsable de excluir
 * `isWarmup` y de agrupar por `sessionId` antes de construir esto.
 */
data class ExerciseSessionLog(
    val timestampMs: Long,
    val sets: List<SetRecord>
)

sealed interface ProgressionSuggestion {
    val message: String

    /** Nunca se entrenó este ejercicio: nunca sugerir un peso a ciegas (rediseno-rutinas.md §9). */
    data class NoHistory(
        override val message: String = "Sin historial todavía. Empieza con un peso de tanteo: " +
            "apunta a terminar la serie sintiendo que te quedaban 3-4 repeticiones."
    ) : ProgressionSuggestion

    /** Solo 1 sesión registrada: no alcanza para un cambio numérico (roadmap: "solo con ≥2 sesiones"). */
    data class TooFewSessions(
        override val message: String = "Todavía reuniendo datos. Repite peso y reps la próxima " +
            "sesión para tener una sugerencia real."
    ) : ProgressionSuggestion

    data class IncreaseWeight(val deltaKg: Double, override val message: String) : ProgressionSuggestion
    data class IncreaseReps(override val message: String) : ProgressionSuggestion
    data class HoldWeight(override val message: String) : ProgressionSuggestion
}

data class DeloadSignal(val weeksWithoutDeload: Int, val message: String)

/**
 * Motor de progresión por RIR (roadmap §6) — doble progresión + autorregulación por RIR,
 * transparente y explicable a propósito (la queja #1 contra Fitbod, según la investigación de
 * mercado citada en el roadmap, es "sugerencias de peso poco confiables"; una caja negra no
 * resuelve eso, una regla que el usuario puede verificar sí).
 *
 * Simplificación consciente de MVP: incremento fijo de [DEFAULT_LOAD_INCREMENT_KG] para toda
 * carga — `Exercise` todavía no tiene un `loadIncrementKg` por ejercicio (rediseno-rutinas.md
 * §6.1 lo dejó fuera de propósito: sin motor de progresión no había nada que lo leyera). Afinar
 * esto por tipo de ejercicio/equipamiento es una pasada aparte, no una razón para no lanzar v1.
 */
object ProgressionEngine {

    private const val DEFAULT_LOAD_INCREMENT_KG = 2.5
    private const val DELOAD_THRESHOLD_WEEKS = 6

    /**
     * `history` debe venir ordenado de más reciente a más antiguo, ya filtrado sin calentamiento.
     * La autorregulación por RIR queda deshabilitada para BEGINNER (rediseno-rutinas.md §4: "los
     * principiantes estiman consistentemente mal su proximidad al fallo... genera dato basura que
     * después envenena el propio motor de progresión") — para ellos solo corre doble progresión
     * pura por reps, que no necesita RIR.
     */
    fun suggestNextLoad(
        exercise: Exercise,
        history: List<ExerciseSessionLog>,
        trainingLevel: TrainingLevel
    ): ProgressionSuggestion {
        val nonEmptyHistory = history.filter { it.sets.isNotEmpty() }
        if (nonEmptyHistory.isEmpty()) return ProgressionSuggestion.NoHistory()
        if (nonEmptyHistory.size < 2) return ProgressionSuggestion.TooFewSessions()

        val repMin = exercise.effectiveRepMin
        val repMax = exercise.effectiveRepMax
        val increment = DEFAULT_LOAD_INCREMENT_KG

        val last = nonEmptyHistory[0]
        val previous = nonEmptyHistory[1]

        val missedRange = repMin != null && last.sets.any { it.reps in 1 until repMin }
        val hitTopLast = repMax != null && last.sets.all { it.reps >= repMax }
        val hitTopPrevious = repMax != null && previous.sets.all { it.reps >= repMax }

        // Solo se usa RIR si hay dato real en las últimas 3 sesiones completas — nunca se
        // promedia parcial ni se inventa un valor faltante.
        val last3 = nonEmptyHistory.take(3)
        val rirAvailable = trainingLevel != TrainingLevel.BEGINNER &&
            last3.size == 3 && last3.all { log -> log.sets.all { it.rir != null } }
        val avgRirLast3 = if (rirAvailable) last3.flatMap { it.sets }.mapNotNull { it.rir }.average() else null

        return when {
            missedRange -> ProgressionSuggestion.HoldWeight(
                "No llegaste al rango objetivo en la última sesión. Repite el mismo peso y busca " +
                    "cerrar todas las series dentro del rango."
            )
            avgRirLast3 != null && avgRirLast3 <= 1.0 && (repMin == null || last.sets.none { it.reps < repMin }) ->
                ProgressionSuggestion.IncreaseWeight(
                    increment,
                    "En tus últimas 3 sesiones registraste RIR 0-1. Sube ${formatKg(increment)} la próxima vez."
                )
            hitTopLast && hitTopPrevious -> ProgressionSuggestion.IncreaseWeight(
                increment,
                "Llegaste al tope del rango (${repMax} reps) en tus últimas 2 sesiones. Sube ${formatKg(increment)}."
            )
            hitTopLast -> ProgressionSuggestion.IncreaseReps(
                "Llegaste al tope del rango esta sesión. Si lo repites la próxima, subimos el peso."
            )
            else -> ProgressionSuggestion.HoldWeight(
                "Vas dentro del rango. Mismo peso la próxima sesión, apunta a una repetición más."
            )
        }
    }

    /**
     * Sugiere descarga tras [DELOAD_THRESHOLD_WEEKS] semanas consecutivas entrenando este
     * ejercicio sin ninguna semana "liviana" (RIR promedio ≥3, que cuenta como autorregulación
     * informal) ni un hueco de calendario (descanso natural ya ocurrido). Deshabilitado para
     * BEGINNER por el mismo motivo que la autorregulación de [suggestNextLoad]: sin RIR confiable
     * no se puede distinguir una semana liviana de una intensa.
     *
     * Limitación conocida y aceptada: la detección de huecos usa año×100+semana, así que
     * subestima (nunca sobreestima) la racha en el borde de un año calendario — falla hacia el
     * lado seguro (no sugerir de más), no hacia el de sobreentrenar a alguien.
     */
    fun detectDeload(history: List<ExerciseSessionLog>, trainingLevel: TrainingLevel): DeloadSignal? {
        if (trainingLevel == TrainingLevel.BEGINNER || history.isEmpty()) return null

        val byWeek = history
            .filter { it.sets.isNotEmpty() }
            .groupBy { isoWeekKey(it.timestampMs) }

        var consecutiveWeeks = 0
        var previousWeekKey: Int? = null
        for (weekKey in byWeek.keys.sortedDescending()) {
            if (previousWeekKey != null && previousWeekKey - weekKey > 1) break
            val ririValues = byWeek.getValue(weekKey).flatMap { it.sets }.mapNotNull { it.rir }
            val isLightWeek = ririValues.isNotEmpty() && ririValues.average() >= 3.0
            if (isLightWeek) break
            consecutiveWeeks++
            previousWeekKey = weekKey
        }

        return if (consecutiveWeeks >= DELOAD_THRESHOLD_WEEKS) {
            DeloadSignal(
                consecutiveWeeks,
                "Llevas $consecutiveWeeks semanas seguidas sin una semana liviana. Considera bajar el peso ~40% esta semana."
            )
        } else null
    }

    private fun formatKg(value: Double): String {
        val text = if (value == value.toLong().toDouble()) value.toLong().toString() else value.toString()
        return "$text kg"
    }

    private fun isoWeekKey(timestampMs: Long): Int {
        val cal = Calendar.getInstance().apply {
            firstDayOfWeek = Calendar.MONDAY
            minimalDaysInFirstWeek = 4
            timeInMillis = timestampMs
        }
        return cal.get(Calendar.YEAR) * 100 + cal.get(Calendar.WEEK_OF_YEAR)
    }
}
