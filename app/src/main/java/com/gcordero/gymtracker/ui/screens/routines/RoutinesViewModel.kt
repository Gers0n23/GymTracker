package com.gcordero.gymtracker.ui.screens.routines

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gcordero.gymtracker.data.repository.ExerciseRepository
import com.gcordero.gymtracker.data.repository.RoutineRepository
import com.gcordero.gymtracker.data.util.RoutineExportUtil
import com.gcordero.gymtracker.domain.model.Routine
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.content
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed class ImportState {
    object Idle : ImportState()
    object Success : ImportState()
    data class Error(val message: String) : ImportState()
}

class RoutinesViewModel(
    private val repository: RoutineRepository = RoutineRepository(),
    private val exerciseRepository: ExerciseRepository = ExerciseRepository(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) : ViewModel() {

    private val _routines = MutableStateFlow<List<Routine>>(emptyList())
    val routines: StateFlow<List<Routine>> = _routines.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _importState = MutableStateFlow<ImportState>(ImportState.Idle)
    val importState: StateFlow<ImportState> = _importState.asStateFlow()

    private val _planAnalysisState = MutableStateFlow<RoutineAnalysisState>(RoutineAnalysisState.Idle)
    val planAnalysisState: StateFlow<RoutineAnalysisState> = _planAnalysisState.asStateFlow()

    // Non-null when export text is ready to share
    private val _exportAllText = MutableStateFlow<String?>(null)
    val exportAllText: StateFlow<String?> = _exportAllText.asStateFlow()

    // gemini-2.5-flash-lite se apaga el 16-oct-2026 (Firebase AI Logic) → migrado a 3.5-flash:
    // este análisis cruza varios días de la semana, vale la pena el tier de mejor razonamiento.
    private val geminiModel by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI())
            .generativeModel("gemini-3.5-flash")
    }

    /** Número de ejercicios por rutina, para la línea de stats de cada tarjeta en RoutinesScreen. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val exerciseCounts: StateFlow<Map<String, Int>> = _routines
        .flatMapLatest { list ->
            if (list.isEmpty()) {
                flowOf(emptyMap())
            } else {
                combine(
                    list.map { routine ->
                        exerciseRepository.getExercisesByRoutine(routine.id).map { routine.id to it.size }
                    }
                ) { pairs -> pairs.toMap() }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    init {
        loadRoutines()
    }

    private fun loadRoutines() {
        val userId = auth.currentUser?.uid ?: "test_user"
        viewModelScope.launch {
            _isLoading.value = true
            repository.getRoutines(userId).collect {
                _routines.value = it
                _isLoading.value = false
            }
        }
    }

    fun addRoutine(
        name: String,
        description: String,
        muscleGroups: List<String> = emptyList(),
        plan: String = ""
    ) {
        val userId = auth.currentUser?.uid ?: "test_user"
        val newRoutine = Routine(
            userId = userId,
            name = name,
            description = description,
            muscleGroups = muscleGroups,
            plan = plan
        )
        viewModelScope.launch {
            repository.addRoutine(newRoutine)
        }
    }

    fun updateRoutine(routine: Routine) {
        viewModelScope.launch {
            repository.updateRoutine(routine)
        }
    }

    fun deleteRoutine(routineId: String) {
        viewModelScope.launch {
            repository.deleteRoutine(routineId)
        }
    }

    fun importRoutine(text: String) {
        val parsed = RoutineExportUtil.parse(text)
        if (parsed == null) {
            _importState.value = ImportState.Error("No se encontró una rutina válida en el texto. Asegúrate de pegar el mensaje completo.")
            return
        }
        val userId = auth.currentUser?.uid ?: "test_user"
        viewModelScope.launch {
            runCatching {
                val routineId = repository.addRoutine(
                    parsed.routine.copy(userId = userId)
                )
                parsed.exercises.forEachIndexed { index, exercise ->
                    exerciseRepository.addExercise(
                        exercise.copy(routineId = routineId, order = index)
                    )
                }
            }.onSuccess {
                _importState.value = ImportState.Success
            }.onFailure {
                _importState.value = ImportState.Error("Error al importar: ${it.message}")
            }
        }
    }

    fun clearImportState() {
        _importState.value = ImportState.Idle
    }

    fun analyzeWeeklyPlan(plan: String? = null) {
        val routines = _routines.value.filter { plan == null || it.plan == plan }
        if (routines.isEmpty()) {
            _planAnalysisState.value = RoutineAnalysisState.Error("No tienes rutinas para analizar.")
            return
        }
        _planAnalysisState.value = RoutineAnalysisState.Loading
        viewModelScope.launch {
            runCatching {
                val plans = routines
                    .sortedBy { it.daysOfWeek.firstOrNull() ?: 99 }
                    .map { routine ->
                        val exercises = exerciseRepository.getExercisesByRoutineOnce(routine.id)
                        routine to exercises
                    }
                val json = RoutineExportUtil.toWeeklyPlanAnalysisJson(plans)
                val prompt = """
                    Eres un experto en fitness y periodización del entrenamiento. Analiza este plan semanal completo y proporciona en español:

                    1. **Evaluación global** (3-4 oraciones): balance semanal, distribución de grupos musculares, ratio trabajo/recuperación.
                    2. **Análisis por día**: para cada día indica si la combinación de músculos y el tipo de entrenamiento es óptimo.
                    3. **Posibles problemas**: sobreentrenamiento, músculos descuidados, días mal ordenados, recuperación insuficiente entre días con músculos solapados.
                    4. **Sugerencias concretas** (numeradas): cambios específicos al orden de días o ejercicios, con justificación breve.
                    5. **Calificación del plan**: X/10 con una frase de resumen.

                    Sé directo, práctico y específico. Ten en cuenta la interacción entre días consecutivos.

                    PLAN SEMANAL (JSON con todas las rutinas):
                    $json
                """.trimIndent()
                val response = geminiModel.generateContent(content { text(prompt) })
                response.text?.trim() ?: throw Exception("Respuesta vacía")
            }.onSuccess { _planAnalysisState.value = RoutineAnalysisState.Result(it) }
             // El mensaje crudo del SDK no se muestra: filtra detalles del proveedor
             // y no le dice nada accionable al usuario. Sí se loguea para poder diagnosticar.
             .onFailure {
                 Log.e("RoutinesViewModel", "analyzeWeeklyPlan failed", it)
                 _planAnalysisState.value = RoutineAnalysisState.Error("No pudimos revisar tu plan ahora. Intenta de nuevo en un momento.")
             }
        }
    }

    fun dismissPlanAnalysis() {
        _planAnalysisState.value = RoutineAnalysisState.Idle
    }

    fun prepareExportAll(plan: String? = null) {
        viewModelScope.launch {
            runCatching {
                val plans = _routines.value
                    .filter { plan == null || it.plan == plan }
                    .sortedBy { it.daysOfWeek.firstOrNull() ?: 99 }
                    .map { routine ->
                        val exercises = exerciseRepository.getExercisesByRoutineOnce(routine.id)
                        routine to exercises
                    }
                RoutineExportUtil.serializeAll(plans)
            }.onSuccess { _exportAllText.value = it }
             .onFailure { /* silently ignore */ }
        }
    }

    fun clearExportAllText() {
        _exportAllText.value = null
    }
}
