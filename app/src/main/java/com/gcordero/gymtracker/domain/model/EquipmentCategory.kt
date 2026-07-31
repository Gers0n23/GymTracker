package com.gcordero.gymtracker.domain.model

/**
 * Roadmap §16 (rediseno-rutinas.md §8, eje 3): categoría filtrable de equipamiento.
 * `CatalogExercise.equipment` sigue siendo texto libre para mostrar ("Polea alta",
 * "Prensa de piernas"); esto es lo que permite responder "¿qué puedo hacer con
 * mancuernas?" y generar variantes de programa por perfil de equipamiento.
 */
enum class EquipmentCategory {
    PESO_CORPORAL,
    MANCUERNAS,
    BARRA,
    MAQUINA,
    POLEA,
    BANDA,
    CARDIO
}
