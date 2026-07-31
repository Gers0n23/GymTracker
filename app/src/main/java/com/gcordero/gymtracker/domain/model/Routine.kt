package com.gcordero.gymtracker.domain.model

data class Routine(
    val id: String = "",
    val userId: String = "",
    val name: String = "",
    val description: String = "",
    val daysOfWeek: List<Int> = emptyList(), // 1 = Monday, 7 = Sunday
    val muscleGroups: List<String> = emptyList(),
    val plan: String = "", // Agrupador: "Casa", "Gym"... "" = Sin plan
    val createdAt: Long = System.currentTimeMillis(),
    // Roadmap §16.4 paso 3 / rediseno-rutinas.md §6.3: "" = rutina propia, creada desde cero.
    // Si viene de un `ProgramTemplate`, queda su id + versión para trazabilidad de analítica
    // — nunca para bloquear edición: "Usar este programa" COPIA, nunca referencia.
    val templateId: String = "",
    val templateVersion: Int = 0,
    val dayIndex: Int = 0,
    val level: String = "",
    val goal: String = "",
    val splitType: String = "",
    val equipmentProfile: String = "",
    // El usuario tocó algo desde que se copió de la plantilla — dispara el snackbar único
    // "Ahora es tu rutina" (rediseno-rutinas.md §4, mecanismo 3) la primera vez que pasa a true.
    val isCustomized: Boolean = false
)
