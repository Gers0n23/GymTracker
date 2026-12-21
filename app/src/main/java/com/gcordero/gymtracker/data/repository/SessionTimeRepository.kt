package com.gcordero.gymtracker.data.repository

import com.gcordero.gymtracker.domain.util.DurationCalibration
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await
import java.util.Date

/**
 * Todo lo que necesita la estimación de duración personalizada: el historial para calibrar
 * ([DurationCalibration]) y el tiempo disponible por sesión (`users/{uid}.sessionBudgetMinutes`).
 */
class SessionTimeRepository(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val dashboardRepository: DashboardRepository = DashboardRepository(firestore)
) {

    /**
     * Calibración a partir de las últimas sesiones (ventana de [WINDOW_DAYS]). Best-effort: ante
     * cualquier fallo devuelve [DurationCalibration.NONE] y la app usa el modelo base.
     */
    suspend fun loadCalibration(userId: String): DurationCalibration = runCatching {
        val since = Timestamp(Date(System.currentTimeMillis() - WINDOW_DAYS * DAY_MS))
        val sessions = dashboardRepository.getRecentSessions(userId, since)
            .filter { it.endTime != null }
            .take(DurationCalibration.MAX_SESSIONS)
        if (sessions.isEmpty()) return@runCatching DurationCalibration.NONE
        val sets = dashboardRepository.getSetRecordsForSessions(sessions.map { it.id })
        val routineIds = sessions.map { it.routineId }.filter { it.isNotEmpty() }.distinct()
        val exercisesByRoutine = dashboardRepository.getExercisesForRoutines(routineIds)
            .groupBy { it.routineId }
            .mapValues { (_, list) -> list.sortedBy { it.order } }
        DurationCalibration.compute(sessions, sets, exercisesByRoutine)
    }.getOrDefault(DurationCalibration.NONE)

    suspend fun getBudgetMinutes(userId: String): Int? =
        runCatching { dashboardRepository.getUser(userId)?.sessionBudgetMinutes }.getOrNull()

    suspend fun setBudgetMinutes(userId: String, minutes: Int?) {
        firestore.collection("users").document(userId)
            .set(mapOf("sessionBudgetMinutes" to minutes), SetOptions.merge())
            .await()
    }

    private companion object {
        const val WINDOW_DAYS = 70L
        const val DAY_MS = 24L * 60 * 60 * 1000
    }
}
