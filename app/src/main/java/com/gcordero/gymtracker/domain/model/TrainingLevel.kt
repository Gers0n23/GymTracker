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
    ADVANCED
}
