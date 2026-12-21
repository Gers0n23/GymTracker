package com.gcordero.gymtracker.domain.model

import kotlin.math.roundToInt

/**
 * Estimación de cuánto dura de verdad una rutina en el gimnasio.
 *
 * Historia: primero eran 7 min fijos por ejercicio; luego `series × (descanso + 40 s) + 60 s` de
 * cambio + 5 min. Las dos versiones describían una sesión de laboratorio y subestimaban de forma
 * sistemática — rutinas que decían ~40 min tomaban 60–90 en la práctica. Lo que faltaba:
 *
 * 1. **El descanso real no es el del cronómetro.** Anotar la serie, cargar discos, tomar agua y
 *    mirar el celular estiran el descanso ~1,3× sobre lo prescrito ([REST_REAL_FACTOR]).
 * 2. **Series de aproximación.** Un básico pesado lleva 2–3 series ligeras antes de las efectivas
 *    que la rutina nunca lista ([RAMP_UP_SECONDS] en los primeros [RAMP_UP_EXERCISES] básicos).
 * 3. **Unilaterales.** `Exercise.isUnilateral` existía y no se usaba: zancadas o remo con mancuerna
 *    hacen cada serie dos veces (una por lado).
 * 4. **Transiciones.** Llegar a la estación, esperar turno y montar barra o banco son 2–3 min, no 60 s.
 * 5. **Trabajo por serie según las reps**, no 40 s fijos para 5 reps y para 15 por igual.
 *
 * Aun así, cada persona entrena a su ritmo: este modelo es el punto de partida, y
 * [com.gcordero.gymtracker.domain.util.DurationCalibration] lo corrige con la duración real de las
 * sesiones del usuario ([estimateWorkout]).
 */
object WorkoutDurationModel {
    /** Entrada en calor general (movilidad, bici suave) antes del primer ejercicio. */
    const val GENERAL_WARMUP_SECONDS = 8 * 60
    /** Descanso real / descanso prescrito. */
    const val REST_REAL_FACTOR = 1.3
    const val SECONDS_PER_REP = 4
    /** Preparación de cada serie: agarrar la barra, acomodarse, respirar. */
    const val SET_SETUP_SECONDS = 15
    /** Caminar a la estación + montar barra/rack/discos. */
    const val TRANSITION_HEAVY_SECONDS = 150
    /** Caminar a la estación + ajustar máquina/mancuernas. */
    const val TRANSITION_LIGHT_SECONDS = 100
    const val TRANSITION_FLOOR_SECONDS = 60
    const val TRANSITION_CARDIO_SECONDS = 90
    /** 2 series de aproximación (~30 s de trabajo + ~60 s de cambio de discos cada una). */
    const val RAMP_UP_SECONDS = 180
    const val RAMP_UP_EXERCISES = 2
    const val DEFAULT_REPS = 10
    const val DEFAULT_TIMED_SECONDS = 45
    const val DEFAULT_CARDIO_SECONDS = 15 * 60

    /** Margen antes de decir que una rutina "se pasa" del tiempo disponible. */
    const val BUDGET_TOLERANCE_MINUTES = 3

    /** Opciones de tiempo disponible que ofrece la UI. null = sin límite. */
    val BUDGET_OPTIONS: List<Int?> = listOf(30, 45, 60, 75, 90, null)
}

/**
 * Básico pesado: los que llevan series de aproximación y montaje de barra. Se apoya en el mismo
 * criterio que deriva el descanso por defecto ([Exercise.effectiveRestSeconds] ≥ 150 s solo se da
 * en multiarticulares con barra o tren inferior pesado) más el equipamiento explícito.
 */
private val Exercise.isHeavyCompound: Boolean
    get() = type == ExerciseType.STRENGTH && (effectiveRestSeconds >= 150 || usesBarbellSetup)

private val Exercise.usesBarbellSetup: Boolean
    get() {
        val equip = equipment.lowercase()
        return listOf("barra", "barbell", "smith", "rack", "multipower").any { equip.contains(it) }
    }

private fun Exercise.transitionSeconds(): Int = when (type) {
    ExerciseType.CARDIO -> WorkoutDurationModel.TRANSITION_CARDIO_SECONDS
    ExerciseType.TIMED -> WorkoutDurationModel.TRANSITION_FLOOR_SECONDS
    ExerciseType.STRENGTH -> if (usesBarbellSetup) WorkoutDurationModel.TRANSITION_HEAVY_SECONDS
        else WorkoutDurationModel.TRANSITION_LIGHT_SECONDS
}

