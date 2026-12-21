package com.gcordero.gymtracker.ui.screens.onboarding

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.gcordero.gymtracker.data.repository.ExerciseCatalogRepository
import com.gcordero.gymtracker.data.repository.ExerciseRepository
import com.gcordero.gymtracker.data.repository.ProgramTemplateRepository
import com.gcordero.gymtracker.data.repository.RoutineRepository
import com.gcordero.gymtracker.data.util.DataPopulator
import com.gcordero.gymtracker.data.util.ExerciseCatalogSeeder
import com.gcordero.gymtracker.data.util.ProgramTemplateSeeder
import com.gcordero.gymtracker.domain.model.CatalogExercise
import com.gcordero.gymtracker.domain.model.EquipmentProfile
import com.gcordero.gymtracker.domain.model.Exercise
import com.gcordero.gymtracker.domain.model.ExerciseType
import com.gcordero.gymtracker.domain.model.ProgramMatcher
import com.gcordero.gymtracker.domain.model.ProgramTemplate
import com.gcordero.gymtracker.domain.model.Routine
import com.gcordero.gymtracker.domain.model.TrainingGoal
import com.gcordero.gymtracker.domain.model.TrainingLevel
import com.gcordero.gymtracker.domain.model.WizardAnswers
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

enum class OnboardingPlan { DAYS_5, PPL, FULL_BODY, NONE }

/**
 * Etapa de disposición al cambio (Modelo Transteórico) — pantalla 3 del onboarding extendido
 * (roadmap docs/business/roadmap.md §4). Se persiste solo para futuro copy de reenganche/tono;
 * no gatilla ninguna rama de lógica dura todavía (evita over-engineering sin un caso de uso real).
 */
enum class ChangeStage(val label: String) {
    NEVER_TRAINED("Nunca he entrenado con regularidad"),
    STOPPED("Entrené antes, pero lo dejé"),
    RESTARTING("Vuelvo después de un tiempo parado"),
    CURRENT("Entreno actualmente y quiero mejorar")
}

/** Una opción de la pregunta "Meta" (pantalla 1). `macroGoal` alimenta directamente el mismo
 * string ("muscle"/"cut"/"maintain") que ya usan BodyMetricsViewModel/NutritionViewModel/
 * ProgressInsightViewModel — antes el onboarding guardaba la etiqueta en español ("Hipertrofia")
 * en la misma key de prefs, así que el cálculo de macros nunca reconocía el objetivo real del
 * usuario recién registrado y caía siempre en la rama "mantenimiento".
 *
 * El ícono no vive aquí sino en OnboardingScreen (GOAL_ICONS): es una decisión de presentación
 * y así el ViewModel no depende de Compose. */
data class GoalOption(
    val label: String,
    val subtitle: String,
    val trainingGoal: TrainingGoal,
    val macroGoal: String,
    val trackingOnly: Boolean = false
)

val GOAL_OPTIONS = listOf(
    GoalOption("Ganar músculo",        "Volumen y progresión de cargas",     TrainingGoal.HYPERTROPHY,     "muscle"),
    GoalOption("Bajar grasa",          "Déficit sostenible, sin perder fuerza", TrainingGoal.FAT_LOSS,     "cut"),
    GoalOption("Ganar fuerza",         "Series pesadas y descansos largos",  TrainingGoal.STRENGTH,        "maintain"),
    GoalOption("Salud general",        "Moverte mejor y sentirte bien",      TrainingGoal.GENERAL_HEALTH,  "maintain"),
    GoalOption("Solo llevar registro", "Sin plan ni objetivos de macros",    TrainingGoal.GENERAL_HEALTH,  "maintain", trackingOnly = true)
)

/** Opciones de equipamiento (pantalla 4). Varias comparten `profile` (p. ej. gimnasio completo y
 * gimnasio básico son ambos FULL_GYM), así que la selección se guarda por índice: comparar por
 * `profile` marcaba dos filas como seleccionadas a la vez. */
data class EquipmentOption(val label: String, val profile: EquipmentProfile)

val EQUIPMENT_OPTIONS = listOf(
    EquipmentOption("Gimnasio completo", EquipmentProfile.FULL_GYM),
    EquipmentOption("Gimnasio básico — mancuernas, barra, poleas", EquipmentProfile.FULL_GYM),
    EquipmentOption("Casa con mancuernas", EquipmentProfile.HOME_DUMBBELL),
    EquipmentOption("Solo mi peso corporal", EquipmentProfile.HOME_DUMBBELL)
)

