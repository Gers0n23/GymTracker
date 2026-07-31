package com.gcordero.gymtracker.data.repository

import com.gcordero.gymtracker.domain.model.Exercise
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class ExerciseRepository(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    private val exercisesCollection = firestore.collection("exercises")

    fun getExercisesByRoutine(routineId: String): Flow<List<Exercise>> = callbackFlow {
        val subscription = exercisesCollection
            .whereEqualTo("routineId", routineId)
            .orderBy("order")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    val exercises = snapshot.documents.mapNotNull { doc ->
                        doc.toObject(Exercise::class.java)?.copy(id = doc.id)
                    }
                    trySend(exercises)
                }
            }
        awaitClose { subscription.remove() }
    }

    suspend fun getExercisesByRoutineOnce(routineId: String): List<Exercise> {
        val snapshot = exercisesCollection
            .whereEqualTo("routineId", routineId)
            .orderBy("order")
            .get()
            .await()
        return snapshot.documents.mapNotNull { doc ->
            doc.toObject(Exercise::class.java)?.copy(id = doc.id)
        }
    }

    suspend fun addExercise(exercise: Exercise) {
        val docRef = exercisesCollection.document()
        val exerciseWithId = exercise.copy(id = docRef.id)
        docRef.set(exerciseWithId).await()
    }

    suspend fun updateExercise(exercise: Exercise) {
        if (exercise.id.isNotEmpty()) {
            exercisesCollection.document(exercise.id).set(exercise).await()
        }
    }

    suspend fun deleteExercise(exerciseId: String) {
        exercisesCollection.document(exerciseId).delete().await()
    }

    /**
     * Aplica altas/actualizaciones/bajas en una sola escritura atómica de Firestore.
     * Se usa para aplicar de una vez una propuesta de rutina generada por IA: si algo falla,
     * no queda la rutina a medio actualizar (algunos ejercicios nuevos y otros no).
     */
    suspend fun applyBatchChanges(
        toAdd: List<Exercise>,
        toUpdate: List<Exercise>,
        toDeleteIds: List<String>
    ) {
        val batch = firestore.batch()
        toAdd.forEach { exercise ->
            val docRef = exercisesCollection.document()
            batch.set(docRef, exercise.copy(id = docRef.id))
        }
        toUpdate.forEach { exercise ->
            batch.set(exercisesCollection.document(exercise.id), exercise)
        }
        toDeleteIds.forEach { id ->
            batch.delete(exercisesCollection.document(id))
        }
        batch.commit().await()
    }
}
