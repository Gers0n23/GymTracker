package com.gcordero.gymtracker.domain.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.Exclude

data class User(
    val id: String = "",
    val name: String = "",
    val email: String = "",
    val heightCm: Double? = null,
    val birthDate: Timestamp? = null,
    val weightUnit: String = "kg",
    val createdAt: Timestamp = Timestamp.now(),
    // Almacenado como String por compatibilidad Firestore. Se escribe una vez en el onboarding
    // extendido (roadmap §4 pantalla 4) a partir de los meses de experiencia declarados.
    val trainingLevel: String? = null,
    // Plan (Routine.plan) que el usuario marcó como el que está ejecutando actualmente.
    // null/"" cuando aún no ha marcado ninguno explícitamente.
    val activePlan: String? = null,
    // Cuota mensual de IA (roadmap §3): cuántos de los N análisis gratis del mes ya se usaron
    // y a qué mes corresponde ese conteo ("yyyyMM"). Regla no negociable: null en cualquiera de
    // los dos campos se trata como "aún no ha usado nada este mes", nunca como bloqueado — ver
    // AiUsageRepository.
    val aiUsageCount: Int? = null,
    val aiUsageMonthKey: String? = null,
    // Minutos que el usuario tiene para entrenar por sesión. null = sin límite. Las rutinas que
    // se pasan se marcan en Rutinas y la sesión activa ofrece una versión ajustada (fitToBudget).
    val sessionBudgetMinutes: Int? = null
) {
    /**
     * Nivel efectivo, con el default de rediseno-rutinas.md §4: "los usuarios existentes no se
     * re-clasifican por nivel. Sin trainingLevel, se asume intermedio (RIR habilitado, sin
     * sugerencias)" — nunca BEGINNER por default, porque eso ocultaría RIR a alguien que ya
     * entrena en serio solo por no haber pasado por el onboarding nuevo.
     */
    @get:Exclude
    val trainingLevelEnum: TrainingLevel
        get() = trainingLevel?.let { raw -> TrainingLevel.entries.find { it.name == raw } }
            ?: TrainingLevel.INTERMEDIATE
}