/** Trabajo de UNA serie, contando ambos lados si es unilateral. */
private fun Exercise.workSecondsPerSet(): Int {
    val sides = if (isUnilateral) 2 else 1
    return when (type) {
        ExerciseType.CARDIO -> effectiveDurationSeconds ?: WorkoutDurationModel.DEFAULT_CARDIO_SECONDS
        ExerciseType.TIMED ->
            (effectiveDurationSeconds ?: WorkoutDurationModel.DEFAULT_TIMED_SECONDS) * sides +
                WorkoutDurationModel.SET_SETUP_SECONDS
        ExerciseType.STRENGTH -> {
            val reps = (effectiveRepMax ?: WorkoutDurationModel.DEFAULT_REPS).coerceIn(1, 30)
            reps * WorkoutDurationModel.SECONDS_PER_REP * sides + WorkoutDurationModel.SET_SETUP_SECONDS
        }
    }
}

private fun Exercise.realRestSeconds(): Int =
    (effectiveRestSeconds * WorkoutDurationModel.REST_REAL_FACTOR).roundToInt()

/**
 * Segundos que toma un ejercicio completo.
 *
 * @param sets series a contar (por defecto las prescritas).
 * @param includeTransition false cuando el ejercicio ya está en curso (ya estás en la estación).
 * @param includeRampUp si suma las series de aproximación.
 * @param restBeforeFirstSet true cuando ya se hizo al menos una serie: la siguiente viene después
 *   de un descanso, no de una transición.
 */
fun exerciseDurationSeconds(
    exercise: Exercise,
    sets: Int = exercise.targetSets,
    includeTransition: Boolean = true,
    includeRampUp: Boolean = false,
    restBeforeFirstSet: Boolean = false
): Int {
    if (sets <= 0) return 0
    val transition = if (includeTransition) exercise.transitionSeconds() else 0
    if (exercise.type == ExerciseType.CARDIO) {
        // El bloque de cardio es uno solo aunque la rutina diga "1 serie".
        return transition + exercise.workSecondsPerSet()
    }
    // El descanso después de la última serie no se cuenta: lo reemplaza la transición al siguiente.
    val rests = if (restBeforeFirstSet) sets else sets - 1
    val rampUp = if (includeRampUp) WorkoutDurationModel.RAMP_UP_SECONDS else 0
    return transition + rampUp + sets * exercise.workSecondsPerSet() + rests * exercise.realRestSeconds()
}

/** Duración del modelo base (sin calibrar) en segundos. */
fun estimateBaseSeconds(exercises: List<Exercise>): Int {
    if (exercises.isEmpty()) return 0
    // Si la rutina abre con cardio, ese bloque YA es la entrada en calor.
    val warmup = if (exercises.first().type == ExerciseType.CARDIO) 0
        else WorkoutDurationModel.GENERAL_WARMUP_SECONDS
    var rampUpsLeft = WorkoutDurationModel.RAMP_UP_EXERCISES
    return warmup + exercises.sumOf { ex ->
        val rampUp = ex.isHeavyCompound && rampUpsLeft > 0
        if (rampUp) rampUpsLeft--
        exerciseDurationSeconds(ex, includeRampUp = rampUp)
    }
}

/**
 * Cuánto falta para terminar a partir de donde va la sesión.
 *
 * @param doneSets series ya registradas por ejercicio (id → cantidad).
 */
fun estimateRemainingSeconds(exercises: List<Exercise>, doneSets: Map<String, Int>): Int =
    exercises.sumOf { ex ->
        val done = doneSets[ex.id] ?: 0
        val target = if (ex.type == ExerciseType.CARDIO) 1 else ex.targetSets.coerceAtLeast(1)
        val remaining = (target - done).coerceAtLeast(0)
        exerciseDurationSeconds(
            ex,
            sets = remaining,
            includeTransition = done == 0,
            restBeforeFirstSet = done > 0
        )
    }

/**
 * Duración estimada de una rutina.
 *
 * @param factor corrección personal (duración real / estimada) de la calibración; 1.0 sin historial.
 * @param samples cuántas sesiones respaldan ese factor — define el ancho del rango mostrado.
 */
data class WorkoutEstimate(
    val minutes: Int,
    val lowMinutes: Int,
    val highMinutes: Int,
    val isPersonalized: Boolean
) {
    /** "50–60 min" — un rango honesto en vez de una precisión que el modelo no tiene. */
    val label: String
        get() = if (highMinutes - lowMinutes < 5) "~$minutes min" else "$lowMinutes–$highMinutes min"

    fun exceeds(budgetMinutes: Int?): Boolean =
        budgetMinutes != null && budgetMinutes > 0 &&
            minutes > budgetMinutes + WorkoutDurationModel.BUDGET_TOLERANCE_MINUTES
}

