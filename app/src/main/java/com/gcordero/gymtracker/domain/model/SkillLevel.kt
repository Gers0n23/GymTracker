package com.gcordero.gymtracker.domain.model

/**
 * Roadmap §16 (rediseno-rutinas.md §8): evita el problema de catálogo-abrumador de JEFIT
 * sin recortar el catálogo — el novato ve por defecto solo BEGINNER, con un toggle "ver todos".
 */
enum class SkillLevel {
    BEGINNER,
    INTERMEDIATE,
    ADVANCED
}