data class ExperienceOption(val label: String, val months: Int)

val EXPERIENCE_OPTIONS = listOf(
    ExperienceOption("Estoy empezando", 0),
    ExperienceOption("Algunos meses", 4),
    ExperienceOption("Más de un año", 15),
    ExperienceOption("Varios años, sé lo que hago", 36)
)

data class OnboardingUiState(
    // ── Pantalla 1: Meta ───────────────────────────────────────────────────
    val goalIndex: Int = 0,

    // ── Pantalla 2: El "por qué" ───────────────────────────────────────────
    val why: String = "",

    // ── Pantalla 3: Disposición al cambio ─────────────────────────────────
    val changeStage: ChangeStage? = null,

    // ── Pantalla 4: Experiencia + equipamiento + días ─────────────────────
    val experienceMonths: Int? = null,
    val equipmentIndex: Int? = null,
    val equipmentProfile: EquipmentProfile? = null,
    val daysPerWeek: Int? = null,

    // ── Pantalla 5: Lesiones/limitaciones ──────────────────────────────────
    val injuries: Set<String> = emptySet(),

    // ── Pantalla 6: Biometría + dieta + exclusión de seguridad ────────────
    val isMale: Boolean = true,
    val age: String = "",
    val heightCm: String = "",
    val dietaryRestrictions: Set<String> = emptySet(),
    val safetyExclusion: Boolean = false,

    // ── Pantalla 7: Selección de plan ──────────────────────────────────────
    val recommendedTemplates: List<ProgramTemplate> = emptyList(),
    val catalogById: Map<String, CatalogExercise> = emptyMap(),
    val templatesReady: Boolean = false,
    val selectedTemplateId: String? = null,
    val selectedPlan: OnboardingPlan = OnboardingPlan.DAYS_5,

    val isLoading: Boolean = false,
    val isDone: Boolean = false,
    val error: String? = null
)

class OnboardingViewModel(application: Application) : AndroidViewModel(application) {

    private val auth = FirebaseAuth.getInstance()
    private val db   = FirebaseFirestore.getInstance()

    private val catalogRepository  = ExerciseCatalogRepository()
    private val templateRepository = ProgramTemplateRepository()
    private val routineRepository  = RoutineRepository()
    private val exerciseRepository = ExerciseRepository()

    private val _uiState = MutableStateFlow(OnboardingUiState())
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    init {
        // Se dispara apenas empieza el onboarding (no depende de ninguna respuesta del usuario)
        // para que el catálogo y los programas curados ya estén listos cuando el usuario llegue
        // a la pantalla 7 — sembrar+leer toma más que el tiempo de llenar las pantallas 1-6.
        loadTemplatesAndCatalog()
    }

    // ── Setters pantalla 1 ───────────────────────────────────────────────────
    fun setGoalIndex(value: Int) {
        _uiState.update { it.copy(goalIndex = value) }
    }

    // ── Setters pantalla 2 ───────────────────────────────────────────────────
    fun setWhy(value: String) { _uiState.update { it.copy(why = value) } }

    // ── Setters pantalla 3 ───────────────────────────────────────────────────
    fun setChangeStage(value: ChangeStage) { _uiState.update { it.copy(changeStage = value) } }

    // ── Setters pantalla 4 ───────────────────────────────────────────────────
    fun setExperienceMonths(value: Int) { _uiState.update { it.copy(experienceMonths = value) } }
    fun setEquipmentChoice(index: Int) {
        val option = EQUIPMENT_OPTIONS.getOrNull(index) ?: return
        _uiState.update { it.copy(equipmentIndex = index, equipmentProfile = option.profile) }
    }
    fun setDaysPerWeek(value: Int) { _uiState.update { it.copy(daysPerWeek = value) } }

    // ── Setters pantalla 5 ───────────────────────────────────────────────────
    fun toggleInjury(tag: String) {
        _uiState.update {
            it.copy(injuries = if (tag in it.injuries) it.injuries - tag else it.injuries + tag)
        }
    }

    // ── Setters pantalla 6 ───────────────────────────────────────────────────
    fun setIsMale(value: Boolean)  { _uiState.update { it.copy(isMale = value) } }
    fun setAge(value: String)      { _uiState.update { it.copy(age = value) } }
    fun setHeightCm(value: String) { _uiState.update { it.copy(heightCm = value) } }
    fun toggleDietaryRestriction(tag: String) {
        _uiState.update {
            it.copy(dietaryRestrictions = if (tag in it.dietaryRestrictions) it.dietaryRestrictions - tag else it.dietaryRestrictions + tag)
        }
    }
    fun setSafetyExclusion(value: Boolean) { _uiState.update { it.copy(safetyExclusion = value) } }

