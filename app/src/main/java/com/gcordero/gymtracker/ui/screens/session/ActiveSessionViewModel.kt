package com.gcordero.gymtracker.ui.screens.session

import android.app.AlarmManager
import android.app.Application
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import com.gcordero.gymtracker.GymTrackerApp
import com.gcordero.gymtracker.data.repository.DashboardRepository
import com.gcordero.gymtracker.data.repository.ExerciseCatalogRepository
import com.gcordero.gymtracker.data.repository.ExerciseRepository
import com.gcordero.gymtracker.data.repository.RoutineRepository
import com.gcordero.gymtracker.data.repository.SessionTimeRepository
import com.gcordero.gymtracker.data.repository.WorkoutRepository
import com.gcordero.gymtracker.data.repository.personalBestScore
import com.gcordero.gymtracker.domain.model.CatalogExercise
import com.gcordero.gymtracker.domain.model.Exercise
import com.gcordero.gymtracker.domain.model.ExerciseType
import com.gcordero.gymtracker.domain.model.MuscleGroups
import com.gcordero.gymtracker.domain.model.SetRecord
import com.gcordero.gymtracker.domain.model.TrainingLevel
import com.gcordero.gymtracker.domain.model.WorkoutSession
import com.gcordero.gymtracker.domain.model.BudgetFit
import com.gcordero.gymtracker.domain.model.estimateRemainingSeconds
import com.gcordero.gymtracker.domain.model.fitToBudget
import com.gcordero.gymtracker.domain.util.DurationCalibration
import com.gcordero.gymtracker.domain.util.DeloadSignal
import com.gcordero.gymtracker.domain.util.ExerciseSessionLog
import com.gcordero.gymtracker.domain.util.ProgressionEngine
import com.gcordero.gymtracker.domain.util.ProgressionSuggestion
import com.gcordero.gymtracker.domain.util.isCurrentUserPro
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.Timestamp
import com.gcordero.gymtracker.ui.navigation.SessionHolder
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.util.Date

/**
 * Récord personal detectado en caliente. [previousBest] y [newBest] están en la unidad que
 * corresponde al tipo: kg para STRENGTH, segundos para TIMED, km para CARDIO.
 */
data class PersonalRecord(
    val exerciseId: String,
    val exerciseName: String,
    val type: ExerciseType,
    val previousBest: Double,
    val newBest: Double
) {
    /** Texto ya formateado del salto, con su unidad. Ej: "22.5 kg → 24 kg". */
    val deltaLabel: String
        get() {
            val unit = when (type) {
                ExerciseType.STRENGTH -> "kg"
                ExerciseType.TIMED -> "s"
                ExerciseType.CARDIO -> "km"
            }
            fun fmt(v: Double) = if (v % 1.0 == 0.0) v.toInt().toString() else "%.1f".format(v)
            return "${fmt(previousBest)} $unit  →  ${fmt(newBest)} $unit"
        }
}

