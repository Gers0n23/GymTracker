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
    // Duración por serie en TIMED (ej. plancha) o del bloque completo en CARDIO. Nullable
    // porque las rutinas ya existentes lo describen solo en `notes` — ver [effectiveDurationSeconds].
    val durationSeconds: Int? = null,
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

    /**
     * Descanso a aplicar entre series.
     *
     * Antes el fallback era 90 s para absolutamente todo, y como las rutinas cargadas por
     * `DataPopulator` no definen `restSeconds`, en la práctica TODA la app usaba 90 s — mientras
     * el tutorial le prometía al usuario que "el tiempo ya viene ajustado a este ejercicio".
     *
     * 90 s en una sentadilla pesada no alcanza para recuperar el fosfágeno y compromete la serie
     * siguiente; 90 s en un curl de bíceps alarga la sesión sin beneficio. El default ahora se
     * deriva del tipo de ejercicio, el grupo muscular y el equipamiento, sin pedirle nada al
     * usuario. Un `restSeconds` explícito siempre manda sobre esto.
     */
    @get:Exclude
    val effectiveRestSeconds: Int
        get() = restSeconds ?: defaultRestSeconds

    @get:Exclude
    private val defaultRestSeconds: Int
        get() {
            if (type == ExerciseType.TIMED) return 45
            if (type == ExerciseType.CARDIO) return 60

            val muscle = muscleGroup.lowercase()
            val equip = equipment.lowercase()
            val isLowerBody = listOf("pierna", "cuádriceps", "cuadriceps", "glúteo", "gluteo", "isquio")
                .any { muscle.contains(it) }
            val isCore = listOf("core", "abdomen", "abdominal", "lumbar").any { muscle.contains(it) }
            val isCompoundGear = listOf("barra", "barbell", "peso corporal", "bodyweight")
                .any { equip.contains(it) }
            val isIsolationGear = listOf("mancuerna", "polea", "máquina", "maquina", "cable", "dumbbell", "machine")
                .any { equip.contains(it) }

            return when {
                isCore -> 45
                // Básico pesado multiarticular de tren inferior con barra o peso corporal.
                isLowerBody && isCompoundGear -> 180
                isLowerBody -> 120
                isCompoundGear -> 150
                isIsolationGear -> 75
                else -> 90
            }
        }

    // Prioriza el campo estructurado; si no existe, lo deriva de `notes` ("2 × 40 seg",
    // "15–20 minutos"). Solo aplica a TIMED/CARDIO, donde SÍ describe segundos/minutos.
    @get:Exclude
    val effectiveDurationSeconds: Int?
        get() = durationSeconds ?: parsedDurationSeconds

    @get:Exclude
    private val parsedDurationSeconds: Int?
        get() = if (type == ExerciseType.STRENGTH) null else PrescriptionParser.parseDurationSeconds(notes)
}
