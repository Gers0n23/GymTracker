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
        val exercises = sets.map { it.exerciseId to it.exerciseName }
            .filter { it.first.isNotBlank() }.distinct()
        val historicalBests = getHistoricalBests(session.userId, exercises)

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
     * el motor de progresión RIR §6).
     *
     * Recibe pares (id, nombre) en vez de solo IDs porque `Exercise.id` no es estable: se
     * regenera cada vez que la rutina se recrea o edita (wizard, aplicar sugerencias de IA), y
     * los `SetRecord` históricos quedan con el ID viejo. Buscar solo por ID hacía que el motor
     * de progresión y la detección de PR mostraran "sin historial" para ejercicios que el
     * usuario sí había entrenado — el nombre es el identificador que sobrevive a esa edición.
     * El resultado se indexa por el ID **actual** que se pasó, no por el que tenga el registro
     * histórico, para que el caller pueda seguir consultando por `exercise.id` de hoy.
     */
    suspend fun getHistoricalBests(userId: String, exercises: List<Pair<String, String>>): Map<String, Double> {
        if (exercises.isEmpty()) return emptyMap()
        val idByName = exercises.associate { (id, name) -> name to id }
        val bests = mutableMapOf<String, Double>()

        fun credit(currentId: String, score: Double) {
            val current = bests[currentId]
            if (current == null || score > current) bests[currentId] = score
        }

        exercises.map { it.first }.distinct().chunked(30).forEach { chunk ->
            setRecordsCollection
                .whereEqualTo("userId", userId)
                .whereIn("exerciseId", chunk)
                .get()
                .await()
                .documents
                .mapNotNull { it.toObject(SetRecord::class.java) }
                .forEach { set -> personalBestScore(set)?.let { credit(set.exerciseId, it) } }
        }
        // Fallback por nombre: cubre los registros cuyo `exerciseId` ya no existe porque el
        // ejercicio se recreó al editar la rutina.
        idByName.keys.chunked(30).forEach { chunk ->
            setRecordsCollection
                .whereEqualTo("userId", userId)
                .whereIn("exerciseName", chunk)
                .get()
                .await()
                .documents
                .mapNotNull { it.toObject(SetRecord::class.java) }
                .forEach { set ->
                    val currentId = idByName[set.exerciseName] ?: return@forEach
                    personalBestScore(set)?.let { credit(currentId, it) }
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
     * §6, [com.gcordero.gymtracker.domain.util.ProgressionEngine]).
     *
     * Busca por `exerciseId` **y** por `exerciseName`: `Exercise.id` se regenera cada vez que la
     * rutina se recrea (wizard, aplicar sugerencias de IA), así que buscar solo por ID hacía que
     * el banner de progresión mostrara "sin historial" para ejercicios que el usuario ya había
     * entrenado varias veces bajo el ID anterior.
     *
     * Sin `orderBy` a propósito: combinado con los dos `whereEqualTo` exigía un índice compuesto
     * en `set_records` (userId+exerciseId+timestamp / userId+exerciseName+timestamp) que nunca se
     * creó en la consola de Firebase, así que la consulta fallaba con FAILED_PRECONDITION en
     * silencio (atrapado por el `runCatching` del ViewModel) y el historial se veía siempre vacío.
     * Dos `whereEqualTo` solos no necesitan índice compuesto (mismo patrón que
     * [getHistoricalBests]), así que se ordena y se recorta acá.
     */
    suspend fun getRecentSetsForExercise(
        userId: String,
        exerciseId: String,
        exerciseName: String,
        sessionLimit: Int = 12
    ): List<SetRecord> {
        val byId = setRecordsCollection
            .whereEqualTo("userId", userId)
            .whereEqualTo("exerciseId", exerciseId)
            .get()
            .await()
            .documents
            .mapNotNull { it.toObject(SetRecord::class.java) }

        val byName = if (exerciseName.isNotBlank()) {
            setRecordsCollection
                .whereEqualTo("userId", userId)
                .whereEqualTo("exerciseName", exerciseName)
                .get()
                .await()
                .documents
                .mapNotNull { it.toObject(SetRecord::class.java) }
        } else emptyList()

        val sets = (byId + byName)
            .distinctBy { it.id }
            .filterNot { it.isWarmup }
            .sortedByDescending { it.timestamp.toDate().time }

        val recentSessionIds = sets.map { it.sessionId }.distinct().take(sessionLimit).toSet()
        return sets.filter { it.sessionId in recentSessionIds }
    }

    /**
     * Obtiene los sets de la sesión más reciente para una rutina dada.
     * Usado para prefill de pesos al iniciar una nueva sesión.
     * Retorna un mapa de exerciseId -> (peso de la última serie del ejercicio)
     */
    suspend fun getLastWeightsByRoutine(routineId: String, userId: String): Map<String, Double> =
        getLastSessionSetsByRoutine(routineId, userId)
            .mapValues { (_, exerciseSets) -> exerciseSets.maxOf { it.weight } }
            .filterValues { it > 0.0 }

    /**
     * Series completas de la última sesión de esta rutina, por ejercicio y en orden de serie.
     *
     * [getLastWeightsByRoutine] colapsa esto a un solo número (el peso máximo), que se usaba para
     * prellenar TODAS las series: quien hace una serie top pesada + back-offs recibía el peso top
     * en las tres. Con la lista completa se puede prellenar serie-contra-serie y, sobre todo,
     * mostrarle al usuario qué hizo la última vez —el dato que un entrenador mira antes de cargar
     * la barra y que la app ya tenía cargado pero solo usaba como prellenado invisible.
     */
    suspend fun getLastSessionSetsByRoutine(
        routineId: String,
        userId: String
    ): Map<String, List<SetRecord>> {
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

        val sets = getSetsBySession(lastSession.id).filter { it.hasRealWork }
        // Indexado por ID y por nombre: si la rutina se editó entre esa sesión y ahora, el
        // ejercicio actual tiene un ID nuevo que no calza con el de la sesión guardada, y la
        // única forma de encontrar "qué hiciste la última vez" es por el nombre.
        return (sets.groupBy { it.exerciseId } + sets.groupBy { it.exerciseName })
            .mapValues { (_, exerciseSets) -> exerciseSets.sortedBy { it.setNumber } }
    }
}

/**
 * Valor comparable para detectar un PR, según el tipo de set: distancia para
 * cardio, duración para series cronometradas, peso para fuerza. `null` si el
 * set no tiene trabajo real (placeholder en cero) y por tanto no puede ser PR.
 */
fun personalBestScore(set: SetRecord): Double? = when {
    set.speedKmh != null && (set.durationSeconds ?: 0) > 0 -> set.distanceKm?.takeIf { it > 0.0 }
    set.durationSeconds != null && set.speedKmh == null -> set.durationSeconds.toDouble().takeIf { it > 0.0 }
    set.reps > 0 && set.weight > 0.0 -> set.weight
    else -> null
}
