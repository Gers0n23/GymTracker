package com.gcordero.gymtracker.domain.model

/**
 * Perfil de equipamiento de un `ProgramTemplate` — distinto de [EquipmentCategory], que
 * clasifica un ejercicio individual. Responde "¿dónde vas a entrenar?" (wizard P2).
 */
enum class EquipmentProfile {
    FULL_GYM,
    MACHINES_ONLY,
    HOME_DUMBBELL
}
