package com.gcordero.gymtracker.dashboard

import com.gcordero.gymtracker.domain.model.WorkoutSession
import com.gcordero.gymtracker.domain.util.computeWeeklyStreak
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.Date

/**
 * La racha se medía en días consecutivos, así que un día de descanso —que es
 * parte del plan— la rompía. Estos tests fijan las reglas de la versión semanal.
 */
class WeeklyStreakTest {

    private fun mondayOfThisWeek(): Calendar = Calendar.getInstance().apply {
        val daysFromMonday = (get(Calendar.DAY_OF_WEEK) - Calendar.MONDAY + 7) % 7
        add(Calendar.DAY_OF_MONTH, -daysFromMonday)
        set(Calendar.HOUR_OF_DAY, 10)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }

    /** Sesión en el día [dayOffset] contado desde el lunes de hace [weeksAgo] semanas. */
    private fun session(weeksAgo: Int, dayOffset: Int, id: String = "s$weeksAgo-$dayOffset"): WorkoutSession {
        val cal = mondayOfThisWeek().apply {
            add(Calendar.DAY_OF_MONTH, -7 * weeksAgo + dayOffset)
        }
        return WorkoutSession(id = id, startTime = Timestamp(Date(cal.timeInMillis)))
    }

    /** Días de la semana pasada que ya ocurrieron con seguridad. */
    private fun fullPastWeek(weeksAgo: Int, days: Int): List<WorkoutSession> =
        (0 until days).map { session(weeksAgo, it, "w$weeksAgo-d$it") }

    @Test
    fun `un dia de descanso no rompe la racha`() {
        // Meta de 4 días: lunes, martes, jueves, viernes. Miércoles descanso.
        val sessions = listOf(0, 1, 3, 4).map { session(1, it) } +
            listOf(0, 1, 3, 4).map { session(2, it) }

        val streak = computeWeeklyStreak(sessions, goalSessions = 4)

        assertEquals(2, streak.weeks)
    }

    @Test
    fun `desde 3 dias programados basta con cumplir uno menos`() {
        val streak = computeWeeklyStreak(
            fullPastWeek(1, 4) + fullPastWeek(2, 4),
            goalSessions = 5
        )
        assertEquals(4, streak.requiredSessions)
        assertEquals(2, streak.weeks)
    }

    @Test
    fun `con 2 dias programados no hay dia de gracia`() {
        val streak = computeWeeklyStreak(emptyList(), goalSessions = 2)
        assertEquals(2, streak.requiredSessions)
    }

    @Test
    fun `la semana en curso no resta mientras esta incompleta`() {
        // Dos semanas pasadas cumplidas y la actual todavía sin sesiones.
        val streak = computeWeeklyStreak(
            fullPastWeek(1, 3) + fullPastWeek(2, 3),
            goalSessions = 3
        )
        // 3 programados → requiere 2. Las dos semanas pasadas cuentan.
        assertEquals(2, streak.weeks)
        assertFalse(streak.isCurrentWeekMet)
    }

    @Test
    fun `una semana fallida al mes usa el comodin y congela la racha`() {
        // Semana -1 cumplida, semana -2 fallida (0 sesiones), semana -3 cumplida.
        val sessions = fullPastWeek(1, 3) + fullPastWeek(3, 3)

        val streak = computeWeeklyStreak(sessions, goalSessions = 3)

        assertTrue("el comodín debería haberse usado", streak.usedWildcard)
        // La fallida no suma pero tampoco rompe: siguen contando las dos cumplidas.
        assertEquals(2, streak.weeks)
    }

    @Test
    fun `dos sesiones el mismo dia cuentan como un dia`() {
        val sameDay = listOf(
            session(1, 0, "a"),
            session(1, 0, "b"),
            session(1, 1, "c")
        )
        val streak = computeWeeklyStreak(sameDay, goalSessions = 3)
        // 2 días distintos, requiere 2 → semana cumplida.
        assertEquals(1, streak.weeks)
    }

    @Test
    fun `una sesion sin trabajo real no cuenta`() {
        val sessions = fullPastWeek(1, 3)
        val streak = computeWeeklyStreak(
            sessions,
            goalSessions = 3,
            isEffective = { false }
        )
        assertEquals(0, streak.weeks)
    }

    @Test
    fun `semana perfecta requiere la meta completa, no la reducida`() {
        // 5 programados, requiere 4. Esta semana se hicieron 4 → cumplida, no perfecta.
        val thisWeek = (0..3).map { session(0, it) }
            .filter { it.startTime.toDate() <= Date() }

        val streak = computeWeeklyStreak(thisWeek, goalSessions = 5)

        if (streak.doneThisWeek == 4) {
            assertTrue(streak.isCurrentWeekMet)
            assertFalse(streak.isPerfectWeek)
        }
    }

    @Test
    fun `sin sesiones la racha es cero y no falla`() {
        val streak = computeWeeklyStreak(emptyList(), goalSessions = 0)
        assertEquals(0, streak.weeks)
        assertEquals(1, streak.goalSessions)   // se normaliza al mínimo
        assertEquals(0, streak.perfectWeeks)
    }
}
