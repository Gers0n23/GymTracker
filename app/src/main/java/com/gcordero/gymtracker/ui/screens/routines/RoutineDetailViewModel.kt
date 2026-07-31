package com.gcordero.gymtracker.ui.screens.routines

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gcordero.gymtracker.data.repository.ExerciseCatalogRepository
import com.gcordero.gymtracker.data.repository.ExerciseRepository
import com.gcordero.gymtracker.data.repository.RoutineRepository
import com.gcordero.gymtracker.data.util.RoutineExportUtil
import com.gcordero.gymtracker.domain.model.CatalogExercise
import com.gcordero.gymtracker.domain.model.Exercise
import com.gcordero.gymtracker.domain.model.MuscleGroups
import com.gcordero.gymtracker.domain.model.Routine
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.content
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.Locale

sealed class RoutineAnalysisState {
    object Idle : RoutineAnalysisState()
    object Loading : RoutineAnalysisState()
    data class Result(val text: String, val proposal: RoutineChangeProposal? = null) : RoutineAnalysisState()
    data class Error(val message: String) : RoutineAnalysisState()
}

/** Un ejercicio existente cuyos campos difieren de lo que propone la IA. */
data class ExerciseChange(val old: Exercise, val new: Exercise) {
    val summary: String
        get() = buildList {
            if (old.targetSets != new.targetSets) add("series ${old.targetSets}→${new.targetSets}")
            if (old.muscleGroup != new.muscleGroup) add("músculo: ${old.muscleGroup}→${new.muscleGroup}")
            if (old.exerciseType != new.exerciseType) add("tipo actualizado")
            if (old.equipment != new.equipment) add("equipo actualizado")
            if (old.notes != new.notes) add("notas actualizadas")
            if (old.secondaryMuscles.toSet() != new.secondaryMuscles.toSet()) add("músculos secundarios actualizados")
        }.joinToString(", ").ifEmpty { "ajustes menores" }
}

/** Diff entre la rutina actual y la propuesta por la IA, listo para mostrar y aplicar. */
data class RoutineChangeProposal(
    val proposedName: String,
    val proposedDescription: String,
    val added: List<Exercise>,
    val removed: List<Exercise>,
    val modified: List<ExerciseChange>,
    val nameChanged: Boolean,
    val descriptionChanged: Boolean
) {
    val hasChanges: Boolean
        get() = added.isNotEmpty() || removed.isNotEmpty() || modified.isNotEmpty() || nameChanged || descriptionChanged
}

sealed class ApplyFeedback {
    object Applied : ApplyFeedback()
    object Undone : ApplyFeedback()
    data class Error(val message: String) : ApplyFeedback()
}

