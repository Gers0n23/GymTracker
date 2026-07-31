package com.gcordero.gymtracker.ui.screens.routines

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gcordero.gymtracker.data.repository.ExerciseCatalogRepository
import com.gcordero.gymtracker.data.repository.ExerciseRepository
import com.gcordero.gymtracker.data.repository.ProgramTemplateRepository
import com.gcordero.gymtracker.data.repository.RoutineRepository
import com.gcordero.gymtracker.domain.model.Exercise
import com.gcordero.gymtracker.domain.model.ExerciseType
import com.gcordero.gymtracker.domain.model.ProgramTemplate
import com.gcordero.gymtracker.domain.model.Routine
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Resultado de "Usar este programa" (rediseno-rutinas.md §4, mecanismo 2: copia, nunca referencia). */
sealed class UseProgramResult {
    data class Success(val routineCount: Int) : UseProgramResult()
    data class Error(val message: String) : UseProgramResult()
}

/**
 * ViewModel compartido por `program_catalog`, `program_detail` y `program_wizard` (roadmap
 * §16.4 pasos 3-4). Centraliza la carga de plantillas y la lógica de copia para no duplicarla
 * entre pantallas.
 */
class ProgramTemplateViewModel(
    private val templateRepository: ProgramTemplateRepository = ProgramTemplateRepository(),
    private val catalogRepository: ExerciseCatalogRepository = ExerciseCatalogRepository(),
    private val routineRepository: RoutineRepository = RoutineRepository(),
    private val exerciseRepository: ExerciseRepository = ExerciseRepository(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) : ViewModel() {

    private val _templates = MutableStateFlow<List<ProgramTemplate>>(emptyList())
    val templates: StateFlow<List<ProgramTemplate>> = _templates.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _useProgramResult = MutableStateFlow<UseProgramResult?>(null)
    val useProgramResult: StateFlow<UseProgramResult?> = _useProgramResult.asStateFlow()

    private val _isApplyingProgram = MutableStateFlow(false)
    val isApplyingProgram: StateFlow<Boolean> = _isApplyingProgram.asStateFlow()

    init {
        viewModelScope.launch {
            _isLoading.value = true
            runCatching { templateRepository.getPublishedTemplates() }
                .onSuccess { _templates.value = it }
            _isLoading.value = false
        }
    }

    fun findTemplate(templateId: String): ProgramTemplate? =
        _templates.value.firstOrNull { it.id == templateId }

    /**
     * Copia cada [com.gcordero.gymtracker.domain.model.ProgramDay] de la plantilla a una
     * [Routine] propia del usuario, agrupadas por `plan = template.name` (reutiliza el
     * agrupador de rutinas ya existente en `RoutinesScreen` en vez de inventar uno nuevo).
     * Nunca referencia la plantilla — cada rutina y ejercicio queda editable de inmediato.
     */
    fun useProgram(template: ProgramTemplate) {
        val userId = auth.currentUser?.uid ?: "test_user"
        viewModelScope.launch {
            _isApplyingProgram.value = true
            runCatching {
                val catalogById = catalogRepository.getAllExercises().associateBy { it.id }
                var routinesCreated = 0
                template.days.forEach { day ->
                    val routine = Routine(
                        userId = userId,
                        name = day.name,
                        description = day.focus,
                        muscleGroups = day.muscleGroups,
                        plan = template.name,
                        templateId = template.id,
                        templateVersion = template.version,
                        dayIndex = day.dayIndex,
                        level = template.level,
                        goal = template.goal,
                        splitType = template.splitType,
                        equipmentProfile = template.equipmentProfile,
                        isCustomized = false
                    )
                    val routineId = routineRepository.addRoutine(routine)
                    day.exercises.forEach { programExercise ->
                        val catalogExercise = catalogById[programExercise.catalogExerciseId]
                        val exercise = Exercise(
                            routineId = routineId,
                            catalogExerciseId = programExercise.catalogExerciseId,
                            name = programExercise.nameSnapshot,
                            muscleGroup = programExercise.muscleGroupSnapshot,
                            secondaryMuscles = catalogExercise?.secondaryMuscles ?: emptyList(),
                            equipment = catalogExercise?.equipment ?: "",
                            mediaUrl = catalogExercise?.mediaUrl ?: "",
                            order = programExercise.order,
                            notes = catalogExercise?.notes ?: "",
                            targetSets = programExercise.targetSets,
                            exerciseType = catalogExercise?.exerciseType ?: ExerciseType.STRENGTH.name,
                            repMin = programExercise.repMin,
                            repMax = programExercise.repMax,
                            restSeconds = programExercise.restSeconds,
                            targetRir = programExercise.targetRir,
                            isUnilateral = programExercise.isUnilateral
                        )
                        exerciseRepository.addExercise(exercise)
                    }
                    routinesCreated++
                }
                routinesCreated
            }.onSuccess { count ->
                _useProgramResult.value = UseProgramResult.Success(count)
            }.onFailure {
                _useProgramResult.value = UseProgramResult.Error(it.message ?: "No se pudo agregar el programa")
            }
            _isApplyingProgram.value = false
        }
    }

    fun dismissUseProgramResult() {
        _useProgramResult.value = null
    }
}
