package com.gcordero.gymtracker.ui.screens.routines

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gcordero.gymtracker.data.repository.ExerciseCatalogRepository
import com.gcordero.gymtracker.data.repository.ExerciseRepository
import com.gcordero.gymtracker.data.repository.RoutineRepository
import com.gcordero.gymtracker.domain.model.CatalogExercise
import com.gcordero.gymtracker.domain.model.Exercise
import com.gcordero.gymtracker.domain.model.MuscleGroups
import com.gcordero.gymtracker.domain.model.Routine
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Resultado de agregar un ejercicio del catálogo a una rutina existente desde
 * `exercise_detail` (roadmap §16.4 paso 2) — distinto del picker dentro de
 * `RoutineDetailScreen`, que ya tiene contexto de rutina y no necesita elegir una.
 */
sealed class AddToRoutineResult {
    data class Success(val routineName: String) : AddToRoutineResult()
    data class Error(val message: String) : AddToRoutineResult()
}

class ExerciseLibraryViewModel(
    private val catalogRepository: ExerciseCatalogRepository = ExerciseCatalogRepository(),
    private val routineRepository: RoutineRepository = RoutineRepository(),
    private val exerciseRepository: ExerciseRepository = ExerciseRepository(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) : ViewModel() {

    private val _allExercises = MutableStateFlow<List<CatalogExercise>>(emptyList())
    val allExercises: StateFlow<List<CatalogExercise>> = _allExercises.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _routines = MutableStateFlow<List<Routine>>(emptyList())
    val routines: StateFlow<List<Routine>> = _routines.asStateFlow()

    private val _addResult = MutableStateFlow<AddToRoutineResult?>(null)
    val addResult: StateFlow<AddToRoutineResult?> = _addResult.asStateFlow()

    init {
        viewModelScope.launch {
            _isLoading.value = true
            runCatching { catalogRepository.getAllExercises() }
                .onSuccess { _allExercises.value = it }
            _isLoading.value = false
        }
        val userId = auth.currentUser?.uid ?: "test_user"
        viewModelScope.launch {
            routineRepository.getRoutines(userId).collect { _routines.value = it }
        }
    }

    fun findExercise(catalogExerciseId: String): CatalogExercise? =
        _allExercises.value.firstOrNull { it.id == catalogExerciseId }

    fun addToRoutine(
        routineId: String,
        routineName: String,
        exercise: CatalogExercise,
        config: ExerciseConfig
    ) {
        viewModelScope.launch {
            runCatching {
                val currentCount = exerciseRepository.getExercisesByRoutineOnce(routineId).size
                val newExercise = Exercise(
                    routineId = routineId,
                    catalogExerciseId = exercise.id,
                    name = exercise.name,
                    muscleGroup = MuscleGroups.canonicalLabel(exercise.muscleGroup) ?: exercise.muscleGroup,
                    secondaryMuscles = exercise.secondaryMuscles.mapNotNull { MuscleGroups.canonicalLabel(it) },
                    equipment = exercise.equipment,
                    notes = exercise.notes,
                    mediaUrl = exercise.mediaUrl,
                    order = currentCount,
                    targetSets = config.targetSets,
                    initialWeight = config.initialWeight,
                    exerciseType = exercise.exerciseType,
                    repMin = config.repMin ?: exercise.repMin,
                    repMax = config.repMax ?: exercise.repMax,
                    restSeconds = exercise.restSeconds,
                    targetRir = exercise.targetRir,
                    isUnilateral = exercise.isUnilateral,
                    durationSeconds = config.durationSeconds
                )
                exerciseRepository.addExercise(newExercise)
            }.onSuccess {
                _addResult.value = AddToRoutineResult.Success(routineName)
            }.onFailure {
                _addResult.value = AddToRoutineResult.Error(it.message ?: "No se pudo agregar el ejercicio")
            }
        }
    }

    fun dismissAddResult() {
        _addResult.value = null
    }
}