class RoutineDetailViewModel(
    private val routineRepository: RoutineRepository = RoutineRepository(),
    private val exerciseRepository: ExerciseRepository = ExerciseRepository(),
    private val catalogRepository: ExerciseCatalogRepository = ExerciseCatalogRepository()
) : ViewModel() {

    companion object {
        private const val TAG = "RoutineDetailViewModel"
    }

    private val _routine = MutableStateFlow<Routine?>(null)
    val routine: StateFlow<Routine?> = _routine.asStateFlow()

    private val _exercises = MutableStateFlow<List<Exercise>>(emptyList())
    val exercises: StateFlow<List<Exercise>> = _exercises.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    // Catálogo global de ejercicios
    private val _catalogExercises = MutableStateFlow<List<CatalogExercise>>(emptyList())
    val catalogExercises: StateFlow<List<CatalogExercise>> = _catalogExercises.asStateFlow()

    private val _catalogMuscleGroups = MutableStateFlow<List<String>>(emptyList())
    val catalogMuscleGroups: StateFlow<List<String>> = _catalogMuscleGroups.asStateFlow()

    private val _isCatalogLoading = MutableStateFlow(false)
    val isCatalogLoading: StateFlow<Boolean> = _isCatalogLoading.asStateFlow()

    private val _analysisState = MutableStateFlow<RoutineAnalysisState>(RoutineAnalysisState.Idle)
    val analysisState: StateFlow<RoutineAnalysisState> = _analysisState.asStateFlow()

    private val _applyFeedback = MutableStateFlow<ApplyFeedback?>(null)
    val applyFeedback: StateFlow<ApplyFeedback?> = _applyFeedback.asStateFlow()

    /** Snapshot previo a la última aplicación de cambios, para poder deshacerla. */
    private var undoSnapshot: Pair<Routine, List<Exercise>>? = null

    // gemini-2.5-flash-lite se apaga el 16-oct-2026 (Firebase AI Logic). Se sube a
    // gemini-3.5-flash (no solo por eso): este análisis ahora también genera la rutina
    // corregida que el usuario puede aplicar directo a sus datos, así que vale más la calidad.
    private val geminiModel by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI())
            .generativeModel("gemini-3.5-flash")
    }

    private fun nameKey(name: String) = name.trim().lowercase(Locale.getDefault())

    /** Busca en el catálogo global un ejercicio cuyo nombre o algún alias coincida. */
    private fun matchCatalogExercise(name: String): CatalogExercise? {
        val key = nameKey(name)
        val catalog = _catalogExercises.value
        return catalog.firstOrNull { nameKey(it.name) == key }
            ?: catalog.firstOrNull { cat -> cat.aliases.any { nameKey(it) == key } }
    }

    /** Copia el video real y el equipo del catálogo sobre un ejercicio propuesto por la IA. */
    private fun enrichFromCatalog(proposed: Exercise, catalogMatch: CatalogExercise): Exercise =
        proposed.copy(
            catalogExerciseId = catalogMatch.id,
            mediaUrl = catalogMatch.mediaUrl,
            equipment = proposed.equipment.ifBlank { catalogMatch.equipment }
        )

    fun loadRoutineDetail(routineId: String) {
        viewModelScope.launch {
            _isLoading.value = true

            // Fetch routine object
            val routineObj = routineRepository.getRoutineById(routineId)
            _routine.value = routineObj

            exerciseRepository.getExercisesByRoutine(routineId).collect {
                _exercises.value = it
                _isLoading.value = false
            }
        }
        // Carga el catálogo global en paralelo
        viewModelScope.launch {
            _isCatalogLoading.value = true
            val all = catalogRepository.getAllExercises()
            _catalogExercises.value = all
            _catalogMuscleGroups.value = all.map { it.muscleGroup }.distinct().sorted()
            _isCatalogLoading.value = false
        }
    }

    fun getExportText(): String? {
        val routine = _routine.value ?: return null
        val exercises = _exercises.value
        return RoutineExportUtil.serialize(routine, exercises)
    }

    fun analyzeRoutine(userNote: String = "") {
        val routine = _routine.value ?: return
        val exercises = _exercises.value
        if (exercises.isEmpty()) {
            _analysisState.value = RoutineAnalysisState.Error("Añade ejercicios a la rutina antes de analizarla.")
            return
        }
        _analysisState.value = RoutineAnalysisState.Loading
        viewModelScope.launch {
            runCatching {
                val json = RoutineExportUtil.toAnalysisJson(routine, exercises)
                val noteSection = if (userNote.isNotBlank()) {
                    "PETICIÓN ESPECÍFICA DEL USUARIO (dale prioridad sobre las reglas generales, " +
                        "tenla en cuenta tanto en el análisis como en la rutina corregida): \"${userNote.trim()}\"\n\n"
                } else ""
                val prompt = """
                    Eres un experto en fitness y ciencias del ejercicio. Analiza esta rutina de entrenamiento.
                    Responde en DOS partes, en este orden:

                    PARTE 1 — Análisis en español (texto plano, sin JSON):
                    1. **Evaluación general** (2-3 oraciones): balance, distribución muscular, puntos fuertes y débiles.
                    2. **Posibles problemas**: sobreentrenamiento, músculos descuidados, secuencia subóptima.
                    3. **Sugerencias concretas** (numeradas): cambios específicos con justificación breve.
                    4. **Calificación**: X/10 con una frase de resumen.
                    Sé directo, práctico y específico. Usa viñetas donde corresponda.

                    PARTE 2 — Rutina corregida:
                    Justo después del análisis, sin nada de texto entre medio, incluye la MISMA rutina pero con
                    tus sugerencias del punto 3 ya aplicadas (agrega/quita/ajusta ejercicios y series según
                    corresponda). Usa EXACTAMENTE este formato JSON, dentro de las etiquetas:
                    - Los ejercicios que NO cambian deben tener el "name" IDÉNTICO al original (para poder
                      emparejarlos). Usa nombres nuevos solo para ejercicios que agregas.
                    - Si un ejercicio debe eliminarse, simplemente no lo incluyas en el array.
                    - Si tu recomendación es solo de técnica/ejecución (sin cambios estructurales), repite
                      la rutina original sin modificar "exercises".

                    [GYMTRACKER_ROUTINE]
                    {"name":"<nombre de la rutina>","description":"<descripción>","plan":"${routine.plan}","muscleGroups":${org.json.JSONArray(routine.muscleGroups)},"daysOfWeek":${org.json.JSONArray(routine.daysOfWeek)},"exercises":[{"name":"<nombre>","muscleGroup":"<grupo>","secondaryMuscles":[],"equipment":"<equipo>","exerciseType":"STRENGTH|TIMED|CARDIO","targetSets":<int>,"initialWeight":<float>,"notes":"<notas>","order":<int>}]}
                    [/GYMTRACKER_ROUTINE]

                    $noteSection
                    RUTINA ACTUAL:
                    $json
                """.trimIndent()
                val response = geminiModel.generateContent(content { text(prompt) })
                val raw = response.text?.trim() ?: throw Exception("Respuesta vacía")
                val displayText = raw.substringBefore("[GYMTRACKER_ROUTINE]").trim().ifEmpty { raw }
                val parsed = RoutineExportUtil.parse(raw)
                val proposal = parsed?.let { buildProposal(routine, exercises, it) }
                displayText to proposal
            }.onSuccess { (text, proposal) -> _analysisState.value = RoutineAnalysisState.Result(text, proposal) }
             // El mensaje crudo del SDK no se muestra: filtra detalles del proveedor
             // y no le dice nada accionable al usuario. Sí se loguea para poder diagnosticar.
             .onFailure {
                 Log.e(TAG, "analyzeRoutine failed", it)
                 _analysisState.value = RoutineAnalysisState.Error("No pudimos revisar tu rutina ahora. Intenta de nuevo en un momento.")
             }
        }
    }

    /** Construye el diff entre la rutina/ejercicios actuales y lo propuesto por la IA. */
    private fun buildProposal(
        currentRoutine: Routine,
        currentExercises: List<Exercise>,
        parsed: RoutineExportUtil.ParsedRoutine
    ): RoutineChangeProposal {
        val currentByKey = currentExercises.associateBy { nameKey(it.name) }
        val proposedByKey = parsed.exercises.associateBy { nameKey(it.name) }

        // Los ejercicios NUEVOS que propone la IA nunca traen mediaUrl (el esquema JSON del
        // prompt no se lo pide, a propósito: pedirle a Gemini que invente un link de YouTube
        // es alucinar una URL que probablemente no exista o no sea el ejercicio correcto). En
        // vez de eso, se busca el nombre contra el catálogo curado por la app y se copia su
        // video real si hay match — igual que hace addExerciseFromCatalog al agregar a mano.
        val added = parsed.exercises
            .filter { nameKey(it.name) !in currentByKey }
            .map { ex -> matchCatalogExercise(ex.name)?.let { enrichFromCatalog(ex, it) } ?: ex }
        val removed = currentExercises.filter { nameKey(it.name) !in proposedByKey }
        val modified = currentExercises.mapNotNull { old ->
            val new = proposedByKey[nameKey(old.name)] ?: return@mapNotNull null
            val changed = old.muscleGroup != new.muscleGroup ||
                old.targetSets != new.targetSets ||
                old.initialWeight != new.initialWeight ||
                old.equipment != new.equipment ||
                old.notes != new.notes ||
                old.exerciseType != new.exerciseType ||
                old.secondaryMuscles.toSet() != new.secondaryMuscles.toSet()
            if (changed) ExerciseChange(old, new) else null
        }

        return RoutineChangeProposal(
            proposedName = parsed.routine.name,
            proposedDescription = parsed.routine.description,
            added = added,
            removed = removed,
            modified = modified,
            nameChanged = parsed.routine.name.isNotBlank() && parsed.routine.name != currentRoutine.name,
            descriptionChanged = parsed.routine.description.isNotBlank() && parsed.routine.description != currentRoutine.description
        )
    }

    fun dismissAnalysis() {
        _analysisState.value = RoutineAnalysisState.Idle
    }

    /** Aplica en Firestore la propuesta de la IA que se está mostrando actualmente. */
    fun applyRoutineSuggestion() {
        val state = _analysisState.value as? RoutineAnalysisState.Result ?: return
        val proposal = state.proposal ?: return
        if (!proposal.hasChanges) return
        val routine = _routine.value ?: return
        val currentExercises = _exercises.value

        undoSnapshot = routine to currentExercises

        viewModelScope.launch {
            runCatching {
                val toAdd = proposal.added.mapIndexed { i, ex ->
                    ex.copy(
                        routineId = routine.id,
                        order = currentExercises.size + i,
                        muscleGroup = MuscleGroups.canonicalLabel(ex.muscleGroup) ?: ex.muscleGroup,
                        secondaryMuscles = ex.secondaryMuscles.mapNotNull { MuscleGroups.canonicalLabel(it) }
                    )
                }
                val toUpdate = proposal.modified.map { (old, new) ->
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
                val toDeleteIds = proposal.removed.map { it.id }

                exerciseRepository.applyBatchChanges(toAdd, toUpdate, toDeleteIds)

                if (proposal.nameChanged || proposal.descriptionChanged) {
                    val updatedRoutine = routine.copy(
                        name = if (proposal.nameChanged) proposal.proposedName else routine.name,
                        description = if (proposal.descriptionChanged) proposal.proposedDescription else routine.description
                    )
                    routineRepository.updateRoutine(updatedRoutine)
                    _routine.value = updatedRoutine
                }
            }.onSuccess {
                _analysisState.value = RoutineAnalysisState.Idle
                _applyFeedback.value = ApplyFeedback.Applied
            }.onFailure {
                Log.e(TAG, "applyRoutineSuggestion failed", it)
                undoSnapshot = null
                _applyFeedback.value = ApplyFeedback.Error("No se pudieron aplicar los cambios. Intenta de nuevo.")
            }
        }
    }

    /** Revierte la última aplicación de cambios (disponible mientras el ViewModel siga vivo). */
    fun undoLastApply() {
        val (originalRoutine, originalExercises) = undoSnapshot ?: return
        val liveExercises = _exercises.value

        viewModelScope.launch {
            runCatching {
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

                if (_routine.value != originalRoutine) {
                    routineRepository.updateRoutine(originalRoutine)
                    _routine.value = originalRoutine
                }
            }.onSuccess {
                undoSnapshot = null
                _applyFeedback.value = ApplyFeedback.Undone
            }.onFailure {
                Log.e(TAG, "undoLastApply failed", it)
                _applyFeedback.value = ApplyFeedback.Error("No se pudo deshacer del todo. Revisa la rutina manualmente.")
            }
        }
    }

    fun dismissApplyFeedback() {
        _applyFeedback.value = null
    }

    fun updateRoutine(routineId: String, name: String, description: String) {
        val currentRoutine = _routine.value ?: return
        val updatedRoutine = currentRoutine.copy(name = name, description = description)
        viewModelScope.launch {
            routineRepository.updateRoutine(updatedRoutine)
            _routine.value = updatedRoutine
        }
    }

    fun deleteRoutine(routineId: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            routineRepository.deleteRoutine(routineId)
            onSuccess()
        }
    }

    fun addExercise(
        routineId: String,
        name: String,
        muscleGroup: String,
        secondaryMuscles: List<String> = emptyList(),
        mediaUrl: String = "",
        targetSets: Int = 3,
        exerciseType: String = "STRENGTH",
        catalogExerciseId: String = "",
        initialWeight: Double = 0.0,
        equipment: String = "",
        notes: String = ""
    ) {
        val newExercise = Exercise(
            routineId = routineId,
            catalogExerciseId = catalogExerciseId,
            name = name,
            // Se canoniza en la frontera de escritura: a partir de aquí el resto
            // de la app puede confiar en que el valor es uno de MuscleGroups.LABELS.
            muscleGroup = MuscleGroups.canonicalLabel(muscleGroup) ?: muscleGroup,
            secondaryMuscles = secondaryMuscles.mapNotNull { MuscleGroups.canonicalLabel(it) },
            equipment = equipment,
            notes = notes,
            mediaUrl = mediaUrl,
            order = _exercises.value.size,
            targetSets = targetSets,
            initialWeight = initialWeight,
            exerciseType = exerciseType
        )
        viewModelScope.launch {
            exerciseRepository.addExercise(newExercise)
        }
    }

    fun addExerciseFromCatalog(
        routineId: String,
        catalogExercise: CatalogExercise,
        targetSets: Int,
        initialWeight: Double
    ) {
        addExercise(
            routineId = routineId,
            name = catalogExercise.name,
            muscleGroup = catalogExercise.muscleGroup,
            secondaryMuscles = catalogExercise.secondaryMuscles,
            mediaUrl = catalogExercise.mediaUrl,
            targetSets = targetSets,
            exerciseType = catalogExercise.exerciseType,
            catalogExerciseId = catalogExercise.id,
            initialWeight = initialWeight,
            equipment = catalogExercise.equipment,
            notes = catalogExercise.notes
        )
    }

    fun deleteExercise(exerciseId: String) {
        viewModelScope.launch {
            exerciseRepository.deleteExercise(exerciseId)
        }
    }

    fun updateExercise(exercise: Exercise) {
        val canonical = exercise.copy(
            muscleGroup = MuscleGroups.canonicalLabel(exercise.muscleGroup)
                ?: exercise.muscleGroup,
            secondaryMuscles = exercise.secondaryMuscles
                .mapNotNull { MuscleGroups.canonicalLabel(it) }
        )
        viewModelScope.launch {
            exerciseRepository.updateExercise(canonical)
        }
    }
}
