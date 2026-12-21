package com.gcordero.gymtracker.domain.model

/**
 * Un ejercicio prescrito dentro de un día de un [ProgramTemplate] — la prescripción ya nace
 * como dato (roadmap §16.4 paso 1), a diferencia de las 5 rutinas originales de `DataPopulator`.
 * `catalogExerciseId`/`nameSnapshot`/`muscleGroupSnapshot` se resuelven una sola vez al sembrar
 * (`ProgramTemplateSeeder`) contra el catálogo ya poblado — snapshot para no depender de un
 * join en cada lectura y para que "Usar este programa" pueda copiar sin golpear Firestore
 * ejercicio por ejercicio.
 */
data class ProgramExercise(
    val order: Int = 0,
    val catalogExerciseId: String = "",
    val nameSnapshot: String = "",
    val muscleGroupSnapshot: String = "",
    val targetSets: Int = 3,
    val repMin: Int = 8,
    val repMax: Int = 12,
    // Nullable y en null para todo programa BEGINNER (rediseno-rutinas.md §4): pedir RIR a
    // alguien en su primera semana genera dato basura que envenena el futuro motor de progresión.
    val targetRir: Int? = null,
    val restSeconds: Int = 90,
    val isUnilateral: Boolean = false
)

/** Un día de entrenamiento dentro de un [ProgramTemplate]. `dayIndex`, no día de la semana. */
data class ProgramDay(
    val dayIndex: Int = 1,
    val name: String = "",
    val focus: String = "",
    val muscleGroups: List<String> = emptyList(),
    val exercises: List<ProgramExercise> = emptyList()
)

/**
 * Plantilla global de programa curado (rediseno-rutinas.md §6.1) — colección `program_templates`,
 * sin `userId`. "Usar este programa" (Fase L bloque 3, roadmap §16.4 paso 3) COPIA cada
 * [ProgramDay] a una [Routine] propia del usuario; la plantilla nunca se referencia.
 *
 * `days` va embebido en el mismo documento (no como subcolección aparte, a diferencia del
 * diseño original de rediseno-rutinas.md §6.1): un programa completo siempre se lee de una vez
 * para `program_detail` y para la copia, y el tamaño total (≤9 programas, pocos KB cada uno)
 * está lejos del límite de 1 MiB de un documento — una subcolección solo agregaría una lectura
 * extra sin beneficio real a esta escala.
 */
data class ProgramTemplate(
    val id: String = "",
    val slug: String = "",
    val name: String = "",
    val subtitle: String = "",
    val version: Int = 1,
    val level: String = TrainingLevel.BEGINNER.name,
    val goal: String = TrainingGoal.GENERAL_HEALTH.name,
    val splitType: String = SplitType.FULL_BODY.name,
    val daysPerWeek: Int = 3,
    // 0 = perpetuo (sin fecha de término, ej. "Mínimo Viable")
    val durationWeeks: Int = 8,
    // Solo respaldo para un programa sin `days`: la UI calcula la duración desde los ejercicios
    // (estimateProgramDayMinutes). Este número tipeado a mano subestimaba hasta un 30%.
    val estimatedSessionMinutes: Int = 45,
    val equipmentProfile: String = EquipmentProfile.FULL_GYM.name,
    // Precalculado y auditado al sembrar (sumado desde `days`, nunca tipeado a mano) — es la
    // red de seguridad contra el hallazgo #1 del roadmap (rutina etiquetada "Glúteos" sin
    // ningún ejercicio de glúteo). Ver `ProgramTemplateSeeder.computeWeeklySetsPerMuscle`.
    val weeklySetsPerMuscle: Map<String, Int> = emptyMap(),
    val minExperienceMonths: Int = 0,
    // Curaduría explícita (rediseno-rutinas.md §12): "para quién es / para quién NO es".
    val forWhom: String = "",
    val notForWhom: String = "",
    // Copy del wizard bajo "Por qué este" (rediseno-rutinas.md §5) — razón concreta, no genérica.
    val whyThis: String = "",
    val authorNote: String = "",
    val isPublished: Boolean = true,
    val publishedAt: Long = System.currentTimeMillis(),
    val days: List<ProgramDay> = emptyList()
) {
    val levelEnum: TrainingLevel
        get() = TrainingLevel.entries.find { it.name == level } ?: TrainingLevel.BEGINNER

    val goalEnum: TrainingGoal
        get() = TrainingGoal.entries.find { it.name == goal } ?: TrainingGoal.GENERAL_HEALTH

    val splitTypeEnum: SplitType
        get() = SplitType.entries.find { it.name == splitType } ?: SplitType.FULL_BODY

    val equipmentProfileEnum: EquipmentProfile
        get() = EquipmentProfile.entries.find { it.name == equipmentProfile } ?: EquipmentProfile.FULL_GYM
}
