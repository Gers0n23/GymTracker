package com.gcordero.gymtracker.data.repository

import com.gcordero.gymtracker.domain.model.SetRecord
import com.gcordero.gymtracker.domain.model.WorkoutSession
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.Calendar

class WorkoutRepository(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    private val sessionsCollection = firestore.collection("sessions")
    private val setRecordsCollection = firestore.collection("set_records")

    suspend fun saveWorkoutSession(session: WorkoutSession, sets: List<SetRecord>): String {
        val exerciseIds = sets.map { it.exerciseId }.filter { it.isNotBlank() }.distinct()
        val historicalBests = getHistoricalBests(session.userId, exerciseIds)

        // Mejor marca de esta propia sesión por ejercicio: si supera el histórico,
        // esa marca (y solo esa) queda etiquetada como PR — no cada set que la iguale.
        val bestNewScoreByExercise = sets
            .mapNotNull { set -> personalBestScore(set)?.let { set.exerciseId to it } }
            .groupBy({ it.first }, { it.second })
            .mapValues { (_, scores) -> scores.max() }

        val batch = firestore.batch()

        val sessionRef = sessionsCollection.document()
        val sessionId = sessionRef.id
        val finalSession = session.copy(id = sessionId)

        batch.set(sessionRef, finalSession)

        sets.forEach { set ->
            val setRef = setRecordsCollection.document()
            val score = personalBestScore(set)
            val isPersonalBest = score != null &&
                bestNewScoreByExercise[set.exerciseId] == score &&
                score > (historicalBests[set.exerciseId] ?: 0.0)
            batch.set(
                setRef,
                set.copy(
                    id = setRef.id,
                    sessionId = sessionId,
                    userId = session.userId,
                    isPersonalBest = isPersonalBest
                )
            )
        }

        batch.commit().await()
        return sessionId
    }

    /**
     * Máximo histórico por ejercicio para un usuario (roadmap §12: base compartida
     * con la detección de PR de la tarjeta compartible, el sistema de hitos §13 y
     * el futuro motor de progresión RIR §6). `exerciseId` ya identifica al usuario
     * de forma implícita (cada ejercicio pertenece a una sola rutina de un solo
     * usuario), así que no hace falta un índice compuesto para el `whereIn`.
     */
    private suspend fun getHistoricalBests(userId: String, exerciseIds: List<String>): Map<String, Double> {
        if (exerciseIds.isEmpty()) return emptyMap()
        val bests = mutableMapOf<String, Double>()
        exerciseIds.chunked(30).forEach { chunk ->
            setRecordsCollection
                .whereEqualTo("userId", userId)
                .whereIn("exerciseId", chunk)
                .get()
                .await()
                .documents
                .mapNotNull { it.toObject(SetRecord::class.java) }
                .forEach { set ->
                    val score = personalBestScore(set) ?: return@forEach
                    val current = bests[set.exerciseId]
                    if (current == null || score > current) bests[set.exerciseId] = score
                }
        }
        return bests
    }

    fun getSessions(userId: String): Flow<List<WorkoutSession>> = callbackFlow {
        val listener = sessionsCollection
            .whereEqualTo("userId", userId)
            .orderBy("startTime", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val sessions = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(WorkoutSession::class.java)
                } ?: emptyList()
                trySend(sessions)
            }
        awaitClose { listener.remove() }
    }

    suspend fun getSetsBySession(sessionId: String): List<SetRecord> {
        return setRecordsCollection
            .whereEqualTo("sessionId", sessionId)
            .get()
            .await()
            .documents
            .mapNotNull { it.toObject(SetRecord::class.java) }
            .sortedWith(compareBy({ it.exerciseName }, { it.setNumber }))
    }

    suspend fun updateSet(set: SetRecord) {
        setRecordsCollection.document(set.id).set(set).await()
    }

    suspend fun deleteSet(setId: String) {
        setRecordsCollection.document(setId).delete().await()
    }

    suspend fun updateSession(session: WorkoutSession) {
        sessionsCollection.document(session.id).set(session).await()
    }

    suspend fun deleteSession(sessionId: String) {
        val batch = firestore.batch()
        batch.delete(sessionsCollection.document(sessionId))
        val sets = setRecordsCollection.whereEqualTo("sessionId", sessionId).get().await()
        sets.documents.forEach { batch.delete(it.reference) }
        batch.commit().await()
    }

    /**
     * Devuelve los sets de la sesión anterior (distinta de currentSessionId) para la misma rutina.
     * Usado para mostrar la comparativa en el detalle de sesión.
     */
    suspend fun getPreviousSessionSets(routineId: String, userId: String, currentSessionId: String): List<SetRecord> {
        val sessions = sessionsCollection
            .whereEqualTo("userId", userId)
            .whereEqualTo("routineId", routineId)
            .orderBy("startTime", Query.Direction.DESCENDING)
            .limit(5)
            .get()
            .await()
            .documents
            .mapNotNull { it.toObject(WorkoutSession::class.java) }
        val previousSession = sessions.firstOrNull { it.id != currentSessionId }
            ?: return emptyList()
        return getSetsBySession(previousSession.id)
    }

    /**
     * Devuelve el total de calorías quemadas hoy (todas las sesiones del día para el usuario).
     */
    suspend fun getTodayCaloriesBurned(userId: String): Int {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        val startOfDay = Timestamp(cal.time)
        return sessionsCollection
            .whereEqualTo("userId", userId)
            .whereGreaterThanOrEqualTo("startTime", startOfDay)
            .get()
            .await()
            .documents
            .mapNotNull { it.toObject(WorkoutSession::class.java) }
            .sumOf { it.caloriesBurned }
    }

    /**
     * Sesiones del usuario desde una fecha, en una sola lectura (no listener).
     * Usado para calcular la racha en la tarjeta compartible de fin de sesión.
     */
    suspend fun getSessionsSince(userId: String, since: Timestamp): List<WorkoutSession> {
        return sessionsCollection
            .whereEqualTo("userId", userId)
            .whereGreaterThanOrEqualTo("startTime", since)
            .get()
            .await()
            .documents
            .mapNotNull { it.toObject(WorkoutSession::class.java) }
    }

    /**
     * Últimas [sessionLimit] sesiones donde el usuario registró series de este ejercicio (sin
     * calentamiento), agrupables por `sessionId` — entrada del motor de progresión RIR (roadmap
     * §6, [com.gcordero.gymtracker.domain.util.ProgressionEngine]). Mismo patrón
     * whereEqualTo×2 + orderBy ya usado en [getPreviousSessionSets]/[getLastWeightsByRoutine],
     * así que no requiere un índice compuesto nuevo. El límite es generoso en cantidad de *sets*
     * (no de sesiones) porque Firestore no puede limitar por sesiones agrupadas directamente.
     */
    suspend fun getRecentSetsForExercise(userId: String, exerciseId: String, sessionLimit: Int = 6): List<SetRecord> {
        val sets = setRecordsCollection
            .whereEqualTo("userId", userId)
            .whereEqualTo("exerciseId", exerciseId)
            .orderBy("timestamp", Query.Direction.DESCENDING)
            .limit(sessionLimit * 12L)
            .get()
            .await()
            .documents
            .mapNotNull { it.toObject(SetRecord::class.java) }
            .filterNot { it.isWarmup }

        val recentSessionIds = sets.map { it.sessionId }.distinct().take(sessionLimit).toSet()
        return sets.filter { it.sessionId in recentSessionIds }
    }

    /**
     * Obtiene los sets de la sesión más reciente para una rutina dada.
     * Usado para prefill de pesos al iniciar una nueva sesión.
     * Retorna un mapa de exerciseId -> (peso de la última serie del ejercicio)
     */
    suspend fun getLastWeightsByRoutine(routineId: String, userId: String): Map<String, Double> {
        val lastSession = sessionsCollection
            .whereEqualTo("userId", userId)
            .whereEqualTo("routineId", routineId)
            .orderBy("startTime", Query.Direction.DESCENDING)
            .limit(1)
            .get()
            .await()
            .documents
            .firstOrNull()
            ?.toObject(WorkoutSession::class.java) ?: return emptyMap()

        val sets = getSetsBySession(lastSession.id)
        // Para cada ejercicio, guardamos el peso más alto de la última sesión
        return sets
            .groupBy { it.exerciseId }
            .mapValues { (_, exerciseSets) ->
                exerciseSets.maxOf { it.weight }
            }
    }
}

/**
 * Valor comparable para detectar un PR, según el tipo de set: distancia para
 * cardio, duración para series cronometradas, peso para fuerza. `null` si el
 * set no tiene trabajo real (placeholder en cero) y por tanto no puede ser PR.
 */
private fun personalBestScore(set: SetRecord): Double? = when {
    set.speedKmh != null && (set.durationSeconds ?: 0) > 0 -> set.distanceKm?.takeIf { it > 0.0 }
    set.durationSeconds != null && set.speedKmh == null -> set.durationSeconds.toDouble().takeIf { it > 0.0 }
    set.reps > 0 && set.weight > 0.0 -> set.weight
    else -> null
}
