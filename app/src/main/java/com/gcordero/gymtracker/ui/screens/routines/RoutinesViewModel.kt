package com.gcordero.gymtracker.ui.screens.routines

import com.gcordero.gymtracker.domain.model.WorkoutEstimate
import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.gcordero.gymtracker.GymTrackerApp
import com.gcordero.gymtracker.data.repository.AiQuotaExceededException
import com.gcordero.gymtracker.data.repository.AiUsageRepository
import com.gcordero.gymtracker.data.repository.ExerciseCatalogRepository
import com.gcordero.gymtracker.data.repository.ExerciseRepository
import com.gcordero.gymtracker.data.repository.RoutineRepository
import com.gcordero.gymtracker.data.repository.SessionTimeRepository
import com.gcordero.gymtracker.data.util.RoutineChangeProposal
import com.gcordero.gymtracker.data.util.RoutineDiffUtil
import com.gcordero.gymtracker.data.util.RoutineExportUtil
import com.gcordero.gymtracker.domain.model.CatalogExercise
import com.gcordero.gymtracker.domain.model.Exercise
import com.gcordero.gymtracker.domain.model.MuscleGroups
import com.gcordero.gymtracker.domain.model.Routine
import com.gcordero.gymtracker.domain.util.DurationCalibration
import com.gcordero.gymtracker.domain.util.isCurrentUserPro
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.content
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed class ImportState {
    object Idle : ImportState()
    object Success : ImportState()
    data class Error(val message: String) : ImportState()
}

/** Estado del flujo "Mejorar programa": análisis + propuesta accionable para varias rutinas a la vez. */
sealed class ProgramAnalysisState {
    object Idle : ProgramAnalysisState()
    object Loading : ProgramAnalysisState()
    data class Result(val text: String, val proposals: List<RoutineChangeProposal>) : ProgramAnalysisState() {
        val hasChanges: Boolean get() = proposals.any { it.hasChanges }
    }
    /** [quotaInfo] no nulo: se agotó la cuota mensual de IA (roadmap §3) — la UI muestra el medidor lleno, no el mensaje en rojo. */
    data class Error(val message: String, val quotaInfo: com.gcordero.gymtracker.data.repository.AiQuotaInfo? = null) : ProgramAnalysisState()
}

/** Estado del flujo "Eliminar programa": borrado en cascada de varias rutinas + sus ejercicios. */
sealed class DeleteProgramState {
    object Idle : DeleteProgramState()
    object Loading : DeleteProgramState()
    object Success : DeleteProgramState()
    data class Error(val message: String) : DeleteProgramState()
}