    // ── Setters pantalla 7 ───────────────────────────────────────────────────
    fun setSelectedPlan(plan: OnboardingPlan) {
        _uiState.update { it.copy(selectedPlan = plan, selectedTemplateId = null) }
    }

    fun setSelectedTemplate(templateId: String) {
        _uiState.update { it.copy(selectedTemplateId = templateId) }
    }

    /** Ejercicios del catálogo, dentro de la plantilla dada, contraindicados para las lesiones
     * que el usuario reportó en la pantalla 5 (roadmap §16.4 paso 2b: `contraindicatedFor` se
     * construyó explícitamente para volver ejecutable esta pregunta). Vacío si no hay cruce. */
    fun injuryWarnings(template: ProgramTemplate): List<String> {
        val injuries = _uiState.value.injuries
        if (injuries.isEmpty()) return emptyList()
        val catalogById = _uiState.value.catalogById
        return template.days.flatMap { it.exercises }
            .mapNotNull { catalogById[it.catalogExerciseId] }
            .filter { it.contraindicatedFor.any { tag -> tag in injuries } }
            .map { it.name }
            .distinct()
    }

    private fun loadTemplatesAndCatalog() {
        viewModelScope.launch {
            runCatching {
                ExerciseCatalogSeeder.seedIfEmpty(catalogRepository)
                ExerciseCatalogSeeder.enrichPrescriptionIfNeeded(catalogRepository)
                // Roadmap §16.4 paso 3: los programas curados dependen de que el catálogo ya
                // tenga los ejercicios que referencian por nombre — por eso corre justo después.
                ProgramTemplateSeeder.seedIfEmpty(catalogRepository, templateRepository)
                val catalog = catalogRepository.getAllExercises()
                val templates = templateRepository.getPublishedTemplates()
                catalog to templates
            }.onSuccess { (catalog, templates) ->
                _uiState.update { it.copy(catalogById = catalog.associateBy { c -> c.id }, templatesReady = true) }
                recomputeRecommendations(templates)
            }.onFailure {
                // Sin catálogo/programas la pantalla 7 sigue funcionando con las 4 opciones
                // clásicas (DAYS_5/PPL/FULL_BODY/NONE) — nunca bloquea el onboarding completo.
                _uiState.update { it.copy(templatesReady = true) }
            }
        }
    }

    /** Recalcula las hasta-2 recomendaciones cuando ya están las 4 respuestas del wizard
     * (días, equipamiento, experiencia, meta) — se llama al entrar a la pantalla 7. */
    fun refreshRecommendations() {
        viewModelScope.launch {
            val templates = runCatching { templateRepository.getPublishedTemplates() }.getOrDefault(emptyList())
            recomputeRecommendations(templates)
        }
    }

    private fun recomputeRecommendations(templates: List<ProgramTemplate>) {
        val s = _uiState.value
        val days = s.daysPerWeek
        val equipment = s.equipmentProfile
        val experience = s.experienceMonths
        val goal = GOAL_OPTIONS[s.goalIndex].trainingGoal
        if (days == null || equipment == null || experience == null) {
            _uiState.update { it.copy(recommendedTemplates = emptyList()) }
            return
        }
        val recommended = ProgramMatcher.recommend(templates, WizardAnswers(days, equipment, experience, goal))
        _uiState.update { it.copy(recommendedTemplates = recommended) }
    }

