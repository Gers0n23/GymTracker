package com.gcordero.gymtracker.domain.model

/**
 * Representa un ejercicio del catálogo global compartido entre todos los usuarios.
 * Colección de Firestore: "exercise_catalog" (sin userId, es global).
 */
data class CatalogExercise(
    val id: String = "",
    val name: String = "",
    // Grupo muscular principal (ej: "Pecho", "Espalda", "Piernas", etc.)
    val muscleGroup: String = "",
    // Músculos secundarios trabajados
    val secondaryMuscles: List<String> = emptyList(),
    // Equipamiento requerido (ej: "Barra", "Mancuernas", "Polea alta")
    val equipment: String = "",
    // STRENGTH, TIMED o CARDIO
    val exerciseType: String = ExerciseType.STRENGTH.name,
    // URL de video demostrativo de referencia
    val mediaUrl: String = "",
    // URL de GIF de ejecución específico del ejercicio (no del grupo muscular). Vacío hasta
    // que exista la biblioteca de GIFs — la ficha ya está lista para leerlo, sin placeholder
    // genérico mientras tanto.
    val gifUrl: String = "",
    // Instrucciones / tips de técnica
    val notes: String = "",
    /**
     * Lista de sinónimos searchables: nombres en inglés, nombres de máquinas,
     * formas coloquiales, variantes, etc. Se usa para buscar de forma flexible.
     * Ejemplo para "Jalón al Pecho": ["Lat Pulldown", "Jalón Dorsal", "Polea al Pecho"]
     */
    val aliases: List<String> = emptyList(),
    // Roadmap §16.4 pasos 1/1b: mismos campos de prescripción que `Exercise`, para que al
    // agregar desde el catálogo (`addExerciseFromCatalog`) se copien directo. Sin UI de edición
    // de catálogo hoy — se completan al enriquecer el catálogo en el paso 2b.
    val repMin: Int? = null,
    val repMax: Int? = null,
    val restSeconds: Int? = null,
    val targetRir: Int? = null,
    val isUnilateral: Boolean = false,
    // Roadmap §16.4 paso 2b: taxonomía de tres ejes (rediseno-rutinas.md §8) para
    // sustitución inteligente y filtrado real ("¿qué puedo hacer con mancuernas?").
    val equipmentCategory: String = EquipmentCategory.MAQUINA.name,
    val movementPattern: String = MovementPattern.AISLAMIENTO.name,
    // Compuesto (multiarticular) vs. accesorio (aislamiento) — etiqueta de una palabra
    // que evita que un novato arme un día entero con ejercicios de aislamiento.
    val isCompound: Boolean = false,
    // BEGINNER por defecto: el catálogo filtrado por nivel debe pecar de mostrar de más
    // antes que ocultar un ejercicio simple por falta de clasificación.
    val skillLevel: String = SkillLevel.BEGINNER.name,
    // Carga axial real sobre la columna (sentadilla/peso muerto/press militar con barra) —
    // es lo que hace ejecutable la pregunta de lesiones del onboarding (pantalla 5).
    val axialLoad: Boolean = false,
    // Tags libres: "rodilla", "hombro", "lumbar" — cruza con las lesiones declaradas por el usuario.
    val contraindicatedFor: List<String> = emptyList(),
    // IDs de otros CatalogExercise equivalentes. Vacío hoy: requiere que el catálogo ya
    // exista en Firestore (los IDs se asignan al sembrar) — se completa en una pasada aparte.
    val substituteIds: List<String> = emptyList(),
    // Nota de montaje/setup ("ajusta el asiento a la altura del pecho") — distinta de
    // `notes` (técnica de ejecución), pensada para cuando exista biblioteca con foto/video.
    val setupNote: String = ""
) {
    val type: ExerciseType
        get() = ExerciseType.entries.find { it.name == exerciseType } ?: ExerciseType.STRENGTH

    val equipmentCategoryEnum: EquipmentCategory
        get() = EquipmentCategory.entries.find { it.name == equipmentCategory } ?: EquipmentCategory.MAQUINA

    val movementPatternEnum: MovementPattern
        get() = MovementPattern.entries.find { it.name == movementPattern } ?: MovementPattern.AISLAMIENTO

    val skillLevelEnum: SkillLevel
        get() = SkillLevel.entries.find { it.name == skillLevel } ?: SkillLevel.BEGINNER
}
