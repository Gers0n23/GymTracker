package com.gcordero.gymtracker.domain.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.Exclude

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
    /**
     * Zona de intensidad percibida del bloque de cardio, 1–5.
     *
     * Sin esto no se puede distinguir un LISS de recuperación de un cardio duro: la rutina puede
     * decir "intensidad moderada, debes poder mantener una conversación" y no había dónde
     * registrar si eso se cumplió. Es RPE aplicado a cardio, así que no requiere pulsómetro; si
     * más adelante entra Health Connect, la FC media puede autocompletarlo.
     */
    val cardioZone: Int? = null,
    val isPersonalBest: Boolean = false,
    // Roadmap §16.4 paso 1b: para que el conteo de volumen (Fase F) excluya series de
    // calentamiento — sin este campo, un warm-up ligero infla el volumen "efectivo" registrado.
    val isWarmup: Boolean = false,
    val timestamp: Timestamp = Timestamp.now(),
    /**
     * Solo en memoria durante la sesión activa (nunca se escribe en Firestore).
     *
     * Tras el descanso, la serie siguiente nace pre-rellenada con peso/reps/RIR de la anterior
     * para ahorrar toques. Sin esta marca esa copia ya contaba como trabajo real: si hacías 3 de
     * 4 series y pasabas al siguiente ejercicio, la 4ª —que nunca hiciste— se guardaba en el
     * historial y alimentaba el ProgressionEngine. Se limpia al tocar "Serie hecha" o al editarla.
     */
    @get:Exclude
    val pendingConfirmation: Boolean = false
) {
    /**
     * `true` si la serie tiene trabajo realmente registrado por el usuario.
     *
     * ActiveSessionViewModel siembra una serie vacía por cada ejercicio de la rutina al iniciar
     * la sesión, así que "existe un SetRecord" NO significa "el usuario hizo el ejercicio". Sin
     * este filtro se guardan series de 0 reps que el historial, el conteo de volumen y el
     * ProgressionEngine leen como una sesión válida.
     */
    val hasRealWork: Boolean
        get() = !pendingConfirmation && (reps > 0 || (durationSeconds ?: 0) > 0)

    /** Distancia estimada en km (solo para CARDIO). */
    val distanceKm: Double?
        get() = if (speedKmh != null && durationSeconds != null)
            speedKmh * (durationSeconds / 3600.0)
        else null
}
