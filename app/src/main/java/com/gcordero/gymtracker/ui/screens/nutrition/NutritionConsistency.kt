package com.gcordero.gymtracker.ui.screens.nutrition

import com.gcordero.gymtracker.domain.model.MealType
import com.gcordero.gymtracker.domain.model.NutritionLog
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * Constancia al registrar comidas. Anotar a diario es el hábito que más se asocia a lograr un
 * objetivo de composición corporal (auto-registro), así que es lo que se premia: no "comer
 * bien" —eso ya lo juzga el coach— sino volver cada día y completar el día.
 */
data class DayMark(
    val dateKey: String,
    val initial: String,
    val isToday: Boolean,
    /** Desayuno, almuerzo y cena registrados (0..3). El snack no cuenta para "día completo". */
    val mainMeals: Int,
    val logs: Int
) {
    val complete get() = mainMeals >= MAIN_MEALS
}

data class LoggingConsistency(
    /** Días seguidos con al menos un registro. Si hoy aún no hay nada, cuenta hasta ayer. */
    val streak: Int = 0,
    val loggedToday: Boolean = false,
    val bestStreak: Int = 0,
    /** Últimos 7 días, del más antiguo a hoy. */
    val week: List<DayMark> = emptyList(),
    val loaded: Boolean = false
) {
    val nextMilestone: Int get() = STREAK_MILESTONES.firstOrNull { it > streak } ?: (streak + 10)
    val previousMilestone: Int get() = STREAK_MILESTONES.lastOrNull { it <= streak } ?: 0
}

const val MAIN_MEALS = 3
val STREAK_MILESTONES = listOf(3, 7, 14, 21, 30, 60, 100, 150, 200, 365)

private val MAIN_MEAL_TYPES = setOf(MealType.BREAKFAST.name, MealType.LUNCH.name, MealType.DINNER.name)

internal fun mainMealsOf(logs: List<NutritionLog>): Int =
    logs.map { it.mealType }.filter { it in MAIN_MEAL_TYPES }.distinct().size

object NutritionConsistency {

    private val initials = mapOf(
        Calendar.MONDAY to "L", Calendar.TUESDAY to "M", Calendar.WEDNESDAY to "X",
        Calendar.THURSDAY to "J", Calendar.FRIDAY to "V", Calendar.SATURDAY to "S", Calendar.SUNDAY to "D"
    )

    /** [logs] cubre la ventana a evaluar (p. ej. 120 días); [today] fija "hoy" para tests. */
    fun compute(logs: List<NutritionLog>, today: Calendar = Calendar.getInstance()): LoggingConsistency {
        val fmt = SimpleDateFormat("yyyyMMdd", Locale.US)
        val byDay = logs.groupBy { it.dateKey }
        fun keyAt(daysAgo: Int): Pair<String, Calendar> {
            val c = today.clone() as Calendar
            c.add(Calendar.DAY_OF_YEAR, -daysAgo)
            return fmt.format(c.time) to c
        }

        val todayKey = keyAt(0).first
        val loggedToday = byDay[todayKey].orEmpty().isNotEmpty()

        var streak = 0
        var d = if (loggedToday) 0 else 1
        while (byDay[keyAt(d).first].orEmpty().isNotEmpty()) { streak++; d++ }

        // Mejor racha dentro de la ventana disponible.
        var best = 0
        var run = 0
        val span = 400
        for (i in span downTo 0) {
            if (byDay[keyAt(i).first].orEmpty().isNotEmpty()) { run++; best = maxOf(best, run) } else run = 0
        }

        val week = (6 downTo 0).map { ago ->
            val (key, cal) = keyAt(ago)
            val dayLogs = byDay[key].orEmpty()
            DayMark(
                dateKey = key,
                initial = initials[cal.get(Calendar.DAY_OF_WEEK)] ?: "",
                isToday = ago == 0,
                mainMeals = mainMealsOf(dayLogs),
                logs = dayLogs.size
            )
        }
        return LoggingConsistency(streak, loggedToday, maxOf(best, streak), week, loaded = true)
    }

    /**
     * Recompensa por registrar [newLog] hoy. Sólo una por registro y por prioridad: un hito de
     * racha manda sobre "día completo", que manda sobre la meta de proteína. Encadenar varias
     * celebraciones seguidas las abarata.
     */
    fun rewardFor(
        before: LoggingConsistency,
        todayLogsBefore: List<NutritionLog>,
        newLog: NutritionLog,
        proteinTarget: Int
    ): NutritionReward {
        val meal = runCatching { MealType.valueOf(newLog.mealType) }.getOrDefault(MealType.SNACK)
        val firstToday = !before.loggedToday && todayLogsBefore.isEmpty()
        val newStreak = if (firstToday) before.streak + 1 else before.streak

        val mainBefore = mainMealsOf(todayLogsBefore)
        val mainAfter = mainMealsOf(todayLogsBefore + newLog)

        val protBefore = todayLogsBefore.sumOf { it.proteinG }
        val protAfter = protBefore + newLog.proteinG

        return when {
            firstToday && newStreak > 1 && newStreak in STREAK_MILESTONES -> NutritionReward(
                kind = RewardKind.STREAK_MILESTONE,
                title = "¡$newStreak días seguidos!",
                subtitle = "Nueva medalla de constancia. Anotar cada día es el hábito que más acerca a tu objetivo.",
                value = newStreak
            )
            mainBefore < MAIN_MEALS && mainAfter >= MAIN_MEALS -> NutritionReward(
                kind = RewardKind.DAY_COMPLETE,
                title = "Día completo",
                subtitle = "Desayuno, almuerzo y cena anotados: los números de hoy son fieles a lo que comiste.",
                value = newStreak
            )
            proteinTarget > 0 && protBefore < proteinTarget && protAfter >= proteinTarget -> NutritionReward(
                kind = RewardKind.PROTEIN_GOAL,
                title = "Meta de proteína cumplida",
                subtitle = "${protAfter.toInt()} de $proteinTarget g. Es el macro que más cuida tu músculo.",
                value = protAfter.toInt()
            )
            firstToday && newStreak == 1 -> NutritionReward(
                kind = RewardKind.STREAK_STARTED,
                title = "Racha encendida",
                subtitle = "Anota algo mañana y empieza a crecer.",
                value = 1
            )
            else -> {
                val progress = when {
                    meal == MealType.SNACK -> "Cada registro afina tus metas."
                    mainAfter in 1 until MAIN_MEALS -> "$mainAfter de $MAIN_MEALS comidas principales hoy."
                    else -> "Bien registrado."
                }
                NutritionReward(
                    kind = RewardKind.MEAL_LOGGED,
                    title = "${meal.label} " + if (meal == MealType.DINNER) "anotada" else "anotado",
                    subtitle = if (firstToday) "Racha de $newStreak días. $progress" else progress,
                    value = newStreak
                )
            }
        }
    }
}

enum class RewardKind { MEAL_LOGGED, STREAK_STARTED, PROTEIN_GOAL, DAY_COMPLETE, STREAK_MILESTONE }

data class NutritionReward(
    val kind: RewardKind,
    val title: String,
    val subtitle: String,
    val value: Int? = null,
    val id: Long = System.nanoTime()
) {
    /** Las grandes merecen medalla y confeti; las chicas, un aviso que se va solo. */
    val isBig get() = kind == RewardKind.STREAK_MILESTONE || kind == RewardKind.DAY_COMPLETE
}
