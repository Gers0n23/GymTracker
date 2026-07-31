package com.gcordero.gymtracker.ui.screens.routines

import com.gcordero.gymtracker.domain.model.EquipmentProfile
import com.gcordero.gymtracker.domain.model.SplitType
import com.gcordero.gymtracker.domain.model.TrainingGoal
import com.gcordero.gymtracker.domain.model.TrainingLevel

/** Etiquetas en español para los enums de `program_templates`, compartidas entre catálogo, ficha y wizard. */
object ProgramLabels {
    fun level(level: TrainingLevel): String = when (level) {
        TrainingLevel.BEGINNER -> "Principiante"
        TrainingLevel.INTERMEDIATE -> "Intermedio"
        TrainingLevel.ADVANCED -> "Avanzado"
    }

    fun goal(goal: TrainingGoal): String = when (goal) {
        TrainingGoal.HYPERTROPHY -> "Ganar músculo"
        TrainingGoal.STRENGTH -> "Fuerza"
        TrainingGoal.FAT_LOSS -> "Bajar grasa"
        TrainingGoal.GENERAL_HEALTH -> "Salud general"
    }

    fun splitType(splitType: SplitType): String = when (splitType) {
        SplitType.FULL_BODY -> "Full body"
        SplitType.UPPER_LOWER -> "Torso/Pierna"
        SplitType.PPL -> "Empuje/Tirón/Pierna"
    }

    fun equipmentProfile(equipmentProfile: EquipmentProfile): String = when (equipmentProfile) {
        EquipmentProfile.FULL_GYM -> "Gimnasio completo"
        EquipmentProfile.MACHINES_ONLY -> "Solo máquinas"
        EquipmentProfile.HOME_DUMBBELL -> "Casa con mancuernas"
    }

    fun duration(durationWeeks: Int): String =
        if (durationWeeks <= 0) "Sin fecha de término" else "$durationWeeks semanas"
}
