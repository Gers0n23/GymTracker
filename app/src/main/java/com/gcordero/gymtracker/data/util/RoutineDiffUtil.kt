package com.gcordero.gymtracker.data.util

import com.gcordero.gymtracker.domain.model.CatalogExercise
import com.gcordero.gymtracker.domain.model.Exercise
import com.gcordero.gymtracker.domain.model.Routine
import java.util.Locale

/** Un ejercicio existente cuyos campos difieren de lo que propone la IA. */
data class ExerciseChange(val old: Exercise, val new: Exercise) {
    val summary: String
        get() = buildList {
            if (old.targetSets != new.targetSets) add("series ${old.targetSets}→${new.targetSets}")
            if (old.muscleGroup != new.muscleGroup) add("músculo: ${old.muscleGroup}→${new.muscleGroup}")
            if (old.exerciseType != new.exerciseType) add("tipo actualizado")
            if (old.equipment != new.equipment) add("equipo actualizado")
            if (old.notes != new.notes) add("notas actualizadas")
            if (old.secondaryMuscles.toSet() != new.secondaryMuscles.toSet()) add("músculos secundarios actualizados")
        }.joinToString(", ").ifEmpty { "ajustes menores" }
}

/** Diff entre una rutina actual y lo propuesto por la IA, listo para mostrar y aplicar. */
data class RoutineChangeProposal(
    val routineId: String,
    val routineName: String,
    val proposedName: String,
    val proposedDescription: String,
    val added: List<Exercise>,
    val removed: List<Exercise>,
    val modified: List<ExerciseChange>,
    val nameChanged: Boolean,
    val descriptionChanged: Boolean
) {
    val hasChanges: Boolean
        get() = added.isNotEmpty() || removed.isNotEmpty() || modified.isNotEmpty() || nameChanged || descriptionChanged
}

/**
 * Construye el diff entre una rutina (+ejercicios) y lo que propuso la IA. Compartido entre
 * el análisis de una rutina individual y el de un programa completo (varias rutinas a la vez)
 * para no duplicar la lógica de emparejamiento por nombre ni el enriquecimiento con el catálogo.
 */
object RoutineDiffUtil {
    private fun nameKey(name: String) = name.trim().lowercase(Locale.getDefault())

    /** Busca en el catálogo global un ejercicio cuyo nombre o algún alias coincida. */
    private fun matchCatalogExercise(name: String, catalog: List<CatalogExercise>): CatalogExercise? {
        val key = nameKey(name)
        return catalog.firstOrNull { nameKey(it.name) == key }
            ?: catalog.firstOrNull { cat -> cat.aliases.any { nameKey(it) == key } }
    }

    /** Copia el video real y el equipo del catálogo sobre un ejercicio propuesto por la IA. */
    private fun enrichFromCatalog(proposed: Exercise, catalogMatch: CatalogExercise): Exercise =
        proposed.copy(
            catalogExerciseId = catalogMatch.id,
            mediaUrl = catalogMatch.mediaUrl,
            equipment = proposed.equipment.ifBlank { catalogMatch.equipment }
        )

    fun buildProposal(
        currentRoutine: Routine,
        currentExercises: List<Exercise>,
        parsed: RoutineExportUtil.ParsedRoutine,
        catalogExercises: List<CatalogExercise>
    ): RoutineChangeProposal {
        val currentByKey = currentExercises.associateBy { nameKey(it.name) }
        val proposedByKey = parsed.exercises.associateBy { nameKey(it.name) }

        // Los ejercicios NUEVOS que propone la IA nunca traen mediaUrl (el esquema JSON del
        // prompt no se lo pide, a propósito: pedirle que invente un link de YouTube es
        // alucinar una URL que probablemente no exista o no sea el ejercicio correcto). En vez
        // de eso, se busca el nombre contra el catálogo curado por la app y se copia su video
        // real si hay match — igual que hace addExerciseFromCatalog al agregar a mano.
        val added = parsed.exercises
            .filter { nameKey(it.name) !in currentByKey }
            .map { ex -> matchCatalogExercise(ex.name, catalogExercises)?.let { enrichFromCatalog(ex, it) } ?: ex }
        val removed = currentExercises.filter { nameKey(it.name) !in proposedByKey }
        val modified = currentExercises.mapNotNull { old ->
            val new = proposedByKey[nameKey(old.name)] ?: return@mapNotNull null
            val changed = old.muscleGroup != new.muscleGroup ||
                old.targetSets != new.targetSets ||
                old.initialWeight != new.initialWeight ||
                old.equipment != new.equipment ||
                old.notes != new.notes ||
                old.exerciseType != new.exerciseType ||
                old.secondaryMuscles.toSet() != new.secondaryMuscles.toSet()
            if (changed) ExerciseChange(old, new) else null
        }

        return RoutineChangeProposal(
            routineId = currentRoutine.id,
            routineName = currentRoutine.name,
            proposedName = parsed.routine.name,
            proposedDescription = parsed.routine.description,
            added = added,
            removed = removed,
            modified = modified,
            nameChanged = parsed.routine.name.isNotBlank() && parsed.routine.name != currentRoutine.name,
            descriptionChanged = parsed.routine.description.isNotBlank() && parsed.routine.description != currentRoutine.description
        )
    }
}
