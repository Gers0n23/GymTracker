package com.gcordero.gymtracker.domain.util

import com.gcordero.gymtracker.domain.model.Exercise
import com.gcordero.gymtracker.domain.model.ExerciseType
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

        // Una plancha progresa por tiempo igual que un press progresa por carga: decir "no aplica"
        // dejaba sin guía a un tercio de la semana del usuario (el miércoles del PDF es casi todo
        // core y cardio).
        if (exercise.type == ExerciseType.TIMED) {
            return suggestTimedProgression(exercise, nonEmptyHistory)
        }

        val repMin = exercise.effectiveRepMin
        val repMax = exercise.effectiveRepMax

        val last = nonEmptyHistory[0]
        val previous = nonEmptyHistory[1]

        // Peso de referencia: el más alto de la última sesión efectiva. Se usa para dimensionar el
        // incremento y, sobre todo, para poder decir el número objetivo concreto en el mensaje.
        val lastWeight = last.sets.maxOfOrNull { it.weight }?.takeIf { it > 0.0 }
        val increment = loadIncrementFor(exercise, lastWeight)
        val targetLabel = lastWeight?.let { " Hoy: ${formatKg(it + increment)}." } ?: ""

        val missedRange = repMin != null && last.sets.any { it.reps in 1 until repMin }
        val hitTopLast = repMax != null && last.sets.all { it.reps >= repMax }
        val hitTopPrevious = repMax != null && previous.sets.all { it.reps >= repMax }

        // Solo se usa RIR si hay dato real en las últimas 3 sesiones completas — nunca se
        // promedia parcial ni se inventa un valor faltante.
        val last3 = nonEmptyHistory.take(3)
        val rirAvailable = trainingLevel != TrainingLevel.BEGINNER &&
            last3.size == 3 && last3.all { log -> log.sets.all { it.rir != null } }
        val avgRirLast3 = if (rirAvailable) last3.flatMap { it.sets }.mapNotNull { it.rir }.average() else null

        // El mensaje va en imperativo presente y con la cifra concreta: esta sugerencia se muestra
        // ANTES de la serie 1 de hoy, sobre un historial cuya sesión más reciente es la anterior.
        // Redactada en futuro ("sube la próxima vez"), el usuario la leía como un consejo para
        // otro día y repetía el peso de siempre — la lógica era correcta y el copy la anulaba.
        val holdLabel = lastWeight?.let { " Hoy: ${formatKg(it)}." } ?: ""
        return when {
            missedRange -> ProgressionSuggestion.HoldWeight(
                "No llegaste al rango objetivo la última vez.$holdLabel " +
                    "Cierra todas las series dentro del rango antes de subir."
            )
            avgRirLast3 != null && avgRirLast3 <= 1.0 && (repMin == null || last.sets.none { it.reps < repMin }) ->
                ProgressionSuggestion.IncreaseWeight(
                    increment,
                    "Tus últimas 3 sesiones fueron a RIR 0-1: sube ${formatKg(increment)}.$targetLabel"
                )
            hitTopLast && hitTopPrevious -> ProgressionSuggestion.IncreaseWeight(
                increment,
                "Cerraste el tope del rango ($repMax reps) dos sesiones seguidas: " +
                    "sube ${formatKg(increment)}.$targetLabel"
            )
            hitTopLast -> ProgressionSuggestion.IncreaseReps(
                "La última vez cerraste el tope del rango.$holdLabel " +
                    "Repítelo hoy y en la próxima subimos el peso."
            )
            else -> ProgressionSuggestion.HoldWeight(
                "Vas dentro del rango.$holdLabel Apunta a una repetición más que la última vez."
            )
        }
    }

    /**
     * Doble progresión aplicada a segundos: si cerraste todas las series en el objetivo dos
     * sesiones seguidas, toca subir el tiempo. El incremento es relativo (10%) con mínimo de 5 s,
     * porque +10 s sobre una plancha de 20 s es un salto del 50%.
     */
    private fun suggestTimedProgression(
        exercise: Exercise,
        history: List<ExerciseSessionLog>
    ): ProgressionSuggestion {
        val target = exercise.effectiveDurationSeconds
        val last = history[0].sets.mapNotNull { it.durationSeconds }.filter { it > 0 }
        val previous = history[1].sets.mapNotNull { it.durationSeconds }.filter { it > 0 }
        if (last.isEmpty()) return ProgressionSuggestion.TooFewSessions()

        val lastBest = last.max()
        val increment = (lastBest * 0.10).toInt().coerceAtLeast(5)

        val hitTarget: (List<Int>) -> Boolean = { sets ->
            target != null && sets.isNotEmpty() && sets.all { it >= target }
        }

        return when {
            hitTarget(last) && hitTarget(previous) -> ProgressionSuggestion.IncreaseWeight(
                increment.toDouble(),
                "Cerraste el objetivo dos sesiones seguidas: sube a ${lastBest + increment}s por serie."
            )
            hitTarget(last) -> ProgressionSuggestion.IncreaseReps(
                "La última vez cerraste el objetivo (${target}s). Repítelo hoy y en la próxima subimos."
            )
            target != null -> ProgressionSuggestion.HoldWeight(
                "Objetivo: ${target}s por serie. Tu mejor serie la última vez fue de ${lastBest}s."
            )
            else -> ProgressionSuggestion.HoldWeight(
                "Tu mejor serie la última vez fue de ${lastBest}s. Apunta a superarla hoy."
            )
        }
    }

    /**
     * Incremento de carga dimensionado al ejercicio, no fijo.
     *
     * Un salto fijo de 2.5 kg es +2.5% en una sentadilla de 100 kg y +42% en una elevación lateral
     * de 6 kg: el segundo caso es imposible de ejecutar y quema la confianza en el motor más rápido
     * que no sugerir nada. Se calcula un porcentaje del peso actual (mayor en tren inferior, que
     * tolera saltos más grandes) y se redondea al escalón real del material — no sirve sugerir
     * +1.25 kg en una polea cuyo stack se mueve de 5 en 5, ni +2.5 kg en mancuernas que van de 2 en 2.
     */
    private fun loadIncrementFor(exercise: Exercise, currentWeight: Double?): Double {
        val step = equipmentStepKg(exercise.equipment)
        val weight = currentWeight ?: return maxOf(step, DEFAULT_LOAD_INCREMENT_KG)
        val pct = if (isLowerBody(exercise.muscleGroup)) 0.05 else 0.025
        val raw = weight * pct
        return (Math.round(raw / step) * step).coerceAtLeast(step)
    }

    /** Escalón mínimo real del material. Ante la duda, el de una barra con discos de 1.25 kg. */
    private fun equipmentStepKg(equipment: String): Double {
        val e = equipment.lowercase()
        return when {
            e.contains("mancuerna") || e.contains("dumbbell") -> 2.0
            e.contains("polea") || e.contains("máquina") || e.contains("maquina") ||
                e.contains("machine") || e.contains("cable") -> 5.0
            else -> DEFAULT_LOAD_INCREMENT_KG
        }
    }

    private fun isLowerBody(muscleGroup: String): Boolean {
        val m = muscleGroup.lowercase()
        return listOf("pierna", "cuádriceps", "cuadriceps", "glúteo", "gluteo", "isquio", "gemelo", "pantorrilla")
            .any { m.contains(it) }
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
