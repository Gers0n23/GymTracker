package com.gcordero.gymtracker.domain.util

import com.gcordero.gymtracker.domain.model.BodyMetric
import com.gcordero.gymtracker.domain.model.Exercise
import com.gcordero.gymtracker.domain.model.MuscleGroups
import com.gcordero.gymtracker.domain.model.SetRecord

/**
 * Cálculo de volumen por grupo muscular, compartido entre el Dashboard
 * (mapa de recuperación, progreso por región) y el dashboard de correlación
 * (Fase F del roadmap de negocio). Antes vivía duplicado como funciones
 * privadas de `DashboardViewModel`.
 */

/** Cuánto cuenta un músculo secundario respecto del principal, para el volumen. */
const val SECONDARY_MUSCLE_LOAD = 0.4

/**
 * Un set solo cuenta como volumen real si registró trabajo real y no fue
 * calentamiento. Al iniciar una sesión cada ejercicio arranca con una serie
 * en cero que se guarda igual, así que sin el primer filtro un ejercicio
 * saltado marcaría el músculo como trabajado; sin el segundo, un warm-up
 * ligero infla el volumen "efectivo" (roadmap §16.4 paso 1b).
 */
fun SetRecord.countsForVolume(): Boolean =
    (reps > 0 || (durationSeconds ?: 0) > 0) && !isWarmup

/**
 * Regiones del mapa corporal que trabaja un set, con su peso de carga.
 *
 * El grupo principal se lee del campo denormalizado en el propio [SetRecord]
 * (con fallback por nombre para documentos anteriores a esa denormalización),
 * y los músculos secundarios del ejercicio suman con carga reducida: un
 * remo trabaja bíceps, pero no los fatiga como un curl directo.
 */
fun muscleLoadOf(
    set: SetRecord,
    exerciseByName: Map<String, Exercise>
): Map<String, Double> {
    val exercise = exerciseByName[set.exerciseName]
    val primaryId = MuscleGroups.bodyMapId(set.muscleGroup)
        ?: MuscleGroups.bodyMapId(exercise?.muscleGroup)
    val secondaryIds = (set.secondaryMuscles.ifEmpty { exercise?.secondaryMuscles.orEmpty() })
        .mapNotNull { MuscleGroups.bodyMapId(it) }
        .filter { it != primaryId }
        .distinct()

    val load = mutableMapOf<String, Double>()
    primaryId?.let { load[it] = 1.0 }
    secondaryIds.forEach { load.putIfAbsent(it, SECONDARY_MUSCLE_LOAD) }
    return load
}

/** Región del cuerpo con sus músculos y las medidas de cinta asociadas. */
data class RegionDef(
    val id: String,
    val name: String,
    val muscles: Set<String>,                                    // muscle IDs internos
    val measurements: List<Pair<String, (BodyMetric) -> Double?>> // medidas de cinta asociadas
)

/**
 * Pares región muscular ↔ medida de cinta ya validados con el entrenador
 * (roadmap §5): piernas cruza contra muslo/pantorrilla, brazos contra
 * bíceps/antebrazo, etc. Reutilizado por el Dashboard (progreso por región)
 * y por el dashboard de correlación (Fase F).
 */
val CORRELATION_REGIONS: List<RegionDef> = listOf(
    RegionDef(
        "legs", "Piernas", setOf("quads", "hamstrings", "glutes", "calves"),
        listOf("Muslo" to BodyMetric::thighCm, "Pantorrilla" to BodyMetric::calfCm)
    ),
    RegionDef("back", "Espalda", setOf("back"), emptyList()),
    RegionDef(
        "chest", "Pecho", setOf("chest"),
        listOf("Pecho" to BodyMetric::chestCm)
    ),
    RegionDef("shoulders", "Hombros", setOf("shoulders"), emptyList()),
    RegionDef(
        "arms", "Brazos", setOf("biceps", "triceps"),
        listOf("Bíceps" to BodyMetric::bicepCm, "Antebrazo" to BodyMetric::forearmCm)
    ),
    RegionDef(
        "core", "Core", setOf("core"),
        listOf("Cintura" to BodyMetric::waistCm)
    )
)
