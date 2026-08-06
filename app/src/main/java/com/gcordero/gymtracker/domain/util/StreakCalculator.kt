package com.gcordero.gymtracker.domain.util

import com.gcordero.gymtracker.domain.model.WorkoutSession
import java.util.Calendar
import java.util.Date

/**
 * Racha **semanal**, no diaria.
 *
 * La racha anterior contaba días consecutivos con sesión, así que un día de
 * descanso — que es parte del plan — la rompía. Eso incentiva entrenar con el
 * cuerpo sin recuperar solo para no perder un número, que es exactamente lo que
 * `docs/business/plan-features.md` veta ("racha con protección, nunca punitiva").
 *
 * Las dos apps de la categoría que ganaron (Strava y Hevy) usan racha semanal;
 * Duolingo usa diaria porque su comportamiento objetivo sí es diario. Aquí no.
 *
 * Reglas:
 * - **Unidad**: semana calendario lunes→domingo. El compromiso se planifica en
 *   semanas ("lunes, miércoles y viernes"), y una ventana rodante nunca tendría
 *   momento de cierre — sin cierre no hay refuerzo.
 * - **Meta**: los días que el usuario programó en sus rutinas. Nunca un 5 fijo.
 * - **Día de gracia**: desde 3 días programados basta con `meta - 1`. Cumplir 4
 *   de 5 es 80% de adherencia, que es el umbral sobre el que sí se ven resultados.
 * - **Comodín**: una semana fallida por mes calendario congela la racha en vez de
 *   romperla. Se otorga solo; no se compra ni se gana, porque monetizar la
 *   ansiedad de perder una racha es un patrón oscuro.
 * - **La semana en curso nunca resta**: cuenta solo cuando ya se cumplió, así el
 *   número no baja un martes.
 * - **Restauración retroactiva**: como todo se recalcula desde las fechas de las
 *   sesiones, registrar una sesión con fecha pasada restaura la racha sola.
 */
data class WeeklyStreak(
    /** Semanas consecutivas cumplidas. Incluye la actual solo si ya se cumplió. */
    val weeks: Int = 0,
    /** Mejor racha dentro del historial disponible. Nunca baja en pantalla. */
    val bestWeeks: Int = 0,
    /** Sesiones que el usuario programó por semana (días distintos en sus rutinas). */
    val goalSessions: Int = 0,
    /** Sesiones necesarias para dar la semana por cumplida (meta con día de gracia). */
    val requiredSessions: Int = 0,
    /** Sesiones efectivas registradas en la semana en curso. */
    val doneThisWeek: Int = 0,
    /** Días que quedan de la semana en curso, contando hoy. */
    val daysLeftInWeek: Int = 0,
    /** La semana en curso ya alcanzó [requiredSessions]. */
    val isCurrentWeekMet: Boolean = false,
    /** Cumplió la meta completa, sin usar el día de gracia. */
    val isPerfectWeek: Boolean = false,
    /** Semanas perfectas acumuladas. Contador de calidad, separado de la racha. */
    val perfectWeeks: Int = 0,
    /** El comodín del mes cubrió una semana fallida dentro de la racha vigente. */
    val usedWildcard: Boolean = false
)

/**
 * @param sessions        sesiones del usuario (cualquier orden). Cuanto más
 *                        historial, más larga puede ser la racha detectada.
 * @param goalSessions    días distintos programados en las rutinas del usuario.
 * @param isEffective     una sesión cuenta solo si registró trabajo real. Se
 *                        recibe como predicado porque el Dashboard solo carga
 *                        `set_records` de las últimas semanas: fuera de esa
 *                        ventana no hay con qué verificarlo y se da por buena.
 */
