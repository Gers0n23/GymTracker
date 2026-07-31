package com.gcordero.gymtracker.domain.model

/** Respuestas del wizard "Arma mi plan" (rediseno-rutinas.md §5) — 4 preguntas, sin Gemini. */
data class WizardAnswers(
    val daysPerWeek: Int,
    val equipmentProfile: EquipmentProfile,
    val experienceMonths: Int,
    val goal: TrainingGoal
)

/**
 * Matching determinista sobre las plantillas ya publicadas — gratis, instantáneo, explicable
 * (rediseno-rutinas.md §5). Sin llamadas a Gemini: es aritmética simple sobre campos que ya
 * existen en [ProgramTemplate].
 */
object ProgramMatcher {

    /**
     * Devuelve como máximo 2 recomendaciones (rediseno-rutinas.md §5: "2 opciones y no 1 es lo
     * que hace que el resultado se sienta elegido y no impuesto"). Filtro duro primero
     * (experiencia mínima y equipamiento compatible — nunca recomendar un programa que el
     * usuario no puede ejecutar), luego ranking por cercanía de días y objetivo.
     */
    fun recommend(templates: List<ProgramTemplate>, answers: WizardAnswers): List<ProgramTemplate> {
        val eligible = templates.filter { template ->
            template.minExperienceMonths <= answers.experienceMonths &&
                template.equipmentProfileEnum == answers.equipmentProfile
        }
        return eligible
            .sortedWith(
                compareBy(
                    { kotlin.math.abs(it.daysPerWeek - answers.daysPerWeek) },
                    { if (it.goalEnum == answers.goal) 0 else 1 },
                    { it.name }
                )
            )
            .take(2)
    }
}