fun estimateWorkout(exercises: List<Exercise>, factor: Double = 1.0, samples: Int = 0): WorkoutEstimate {
    if (exercises.isEmpty()) return WorkoutEstimate(30, 30, 30, false)
    val minutes = (estimateBaseSeconds(exercises) * factor / 60.0).coerceAtLeast(15.0)
    // Sin historial el modelo genérico puede errar ±15%; con varias sesiones propias, bastante menos.
    val spread = when {
        samples >= 4 -> 0.06
        samples >= 2 -> 0.10
        else -> 0.15
    }
    return WorkoutEstimate(
        minutes = minutes.roundToInt(),
        lowMinutes = roundTo5Down(minutes * (1 - spread)),
        highMinutes = roundTo5Up(minutes * (1 + spread)),
        isPersonalized = samples > 0
    )
}

/** Atajo del modelo base sin calibrar, en minutos. */
fun estimateWorkoutMinutes(exercises: List<Exercise>): Int = estimateWorkout(exercises).minutes

/** Estimación de un día de un programa del catálogo, sin depender de un número tipeado a mano. */
fun estimateProgramDayMinutes(day: ProgramDay): Int =
    estimateWorkoutMinutes(day.exercises.map { it.toEstimationExercise() })

private fun ProgramExercise.toEstimationExercise() = Exercise(
    name = nameSnapshot,
    muscleGroup = muscleGroupSnapshot,
    order = order,
    targetSets = targetSets,
    repMin = repMin,
    repMax = repMax,
    restSeconds = restSeconds,
    isUnilateral = isUnilateral
)

private fun roundTo5Down(v: Double) = ((v / 5).toInt() * 5).coerceAtLeast(10)
private fun roundTo5Up(v: Double) = kotlin.math.ceil(v / 5).toInt() * 5

// ── Ajuste al tiempo disponible ───────────────────────────────────────────────

/**
 * Resultado de recortar una rutina para que quepa en [budgetMinutes].
 *
 * @param exercises la rutina ya ajustada (solo para esta sesión; nunca se escribe en Firestore).
 * @param changes descripción legible de cada recorte, para mostrarle al usuario qué se sacrificó.
 * @param fits false si ni recortando todo lo recortable se llega al presupuesto.
 */
data class BudgetFit(
    val exercises: List<Exercise>,
    val changes: List<String>,
    val estimatedMinutes: Int,
    val fits: Boolean
)

/**
 * Recorta la rutina hasta que quepa en el tiempo disponible, en el orden en que un entrenador
 * sacrificaría volumen:
 *
 * 1. Una serie menos a los accesorios y al core, del último al primero, sin bajar de 2.
 * 2. Cardio acortado hasta la mitad (mínimo 10 min).
 * 3. Se quitan los últimos accesorios/core, empezando por el final de la rutina.
 *
 * Los básicos pesados nunca se tocan: son el estímulo principal de la sesión, y recortar ahí
 * es lo que hace que la rutina "ajustada" deje de servir.
 */
fun fitToBudget(exercises: List<Exercise>, budgetMinutes: Int, factor: Double = 1.0): BudgetFit {
    val budgetSeconds = budgetMinutes * 60 / factor.coerceAtLeast(0.1)
    val current = exercises.toMutableList()
    val changes = mutableListOf<String>()
    fun total() = estimateBaseSeconds(current)
    fun done() = BudgetFit(current.toList(), changes, (total() * factor / 60.0).roundToInt(), total() <= budgetSeconds)

    if (total() <= budgetSeconds) return done()

    val isAccessory: (Exercise) -> Boolean = { it.type == ExerciseType.STRENGTH && !it.isHeavyCompound }
    val isTrimmable: (Exercise) -> Boolean = { it.type == ExerciseType.TIMED || isAccessory(it) }

    // 1. Una serie menos por accesorio/core, de atrás hacia adelante, hasta 2 series.
    for (i in current.indices.reversed()) {
        if (total() <= budgetSeconds) return done()
        val ex = current[i]
        if (isTrimmable(ex) && ex.targetSets > 2) {
            current[i] = ex.copy(targetSets = ex.targetSets - 1)
            changes += "${ex.name}: ${ex.targetSets} → ${ex.targetSets - 1} series"
        }
    }

    // 2. Cardio a la mitad, sin bajar de 10 min.
    for (i in current.indices) {
        if (total() <= budgetSeconds) return done()
        val ex = current[i]
        val dur = ex.effectiveDurationSeconds ?: WorkoutDurationModel.DEFAULT_CARDIO_SECONDS
        if (ex.type == ExerciseType.CARDIO && dur > 10 * 60) {
            val newDur = maxOf(10 * 60, dur / 2)
            current[i] = ex.copy(durationSeconds = newDur)
            changes += "${ex.name}: ${dur / 60} → ${newDur / 60} min"
        }
    }

    // 3. Fuera los últimos accesorios, siempre dejando al menos un ejercicio.
    for (i in current.indices.reversed()) {
        if (total() <= budgetSeconds) return done()
        val ex = current[i]
        if (isTrimmable(ex) && current.size > 1) {
            current.removeAt(i)
            changes += "Sin ${ex.name} hoy"
        }
    }
    return done()
}