    fun finish() {
        val userId = auth.currentUser?.uid ?: return
        val s = _uiState.value
        val goalOption = GOAL_OPTIONS[s.goalIndex]
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            try {
                val prefs = getApplication<Application>()
                    .getSharedPreferences("body_prefs_$userId", Context.MODE_PRIVATE)
                    .edit()
                prefs.putBoolean("profile_set", true)
                prefs.putBoolean("is_male", s.isMale)
                s.age.toIntOrNull()?.let { prefs.putInt("age", it) }
                s.heightCm.toIntOrNull()?.let { prefs.putInt("height_cm", it) }
                prefs.putString("goal", goalOption.macroGoal)
                prefs.putString("training_goal", goalOption.trainingGoal.name)
                prefs.putBoolean("tracking_only", goalOption.trackingOnly)
                prefs.putString("onboarding_why", s.why)
                s.changeStage?.let { prefs.putString("change_stage", it.name) }
                s.experienceMonths?.let { prefs.putInt("experience_months", it) }
                s.equipmentProfile?.let { prefs.putString("equipment_profile", it.name) }
                s.daysPerWeek?.let { prefs.putInt("days_per_week", it) }
                prefs.putStringSet("injuries", s.injuries)
                prefs.putStringSet("dietary_restrictions", s.dietaryRestrictions)
                prefs.putBoolean("safety_exclusion", s.safetyExclusion)
                prefs.apply()

                // roadmap §6/rediseno-rutinas.md §4: el motor de progresión RIR y el gating de
                // RIR en ActiveSession leen esto desde users/{uid} (no desde prefs locales, para
                // que sea consistente entre dispositivos). merge() porque RegisterScreen ya creó
                // el documento antes con name/email.
                s.experienceMonths?.let { months ->
                    runCatching {
                        db.collection("users").document(userId)
                            .set(mapOf("trainingLevel" to TrainingLevel.fromExperienceMonths(months).name), SetOptions.merge())
                            .await()
                    }
                }

                // "Solo llevar registro" (pantalla 1) preselecciona OnboardingPlan.NONE en la
                // pantalla 7 (ver StepPlan) — este bloque no necesita un caso especial para eso.
                val selectedTemplate = s.selectedTemplateId?.let { id ->
                    s.recommendedTemplates.firstOrNull { it.id == id }
                        ?: runCatching { templateRepository.getPublishedTemplates().firstOrNull { it.id == id } }.getOrNull()
                }
                when {
                    selectedTemplate != null -> applyTemplate(userId, selectedTemplate)
                    else -> when (s.selectedPlan) {
                        OnboardingPlan.DAYS_5    -> DataPopulator.populateInitialData(userId)
                        OnboardingPlan.PPL       -> createPPLRoutines(userId)
                        OnboardingPlan.FULL_BODY -> createFullBodyRoutine(userId)
                        OnboardingPlan.NONE      -> Unit
                    }
                }
                _uiState.update { it.copy(isLoading = false, isDone = true) }
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, error = e.message ?: "Error desconocido") }
            }
        }
    }

    // ── Copia de programa curado (mismo patrón que ProgramTemplateViewModel.useProgram) ────────

    private suspend fun applyTemplate(userId: String, template: ProgramTemplate) {
        val catalogById = _uiState.value.catalogById.ifEmpty {
            catalogRepository.getAllExercises().associateBy { it.id }
        }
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
                exerciseRepository.addExercise(
                    Exercise(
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
                )
            }
        }
    }

    // ── PPL ──────────────────────────────────────────────────────────────────

    private suspend fun createPPLRoutines(userId: String) {
        listOf(pplPush(), pplPull(), pplLegs()).forEach { (routineBase, exercises) ->
            val ref = db.collection("routines").document()
            ref.set(routineBase.copy(id = ref.id, userId = userId)).await()
            exercises.forEachIndexed { i, ex ->
                val exRef = db.collection("exercises").document()
                exRef.set(ex.copy(id = exRef.id, routineId = ref.id, order = i)).await()
            }
        }
    }

    private fun pplPush() = Pair(
        Routine(
            name         = "Push – Pecho, Hombros, Tríceps",
            description  = "Empujes horizontales y verticales.",
            daysOfWeek   = listOf(1),
            muscleGroups = listOf("Pecho", "Hombros", "Tríceps")
        ),
        listOf(
            Exercise(name = "Chest Press en Máquina",  muscleGroup = "Pecho",   equipment = "Máquina de pecho",   targetSets = 4),
            Exercise(name = "Pec Deck / Aperturas",    muscleGroup = "Pecho",   equipment = "Pec Deck",           targetSets = 3),
            Exercise(name = "Press de Hombros",        muscleGroup = "Hombros", equipment = "Máquina de hombros", targetSets = 3),
            Exercise(name = "Elevaciones Laterales",   muscleGroup = "Hombros", equipment = "Máquina lateral",    targetSets = 3),
            Exercise(name = "Extensión de Tríceps",    muscleGroup = "Tríceps", equipment = "Polea alta",         targetSets = 3),
            Exercise(name = "Fondos Asistidos",        muscleGroup = "Tríceps", equipment = "Máquina de fondos",  targetSets = 2)
        )
    )

    private fun pplPull() = Pair(
        Routine(
            name         = "Pull – Espalda, Bíceps",
            description  = "Tracciones y curl.",
            daysOfWeek   = listOf(3),
            muscleGroups = listOf("Espalda", "Bíceps")
        ),
        listOf(
            Exercise(name = "Jalón al Pecho",          muscleGroup = "Espalda", equipment = "Polea alta",       targetSets = 4),
            Exercise(name = "Remo Sentado en Máquina", muscleGroup = "Espalda", equipment = "Polea baja",       targetSets = 3),
            Exercise(name = "Jalón Agarre Estrecho",   muscleGroup = "Espalda", equipment = "Polea alta",       targetSets = 3),
            Exercise(name = "Curl Bíceps en Máquina",  muscleGroup = "Bíceps",  equipment = "Máquina de curl",  targetSets = 3),
            Exercise(name = "Curl Polea Baja",         muscleGroup = "Bíceps",  equipment = "Polea baja",       targetSets = 2),
            Exercise(name = "Curl Martillo",           muscleGroup = "Bíceps",  equipment = "Mancuernas",       targetSets = 2)
        )
    )

    private fun pplLegs() = Pair(
        Routine(
            name         = "Legs – Piernas completas",
            description  = "Cuádriceps, femorales y glúteos.",
            daysOfWeek   = listOf(5),
            muscleGroups = listOf("Cuádriceps", "Isquiotibiales", "Glúteos")
        ),
        listOf(
            Exercise(name = "Prensa de Piernas",       muscleGroup = "Cuádriceps",     equipment = "Prensa de piernas",       targetSets = 4),
            Exercise(name = "Extensión de Cuádriceps", muscleGroup = "Cuádriceps",     equipment = "Máquina de extensión",    targetSets = 3),
            Exercise(name = "Curl Femoral",            muscleGroup = "Isquiotibiales", equipment = "Máquina de curl femoral", targetSets = 3),
            Exercise(name = "Hip Thrust en Máquina",   muscleGroup = "Glúteos",        equipment = "Máquina hip thrust",      targetSets = 3),
            Exercise(name = "Abductores en Máquina",   muscleGroup = "Abductores",     equipment = "Máquina abductores",      targetSets = 3),
            Exercise(name = "Gemelos en Máquina",      muscleGroup = "Gemelos",        equipment = "Máquina de gemelos",      targetSets = 3)
        )
    )

    // ── Full Body ─────────────────────────────────────────────────────────────

    private suspend fun createFullBodyRoutine(userId: String) {
        val ref = db.collection("routines").document()
        ref.set(
            Routine(
                id           = ref.id,
                userId       = userId,
                name         = "Full Body",
                description  = "Cuerpo completo, 3 días a la semana.",
                daysOfWeek   = listOf(1, 3, 5),
                muscleGroups = listOf("Cuádriceps", "Glúteos", "Pecho", "Espalda", "Hombros", "Bíceps", "Tríceps", "Core")
            )
        ).await()

        listOf(
            Exercise(name = "Prensa de Piernas",       muscleGroup = "Cuádriceps", equipment = "Prensa de piernas",    targetSets = 3),
            Exercise(name = "Hip Thrust en Máquina",   muscleGroup = "Glúteos",    equipment = "Máquina hip thrust",   targetSets = 3),
            Exercise(name = "Chest Press en Máquina",  muscleGroup = "Pecho",      equipment = "Máquina de pecho",     targetSets = 3),
            Exercise(name = "Jalón al Pecho",          muscleGroup = "Espalda",    equipment = "Polea alta",           targetSets = 3),
            Exercise(name = "Press de Hombros",        muscleGroup = "Hombros",    equipment = "Máquina de hombros",   targetSets = 3),
            Exercise(name = "Curl Bíceps en Máquina",  muscleGroup = "Bíceps",     equipment = "Máquina de curl",      targetSets = 2),
            Exercise(name = "Extensión de Tríceps",    muscleGroup = "Tríceps",    equipment = "Polea alta",           targetSets = 2),
            Exercise(name = "Plancha Frontal",         muscleGroup = "Core",       equipment = "Suelo",                targetSets = 3,
                     exerciseType = ExerciseType.TIMED.name)
        ).forEachIndexed { i, ex ->
            val exRef = db.collection("exercises").document()
            exRef.set(ex.copy(id = exRef.id, routineId = ref.id, order = i)).await()
        }
    }
}
