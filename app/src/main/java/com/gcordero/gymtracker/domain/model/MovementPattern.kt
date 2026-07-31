package com.gcordero.gymtracker.domain.model

/**
 * Roadmap §16 (rediseno-rutinas.md §8, eje 2): patrón de movimiento, no grupo muscular.
 * Habilita sustitución inteligente real (RDL sí reemplaza hip thrust, patada de glúteo
 * en polea no) y auditoría de balance del programa (ratio empuje:tracción).
 */
enum class MovementPattern {
    EMPUJE_HORIZONTAL,
    EMPUJE_VERTICAL,
    TRACCION_HORIZONTAL,
    TRACCION_VERTICAL,
    DOMINANTE_RODILLA,
    DOMINANTE_CADERA,
    UNILATERAL_PIERNA,
    ANTI_EXTENSION,
    ANTI_ROTACION,
    ANTI_FLEXION_LATERAL,
    AISLAMIENTO,
    LOCOMOCION
}
