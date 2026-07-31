package com.gcordero.gymtracker.ui.screens.session

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gcordero.gymtracker.data.repository.WorkoutRepository
import com.gcordero.gymtracker.domain.model.SetRecord
import com.gcordero.gymtracker.domain.model.WorkoutSession
import com.gcordero.gymtracker.domain.util.computeStreak
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.util.Calendar

class SessionSummaryViewModel(
    private val workoutRepository: WorkoutRepository = WorkoutRepository()
) : ViewModel() {

    private val _sets = MutableStateFlow<List<SetRecord>>(emptyList())
    val sets: StateFlow<List<SetRecord>> = _sets

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving

    private val _streak = MutableStateFlow(0)
    val streak: StateFlow<Int> = _streak

    fun loadSets(sessionId: String) {
        viewModelScope.launch {
            _sets.value = workoutRepository.getSetsBySession(sessionId)
        }
    }

    /** Racha usada en la tarjeta compartible (roadmap §12) — reutiliza [[computeStreak]]. */
    fun loadStreak(session: WorkoutSession) {
        viewModelScope.launch {
            val since = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -90) }
            val recentSessions = workoutRepository.getSessionsSince(session.userId, Timestamp(since.time))
            // La sesión recién terminada puede no estar aún reflejada en la lectura
            // anterior si hay lag de propagación; se incluye a mano para no mostrar
            // una racha atrasada en un día en que el usuario sí entrenó.
            _streak.value = computeStreak(recentSessions + session)
        }
    }

    fun saveFinal(
        session: WorkoutSession,
        rpe: Int,
        sleepQuality: Int,
        energyLevel: Int,
        previousDayProtein: Int? = null,
        onSaved: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val updated = session.copy(
                rpe = rpe,
                sleepQuality = sleepQuality,
                energyLevel = energyLevel,
                proteinConsumedPreviousDay = previousDayProtein
            )
            workoutRepository.updateSession(updated)
            _isSaving.value = false
            onSaved()
        }
    }
}
