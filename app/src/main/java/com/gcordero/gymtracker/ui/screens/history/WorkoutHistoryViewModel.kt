package com.gcordero.gymtracker.ui.screens.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gcordero.gymtracker.data.repository.WorkoutRepository
import com.gcordero.gymtracker.domain.model.WorkoutSession
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Date

class WorkoutHistoryViewModel(
    private val workoutRepository: WorkoutRepository = WorkoutRepository(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) : ViewModel() {

    private val _allSessions = MutableStateFlow<List<WorkoutSession>>(emptyList())

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    // Filter state
    private val _selectedRoutines = MutableStateFlow<Set<String>>(emptySet())
    val selectedRoutines: StateFlow<Set<String>> = _selectedRoutines.asStateFlow()

    private val _dateFrom = MutableStateFlow<Date?>(null)
    val dateFrom: StateFlow<Date?> = _dateFrom.asStateFlow()

    private val _dateTo = MutableStateFlow<Date?>(null)
    val dateTo: StateFlow<Date?> = _dateTo.asStateFlow()

    val availableRoutines: StateFlow<List<String>> = _allSessions
        .map { list -> list.map { it.routineName }.distinct().sorted() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val sessions: StateFlow<List<WorkoutSession>> = combine(
        _allSessions, _selectedRoutines, _dateFrom, _dateTo
    ) { all, routines, from, to ->
        all.filter { session ->
            val matchRoutine = routines.isEmpty() || routines.contains(session.routineName)
            val sessionDate = session.startTime.toDate()
            val matchFrom = from == null || !sessionDate.before(from)
            val matchTo = to == null || !sessionDate.after(adjustToEndOfDay(to))
            matchRoutine && matchFrom && matchTo
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val hasActiveFilters: StateFlow<Boolean> = combine(
        _selectedRoutines, _dateFrom, _dateTo
    ) { routines, from, to ->
        routines.isNotEmpty() || from != null || to != null
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    // ── Summary card (derived from the currently filtered `sessions`) ────────

    /** Número de sesiones (dentro del filtro actual) que caen en el mes en curso. */
    val sessionsThisMonth: StateFlow<Int> = sessions
        .map { list ->
            val now = Calendar.getInstance()
            val firstOfMonth = Calendar.getInstance().apply {
                set(now.get(Calendar.YEAR), now.get(Calendar.MONTH), 1, 0, 0, 0)
                set(Calendar.MILLISECOND, 0)
            }.time
            list.count { it.startTime.toDate() >= firstOfMonth }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    /** Duración media de sesión en minutos (ignora sesiones sin endTime). */
    val avgDurationMinutes: StateFlow<Int?> = sessions
        .map { list ->
            val durations = list.mapNotNull { s ->
                s.endTime?.let { end -> (end.toDate().time - s.startTime.toDate().time) / 60000 }
            }.filter { it > 0 }
            if (durations.isEmpty()) null else durations.average().toInt()
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    /** RPE medio (ignora sesiones sin RPE registrado). */
    val avgRpe: StateFlow<Double?> = sessions
        .map { list ->
            val rpes = list.mapNotNull { it.rpe }
            if (rpes.isEmpty()) null else rpes.average()
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    /**
     * Volumen normalizado (0-1) de las últimas 7 sesiones para el mini-gráfico de barras,
     * en orden cronológico (más antigua a la izquierda, más reciente a la derecha).
     * Si hay menos de 7 sesiones, se rellena con 0f al inicio para mantener siempre 7 barras.
     */
    val volumeBarHeights: StateFlow<List<Float>> = sessions
        .map { list ->
            val recentChronological = list.take(7).reversed()
            val volumes = recentChronological.map { it.totalWeightLifted }
            val max = volumes.maxOrNull()?.takeIf { it > 0.0 } ?: 1.0
            val bars = volumes.map { (it / max).toFloat() }
            val padCount = (7 - bars.size).coerceAtLeast(0)
            List(padCount) { 0f } + bars
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), List(7) { 0f })

    init {
        loadSessions()
    }

    private fun loadSessions() {
        val userId = auth.currentUser?.uid ?: "test_user"
        viewModelScope.launch {
            workoutRepository.getSessions(userId).collect { list ->
                _allSessions.value = list
                _isLoading.value = false
            }
        }
    }

    fun toggleRoutineFilter(routineName: String) {
        _selectedRoutines.value = _selectedRoutines.value.toMutableSet().apply {
            if (contains(routineName)) remove(routineName) else add(routineName)
        }
    }

    fun setDateFrom(date: Date?) {
        _dateFrom.value = date
    }

    fun setDateTo(date: Date?) {
        _dateTo.value = date
    }

    fun clearFilters() {
        _selectedRoutines.value = emptySet()
        _dateFrom.value = null
        _dateTo.value = null
    }

    fun deleteSession(sessionId: String) {
        viewModelScope.launch {
            workoutRepository.deleteSession(sessionId)
        }
    }

    private fun adjustToEndOfDay(date: Date?): Date? {
        if (date == null) return null
        val cal = java.util.Calendar.getInstance().apply {
            time = date
            set(java.util.Calendar.HOUR_OF_DAY, 23)
            set(java.util.Calendar.MINUTE, 59)
            set(java.util.Calendar.SECOND, 59)
        }
        return cal.time
    }
}