// AndroidViewModel con un único parámetro de constructor (Application) a propósito: la
// factory por defecto de `viewModel()` en Compose (AndroidViewModelFactory) solo sabe resolver
// por reflexión un constructor que tome exactamente Application — con más parámetros (aunque
// tengan default) deja de encontrarlo y la pantalla crashea al crear el ViewModel. Por eso los
// repos van como propiedades del cuerpo, igual que en BodyMetricsViewModel/NutritionViewModel.
class RoutinesViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = RoutineRepository()
    private val exerciseRepository = ExerciseRepository()
    private val catalogRepository = ExerciseCatalogRepository()
    private val sessionTimeRepository = SessionTimeRepository()
    private val aiUsageRepository = AiUsageRepository()
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()

    private val _routines = MutableStateFlow<List<Routine>>(emptyList())
    val routines: StateFlow<List<Routine>> = _routines.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    // Plan que el usuario marcó como el que está ejecutando actualmente (null = ninguno marcado).
    private val _activePlan = MutableStateFlow<String?>(null)
    val activePlan: StateFlow<String?> = _activePlan.asStateFlow()

    private val _deleteProgramState = MutableStateFlow<DeleteProgramState>(DeleteProgramState.Idle)
    val deleteProgramState: StateFlow<DeleteProgramState> = _deleteProgramState.asStateFlow()

    private val _importState = MutableStateFlow<ImportState>(ImportState.Idle)
    val importState: StateFlow<ImportState> = _importState.asStateFlow()

    private val _catalogExercises = MutableStateFlow<List<CatalogExercise>>(emptyList())

    private val _programAnalysisState = MutableStateFlow<ProgramAnalysisState>(ProgramAnalysisState.Idle)
    val programAnalysisState: StateFlow<ProgramAnalysisState> = _programAnalysisState.asStateFlow()

    private val _applyFeedback = MutableStateFlow<ApplyFeedback?>(null)
    val applyFeedback: StateFlow<ApplyFeedback?> = _applyFeedback.asStateFlow()

    // Non-null when export text is ready to share
    private val _exportAllText = MutableStateFlow<String?>(null)
    val exportAllText: StateFlow<String?> = _exportAllText.asStateFlow()

    // Rutinas + ejercicios tal como se enviaron a Gemini en el último "Mejorar programa": se
    // reusa tanto para aplicar (no hay que releer Firestore) como para poder deshacer.
    private var programContext: List<Pair<Routine, List<Exercise>>> = emptyList()
    private var programUndoSnapshot: List<Pair<Routine, List<Exercise>>> = emptyList()

    // gemini-2.5-flash se apaga el 16-oct-2026 (Firebase AI Logic) → migrado a 3.5-flash:
    // este análisis cruza varios días de la semana y ahora también genera el programa
    // corregido que el usuario puede aplicar, vale la pena el tier de mejor razonamiento.
    private val geminiModel by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI())
            .generativeModel("gemini-3.5-flash")
    }

    // Número de ejercicios por rutina, para la línea de stats de cada tarjeta en RoutinesScreen.
    // Roadmap §15/§16.4 paso 0b: antes abría un listener en tiempo real POR rutina solo para
    // contar (con 10 rutinas, 10 listeners activos simultáneos) — una lectura única basta,
    // ya que el conteo se refresca cada vez que cambia la lista de rutinas.
    private val _exerciseCounts = MutableStateFlow<Map<String, Int>>(emptyMap())
    val exerciseCounts: StateFlow<Map<String, Int>> = _exerciseCounts.asStateFlow()

    // Duración estimada por rutina, calibrada con tu historial (misma lógica que el hero del Dashboard).
    private val _estimates = MutableStateFlow<Map<String, WorkoutEstimate>>(emptyMap())
    val estimates: StateFlow<Map<String, WorkoutEstimate>> = _estimates.asStateFlow()

    // Minutos disponibles por sesión; null = sin límite.
    private val _sessionBudget = MutableStateFlow<Int?>(null)
    val sessionBudget: StateFlow<Int?> = _sessionBudget.asStateFlow()

    private var calibration: DurationCalibration = DurationCalibration.NONE
    private var lastExercisesByRoutine: Map<String, List<Exercise>> = emptyMap()

    init {
        loadRoutines()
        viewModelScope.launch {
            _catalogExercises.value = catalogRepository.getAllExercises()
        }
        viewModelScope.launch {
            runCatching { repository.getActivePlan(auth.currentUser?.uid ?: "test_user") }
                .onSuccess { _activePlan.value = it }
        }
        viewModelScope.launch {
            val userId = auth.currentUser?.uid ?: "test_user"
            _sessionBudget.value = sessionTimeRepository.getBudgetMinutes(userId)
            calibration = sessionTimeRepository.loadCalibration(userId)
            recomputeEstimates()
        }
    }

    fun setSessionBudget(minutes: Int?) {
        val userId = auth.currentUser?.uid ?: "test_user"
        _sessionBudget.value = minutes
        viewModelScope.launch {
            runCatching { sessionTimeRepository.setBudgetMinutes(userId, minutes) }
        }
    }

    private fun recomputeEstimates() {
        _estimates.value = lastExercisesByRoutine.mapValues { (routineId, exercises) ->
            calibration.estimate(routineId, exercises.sortedBy { it.order })
        }
    }

    fun setActivePlan(plan: String) {
        val userId = auth.currentUser?.uid ?: "test_user"
        _activePlan.value = plan
        viewModelScope.launch {
            runCatching { repository.setActivePlan(userId, plan) }
        }
    }

    private fun loadRoutines() {
        val userId = auth.currentUser?.uid ?: "test_user"
        viewModelScope.launch {
            _isLoading.value = true
            repository.getRoutines(userId).collect { list ->
                _routines.value = list
                _isLoading.value = false
                refreshExerciseCounts(list)
            }
        }
    }

    private fun refreshExerciseCounts(routines: List<Routine>) {
        viewModelScope.launch {
            runCatching {
                routines.associate { routine ->
                    routine.id to exerciseRepository.getExercisesByRoutineOnce(routine.id)
                }
            }.onSuccess { byRoutine ->
                _exerciseCounts.value = byRoutine.mapValues { it.value.size }
                lastExercisesByRoutine = byRoutine
                recomputeEstimates()
            }
        }
    }

    fun addRoutine(
        name: String,
        description: String,
        muscleGroups: List<String> = emptyList(),
        plan: String = "",
        daysOfWeek: List<Int> = emptyList()
    ) {
        val userId = auth.currentUser?.uid ?: "test_user"
        val newRoutine = Routine(
            userId = userId,
            name = name,
            description = description,
            muscleGroups = muscleGroups,
            plan = plan,
            daysOfWeek = daysOfWeek
        )
        viewModelScope.launch {
            runCatching { repository.addRoutine(newRoutine) }
        }
    }

    fun updateRoutine(routine: Routine) {
        viewModelScope.launch {
            runCatching { repository.updateRoutine(routine) }
        }
    }

    fun deleteRoutine(routineId: String) {
        viewModelScope.launch {
            runCatching { repository.deleteRoutine(routineId) }
        }
    }

    /** Elimina todas las rutinas de un programa (plan) junto con sus ejercicios. */
    fun deleteProgram(plan: String) {
        val routineIds = _routines.value.filter { it.plan == plan }.map { it.id }
        if (routineIds.isEmpty()) return
        _deleteProgramState.value = DeleteProgramState.Loading
        viewModelScope.launch {
            runCatching {
                routineIds.forEach { routineId ->
                    val exercises = exerciseRepository.getExercisesByRoutineOnce(routineId)
                    exercises.forEach { exerciseRepository.deleteExercise(it.id) }
                    repository.deleteRoutine(routineId)
                }
            }.onSuccess {
                _deleteProgramState.value = DeleteProgramState.Success
            }.onFailure {
                Log.e("RoutinesViewModel", "deleteProgram failed", it)
                _deleteProgramState.value = DeleteProgramState.Error("No se pudo eliminar el programa por completo. Intenta de nuevo.")
            }
        }
    }

    fun dismissDeleteProgramState() {
        _deleteProgramState.value = DeleteProgramState.Idle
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

    /**
     * Analiza y propone una mejora para TODAS las rutinas de un programa (plan) a la vez, según
     * el objetivo/equipamiento indicados. Mantiene el mismo número de rutinas y de días — solo
     * ajusta el contenido de cada una (ver [RoutineDiffUtil]); reestructurar el programa completo
     * queda para una versión futura.
     */
    fun improveProgram(plan: String?, objective: String, equipment: String, note: String = "") {
        val routines = _routines.value
            .filter { plan == null || it.plan == plan }
            .sortedBy { it.daysOfWeek.firstOrNull() ?: 99 }
        if (routines.isEmpty()) {
            _programAnalysisState.value = ProgramAnalysisState.Error("No tienes rutinas para mejorar.")
            return
        }
        _programAnalysisState.value = ProgramAnalysisState.Loading
        val userId = auth.currentUser?.uid ?: "test_user"
        viewModelScope.launch {
            runCatching {
                val context = routines.map { routine ->
                    routine to exerciseRepository.getExercisesByRoutineOnce(routine.id)
                }
                programContext = context

                if (!getApplication<GymTrackerApp>().isCurrentUserPro(userId)) {
                    aiUsageRepository.consumeQuota(userId).getOrThrow()
                }

                val json = RoutineExportUtil.toWeeklyPlanAnalysisJson(context)
                val noteSection = if (note.isNotBlank()) {
                    "PETICIÓN ESPECÍFICA DEL USUARIO (dale prioridad sobre las reglas generales): \"${note.trim()}\"\n\n"
                } else ""
                val prompt = """
                    Eres un experto en fitness y ciencias del ejercicio. Vas a mejorar un programa de
                    entrenamiento completo (varias rutinas) según el contexto de este usuario.

                    CONTEXTO DEL USUARIO:
                    - Objetivo: $objective
                    - Equipamiento disponible: $equipment
                    $noteSection
                    REGLAS IMPORTANTES:
                    - El programa mantiene EXACTAMENTE el mismo número de rutinas y los mismos días
                      asignados a cada una. No agregues, elimines ni fusiones rutinas — solo ajusta
                      el contenido de cada una (ejercicios, series, orden) según el objetivo y el
                      equipamiento disponible.
                    - Devuelve las rutinas en el MISMO ORDEN en que se te entregan, una por una.
                    - Los ejercicios que NO cambian deben tener el "name" IDÉNTICO al original (para
                      poder emparejarlos). Usa nombres nuevos solo para ejercicios que agregas.
                    - Si un ejercicio debe eliminarse de una rutina, simplemente no lo incluyas.

                    Responde en DOS partes, en este orden:

                    PARTE 1 — Evaluación en español (texto plano, sin JSON): 3-4 oraciones sobre qué
                    tan bien encaja el programa con el objetivo y equipamiento indicados, y qué
                    cambiaste.

                    PARTE 2 — Programa mejorado: exactamente un bloque
                    [GYMTRACKER_ROUTINE]...[/GYMTRACKER_ROUTINE] por cada rutina de arriba, en el
                    mismo orden, con este formato JSON dentro de cada bloque:
                    {"name":"<nombre>","description":"<descripción>","plan":"<plan>","muscleGroups":[...],"daysOfWeek":[...],"exercises":[{"name":"<nombre>","muscleGroup":"<grupo>","secondaryMuscles":[],"equipment":"<equipo>","exerciseType":"STRENGTH|TIMED|CARDIO","targetSets":<int>,"initialWeight":<float>,"notes":"<notas>","order":<int>}]}

                    PROGRAMA ACTUAL (JSON con todas las rutinas, en orden):
                    $json
                """.trimIndent()
                val response = geminiModel.generateContent(content { text(prompt) })
                val raw = response.text?.trim() ?: throw Exception("Respuesta vacía")
                val displayText = raw.substringBefore("[GYMTRACKER_ROUTINE]").trim().ifEmpty { raw }
                val blocks = RoutineExportUtil.parseAll(raw)
                if (blocks.size != context.size) {
                    throw IllegalStateException("Respuesta incompleta: se esperaban ${context.size} rutinas y llegaron ${blocks.size}")
                }
                val catalog = _catalogExercises.value
                val proposals = context.indices.map { i ->
                    val (routine, exercises) = context[i]
                    RoutineDiffUtil.buildProposal(routine, exercises, blocks[i], catalog)
                }
                displayText to proposals
            }.onSuccess { (text, proposals) -> _programAnalysisState.value = ProgramAnalysisState.Result(text, proposals) }
             // El mensaje crudo del SDK no se muestra: filtra detalles del proveedor
             // y no le dice nada accionable al usuario. Sí se loguea para poder diagnosticar.
             .onFailure {
                 Log.e("RoutinesViewModel", "improveProgram failed", it)
                 _programAnalysisState.value = ProgramAnalysisState.Error(
                     message = "No pudimos mejorar tu programa ahora. Intenta de nuevo en un momento.",
                     quotaInfo = (it as? AiQuotaExceededException)?.quotaInfo
                 )
             }
        }
    }

    fun dismissProgramAnalysis() {
        _programAnalysisState.value = ProgramAnalysisState.Idle
    }

    /** Aplica en Firestore, en un solo batch, la propuesta de mejora del programa completo. */
    fun applyProgramImprovement() {
        val state = _programAnalysisState.value as? ProgramAnalysisState.Result ?: return
        val proposals = state.proposals.filter { it.hasChanges }
        if (proposals.isEmpty()) return
        val context = programContext
        val contextByRoutineId = context.associateBy { (routine, _) -> routine.id }

        programUndoSnapshot = context

        viewModelScope.launch {
            runCatching {
                val toAdd = mutableListOf<Exercise>()
                val toUpdate = mutableListOf<Exercise>()
                val toDeleteIds = mutableListOf<String>()
                val routineUpdates = mutableListOf<Routine>()

                proposals.forEach { proposal ->
                    val (routine, currentExercises) = contextByRoutineId[proposal.routineId] ?: return@forEach
                    toAdd += proposal.added.mapIndexed { i, ex ->
                        ex.copy(
                            routineId = routine.id,
                            order = currentExercises.size + i,
                            muscleGroup = MuscleGroups.canonicalLabel(ex.muscleGroup) ?: ex.muscleGroup,
                            secondaryMuscles = ex.secondaryMuscles.mapNotNull { MuscleGroups.canonicalLabel(it) }
                        )
                    }
                    toUpdate += proposal.modified.map { (old, new) ->
                        old.copy(
                            muscleGroup = MuscleGroups.canonicalLabel(new.muscleGroup) ?: new.muscleGroup,
                            secondaryMuscles = new.secondaryMuscles.mapNotNull { MuscleGroups.canonicalLabel(it) },
                            equipment = new.equipment,
                            exerciseType = new.exerciseType,
                            targetSets = new.targetSets,
                            initialWeight = new.initialWeight,
                            notes = new.notes
                        )
                    }
                    toDeleteIds += proposal.removed.map { it.id }
                    if (proposal.nameChanged || proposal.descriptionChanged) {
                        routineUpdates += routine.copy(
                            name = if (proposal.nameChanged) proposal.proposedName else routine.name,
                            description = if (proposal.descriptionChanged) proposal.proposedDescription else routine.description
                        )
                    }
                }

                exerciseRepository.applyBatchChanges(toAdd, toUpdate, toDeleteIds)
                routineUpdates.forEach { repository.updateRoutine(it) }
            }.onSuccess {
                _programAnalysisState.value = ProgramAnalysisState.Idle
                _applyFeedback.value = ApplyFeedback.Applied
            }.onFailure {
                Log.e("RoutinesViewModel", "applyProgramImprovement failed", it)
                programUndoSnapshot = emptyList()
                _applyFeedback.value = ApplyFeedback.Error("No se pudieron aplicar los cambios. Intenta de nuevo.")
            }
        }
    }

    /** Revierte la última aplicación de una mejora de programa (disponible mientras el ViewModel siga vivo). */
    fun undoProgramApply() {
        val snapshot = programUndoSnapshot
        if (snapshot.isEmpty()) return

        viewModelScope.launch {
            runCatching {
                snapshot.forEach { (originalRoutine, originalExercises) ->
                    val liveExercises = exerciseRepository.getExercisesByRoutineOnce(originalRoutine.id)
                    val originalIds = originalExercises.map { it.id }.toSet()
                    val addedByApply = liveExercises.filter { it.id !in originalIds }
                    addedByApply.forEach { exerciseRepository.deleteExercise(it.id) }

                    val liveById = liveExercises.associateBy { it.id }
                    originalExercises.forEach { original ->
                        val stillPresent = liveById[original.id]
                        if (stillPresent != null) {
                            if (stillPresent != original) exerciseRepository.updateExercise(original)
                        } else {
                            // Fue eliminado al aplicar los cambios -> se recrea con los mismos datos.
                            exerciseRepository.addExercise(original.copy(id = ""))
                        }
                    }

                    val liveRoutine = _routines.value.firstOrNull { it.id == originalRoutine.id }
                    if (liveRoutine != null && liveRoutine != originalRoutine) {
                        repository.updateRoutine(originalRoutine)
                    }
                }
            }.onSuccess {
                programUndoSnapshot = emptyList()
                _applyFeedback.value = ApplyFeedback.Undone
            }.onFailure {
                Log.e("RoutinesViewModel", "undoProgramApply failed", it)
                _applyFeedback.value = ApplyFeedback.Error("No se pudo deshacer del todo. Revisa el programa manualmente.")
            }
        }
    }

    fun dismissApplyFeedback() {
        _applyFeedback.value = null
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
