package com.gcordero.gymtracker.domain.model

import com.google.firebase.Timestamp

data class WorkoutSession(
    val id: String = "",
    val userId: String = "",
    val routineId: String = "",
    val routineName: String = "",
    val startTime: Timestamp = Timestamp.now(),
    val endTime: Timestamp? = null,
    val totalWeightLifted: Double = 0.0,
    val comments: String = "",
    val rpe: Int? = null, // Rate of Perceived Exertion
    val sleepQuality: Int? = null, // 1–5
    val energyLevel: Int? = null,   // 1–5
    val proteinConsumedPreviousDay: Int? = null, // Track previous day's complete protein intake
    val caloriesBurned: Int = 0 // Estimated kcal burned during the session
)

data class SetRecord(
    val id: String = "",
    val sessionId: String = "",
    // Denormalizado desde WorkoutSession.userId al guardar, para poder consultar
    // el mejor histórico de un ejercicio (detección de PR) sin tener que leer
    // primero todas las sesiones del usuario y hacer join en memoria.
    val userId: String = "",
    val exerciseId: String = "",
    val exerciseName: String = "",
    // Denormalizado desde Exercise.muscleGroup al guardar la sesión, para poder
    // agrupar sets por grupo muscular con una sola query (sin join con exercises).
    // Documentos antiguos no tienen este campo → fallback por exerciseName.
    val muscleGroup: String = "",
    // También denormalizado desde Exercise.secondaryMuscles, por la misma razón.
    val secondaryMuscles: List<String> = emptyList(),
    val setNumber: Int = 1,
    // STRENGTH
    val weight: Double = 0.0,
    val reps: Int = 0,
    val rir: Int? = null, // Reps In Reserve
    // TIMED (plancha, isométricos)
    val durationSeconds: Int? = null,
    // CARDIO (trotadora, elíptica)
    val speedKmh: Double? = null,
    val inclinePercent: Double? = null,
    val isPersonalBest: Boolean = false,
    // Roadmap §16.4 paso 1b: para que el conteo de volumen (Fase F) excluya series de
    // calentamiento — sin este campo, un warm-up ligero infla el volumen "efectivo" registrado.
    val isWarmup: Boolean = false,
    val timestamp: Timestamp = Timestamp.now()
) {
    /** Distancia estimada en km (solo para CARDIO). */
    val distanceKm: Double?
        get() = if (speedKmh != null && durationSeconds != null)
            speedKmh * (durationSeconds / 3600.0)
        else null
}
