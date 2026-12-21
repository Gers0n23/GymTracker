package com.gcordero.gymtracker.data.repository

import com.gcordero.gymtracker.domain.model.Routine
import com.gcordero.gymtracker.domain.model.User
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class RoutineRepository(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    private val routinesCollection = firestore.collection("routines")
    private val usersCollection = firestore.collection("users")

    fun getRoutines(userId: String): Flow<List<Routine>> = callbackFlow {
        val subscription = routinesCollection
            .whereEqualTo("userId", userId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    val routines = snapshot.documents.mapNotNull { doc ->
                        doc.toObject(Routine::class.java)?.copy(id = doc.id)
                    }
                    trySend(routines)
                }
            }
        awaitClose { subscription.remove() }
    }

    suspend fun addRoutine(routine: Routine): String {
        val docRef = routinesCollection.document()
        val routineWithId = routine.copy(id = docRef.id)
        docRef.set(routineWithId).await()
        return docRef.id
    }

    suspend fun updateRoutine(routine: Routine) {
        if (routine.id.isNotEmpty()) {
            routinesCollection.document(routine.id).set(routine).await()
        }
    }

    suspend fun deleteRoutine(routineId: String) {
        routinesCollection.document(routineId).delete().await()
    }

    suspend fun getRoutineById(routineId: String): Routine? {
        val doc = routinesCollection.document(routineId).get().await()
        return doc.toObject(Routine::class.java)?.copy(id = doc.id)
    }

    suspend fun getActivePlan(userId: String): String? {
        return usersCollection.document(userId).get().await()
            .toObject(User::class.java)?.activePlan
    }

    suspend fun setActivePlan(userId: String, plan: String) {
        usersCollection.document(userId).set(mapOf("activePlan" to plan), SetOptions.merge()).await()
    }
}
