package com.gcordero.gymtracker.domain.util

import com.gcordero.gymtracker.domain.model.Exercise
import com.gcordero.gymtracker.domain.model.ExerciseType
import com.gcordero.gymtracker.domain.model.SetRecord
import com.gcordero.gymtracker.domain.model.WorkoutEstimate
import com.gcordero.gymtracker.domain.model.WorkoutSession
import com.gcordero.gymtracker.domain.model.estimateBaseSeconds
import com.gcordero.gymtracker.domain.model.estimateWorkout

/**
 * Factor personal de duración: cuánto más (o menos) tarda ESTE usuario respecto del modelo base de
 * [estimateBaseSeconds].
 *
 * Ningún modelo genérico acierta el ritmo de cada persona — hay quien descansa justo lo prescrito y
 * quien espera la máquina 5 min. Las sesiones ya guardan `startTime`/`endTime`, así que la app
 * puede aprender sola: tras 2–3 sesiones de una rutina, la estimación pasa a ser la tuya.
 *
 * Detalle importante: se compara la duración real contra la estimación de **lo que efectivamente
 * se hizo** (series registradas), no contra la rutina completa. Si no, cortar una rutina a la
 * mitad por falta de tiempo —justo el problema que esto resuelve— haría parecer que el usuario es
 * más rápido de lo que es, y el error se autoalimentaría.
 */
data class DurationCalibration(
    private val globalFactor: Double?,
    private val globalSamples: Int,
    private val byRoutine: Map<String, Pair<Double, Int>>
) {
    /** (factor, sesiones que lo respaldan) para una rutina; cae al global si la rutina no tiene historial. */
    fun factorFor(routineId: String?): Pair<Double, Int> {
        byRoutine[routineId]?.let { return it }
        return if (globalFactor != null) globalFactor to globalSamples else 1.0 to 0
    }

    fun estimate(routineId: String?, exercises: List<Exercise>): WorkoutEstimate {
        val (factor, samples) = factorFor(routineId)
        return estimateWorkout(exercises, factor, samples)
    }

    companion object {
        val NONE = DurationCalibration(null, 0, emptyMap())

        /** Sesiones más recientes que entran al cálculo (el ritmo cambia con el tiempo). */
        const val MAX_SESSIONS = 12
        private const val MIN_ROUTINE_SAMPLES = 2
        private const val MIN_GLOBAL_SAMPLES = 2
        // Fuera de este rango la sesión no describe tu ritmo: se olvidó cerrarla, o se abrió y
        // cerró sin entrenar de verdad.
        private const val MIN_RATIO = 0.6
        private const val MAX_RATIO = 2.5
        private const val MIN_ACTUAL_SECONDS = 10 * 60
        // Nunca proponer menos que el modelo base menos 15%, ni más del doble.
        private const val MIN_FACTOR = 0.85
        private const val MAX_FACTOR = 2.0

        /**
         * @param sessions sesiones terminadas, en cualquier orden.
         * @param setRecords series de esas sesiones.
         * @param exercisesByRoutine ejercicios actuales de cada rutina (para recuperar descanso,
         *   reps y equipamiento de cada serie registrada).
         */
        fun compute(
            sessions: List<WorkoutSession>,
            setRecords: List<SetRecord>,
            exercisesByRoutine: Map<String, List<Exercise>>
        ): DurationCalibration {
            val setsBySession = setRecords.filter { it.hasRealWork }.groupBy { it.sessionId }

            val ratios = sessions
                .filter { it.endTime != null }
                .sortedByDescending { it.startTime }
                .take(MAX_SESSIONS)
                .mapNotNull { session ->
                    val actual = (session.endTime!!.seconds - session.startTime.seconds).toInt()
                    if (actual < MIN_ACTUAL_SECONDS) return@mapNotNull null
                    val sets = setsBySession[session.id].orEmpty()
                    if (sets.isEmpty()) return@mapNotNull null
                    val performed = performedExercises(sets, exercisesByRoutine[session.routineId].orEmpty())
                    val estimated = estimateBaseSeconds(performed)
                    if (estimated <= 0) return@mapNotNull null
                    val ratio = actual.toDouble() / estimated
                    if (ratio !in MIN_RATIO..MAX_RATIO) return@mapNotNull null
                    session.routineId to ratio
                }

            val global = ratios.map { it.second }
            val byRoutine = ratios.groupBy({ it.first }, { it.second })
                .filterValues { it.size >= MIN_ROUTINE_SAMPLES }
                .mapValues { (_, r) -> clampFactor(median(r)) to r.size }

            return DurationCalibration(
                globalFactor = if (global.size >= MIN_GLOBAL_SAMPLES) clampFactor(median(global)) else null,
                globalSamples = global.size,
                byRoutine = byRoutine
            )
        }

        /**
         * Reconstruye "la rutina que se hizo": los ejercicios de la rutina con `targetSets` igual a
         * las series registradas, en el orden en que se hicieron. Busca por id y cae al nombre —
         * los ids se regeneran al editar la rutina, el nombre sobrevive. Si el ejercicio ya no
         * existe (se reemplazó en la sesión), usa los defaults del modelo.
         */
        private fun performedExercises(sets: List<SetRecord>, routineExercises: List<Exercise>): List<Exercise> {
            val byId = routineExercises.associateBy { it.id }
            val byName = routineExercises.associateBy { it.name.lowercase() }
            val position = routineExercises.withIndex().associate { (i, ex) -> ex.id to i }
            return sets
                .groupBy { it.exerciseId.ifEmpty { it.exerciseName } }
                .values
                // Orden de la rutina: el timestamp de la primera serie no sirve, porque todas se
                // siembran juntas al abrir la sesión.
                .sortedBy { group -> position[group.first().exerciseId] ?: Int.MAX_VALUE }
                .map { group ->
                    val first = group.first()
                    val base = byId[first.exerciseId]
                        ?: byName[first.exerciseName.lowercase()]
                        ?: Exercise(
                            id = first.exerciseId,
                            name = first.exerciseName,
                            muscleGroup = first.muscleGroup,
                            exerciseType = when {
                                first.speedKmh != null -> ExerciseType.CARDIO.name
                                first.reps == 0 && (first.durationSeconds ?: 0) > 0 -> ExerciseType.TIMED.name
                                else -> ExerciseType.STRENGTH.name
                            }
                        )
                    // Las aproximaciones ya las suma el modelo base en los básicos pesados.
                    val effective = group.count { !it.isWarmup }.coerceAtLeast(1)
                    if (base.type == ExerciseType.CARDIO) {
                        base.copy(targetSets = 1, durationSeconds = group.sumOf { it.durationSeconds ?: 0 }
                            .takeIf { it > 0 } ?: base.durationSeconds)
                    } else {
                        base.copy(targetSets = effective)
                    }
                }
        }

        private fun median(values: List<Double>): Double {
            val sorted = values.sorted()
            val mid = sorted.size / 2
            return if (sorted.size % 2 == 1) sorted[mid] else (sorted[mid - 1] + sorted[mid]) / 2
        }

        private fun clampFactor(f: Double) = f.coerceIn(MIN_FACTOR, MAX_FACTOR)
    }
}
