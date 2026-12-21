package com.gcordero.gymtracker.ui.screens.routines

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gcordero.gymtracker.data.repository.ExerciseCatalogRepository
import com.gcordero.gymtracker.domain.model.Muscle
import com.gcordero.gymtracker.domain.model.MuscleGroups
import com.gcordero.gymtracker.ui.components.CARDIO_REGION_ID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Cuántos ejercicios del catálogo tiene cada región del cuerpo, para decidir qué músculos
 * se encienden en el selector de Explorar. Una región sin ejercicios se queda en grafito y
 * deja de responder al toque: llevar a una lista vacía es peor que no ofrecer el camino.
 *
 * La clave es el `bodyMapId` de [Muscle] — Cardio no tiene región dibujable y viaja bajo
 * [CARDIO_REGION_ID], que es el corazón del pecho.
 */
class ExploreCatalogViewModel(
    private val catalogRepository: ExerciseCatalogRepository = ExerciseCatalogRepository()
) : ViewModel() {

    private val _countsByRegion = MutableStateFlow<Map<String, Int>>(emptyMap())
    val countsByRegion: StateFlow<Map<String, Int>> = _countsByRegion.asStateFlow()

    init {
        viewModelScope.launch {
            runCatching { catalogRepository.getAllExercises() }
                .onSuccess { exercises ->
                    _countsByRegion.value = exercises
                        .mapNotNull { MuscleGroups.normalize(it.muscleGroup) }
                        .groupingBy { it.bodyMapId ?: CARDIO_REGION_ID }
                        .eachCount()
                }
        }
    }

    companion object {
        /**
         * Región del cuerpo → etiqueta canónica del grupo, que es lo que espera la
         * biblioteca de ejercicios para filtrar.
         */
        val REGION_LABELS: Map<String, String> =
            Muscle.entries.associate { (it.bodyMapId ?: CARDIO_REGION_ID) to it.label }
    }
}
