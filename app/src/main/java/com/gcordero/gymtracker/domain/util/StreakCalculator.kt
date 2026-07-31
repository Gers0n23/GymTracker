package com.gcordero.gymtracker.domain.util

import com.gcordero.gymtracker.domain.model.WorkoutSession
import java.util.Calendar
import java.util.Date

/**
 * Extraído de DashboardViewModel para reutilizarse también en la tarjeta
 * compartible de fin de sesión (roadmap §12) sin duplicar el algoritmo.
 *
 * Cuenta días consecutivos con al menos una sesión, terminando hoy o ayer
 * (una racha no se considera rota hasta que pasa un día completo sin entrenar).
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
