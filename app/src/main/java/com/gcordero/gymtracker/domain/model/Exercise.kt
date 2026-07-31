package com.gcordero.gymtracker.domain.model

import com.google.firebase.firestore.Exclude

data class Exercise(
    val id: String = "",
    val routineId: String = "",
    // Referencia al ejercicio en el catálogo global (vacío si fue creado manualmente)
    val catalogExerciseId: String = "",
    val name: String = "",
    val muscleGroup: String = "",
    // Músculos que el ejercicio trabaja de forma indirecta. Se copian del
    // catálogo al añadir el ejercicio y alimentan el mapa de recuperación con
    // carga reducida (ver SECONDARY_MUSCLE_LOAD en DashboardViewModel).
    val secondaryMuscles: List<String> = emptyList(),
    val equipment: String = "",
    val mediaUrl: String = "",
    val order: Int = 0,
    val notes: String = "",
    val targetSets: Int = 3,
    // Peso inicial sugerido para la primera sesión de este ejercicio en la rutina
    val initialWeight: Double = 0.0,
    // Almacenado como String para compatibilidad con Firestore.
    // Documentos existentes sin este campo usarán "STRENGTH" por defecto.
    val exerciseType: String = ExerciseType.STRENGTH.name,
    // Roadmap §16.4 paso 1: prescripción como dato en vez de texto libre en `notes`.
    // Nullable porque las rutinas ya existentes no los tienen — ver [effectiveRepMin]/[effectiveRepMax].
    val repMin: Int? = null,
    val repMax: Int? = null,
    val restSeconds: Int? = null,
    val targetRir: Int? = null,
    // Roadmap §16.4 paso 1b: para que el conteo de volumen por grupo muscular (Fase F) no
    // cuente doble un ejercicio que solo trabaja un lado del cuerpo por serie.
    val isUnilateral: Boolean = false
) {
    /** Acceso type-safe al tipo de ejercicio. */
    @get:Exclude
    val type: ExerciseType
        get() = ExerciseType.entries.find { it.name == exerciseType } ?: ExerciseType.STRENGTH

    // Prioriza el campo estructurado; si no existe, lo deriva de `notes` (rutinas ya creadas
    // antes de este cambio) — nunca aplica a TIMED/CARDIO, donde el mismo patrón son segundos.
    @get:Exclude
    val effectiveRepMin: Int?
        get() = repMin ?: parsedRepRange.first

    @get:Exclude
    val effectiveRepMax: Int?
        get() = repMax ?: parsedRepRange.second

    @get:Exclude
    private val parsedRepRange: Pair<Int?, Int?>
        get() = if (type == ExerciseType.STRENGTH) PrescriptionParser.parseRepRange(notes) else null to null

    @get:Exclude
    val effectiveRestSeconds: Int
        get() = restSeconds ?: 90
}