class ActiveSessionViewModel(
    application: Application,
    private val exerciseRepository: ExerciseRepository = ExerciseRepository(),
    private val workoutRepository: WorkoutRepository = WorkoutRepository(),
    private val routineRepository: RoutineRepository = RoutineRepository(),
    private val dashboardRepository: DashboardRepository = DashboardRepository(),
    private val catalogRepository: ExerciseCatalogRepository = ExerciseCatalogRepository(),
    private val sessionTimeRepository: SessionTimeRepository = SessionTimeRepository(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) : AndroidViewModel(application) {

    private val alarmManager = application.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    private val _exercises = MutableStateFlow<List<Exercise>>(emptyList())
    val exercises: StateFlow<List<Exercise>> = _exercises.asStateFlow()

    private val _sets = MutableStateFlow<Map<String, List<SetRecord>>>(emptyMap())
    val sets: StateFlow<Map<String, List<SetRecord>>> = _sets.asStateFlow()

    private val _currentExerciseIndex = MutableStateFlow(0)
    val currentExerciseIndex: StateFlow<Int> = _currentExerciseIndex.asStateFlow()

    private val _currentSetNumber = MutableStateFlow(1)
    val currentSetNumber: StateFlow<Int> = _currentSetNumber.asStateFlow()

    private val _isResting = MutableStateFlow(false)
    val isResting: StateFlow<Boolean> = _isResting.asStateFlow()

    // true cuando el descanso ya llegó a 0 y se espera que el usuario confirme "Continuar"
    private val _restCompleted = MutableStateFlow(false)
    val restCompleted: StateFlow<Boolean> = _restCompleted.asStateFlow()

    private val _timerSeconds = MutableStateFlow(0)
    val timerSeconds: StateFlow<Int> = _timerSeconds.asStateFlow()

    private val _restTimerSeconds = MutableStateFlow(0)
    val restTimerSeconds: StateFlow<Int> = _restTimerSeconds.asStateFlow()

    /** Duración total del descanso en curso — sin ella no hay contra qué dibujar el progreso. */
    private val _restTotalSeconds = MutableStateFlow(0)
    val restTotalSeconds: StateFlow<Int> = _restTotalSeconds.asStateFlow()

    /**
     * Cronómetro del ejercicio en curso (TIMED y CARDIO).
     *
     * Antes la app le pedía al usuario que ESCRIBIERA a mano los segundos de una plancha que
     * acababa de hacer, mirando qué reloj. La app ya tenía cronómetro de sesión y timer de
     * descanso, pero ninguno para el ejercicio. Es la misma queja documentada contra Gymshark.
     */
    private val _exerciseTimerSeconds = MutableStateFlow(0)
    val exerciseTimerSeconds: StateFlow<Int> = _exerciseTimerSeconds.asStateFlow()

    private val _isExerciseTimerRunning = MutableStateFlow(false)
    val isExerciseTimerRunning: StateFlow<Boolean> = _isExerciseTimerRunning.asStateFlow()

    private val _routineName = MutableStateFlow("")
    val routineName: StateFlow<String> = _routineName.asStateFlow()

    private val _lastSessionWeights = MutableStateFlow<Map<String, Double>>(emptyMap())
    val lastSessionWeights: StateFlow<Map<String, Double>> = _lastSessionWeights.asStateFlow()

    /** Series de la última sesión de esta rutina, por ejercicio. Alimenta la línea "Última vez". */
    private val _lastSessionSets = MutableStateFlow<Map<String, List<SetRecord>>>(emptyMap())
    val lastSessionSets: StateFlow<Map<String, List<SetRecord>>> = _lastSessionSets.asStateFlow()

    /** Fecha de esa última sesión, para poder decir "Última vez (28 jul)". */
    private val _lastSessionDate = MutableStateFlow<Date?>(null)
    val lastSessionDate: StateFlow<Date?> = _lastSessionDate.asStateFlow()

    /** Últimas sesiones del ejercicio abierto en el modal de historial (recorte según [isProUser]). */
    private val _exerciseHistory = MutableStateFlow<List<ExerciseSessionLog>>(emptyList())
    val exerciseHistory: StateFlow<List<ExerciseSessionLog>> = _exerciseHistory.asStateFlow()

    private val _isLoadingHistory = MutableStateFlow(false)
    val isLoadingHistory: StateFlow<Boolean> = _isLoadingHistory.asStateFlow()

    /** Total de sesiones con datos para el ejercicio abierto, sin recortar — para el CTA de Premium. */
    private val _exerciseHistoryTotalCount = MutableStateFlow(0)
    val exerciseHistoryTotalCount: StateFlow<Int> = _exerciseHistoryTotalCount.asStateFlow()

    private val _isProUser = MutableStateFlow(false)
    val isProUser: StateFlow<Boolean> = _isProUser.asStateFlow()

    // Evita re-consultar Firestore si el usuario abre y cierra el modal varias veces sobre el
    // mismo ejercicio dentro de la misma sesión activa. Guarda el historial completo (sin
    // recortar); el recorte por plan se aplica en cada lectura vía [applyExerciseHistoryVisibility].
    private val exerciseHistoryCache = mutableMapOf<String, List<ExerciseSessionLog>>()

    // Se resuelve una sola vez por sesión activa: no cambia mientras el usuario entrena.
    private var proStatusCache: Boolean? = null

    /**
     * Mejor marca histórica por ejercicio, precargada al iniciar la sesión.
     *
     * La detección de PR ya existía en `WorkoutRepository.saveWorkoutSession`, pero ocurría al
     * guardar: el usuario se enteraba —si acaso— tres pantallas después. Precargarla permite
     * celebrar el récord en el instante en que se consigue, que es cuando significa algo.
     */
    private val _personalBests = MutableStateFlow<Map<String, Double>>(emptyMap())
    val personalBests: StateFlow<Map<String, Double>> = _personalBests.asStateFlow()

    /** Se emite cuando la serie recién cerrada supera la mejor marca histórica del ejercicio. */
    private val _personalRecordEvent = MutableSharedFlow<PersonalRecord>(extraBufferCapacity = 1)
    val personalRecordEvent: SharedFlow<PersonalRecord> = _personalRecordEvent.asSharedFlow()

    /** Récords ya celebrados en esta sesión, para no repetir la animación en cada serie. */
    private val celebratedRecords = mutableMapOf<String, Double>()

    private val _isSessionSaved = MutableStateFlow(false)
    val isSessionSaved: StateFlow<Boolean> = _isSessionSaved.asStateFlow()

    // Controla qué pasa al terminar el descanso: "serie" = otra serie, "ejercicio" = siguiente ejercicio
    private val _restNextAction = MutableStateFlow("serie")
    val restNextAction: StateFlow<String> = _restNextAction.asStateFlow()

    // Mensaje motivacional / estado en la pantalla de descanso
    private val _restMessage = MutableStateFlow("")
    val restMessage: StateFlow<String> = _restMessage.asStateFlow()

    // Evento que se emite cuando el descanso termina naturalmente (para vibración/sonido)
    private val _restCompletedEvent = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val restCompletedEvent: SharedFlow<Unit> = _restCompletedEvent.asSharedFlow()

    // Se emite true si la sesión se restauró desde un borrador guardado
    private val _isDraftRestored = MutableStateFlow(false)
    val isDraftRestored: StateFlow<Boolean> = _isDraftRestored.asStateFlow()

    // ── Tiempo disponible ────────────────────────────────────────────────────
    // La rutina completa no cabe en el tiempo que el usuario declaró: se le ofrece, al empezar,
    // una versión recortada (fitToBudget). null = no hay nada que ofrecer.
    private val _budgetOffer = MutableStateFlow<BudgetOffer?>(null)
    val budgetOffer: StateFlow<BudgetOffer?> = _budgetOffer.asStateFlow()

    // A qué ritmo va la sesión: minutos totales proyectados (transcurrido + lo que falta).
    private val _pace = MutableStateFlow<SessionPace?>(null)
    val pace: StateFlow<SessionPace?> = _pace.asStateFlow()

    private var sessionBudgetMinutes: Int? = null
    private var durationCalibration: DurationCalibration = DurationCalibration.NONE
    private var budgetDataReady = false
    private var budgetOfferEvaluated = false
    // Recortes aceptados para ESTA sesión (nunca se escriben en la rutina): series/duración por
    // id y ejercicios quitados. Se reaplican cada vez que el listener de ejercicios re-emite.
    private var budgetAdjusted: Map<String, BudgetAdjustment> = emptyMap()
    private var budgetDropped: Set<String> = emptySet()

    // Roadmap §6 (motor de progresión RIR). Default INTERMEDIATE: mismo criterio que
    // User.trainingLevelEnum — nunca asumir BEGINNER por default, ocultaría RIR a alguien que ya
    // entrena en serio solo por no haber pasado por el onboarding nuevo.
    private val _trainingLevel = MutableStateFlow(TrainingLevel.INTERMEDIATE)
    val trainingLevel: StateFlow<TrainingLevel> = _trainingLevel.asStateFlow()

    private val _progressionSuggestions = MutableStateFlow<Map<String, ProgressionSuggestion>>(emptyMap())
    val progressionSuggestions: StateFlow<Map<String, ProgressionSuggestion>> = _progressionSuggestions.asStateFlow()

    private val _deloadSignals = MutableStateFlow<Map<String, DeloadSignal>>(emptyMap())
    val deloadSignals: StateFlow<Map<String, DeloadSignal>> = _deloadSignals.asStateFlow()

    /** Alternativas del catálogo para sustituir el ejercicio actual (máquina ocupada). */
    private val _substitutes = MutableStateFlow<List<CatalogExercise>>(emptyList())
    val substitutes: StateFlow<List<CatalogExercise>> = _substitutes.asStateFlow()

    // Evita repetir la lectura de Firestore si el usuario vuelve varias veces al mismo ejercicio
    // dentro de la misma sesión activa.
    private val requestedSuggestionExerciseIds = mutableSetOf<String>()

    private val motivationalMessages = listOf(
        "Buena serie",
        "Recupera el aire",
        "Así se hace",
        "Respira y vuelve"
    )

    fun setRestNextAction(action: String) {
        _restNextAction.value = action
    }

    /**
     * Se llama al cerrar una serie, en cualquiera de los caminos ("LISTO", "TERMINAR CARDIO",
     * "FIN ENTRENAMIENTO"). Compara la marca recién registrada contra el máximo histórico y emite
     * el evento de récord si lo supera.
     *
     * Se evalúa contra [personalBests] precargado y contra lo ya celebrado en esta sesión, así que
     * mejorar tres veces el mismo ejercicio celebra una vez por marca superada, no una por serie.
     */
    fun onSetCompleted(exerciseId: String) {
        val exercise = _exercises.value.firstOrNull { it.id == exerciseId } ?: return
        val sets = _sets.value[exerciseId] ?: return
        val best = sets.mapNotNull { personalBestScore(it) }.maxOrNull() ?: return

        val previous = _personalBests.value[exerciseId] ?: 0.0
        // Sin historial no hay récord que batir: el "PR" de la primera vez que haces un ejercicio
        // es ruido, no logro.
        if (previous <= 0.0 || best <= previous) return
        if ((celebratedRecords[exerciseId] ?: 0.0) >= best) return

        celebratedRecords[exerciseId] = best
        _personalRecordEvent.tryEmit(
            PersonalRecord(
                exerciseId = exerciseId,
                exerciseName = exercise.name,
                type = exercise.type,
                previousBest = previous,
                newBest = best
            )
        )
    }

    // Identificador de la rutina actual (necesario para persistencia del borrador)
    private var currentRoutineId: String = ""

    /**
     * true una vez que la sesión se abandonó o se terminó.
     *
     * `ActiveSessionScreen` escucha `ON_PAUSE` del propio `NavBackStackEntry` (no de la Activity)
     * para forzar `flushDraft()` y no perder datos si Android mata el proceso. Pero salir de la
     * pantalla vía `popBackStack()` —lo que hacen tanto abandonar como terminar— también dispara
     * ese mismo `ON_PAUSE` en el entry que se está quitando de la pila. Sin esta bandera,
     * `flushDraft()` volvía a escribir el borrador justo después de que `abandonSession()` (o
     * `finishSession()`) lo borrara, "resucitándolo" para la próxima vez que se abría esa rutina.
     */
    private var sessionEnded = false

    // Timestamp de inicio real de la sesión (ms desde epoch). Se restaura del borrador si existe.
    private var startTimeMs: Long = System.currentTimeMillis()

    // Tiempo objetivo exacto de finalización del descanso
    private var targetRestEndTimeMs: Long = 0L

    // Ejercicio sobre el que se inició el descanso actual. El usuario puede navegar a otro
    // ejercicio mientras descansa (hoy es la única forma de hacer una superserie), y sin esto
    // `advanceAfterRest` le agregaba la serie siguiente al ejercicio equivocado.
    private var restingExerciseId: String = ""

    private var timerJob: Job? = null
    private var restTimerJob: Job? = null
    private var draftJob: Job? = null
    private var exerciseTimerJob: Job? = null
    private var exerciseTimerStartMs: Long = 0L

    fun startSession(routineId: String) {
        // Si el ViewModel sobrevivió (e.g., volvió de YouTube), el estado sigue intacto
        if (_sets.value.isNotEmpty()) return

        currentRoutineId = routineId

        // Intentar restaurar un borrador guardado
        val draft = loadDraft(routineId)
        if (draft != null) {
            startTimeMs = draft.startTimeMs
            _currentExerciseIndex.value = draft.currentExerciseIndex
            _currentSetNumber.value = draft.currentSetNumber
            _sets.value = draft.sets
            budgetAdjusted = draft.budgetAdjusted
            budgetDropped = draft.budgetDropped
            // Retomar una sesión no es "empezar": no se vuelve a ofrecer el ajuste.
            budgetOfferEvaluated = true
            // Calcular cuánto tiempo ha pasado realmente desde el inicio
            _timerSeconds.value = ((System.currentTimeMillis() - startTimeMs) / 1000).toInt()
            _isDraftRestored.value = true
        } else {
            startTimeMs = System.currentTimeMillis()
        }

        viewModelScope.launch {
            val routine = routineRepository.getRoutineById(routineId)
            _routineName.value = routine?.name ?: "Entrenamiento"
        }

        val userId = auth.currentUser?.uid ?: "test_user"
        viewModelScope.launch {
            sessionBudgetMinutes = sessionTimeRepository.getBudgetMinutes(userId)
            durationCalibration = sessionTimeRepository.loadCalibration(userId)
            budgetDataReady = true
            maybeOfferBudgetFit()
            refreshPace()
        }
        viewModelScope.launch {
            _trainingLevel.value = runCatching { dashboardRepository.getUser(userId)?.trainingLevelEnum }
                .getOrNull() ?: TrainingLevel.INTERMEDIATE
        }
        viewModelScope.launch {
            val lastSets = runCatching {
                workoutRepository.getLastSessionSetsByRoutine(routineId, userId)
            }.getOrDefault(emptyMap())
            _lastSessionSets.value = lastSets
            _lastSessionWeights.value = lastSets
                .mapValues { (_, sets) -> sets.maxOf { it.weight } }
                .filterValues { it > 0.0 }
            _lastSessionDate.value = lastSets.values.flatten()
                .minByOrNull { it.timestamp.toDate().time }
                ?.timestamp?.toDate()

            exerciseRepository.getExercisesByRoutine(routineId).collect { rawList ->
                val exerciseList = applyBudgetAdjustments(rawList)
                _exercises.value = exerciseList

                // Mejores marcas históricas, para poder celebrar el PR en el momento.
                viewModelScope.launch {
                    _personalBests.value = runCatching {
                        workoutRepository.getHistoricalBests(userId, exerciseList.map { it.id to it.name })
                    }.getOrDefault(emptyMap())
                }

                // Reconcilia `_sets` contra la lista real de ejercicios de la rutina, tanto en el
                // arranque en frío como al restaurar un borrador. Sin esto, un ejercicio que se
                // eliminó de la rutina después de guardarse un borrador seguía viviendo en `_sets`
                // para siempre (el borrador solo se limpia al terminar/abandonar la sesión), y
                // `finishSession` lo volvía a guardar como si el usuario lo hubiera registrado en
                // la sesión actual.
                val validIds = exerciseList.map { it.id }.toSet()
                val reconciledSets = _sets.value.toMutableMap()
                reconciledSets.keys.retainAll(validIds)
                exerciseList.forEach { exercise ->
                    if (reconciledSets[exercise.id].isNullOrEmpty()) {
                        // Prellenado serie-contra-serie: antes se usaba el peso MÁXIMO de la
                        // última sesión para todas las series, lo que en un esquema de serie top
                        // + back-offs inflaba el volumen registrado en las series ligeras.
                        // Fallback por nombre: mismo motivo que en `_lastSessionSets` — el ID del
                        // ejercicio no sobrevive a una edición de la rutina, el nombre sí.
                        val lastFirstSet = (lastSets[exercise.id] ?: lastSets[exercise.name])?.firstOrNull()
                        reconciledSets[exercise.id] = listOf(
                            SetRecord(
                                exerciseId = exercise.id,
                                exerciseName = exercise.name,
                                setNumber = 1,
                                weight = lastFirstSet?.weight ?: 0.0
                            )
                        )
                    }
                }
                _sets.value = reconciledSets

                // El índice/número de serie puede venir de un borrador anterior a que se eliminara
                // un ejercicio: sin este ajuste, apuntaban fuera de rango y la card principal
                // quedaba en blanco.
                _currentExerciseIndex.value =
                    _currentExerciseIndex.value.coerceIn(0, (exerciseList.size - 1).coerceAtLeast(0))
                val currentExerciseAfterReconcile = exerciseList.getOrNull(_currentExerciseIndex.value)
                if (currentExerciseAfterReconcile != null) {
                    val setCount = reconciledSets[currentExerciseAfterReconcile.id]?.size ?: 1
                    _currentSetNumber.value = _currentSetNumber.value.coerceIn(1, setCount.coerceAtLeast(1))
                }
                maybeOfferBudgetFit()
                refreshPace()
            }
        }
        startTimer()
    }

    private fun applyBudgetAdjustments(list: List<Exercise>): List<Exercise> =
        list.filter { it.id !in budgetDropped }.map { ex ->
            val adj = budgetAdjusted[ex.id] ?: return@map ex
            ex.copy(targetSets = adj.targetSets, durationSeconds = adj.durationSeconds ?: ex.durationSeconds)
        }

    /**
     * Se evalúa una sola vez, cuando ya están los ejercicios Y el tiempo disponible + calibración.
     * Solo ofrece si la rutina se pasa del presupuesto y hay algo razonable que recortar.
     */
    private fun maybeOfferBudgetFit() {
        if (!budgetDataReady || budgetOfferEvaluated) return
        val exercises = _exercises.value
        if (exercises.isEmpty()) return
        budgetOfferEvaluated = true
        val budget = sessionBudgetMinutes ?: return
        val (factor, samples) = durationCalibration.factorFor(currentRoutineId)
        val estimate = durationCalibration.estimate(currentRoutineId, exercises)
        if (!estimate.exceeds(budget)) return
        val fit = fitToBudget(exercises, budget, factor)
        if (fit.changes.isEmpty()) return
        _budgetOffer.value = BudgetOffer(
            fullMinutes = estimate.minutes,
            budgetMinutes = budget,
            fit = fit,
            isPersonalized = samples > 0
        )
    }

    /** El usuario aceptó la versión ajustada: se aplica solo a esta sesión. */
    fun acceptBudgetFit() {
        val offer = _budgetOffer.value ?: return
        _budgetOffer.value = null
        val keptIds = offer.fit.exercises.map { it.id }.toSet()
        budgetDropped = _exercises.value.map { it.id }.filter { it !in keptIds }.toSet()
        budgetAdjusted = offer.fit.exercises.associate {
            it.id to BudgetAdjustment(it.targetSets, it.durationSeconds)
        }
        val adjusted = applyBudgetAdjustments(_exercises.value)
        _exercises.value = adjusted
        _sets.value = _sets.value.filterKeys { id -> adjusted.any { it.id == id } }
        _currentExerciseIndex.value = _currentExerciseIndex.value.coerceIn(0, (adjusted.size - 1).coerceAtLeast(0))
        returnToLatestSet()
        refreshPace()
        flushDraft()
    }

    fun dismissBudgetOffer() {
        _budgetOffer.value = null
    }

    /**
     * Proyección de duración total: lo transcurrido + lo que falta según el modelo calibrado.
     * Se recalcula al cerrar series/ejercicios y cada 15 s del cronómetro, no en cada tick.
     */
    private fun refreshPace() {
        val exercises = _exercises.value
        if (exercises.isEmpty()) return
        val doneSets = _sets.value.mapValues { (_, list) -> list.count { it.hasRealWork && !it.isWarmup } }
        val (factor, _) = durationCalibration.factorFor(currentRoutineId)
        val remaining = estimateRemainingSeconds(exercises, doneSets) * factor
        val elapsed = (System.currentTimeMillis() - startTimeMs) / 1000.0
        _pace.value = SessionPace(
            projectedTotalMinutes = ((elapsed + remaining) / 60).toInt(),
            remainingMinutes = (remaining / 60).toInt(),
            budgetMinutes = sessionBudgetMinutes
        )
    }

    /**
     * Calcula (una sola vez por ejercicio y por sesión activa) la sugerencia de carga y la señal
     * de descarga del motor de progresión (roadmap §6). Solo aplica a STRENGTH — TIMED/CARDIO no
     * tienen rango de reps ni RIR sobre los que progresar. Se llama de forma lazy desde la UI
     * cuando el usuario entra a un ejercicio (nunca desde Rutinas — "su momento es ActiveSession",
     * rediseno-rutinas.md §3).
     */
    fun ensureProgressionSuggestion(exercise: Exercise) {
        // CARDIO queda fuera: su progresión depende de la modalidad y de la zona, no de una regla
        // de doble progresión. TIMED sí progresa (por tiempo) — ver `suggestTimedProgression`.
        if (exercise.type == ExerciseType.CARDIO) return
        if (!requestedSuggestionExerciseIds.add(exercise.id)) return

        val userId = auth.currentUser?.uid ?: "test_user"
        viewModelScope.launch {
            val history = runCatching {
                workoutRepository.getRecentSetsForExercise(userId, exercise.id, exercise.name)
                    .groupBy { it.sessionId }
                    .map { (_, sets) -> ExerciseSessionLog(sets.first().timestamp.toDate().time, sets) }
                    .sortedByDescending { it.timestampMs }
            }.getOrDefault(emptyList())

            val level = _trainingLevel.value
            _progressionSuggestions.value = _progressionSuggestions.value +
                (exercise.id to ProgressionEngine.suggestNextLoad(exercise, history, level))
            ProgressionEngine.detectDeload(history, level)?.let { signal ->
                _deloadSignals.value = _deloadSignals.value + (exercise.id to signal)
            }
        }
    }

    /**
     * Historial de sesiones pasadas del ejercicio, para el modal de "Historial del ejercicio".
     * Se dispara al tocar el ícono/fila de historial, no al entrar al ejercicio: es una consulta
     * que trae más datos que `ensureProgressionSuggestion` y no vale pagarla si el usuario nunca
     * abre el modal.
     *
     * Free ve las últimas [FREE_HISTORY_SESSIONS] sesiones; Pro ve todo lo que trae el repositorio.
     * El total real (sin recortar) queda en [exerciseHistoryTotalCount] para el CTA "Hazte Premium
     * para ver las N sesiones restantes" en el modal.
     */
    fun loadExerciseHistory(exercise: Exercise) {
        val userId = auth.currentUser?.uid ?: "test_user"
        val cachedHistory = exerciseHistoryCache[exercise.id]
        val cachedProStatus = proStatusCache
        if (cachedHistory != null && cachedProStatus != null) {
            _isProUser.value = cachedProStatus
            applyExerciseHistoryVisibility(cachedHistory, cachedProStatus)
            return
        }
        viewModelScope.launch {
            _isLoadingHistory.value = cachedHistory == null
            val isPro = cachedProStatus ?: runCatching {
                getApplication<GymTrackerApp>().isCurrentUserPro(userId)
            }.getOrDefault(false).also { proStatusCache = it }
            _isProUser.value = isPro

            val history = cachedHistory ?: runCatching {
                workoutRepository.getRecentSetsForExercise(userId, exercise.id, exercise.name)
                    .groupBy { it.sessionId }
                    .map { (_, sets) -> ExerciseSessionLog(sets.first().timestamp.toDate().time, sets) }
                    .sortedByDescending { it.timestampMs }
            }.getOrDefault(emptyList()).also { exerciseHistoryCache[exercise.id] = it }

            applyExerciseHistoryVisibility(history, isPro)
            _isLoadingHistory.value = false
        }
    }

    private fun applyExerciseHistoryVisibility(full: List<ExerciseSessionLog>, isPro: Boolean) {
        _exerciseHistoryTotalCount.value = full.size
        _exerciseHistory.value = if (isPro) full else full.take(FREE_HISTORY_SESSIONS)
    }

    // ── Cronómetro de ejercicio (TIMED / CARDIO) ──────────────────────────────

    /**
     * Arranca el cronómetro del ejercicio. Se ancla a `elapsedRealtime` en vez de contar ticks,
     * igual que el descanso, para que no derive ni se detenga si el proceso se pausa.
     */
    fun startExerciseTimer() {
        exerciseTimerJob?.cancel()
        exerciseTimerStartMs = SystemClock.elapsedRealtime() - _exerciseTimerSeconds.value * 1000L
        _isExerciseTimerRunning.value = true
        exerciseTimerJob = viewModelScope.launch {
            while (true) {
                _exerciseTimerSeconds.value =
                    ((SystemClock.elapsedRealtime() - exerciseTimerStartMs) / 1000).toInt()
                delay(200)
            }
        }
    }

    /** Detiene el cronómetro y devuelve los segundos acumulados, para volcarlos en la serie. */
    fun stopExerciseTimer(): Int {
        exerciseTimerJob?.cancel()
        exerciseTimerJob = null
        _isExerciseTimerRunning.value = false
        return _exerciseTimerSeconds.value
    }

    /** Pone el cronómetro a cero. Se llama al cambiar de serie o de ejercicio. */
    fun resetExerciseTimer() {
        exerciseTimerJob?.cancel()
        exerciseTimerJob = null
        _isExerciseTimerRunning.value = false
        _exerciseTimerSeconds.value = 0
    }

    private fun startTimer() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (true) {
                delay(1000)
                _timerSeconds.value++
                if (_timerSeconds.value % 15 == 0) refreshPace()
            }
        }
    }

    private fun getRestAlarmPendingIntent(): PendingIntent {
        val intent = Intent(getApplication(), RestTimerReceiver::class.java)
        return PendingIntent.getBroadcast(
            getApplication(),
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun scheduleRestAlarm(delaySeconds: Int) {
        val triggerAt = SystemClock.elapsedRealtime() + delaySeconds * 1000L
        val pendingIntent = getRestAlarmPendingIntent()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, triggerAt, pendingIntent)
        } else {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, triggerAt, pendingIntent)
        }
    }

    private fun cancelRestAlarm() {
        alarmManager.cancel(getRestAlarmPendingIntent())
    }

    fun startRestTimer() {
        restTimerJob?.cancel()
        _isResting.value = true

        val exercise = _exercises.value.getOrNull(_currentExerciseIndex.value)
        confirmCurrentSet()
        restingExerciseId = exercise?.id ?: ""
        // Roadmap §16.4 paso 1: antes 90s fijo para todo ejercicio; ahora respeta el descanso
        // prescrito por ejercicio cuando existe (`Exercise.restSeconds`), con el mismo 90s de
        // siempre como fallback para ejercicios sin ese dato.
        val restSeconds = exercise?.effectiveRestSeconds ?: 90
        _restTimerSeconds.value = restSeconds
        _restTotalSeconds.value = restSeconds
        val completedSetNum = _currentSetNumber.value
        val targetSets = (exercise?.targetSets ?: 3).coerceAtLeast(1)

        val message = when {
            completedSetNum >= targetSets -> {
                _restNextAction.value = "ejercicio"
                "Ejercicio terminado"
            }
            completedSetNum == targetSets - 1 -> "Queda 1 serie"
            else -> motivationalMessages[(completedSetNum - 1).coerceAtLeast(0) % motivationalMessages.size]
        }
        _restMessage.value = message

        targetRestEndTimeMs = SystemClock.elapsedRealtime() + restSeconds * 1000L
        scheduleRestAlarm(restSeconds)

        startRestCoroutine()
    }

    private fun startRestCoroutine() {
        restTimerJob?.cancel()
        restTimerJob = viewModelScope.launch {
            while (true) {
                val remainingMs = targetRestEndTimeMs - SystemClock.elapsedRealtime()
                if (remainingMs <= 0) {
                    _restTimerSeconds.value = 0
                    break
                }
                _restTimerSeconds.value = (remainingMs / 1000).toInt() + 1
                delay(200) // Verificación frecuente para evitar deriva y ser preciso
            }
            onRestComplete(skipped = false)
        }
    }

    fun adjustRestTime(deltaSeconds: Int) {
        if (!_isResting.value) return
        val currentRemainingSeconds = _restTimerSeconds.value
        val newRemaining = (currentRemainingSeconds + deltaSeconds).coerceAtLeast(5)

        targetRestEndTimeMs = SystemClock.elapsedRealtime() + newRemaining * 1000L
        _restTimerSeconds.value = newRemaining
        // El total crece con el ajuste para que la barra no se pase de 100% al sumar tiempo.
        _restTotalSeconds.value = maxOf(_restTotalSeconds.value, newRemaining)
        
        cancelRestAlarm()
        scheduleRestAlarm(newRemaining)
    }

    fun skipRest() {
        restTimerJob?.cancel()
        cancelRestAlarm()
        RestAlarmService.stop(getApplication())
        _isResting.value = false
        _restCompleted.value = false
        _restTimerSeconds.value = 0
        advanceAfterRest()
    }

    /** El descanso llegó a 0: se dispara la alarma y se espera confirmación del usuario. */
    private fun onRestComplete(skipped: Boolean = false) {
        cancelRestAlarm()
        _restTimerSeconds.value = 0
        if (skipped) {
            _isResting.value = false
            advanceAfterRest()
            return
        }
        RestAlarmService.start(getApplication())
        _restCompleted.value = true
        // _isResting se mantiene en true: el overlay sigue visible pero muestra el modal de confirmación
    }

    /** El usuario confirmó "Continuar" en el modal de descanso terminado. */
    fun confirmRestComplete() {
        RestAlarmService.stop(getApplication())
        _restCompleted.value = false
        _isResting.value = false
        advanceAfterRest()
    }

    /** Detiene el sonido/vibración en loop (p. ej. al volver a la app), sin avanzar de serie. */
    fun stopRestAlarmIfPlaying() {
        if (_restCompleted.value) {
            RestAlarmService.stop(getApplication())
        }
    }

    private fun advanceAfterRest() {
        val exercise = _exercises.value.getOrNull(_currentExerciseIndex.value) ?: return

        // El usuario se movió a otro ejercicio durante el descanso (superserie, o la máquina
        // estaba ocupada). Su navegación manda: avanzar aquí crearía una serie fantasma en un
        // ejercicio que no es el que acaba de entrenar.
        if (restingExerciseId.isNotEmpty() && exercise.id != restingExerciseId) {
            _restNextAction.value = "serie"
            return
        }

        if (_restNextAction.value == "ejercicio") {
            nextExercise()
            _restNextAction.value = "serie"
            return
        }

        val currentSets = _sets.value[exercise.id] ?: emptyList()
        val lastSet = currentSets.lastOrNull()

        _currentSetNumber.value += 1
        if (currentSets.size < _currentSetNumber.value) {
            addSet(
                exerciseId = exercise.id,
                exerciseName = exercise.name,
                initialWeight = lastSet?.weight ?: 0.0,
                initialReps = lastSet?.reps ?: 0,
                initialRir = lastSet?.rir,
                initialDurationSeconds = lastSet?.durationSeconds,
                initialSpeedKmh = lastSet?.speedKmh,
                initialInclinePercent = lastSet?.inclinePercent,
                pendingConfirmation = true
            )
        }

        flushDraft()
    }

    fun nextExercise() {
        if (_currentExerciseIndex.value < _exercises.value.size - 1) {
            _currentExerciseIndex.value += 1
            returnToLatestSet()
            flushDraft()
        }
    }

    /**
     * Cambia de ejercicio. Si hay un descanso corriendo se deja correr a propósito: es lo que
     * permite hacer una superserie (A → B mientras A descansa). `advanceAfterRest` detecta el
     * cambio vía [restingExerciseId] y no avanza la serie del ejercicio equivocado.
     */
    fun selectExercise(index: Int) {
        if (index in _exercises.value.indices) {
            _currentExerciseIndex.value = index
            returnToLatestSet()
            flushDraft()
        }
    }

    fun selectSet(setNumber: Int) {
        val exercise = _exercises.value.getOrNull(_currentExerciseIndex.value) ?: return
        val currentSets = _sets.value[exercise.id] ?: emptyList()
        if (setNumber in 1..currentSets.size) {
            _currentSetNumber.value = setNumber
        }
    }

    fun returnToLatestSet() {
        val exercise = _exercises.value.getOrNull(_currentExerciseIndex.value) ?: return
        val currentSets = _sets.value[exercise.id] ?: emptyList()
        // El último elemento añadido en la lista de sets es precisamente el set actual en progreso
        _currentSetNumber.value = maxOf(1, currentSets.size)
    }

    /**
     * Agrega una serie extra al ejercicio actual sin pasar por el descanso.
     *
     * Antes el ÚNICO camino a la serie N+1 era `advanceAfterRest`, así que el círculo "+" del
     * selector de series —que todo el mundo lee como "añadir serie"— no hacía nada cuando ya
     * estabas en la última: prometía la función más pedida y no la entregaba.
     */
    fun addSetManually() {
        val exercise = _exercises.value.getOrNull(_currentExerciseIndex.value) ?: return
        val currentSets = _sets.value[exercise.id] ?: emptyList()
        val lastSet = currentSets.lastOrNull()
        addSet(
            exerciseId = exercise.id,
            exerciseName = exercise.name,
            initialWeight = lastSet?.weight ?: 0.0,
            initialReps = 0,
            initialRir = null,
            initialDurationSeconds = null,
            initialSpeedKmh = lastSet?.speedKmh,
            initialInclinePercent = lastSet?.inclinePercent
        )
        _currentSetNumber.value = (_sets.value[exercise.id] ?: emptyList()).size
        flushDraft()
    }

    /**
     * Alternativas para sustituir el ejercicio actual: la máquina está ocupada.
     *
     * Es el escenario más cotidiano del gimnasio a las 19:00 y hoy la única salida era saltar el
     * ejercicio y perder el registro. Se filtra por mismo grupo muscular, se excluye el propio
     * ejercicio y se priorizan los que comparten equipamiento distinto (que es justamente lo que
     * necesitas cuando la máquina está tomada).
     */
    fun loadSubstitutes(exercise: Exercise) {
        viewModelScope.launch {
            _substitutes.value = runCatching {
                catalogRepository.getAllExercises()
                    .filter {
                        MuscleGroups.sameGroup(it.muscleGroup, exercise.muscleGroup) &&
                            !it.name.equals(exercise.name, ignoreCase = true)
                    }
                    .sortedBy { it.equipment.equals(exercise.equipment, ignoreCase = true) }
                    .take(20)
            }.getOrDefault(emptyList())
        }
    }

    /**
     * Sustituye el ejercicio actual por otro del catálogo, **solo para esta sesión**.
     *
     * No toca la rutina en Firestore a propósito: cambiar de máquina un martes no significa que
     * quieras reescribir tu programa. Conserva la prescripción del original (series, rango de
     * reps, descanso, RIR objetivo) porque el hueco que rellena es el mismo.
     */
    fun replaceCurrentExercise(substitute: CatalogExercise) {
        val index = _currentExerciseIndex.value
        val original = _exercises.value.getOrNull(index) ?: return

        val replacement = original.copy(
            catalogExerciseId = substitute.id,
            name = substitute.name,
            muscleGroup = substitute.muscleGroup.ifEmpty { original.muscleGroup },
            secondaryMuscles = substitute.secondaryMuscles.ifEmpty { original.secondaryMuscles },
            equipment = substitute.equipment,
            mediaUrl = substitute.mediaUrl,
            notes = substitute.notes.ifEmpty { original.notes },
            exerciseType = substitute.exerciseType,
            isUnilateral = substitute.isUnilateral
        )
        _exercises.value = _exercises.value.toMutableList().also { it[index] = replacement }

        // Las series ya registradas pertenecían al ejercicio anterior: se descartan y se empieza
        // limpio. Guardarlas bajo el nombre nuevo sería inventar datos.
        _sets.value = _sets.value + (original.id to listOf(
            SetRecord(
                exerciseId = original.id,
                exerciseName = replacement.name,
                setNumber = 1
            )
        ))
        _currentSetNumber.value = 1
        requestedSuggestionExerciseIds.remove(original.id)
        _progressionSuggestions.value = _progressionSuggestions.value - original.id
        _deloadSignals.value = _deloadSignals.value - original.id
        _substitutes.value = emptyList()
        flushDraft()
    }

    /** Elimina una serie y renumera las siguientes. Sin esto, un toque de más quedaba para siempre. */
    fun removeSet(exerciseId: String, index: Int) {
        val currentSets = _sets.value.toMutableMap()
        val exerciseSets = currentSets[exerciseId]?.toMutableList() ?: return
        if (index !in exerciseSets.indices) return
        // Nunca dejar el ejercicio sin ninguna fila: la UI necesita dónde escribir.
        if (exerciseSets.size <= 1) return

        exerciseSets.removeAt(index)
        currentSets[exerciseId] = exerciseSets.mapIndexed { i, set -> set.copy(setNumber = i + 1) }
        _sets.value = currentSets

        if (exerciseId == _exercises.value.getOrNull(_currentExerciseIndex.value)?.id) {
            _currentSetNumber.value = _currentSetNumber.value.coerceIn(1, exerciseSets.size)
        }
        flushDraft()
    }

    /**
     * Marca o desmarca una serie como calentamiento.
     *
     * `SetRecord.isWarmup` ya lo consumían el ProgressionEngine, el conteo de volumen por grupo
     * muscular y el Dashboard — pero ninguna UI lo escribía, así que era siempre `false`. Sin
     * poder marcar las aproximaciones, tres series ligeras de press banca inflaban el volumen
     * semanal, el mapa de recuperación y la propia sugerencia de carga.
     */
    fun toggleWarmup(exerciseId: String, index: Int) {
        val currentSets = _sets.value.toMutableMap()
        val exerciseSets = currentSets[exerciseId]?.toMutableList() ?: return
        if (index !in exerciseSets.indices) return
        exerciseSets[index] = exerciseSets[index].copy(isWarmup = !exerciseSets[index].isWarmup)
        currentSets[exerciseId] = exerciseSets
        _sets.value = currentSets
        flushDraft()
    }

    fun addSet(
        exerciseId: String,
        exerciseName: String,
        initialWeight: Double = 0.0,
        initialReps: Int = 0,
        initialRir: Int? = null,
        initialDurationSeconds: Int? = null,
        initialSpeedKmh: Double? = null,
        initialInclinePercent: Double? = null,
        pendingConfirmation: Boolean = false
    ) {
        val currentSets = _sets.value.toMutableMap()
        val exerciseSets = currentSets[exerciseId]?.toMutableList() ?: mutableListOf()
        exerciseSets.add(
            SetRecord(
                exerciseId = exerciseId,
                exerciseName = exerciseName,
                setNumber = exerciseSets.size + 1,
                weight = initialWeight,
                reps = initialReps,
                rir = initialRir,
                durationSeconds = initialDurationSeconds,
                speedKmh = initialSpeedKmh,
                inclinePercent = initialInclinePercent,
                pendingConfirmation = pendingConfirmation
            )
        )
        currentSets[exerciseId] = exerciseSets
        _sets.value = currentSets
    }

    /**
     * La serie actual pasa a contar como registrada (ver [SetRecord.pendingConfirmation]).
     * Solo la llaman los caminos que significan "la hice": "Serie hecha" (vía [startRestTimer])
     * y "Fin entrenamiento". "Saltar ejercicio" a propósito no: la serie en pantalla no se hizo.
     */
    fun confirmCurrentSet() {
        val exerciseId = _exercises.value.getOrNull(_currentExerciseIndex.value)?.id ?: return
        val index = _currentSetNumber.value - 1
        val exerciseSets = _sets.value[exerciseId] ?: return
        val set = exerciseSets.getOrNull(index) ?: return
        // Se registra la hora de "Serie hecha". Antes `timestamp` era la hora en que se SEMBRÓ la
        // serie, así que no servía para medir descanso real ni tiempo entre ejercicios — base para
        // afinar la estimación de duración por ejercicio.
        _sets.value = _sets.value + (exerciseId to exerciseSets.toMutableList().also {
            it[index] = set.copy(pendingConfirmation = false, timestamp = Timestamp.now())
        })
        refreshPace()
    }

    fun updateSet(exerciseId: String, index: Int, weight: Double, reps: Int, rir: Int?) {
        val currentSets = _sets.value.toMutableMap()
        val exerciseSets = currentSets[exerciseId]?.toMutableList() ?: return
        if (index < exerciseSets.size) {
            val old = exerciseSets[index]
            // Un "commit" con los mismos valores pre-rellenados (p. ej. al saltar de ejercicio)
            // no es una confirmación; tocar cualquier valor sí lo es.
            val unchanged = old.weight == weight && old.reps == reps && old.rir == rir
            exerciseSets[index] = old.copy(weight = weight, reps = reps, rir = rir,
                pendingConfirmation = old.pendingConfirmation && unchanged)
            currentSets[exerciseId] = exerciseSets
            _sets.value = currentSets
            saveDraft(currentRoutineId)
        }
    }

    fun updateTimedSet(exerciseId: String, index: Int, durationSeconds: Int) {
        val currentSets = _sets.value.toMutableMap()
        val exerciseSets = currentSets[exerciseId]?.toMutableList() ?: return
        if (index < exerciseSets.size) {
            val old = exerciseSets[index]
            exerciseSets[index] = old.copy(durationSeconds = durationSeconds,
                pendingConfirmation = old.pendingConfirmation && old.durationSeconds == durationSeconds)
            currentSets[exerciseId] = exerciseSets
            _sets.value = currentSets
            saveDraft(currentRoutineId)
        }
    }

    fun updateCardioSet(
        exerciseId: String,
        index: Int,
        speedKmh: Double,
        inclinePercent: Double,
        durationSeconds: Int,
        cardioZone: Int? = null
    ) {
        val currentSets = _sets.value.toMutableMap()
        val exerciseSets = currentSets[exerciseId]?.toMutableList() ?: return
        if (index < exerciseSets.size) {
            exerciseSets[index] = exerciseSets[index].copy(
                // `speedKmh` solo tiene sentido en cinta. En bici/elíptica/remo se guarda `null`
                // en vez de 0.0 para no marcar el set como cardio con velocidad cero, que era lo
                // que hacía que `calculateCaloriesBurned` diera ~0 kcal por 30 min de trabajo.
                speedKmh = speedKmh.takeIf { it > 0.0 },
                inclinePercent = inclinePercent.takeIf { it > 0.0 },
                durationSeconds = durationSeconds,
                cardioZone = cardioZone ?: exerciseSets[index].cardioZone,
                pendingConfirmation = false
            )
            currentSets[exerciseId] = exerciseSets
            _sets.value = currentSets
            saveDraft(currentRoutineId)
        }
    }

    /** Abandona la sesión sin guardar: limpia el borrador y cancela timers. */
    fun abandonSession() {
        sessionEnded = true
        draftJob?.cancel()
        clearDraft(currentRoutineId)
        timerJob?.cancel()
        restTimerJob?.cancel()
        cancelRestAlarm()
        RestAlarmService.stop(getApplication())
    }

    /**
     * Estima calorías quemadas usando fórmulas MET por tipo de ejercicio (inferido de los campos):
     * - CARDIO (speedKmh != null): fórmula ACSM para cinta/cardio con velocidad e inclinación.
     * - TIMED (durationSeconds != null, speedKmh == null): MET fijo 3.5 (planchas, isométricos).
     * - STRENGTH: MET 5.0 aplicado al tiempo de sesión no cubierto por CARDIO/TIMED.
     */
    private fun calculateCaloriesBurned(
        allSets: List<SetRecord>,
        bodyWeightKg: Double,
        totalDurationMinutes: Double
    ): Int {
        var calories = 0.0
        // Cardio de cinta: hay velocidad, así que aplica ACSM.
        val treadmillSets = allSets.filter { it.speedKmh != null && it.durationSeconds != null }
        // Cardio sin velocidad (bici, elíptica, remo, escaladora): se estima por zona percibida.
        val zoneCardioSets = allSets.filter {
            it.speedKmh == null && it.cardioZone != null && it.durationSeconds != null
        }
        val timedSets = allSets.filter {
            it.speedKmh == null && it.cardioZone == null && it.durationSeconds != null
        }

        // CARDIO en cinta — ACSM: VO2 (mL/kg/min) = 0.1*speed_m_min + 1.8*speed_m_min*grade + 3.5
        treadmillSets.forEach { set ->
            val speedMMin = (set.speedKmh!! * 1000.0) / 60.0
            val grade     = (set.inclinePercent ?: 0.0) / 100.0
            val vo2       = 0.1 * speedMMin + 1.8 * speedMMin * grade + 3.5
            val met       = vo2 / 3.5
            calories += met * bodyWeightKg * (set.durationSeconds!! / 3600.0)
        }
        // CARDIO por zona — MET aproximado por intensidad percibida (Z1 muy suave → Z5 máximo).
        // Sin esto, una sesión de bici sin velocidad daba ~0 kcal por 30 minutos de trabajo real.
        zoneCardioSets.forEach { set ->
            val met = when (set.cardioZone) {
                1 -> 3.5
                2 -> 5.5
                3 -> 7.5
                4 -> 10.0
                else -> 12.5
            }
            calories += met * bodyWeightKg * (set.durationSeconds!! / 3600.0)
        }
        // TIMED — plancha/isométrico: MET 3.5
        timedSets.forEach { set ->
            calories += 3.5 * bodyWeightKg * (set.durationSeconds!! / 3600.0)
        }
        // STRENGTH — MET 5.0 para el tiempo restante de la sesión
        val cardioMinutes   = (treadmillSets + zoneCardioSets).sumOf { it.durationSeconds!! } / 60.0
        val timedMinutes    = timedSets.sumOf  { it.durationSeconds!! } / 60.0
        val strengthMinutes = (totalDurationMinutes - cardioMinutes - timedMinutes).coerceAtLeast(0.0)
        calories += 5.0 * bodyWeightKg * (strengthMinutes / 60.0)

        return calories.toInt().coerceAtLeast(0)
    }

    fun finishSession(routineId: String) {
        sessionEnded = true
        val userId = auth.currentUser?.uid ?: "test_user"
        val exerciseById = _exercises.value.associateBy { it.id }
        // `startSession` siembra una serie placeholder por cada ejercicio de la rutina para que la
        // UI tenga dónde escribir. Si el usuario hizo 3 de 8 ejercicios, las 5 restantes siguen en
        // el mapa con reps=0 y sin duración: guardarlas contamina el historial, el mapa de
        // recuperación muscular y —lo más grave— el ProgressionEngine, que las leería como una
        // sesión válida del ejercicio. Solo persiste lo que tiene trabajo real registrado.
        val allSets = _sets.value.values.flatten().filter { it.hasRealWork }.map { set ->
            val exercise = exerciseById[set.exerciseId]
            set.copy(
                // Se guarda ya canonizado para que el mapa de recuperación no
                // dependa de cómo se escribió el grupo muscular en la rutina.
                muscleGroup = MuscleGroups.canonicalLabel(exercise?.muscleGroup)
                    ?: exercise?.muscleGroup
                    ?: set.muscleGroup,
                secondaryMuscles = exercise?.secondaryMuscles
                    ?.mapNotNull { MuscleGroups.canonicalLabel(it) }
                    ?: set.secondaryMuscles
            )
        }
        val totalWeight = allSets.sumOf { it.weight * it.reps }
        val name = _routineName.value.ifEmpty { "Entrenamiento" }

        val durationMinutes = (System.currentTimeMillis() - startTimeMs) / 60000.0
        val prefs = getApplication<Application>()
            .getSharedPreferences("body_prefs_$userId", android.content.Context.MODE_PRIVATE)
        val bodyWeightKg = prefs.getFloat("latest_weight_kg", 70f).toDouble()
        val caloriesBurned = calculateCaloriesBurned(allSets, bodyWeightKg, durationMinutes)

        val session = WorkoutSession(
            userId = userId,
            routineId = routineId,
            routineName = name,
            startTime = Timestamp(Date(startTimeMs)),
            endTime = Timestamp.now(),
            totalWeightLifted = totalWeight,
            caloriesBurned = caloriesBurned
        )

        draftJob?.cancel()
        viewModelScope.launch {
            val sessionId = workoutRepository.saveWorkoutSession(session, allSets)
            clearDraft(routineId)
            SessionHolder.selectedSession = session.copy(id = sessionId)
            timerJob?.cancel()
            _isSessionSaved.value = true
        }
    }

    // =====================================================================
    // Persistencia de borrador en SharedPreferences (org.json)
    // Protege contra la muerte del proceso cuando Android mata la app.
    // =====================================================================

    private data class SessionDraft(
        val startTimeMs: Long,
        val currentExerciseIndex: Int,
        val currentSetNumber: Int,
        val sets: Map<String, List<SetRecord>>,
        val budgetAdjusted: Map<String, BudgetAdjustment> = emptyMap(),
        val budgetDropped: Set<String> = emptySet()
    )

    /**
     * Guardado diferido del borrador. `onValueChange` dispara en cada tecla, y [writeDraft]
     * serializa el mapa completo de series a JSON: escribir "62.5" costaba 4 serializaciones
     * completas + 4 `apply()` mientras el usuario teclea. El debounce agrupa esas escrituras.
     *
     * La garantía anti-muerte-de-proceso no se debilita: [flushDraft] escribe de inmediato y se
     * llama desde `ON_PAUSE`, que es el momento en que Android puede matar el proceso.
     */
    private fun saveDraft(routineId: String) {
        if (routineId.isEmpty()) return
        draftJob?.cancel()
        draftJob = viewModelScope.launch {
            delay(DRAFT_DEBOUNCE_MS)
            writeDraft(routineId)
        }
    }

    /** Escribe el borrador ya, sin esperar al debounce (cambios de ejercicio, `ON_PAUSE`). */
    fun flushDraft() {
        draftJob?.cancel()
        writeDraft(currentRoutineId)
    }

    private fun writeDraft(routineId: String) {
        // Punto único de bloqueo: tanto el debounce de `saveDraft` como el `flushDraft` inmediato
        // (disparado por `ON_PAUSE` del `NavBackStackEntry` al salir de la pantalla) pasan por
        // acá. Sin este freno, salir después de abandonar o terminar la sesión resucitaba el
        // borrador que `abandonSession`/`finishSession` ya habían borrado.
        if (routineId.isEmpty() || sessionEnded) return
        val prefs = getApplication<Application>()
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        try {
            val setsJson = JSONObject()
            _sets.value.forEach { (exerciseId, setList) ->
                val setArray = JSONArray()
                setList.forEach { set ->
                    setArray.put(JSONObject().apply {
                        put("exerciseId", set.exerciseId)
                        put("exerciseName", set.exerciseName)
                        put("setNumber", set.setNumber)
                        put("weight", set.weight)
                        put("reps", set.reps)
                        if (set.rir != null) put("rir", set.rir)
                        if (set.durationSeconds != null) put("durationSeconds", set.durationSeconds)
                        if (set.speedKmh != null) put("speedKmh", set.speedKmh)
                        if (set.inclinePercent != null) put("inclinePercent", set.inclinePercent)
                        if (set.isWarmup) put("isWarmup", true)
                        if (set.cardioZone != null) put("cardioZone", set.cardioZone)
                        if (set.pendingConfirmation) put("pendingConfirmation", true)
                        put("timestampMs", set.timestamp.toDate().time)
                    })
                }
                setsJson.put(exerciseId, setArray)
            }
            val json = JSONObject().apply {
                put("startTimeMs", startTimeMs)
                put("currentExerciseIndex", _currentExerciseIndex.value)
                put("currentSetNumber", _currentSetNumber.value)
                put("savedAt", System.currentTimeMillis())
                put("sets", setsJson)
                // Recortes por tiempo disponible: sin esto, tras matar el proceso la sesión
                // volvía a la rutina completa a mitad de entrenamiento.
                if (budgetAdjusted.isNotEmpty() || budgetDropped.isNotEmpty()) {
                    put("budgetAdjusted", JSONObject().apply {
                        budgetAdjusted.forEach { (id, adj) ->
                            put(id, JSONObject().apply {
                                put("targetSets", adj.targetSets)
                                adj.durationSeconds?.let { put("durationSeconds", it) }
                            })
                        }
                    })
                    put("budgetDropped", JSONArray(budgetDropped.toList()))
                }
            }
            prefs.edit().putString("draft_$routineId", json.toString()).apply()
        } catch (_: Exception) {
            // Fallo silencioso — el guardado del borrador es best-effort
        }
    }

    private fun loadDraft(routineId: String): SessionDraft? {
        val prefs = getApplication<Application>()
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val jsonStr = prefs.getString("draft_$routineId", null) ?: return null
        return try {
            val json = JSONObject(jsonStr)
            val savedAt = json.getLong("savedAt")
            // Solo restaurar borradores de las últimas 12 horas
            if (System.currentTimeMillis() - savedAt > 12 * 60 * 60 * 1000L) {
                clearDraft(routineId)
                return null
            }
            val startTimeMsVal = json.getLong("startTimeMs")
            val currentExerciseIndex = json.getInt("currentExerciseIndex")
            val currentSetNumber = json.getInt("currentSetNumber")
            val setsJson = json.getJSONObject("sets")
            val sets = mutableMapOf<String, List<SetRecord>>()
            setsJson.keys().forEach { exerciseId ->
                val setArray = setsJson.getJSONArray(exerciseId)
                val setList = mutableListOf<SetRecord>()
                for (i in 0 until setArray.length()) {
                    val s = setArray.getJSONObject(i)
                    setList.add(
                        SetRecord(
                            exerciseId = s.getString("exerciseId"),
                            exerciseName = s.getString("exerciseName"),
                            setNumber = s.getInt("setNumber"),
                            weight = s.getDouble("weight"),
                            reps = s.getInt("reps"),
                            rir = if (s.has("rir")) s.getInt("rir") else null,
                            durationSeconds = if (s.has("durationSeconds")) s.getInt("durationSeconds") else null,
                            speedKmh = if (s.has("speedKmh")) s.getDouble("speedKmh") else null,
                            inclinePercent = if (s.has("inclinePercent")) s.getDouble("inclinePercent") else null,
                            isWarmup = s.optBoolean("isWarmup", false),
                            cardioZone = if (s.has("cardioZone")) s.getInt("cardioZone") else null,
                            pendingConfirmation = s.optBoolean("pendingConfirmation", false),
                            timestamp = if (s.has("timestampMs")) Timestamp(Date(s.getLong("timestampMs")))
                                else Timestamp.now()
                        )
                    )
                }
                sets[exerciseId] = setList
            }
            val adjustedJson = json.optJSONObject("budgetAdjusted")
            val adjusted = mutableMapOf<String, BudgetAdjustment>()
            adjustedJson?.keys()?.forEach { id ->
                val a = adjustedJson.getJSONObject(id)
                adjusted[id] = BudgetAdjustment(
                    targetSets = a.getInt("targetSets"),
                    durationSeconds = if (a.has("durationSeconds")) a.getInt("durationSeconds") else null
                )
            }
            val droppedJson = json.optJSONArray("budgetDropped")
            val dropped = (0 until (droppedJson?.length() ?: 0)).map { droppedJson!!.getString(it) }.toSet()
            SessionDraft(startTimeMsVal, currentExerciseIndex, currentSetNumber, sets, adjusted, dropped)
        } catch (_: Exception) {
            null
        }
    }

    private fun clearDraft(routineId: String) {
        if (routineId.isEmpty()) return
        val prefs = getApplication<Application>()
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().remove("draft_$routineId").apply()
    }

    companion object {
        private const val PREFS_NAME = "gymtracker_session_drafts"
        private const val DRAFT_DEBOUNCE_MS = 800L

        /** Sesiones visibles en el modal de historial del ejercicio para usuarios no Premium. */
        const val FREE_HISTORY_SESSIONS = 4

        val Factory: ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
                val application = checkNotNull(extras[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY])
                return ActiveSessionViewModel(application) as T
            }
        }
    }
}

/** Recorte de un ejercicio para caber en el tiempo disponible (solo esta sesión). */
data class BudgetAdjustment(val targetSets: Int, val durationSeconds: Int?)

/** Oferta de "versión ajustada" al empezar una rutina que no cabe en el tiempo disponible. */
data class BudgetOffer(
    val fullMinutes: Int,
    val budgetMinutes: Int,
    val fit: BudgetFit,
    /** true si [fullMinutes] ya viene calibrado con las sesiones del usuario. */
    val isPersonalized: Boolean
)

data class SessionPace(
    val projectedTotalMinutes: Int,
    val remainingMinutes: Int,
    val budgetMinutes: Int?
) {
    /** Minutos que se pasaría del tiempo disponible a este ritmo (0 si cabe o no hay límite). */
    val overBudgetMinutes: Int
        get() = budgetMinutes?.let { (projectedTotalMinutes - it).coerceAtLeast(0) } ?: 0
}
