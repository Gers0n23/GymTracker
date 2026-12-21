package com.gcordero.gymtracker.ui.screens.session

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gcordero.gymtracker.data.repository.DashboardRepository
import com.gcordero.gymtracker.data.repository.WorkoutRepository
import com.gcordero.gymtracker.domain.model.SetRecord
import com.gcordero.gymtracker.domain.model.WorkoutSession
import com.gcordero.gymtracker.domain.util.computeWeeklyStreak
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.util.Calendar

class SessionSummaryViewModel(
    private val workoutRepository: WorkoutRepository = WorkoutRepository(),
    private val dashboardRepository: DashboardRepository = DashboardRepository()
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

    /**
     * Racha **semanal**, la misma unidad que usa el Dashboard.
     *
     * Antes esta pantalla usaba la racha diaria, que contradecía al propio producto: quien entrena
     * lunes/miércoles/viernes —el patrón más común— veía casi siempre "1 día". Como número para
     * celebrar y compartir era además el peor posible, porque el descanso planificado lo reseteaba
     * a diario. `StreakCalculator` documenta por qué la unidad correcta es la semana.
     */
    fun loadStreak(session: WorkoutSession) {
        viewModelScope.launch {
            val since = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -90) }
            val recentSessions = workoutRepository.getSessionsSince(session.userId, Timestamp(since.time))
            val goalSessions = runCatching {
                dashboardRepository.getUserRoutines(session.userId)
                    .flatMap { it.daysOfWeek }
                    .distinct()
                    .size
            }.getOrDefault(0)
            // La sesión recién terminada puede no estar aún reflejada en la lectura
            // anterior si hay lag de propagación; se incluye a mano para no mostrar
            // una racha atrasada en un día en que el usuario sí entrenó.
            _streak.value = computeWeeklyStreak(recentSessions + session, goalSessions).weeks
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
