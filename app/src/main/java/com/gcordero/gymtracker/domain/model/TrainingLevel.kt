package com.gcordero.gymtracker.domain.model

/**
 * Nivel de experiencia de entrenamiento, distinto de [SkillLevel] (que clasifica ejercicios
 * individuales del catálogo). Este se guarda en `users/{uid}.trainingLevel` (rediseno-rutinas.md
 * §4) y determina qué plantillas de `program_templates` se recomiendan en el wizard, y si el
 * RIR se habilita en `ActiveSession`.
 */
enum class TrainingLevel {
    BEGINNER,
    INTERMEDIATE,
    ADVANCED;

    companion object {
        /**
         * Bucketiza los meses de experiencia que ya se preguntan en la pantalla 4 del onboarding
         * y en el wizard "Arma mi plan" (0/4/15/36 son los valores reales de esos botones) según
         * los umbrales de rediseno-rutinas.md §4: "Novato (0-3 meses) | Intermedio (3-12) | Pro (12+)".
         */
        fun fromExperienceMonths(months: Int): TrainingLevel = when {
            months < 3 -> BEGINNER
            months < 12 -> INTERMEDIATE
            else -> ADVANCED
        }
    }
}