fun computeWeeklyStreak(
    sessions: List<WorkoutSession>,
    goalSessions: Int,
    isEffective: (WorkoutSession) -> Boolean = { true }
): WeeklyStreak {
    val goal = goalSessions.coerceAtLeast(1)
    // Con 1 o 2 días programados no hay margen que dar: la meta ya es mínima.
    val required = if (goal <= 2) goal else goal - 1

    val currentWeekStart = startOfWeek(Date())
    val daysLeft = 7 - daysSinceMonday(Date())

    // Sesiones efectivas por semana, contando días distintos: dos sesiones el
    // mismo día son un día de entrenamiento, no dos.
    val daysByWeek: Map<Long, Int> = sessions
        .filter(isEffective)
        .groupBy { startOfWeek(it.startTime.toDate()).time }
        .mapValues { (_, weekSessions) ->
            weekSessions.map { stripToDate(it.startTime.toDate()).time }.distinct().size
        }

    val doneThisWeek = daysByWeek[currentWeekStart.time] ?: 0
    val currentMet = doneThisWeek >= required
    val perfectNow = doneThisWeek >= goal

    // ── Racha hacia atrás ─────────────────────────────────────────────────────
    // La semana en curso solo suma si ya se cumplió; si todavía no, se arranca
    // desde la semana pasada para que el número no baje a mitad de semana.
    var cursor = if (currentMet) currentWeekStart else addDays(currentWeekStart, -7)
    var weeks = 0
    var wildcardUsed = false
    val wildcardMonths = mutableSetOf<String>()
    val oldestWeek = daysByWeek.keys.minOrNull()

    while (oldestWeek != null && cursor.time >= oldestWeek) {
        val done = daysByWeek[cursor.time] ?: 0
        if (done >= required) {
            weeks++
        } else {
            // Comodín: una semana fallida por mes calendario congela la racha.
            val monthKey = monthKeyOf(cursor)
            if (monthKey in wildcardMonths) break
            wildcardMonths.add(monthKey)
            wildcardUsed = true
        }
        cursor = addDays(cursor, -7)
    }

    // ── Récord histórico y semanas perfectas ──────────────────────────────────
    val perfectWeeks = daysByWeek.count { (_, done) -> done >= goal }

    var best = 0
    var run = 0
    val sortedWeeks = daysByWeek.keys.sorted()
    if (sortedWeeks.isNotEmpty()) {
        var w = Date(sortedWeeks.first())
        val lastWeek = Date(sortedWeeks.last())
        while (w.time <= lastWeek.time) {
            if ((daysByWeek[w.time] ?: 0) >= required) {
                run++
                if (run > best) best = run
            } else {
                run = 0
            }
            w = addDays(w, 7)
        }
    }

    return WeeklyStreak(
        weeks             = weeks,
        bestWeeks         = maxOf(best, weeks),
        goalSessions      = goal,
        requiredSessions  = required,
        doneThisWeek      = doneThisWeek,
        daysLeftInWeek    = daysLeft,
        isCurrentWeekMet  = currentMet,
        isPerfectWeek     = perfectNow,
        perfectWeeks      = perfectWeeks,
        usedWildcard      = wildcardUsed
    )
}

/**
 * Racha en días consecutivos. Se conserva solo para la tarjeta compartible de
 * fin de sesión (roadmap §12), donde el número que tiene sentido celebrar es el
 * del momento. El Dashboard usa [computeWeeklyStreak].
 */
fun computeStreak(sessions: List<WorkoutSession>): Int {
    if (sessions.isEmpty()) return 0
    val sessionDays = sessions
        .map { stripToDate(it.startTime.toDate()) }
        .toSortedSet(reverseOrder())

    val today = stripToDate(Date())
    var current = today
    var streak = 0

    if (!sessionDays.contains(current)) {
        val yesterday = addDays(current, -1)
        if (!sessionDays.contains(yesterday)) return 0
        current = yesterday
    }

    while (sessionDays.contains(current)) {
        streak++
        current = addDays(current, -1)
    }
    return streak
}

// ── Date helpers ──────────────────────────────────────────────────────────────

private fun daysSinceMonday(date: Date): Int = Calendar.getInstance().apply { time = date }
    .let { (it.get(Calendar.DAY_OF_WEEK) - Calendar.MONDAY + 7) % 7 }

internal fun startOfWeek(date: Date): Date = Calendar.getInstance().apply {
    time = date
    add(Calendar.DAY_OF_MONTH, -daysSinceMonday(date))
    set(Calendar.HOUR_OF_DAY, 0)
    set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
}.time

private fun monthKeyOf(date: Date): String = Calendar.getInstance().apply { time = date }
    .let { "${it.get(Calendar.YEAR)}-${it.get(Calendar.MONTH)}" }

private fun stripToDate(date: Date): Date = Calendar.getInstance().apply {
    time = date
    set(Calendar.HOUR_OF_DAY, 0)
    set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
}.time

private fun addDays(date: Date, days: Int): Date = Calendar.getInstance().apply {
    time = date
    add(Calendar.DAY_OF_MONTH, days)
}.time
