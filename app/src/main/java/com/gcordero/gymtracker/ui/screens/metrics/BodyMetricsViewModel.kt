package com.gcordero.gymtracker.ui.screens.metrics

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.gcordero.gymtracker.data.health.HealthConnectAvailability
import com.gcordero.gymtracker.data.health.HealthConnectRepository
import com.gcordero.gymtracker.data.health.TodayHealthData
import com.gcordero.gymtracker.data.repository.AiQuotaExceededException
import com.gcordero.gymtracker.data.repository.AiUsageRepository
import com.gcordero.gymtracker.data.repository.BodyMetricsRepository
import com.gcordero.gymtracker.data.repository.ExerciseCatalogRepository
import com.gcordero.gymtracker.data.repository.NutritionRepository
import com.gcordero.gymtracker.data.repository.ProgramTemplateRepository
import com.gcordero.gymtracker.data.repository.WorkoutRepository
import com.gcordero.gymtracker.data.util.DataPopulator
import com.gcordero.gymtracker.data.util.ExerciseCatalogSeeder
import com.gcordero.gymtracker.data.util.ProgramTemplateSeeder
import com.gcordero.gymtracker.domain.model.BodyMetric
import com.gcordero.gymtracker.domain.util.isCurrentUserPro
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.log10
import kotlin.math.roundToInt

data class MacroRecommendation(
    val proteinG: Int,
    val carbsG: Int,
    val fatG: Int,
    val calories: Int,
    /** true si el objetivo calculado tuvo que subirse al piso de seguridad mínimo (1200♀/1500♂ o 0.8×BMR). */
    val isSafetyFloorApplied: Boolean = false,
    /** true si los carbohidratos tuvieron que subirse al piso funcional (~100g) porque proteína+grasa dejaban muy poco margen. */
    val isCarbsFloorApplied: Boolean = false
)

/** Nivel de actividad para el factor TDEE. Se infiere de la frecuencia real de entrenamiento
 * (sesiones/semana en las últimas 4 semanas) en vez de asumir un valor fijo para todos. */
enum class ActivityLevel(val multiplier: Double, val label: String) {
    SEDENTARY  (1.2,   "Sedentario"),
    LIGHT      (1.375, "Ligero (1-2 sesiones/semana)"),
    MODERATE   (1.55,  "Moderado (3-4 sesiones/semana)"),
    ACTIVE     (1.725, "Activo (5-6 sesiones/semana)"),
    VERY_ACTIVE(1.9,   "Muy activo (7+ sesiones/semana)");

    companion object {
        fun fromSessionsPerWeek(perWeek: Double): ActivityLevel = when {
            perWeek < 1.0 -> SEDENTARY
            perWeek < 2.5 -> LIGHT
            perWeek < 4.5 -> MODERATE
            perWeek < 6.5 -> ACTIVE
            else          -> VERY_ACTIVE
        }

        /**
         * Nivel según las sesiones de las últimas 4 semanas. Lo usan Perfil y Nutrición: antes
         * sólo Perfil lo recalculaba, así que Nutrición mostraba la meta calórica de un nivel
         * viejo (p.ej. 2892 kcal en vez de 2304) hasta que el usuario pasaba por Perfil.
         */
        fun fromRecentSessions(startSeconds: List<Long>, nowMillis: Long = System.currentTimeMillis()): ActivityLevel {
            val cutoff = nowMillis / 1000 - 28L * 24 * 3600
            return fromSessionsPerWeek(startSeconds.count { it >= cutoff } / 4.0)
        }
    }
}

// ── AI: análisis de consistencia de macros ────────────────────────────────────

data class MacroConsistencyResult(
    /** "verde" | "amarillo" | "naranja" | "rojo" — semáforo de severidad, nunca lenguaje diagnóstico. */
    val severity: String,
    val message: String,
    val suggestProfessional: Boolean,
    /** true cuando hay muy pocos días de datos como para tener confianza en el análisis. */
    val lowConfidence: Boolean
)

sealed class MacroAnalysisState {
    data object Idle : MacroAnalysisState()
    data object Loading : MacroAnalysisState()
    data class Success(val result: MacroConsistencyResult) : MacroAnalysisState()
    /** [quotaInfo] no nulo: se agotó la cuota mensual de IA (roadmap §3) — la UI muestra el medidor lleno, no el mensaje en rojo. */
    data class Error(val message: String, val quotaInfo: com.gcordero.gymtracker.data.repository.AiQuotaInfo? = null) : MacroAnalysisState()
}

data class ScannedMacros(
    val description: String,
    val calories: Int,
    val proteinG: Double,
    val carbsG: Double,
    val fatG: Double,
    val fiberG: Double,
    /** Confianza declarada por el modelo: "alta" | "media" | "baja". Fuente para el aviso de incertidumbre en la UI. */
    val confidence: String = "media",
    /** Origen del dato: IA por foto/texto, OCR de etiqueta, o base de datos por código de barras. */
    val source: MacroSource = MacroSource.AI_ESTIMATE
)

enum class MacroSource { AI_ESTIMATE, LABEL_OCR, BARCODE_DB }

sealed class ScanState {
    data object Idle : ScanState()
    data object Loading : ScanState()
    data class Success(val result: ScannedMacros) : ScanState()
    /** [quotaInfo] no nulo: se agotó la cuota mensual de IA (roadmap §3) — la UI muestra el medidor lleno, no el mensaje en rojo. */
    data class Error(val message: String, val quotaInfo: com.gcordero.gymtracker.data.repository.AiQuotaInfo? = null) : ScanState()
}

// ── Body Analysis ─────────────────────────────────────────────────────────────

data class BodyAnalysis(
    /** % grasa US Navy (requiere cuello + cintura [+ cadera mujeres] + altura) */
    val navyFatPct: Double? = null,
    /** Relación Cintura-Cadera */
    val rcc: Double? = null,
    /** Relación Cintura-Estatura */
    val rce: Double? = null,
    /** Fat-Free Mass Index */
    val ffmi: Double? = null,
    /** Masa muscular libre de grasa (kg) */
    val leanMassKg: Double? = null,
    /** Ratio estético: pecho / cintura */
    val chestToWaist: Double? = null,
    /** Ratio estético: bíceps / cuello */
    val bicepToNeck: Double? = null,
    /** Ratio estético: muslo / pantorrilla */
    val thighToCalf: Double? = null,
    /** Clasificación de silueta */
    val bodyShape: BodyShape? = null
)

enum class BodyShape(val labelEs: String, val emoji: String) {
    V_SHAPE    ("V-Shape",       "🔺"),
    HOURGLASS  ("Reloj de arena","⏳"),
    PEAR       ("Pera",          "🍐"),
    APPLE      ("Manzana",       "🍎"),
    RECTANGLE  ("Rectángulo",    "📏")
}

// ── Composition progress (Resumen tab · "Progreso de composición") ───────────

/** Un punto de la serie muscle-kg / fat-kg dentro de la ventana de 30 días. */
data class CompositionPoint(
    val timestamp: Timestamp,
    val muscleKg: Double,
    val fatKg: Double
)

enum class CompositionVerdict { RECOMPOSITION }

/**
 * Progreso de composición corporal (músculo vs. grasa, no solo peso) en los
 * últimos 30 días. `points` está ordenado de más antiguo a más reciente.
 * `null` si hay menos de 2 mediciones con % grasa Y % músculo en la ventana.
 */
data class CompositionProgress(
    val points: List<CompositionPoint>,
    val muscleDeltaKg: Double,
    val fatDeltaKg: Double,
    val verdict: CompositionVerdict?
)

// ── Health Connect UI state ───────────────────────────────────────────────────

sealed class HealthUiState {
    /** HC not supported on this device (API < 28) — hide section */
    data object NotSupported : HealthUiState()
    /** HC app not installed */
    data object NotInstalled : HealthUiState()
    /** HC installed but permission not granted yet */
    data object NeedsPermission : HealthUiState()
    /** Loading data */
    data object Loading : HealthUiState()
    /** Data loaded — may have nulls if no source app is writing to HC */
    data class Ready(val data: TodayHealthData) : HealthUiState()
}

// ── ViewModel ─────────────────────────────────────────────────────────────────

class BodyMetricsViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = BodyMetricsRepository()
    private val workoutRepo = WorkoutRepository()
    private val nutritionRepo = NutritionRepository()
    private val auth = FirebaseAuth.getInstance()
    private val userId = auth.currentUser?.uid ?: "default"

    private val prefs = application.getSharedPreferences("body_prefs_$userId", Context.MODE_PRIVATE)
    private val dateKeyFormatter = SimpleDateFormat("yyyyMMdd", Locale.getDefault())
    private val dateOnlyFormatter = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())

    // ── Health Connect ────────────────────────────────────────────────────────
    val healthRepo = HealthConnectRepository(application)

    private val _healthState = MutableStateFlow<HealthUiState>(HealthUiState.Loading)
    val healthState: StateFlow<HealthUiState> = _healthState.asStateFlow()

    fun loadHealthData() {
        viewModelScope.launch {
            when (healthRepo.checkAvailability()) {
                HealthConnectAvailability.NOT_SUPPORTED -> {
                    _healthState.value = HealthUiState.NotSupported
                    return@launch
                }
                HealthConnectAvailability.NOT_INSTALLED -> {
                    _healthState.value = HealthUiState.NotInstalled
                    return@launch
                }
                HealthConnectAvailability.AVAILABLE -> { /* continue */ }
            }
            if (!healthRepo.hasAllPermissions()) {
                _healthState.value = HealthUiState.NeedsPermission
                return@launch
            }
            _healthState.value = HealthUiState.Loading
            val data = runCatching { healthRepo.getTodayData() }.getOrDefault(TodayHealthData())
            _healthState.value = HealthUiState.Ready(data)
        }
    }

    /** Called after the permission launcher returns to re-check and load. */
    fun onPermissionResult() = loadHealthData()

    private val _metrics = MutableStateFlow<List<BodyMetric>>(emptyList())
    val metrics: StateFlow<List<BodyMetric>> = _metrics.asStateFlow()

    private val _compositionProgress = MutableStateFlow<CompositionProgress?>(null)
    val compositionProgress: StateFlow<CompositionProgress?> = _compositionProgress.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    // ── Profile ──────────────────────────────────────────────────────────────
    private val _heightCm = MutableStateFlow(prefs.getInt("height_cm", 0))
    val heightCm: StateFlow<Int> = _heightCm.asStateFlow()

    private val _age = MutableStateFlow(prefs.getInt("age", 0))
    val age: StateFlow<Int> = _age.asStateFlow()

    private val _isMale = MutableStateFlow(prefs.getBoolean("is_male", true))
    val isMale: StateFlow<Boolean> = _isMale.asStateFlow()

    private val _isProfileSet = MutableStateFlow(prefs.getBoolean("profile_set", false))
    val isProfileSet: StateFlow<Boolean> = _isProfileSet.asStateFlow()

    // ── Goal ─────────────────────────────────────────────────────────────────
    private val _goal = MutableStateFlow(prefs.getString("goal", "muscle") ?: "muscle")
    val goal: StateFlow<String> = _goal.asStateFlow()

    // ── Activity level (inferido de la frecuencia real de entrenamiento) ──────
    private val _activityLevel = MutableStateFlow(
        ActivityLevel.entries.firstOrNull { it.name == prefs.getString("activity_level", null) }
            ?: ActivityLevel.MODERATE
    )
    val activityLevel: StateFlow<ActivityLevel> = _activityLevel.asStateFlow()

    // ── Macros editadas manualmente (ej. plan de un nutricionista) ────────────
    private val _manualMacros = MutableStateFlow(loadManualMacrosFromPrefs())
    val manualMacros: StateFlow<MacroRecommendation?> = _manualMacros.asStateFlow()

    // ── Análisis de consistencia por IA ────────────────────────────────────────
    private val _macroAnalysisState = MutableStateFlow<MacroAnalysisState>(MacroAnalysisState.Idle)
    val macroAnalysisState: StateFlow<MacroAnalysisState> = _macroAnalysisState.asStateFlow()

    // ── Estado Pro (maqueta de pago, roadmap "Fase C") ─────────────────────────
    // Cierra el loop de la maqueta: tras canjear un código en el paywall, el usuario vuelve
    // acá y ve reflejado que de verdad quedó Pro, sin tener que confiar solo en lo que vio
    // en la otra pantalla.
    private val _isPro = MutableStateFlow(false)
    val isPro: StateFlow<Boolean> = _isPro.asStateFlow()

    private val _proExpiresAtLabel = MutableStateFlow<String?>(null)
    val proExpiresAtLabel: StateFlow<String?> = _proExpiresAtLabel.asStateFlow()

    // Roadmap §3: null mientras no se sabe/usuario Pro (sin límite) — la tarjeta de cuenta
    // solo muestra el contador cuando hay un número real que mostrar.
    private val _aiQuotaRemaining = MutableStateFlow<Int?>(null)
    val aiQuotaRemaining: StateFlow<Int?> = _aiQuotaRemaining.asStateFlow()

    init {
        loadMetrics()
        loadHealthData()
        loadActivityLevel()
        loadProStatus()
    }

    /**
     * Refresca el estado de cuenta completo: Pro real o no (combinando RevenueCat + el canje de
     * código promo de la maqueta — antes esta función solo miraba el canje, dejando afuera una
     * suscripción real) y la cuota de IA restante. Se llama en init y en cada ON_RESUME de la
     * pantalla (ver BodyMetricsScreen) para que volver de usar IA en otra pantalla, o de canjear
     * un código en el paywall, siempre muestre el número/estado real, no uno resuelto una vez.
     */
    fun loadProStatus() {
        viewModelScope.launch {
            val app = getApplication<com.gcordero.gymtracker.GymTrackerApp>()
            val billingStatus = app.billingRepository.subscriptionStatus.value
            val redemption = if (billingStatus.isPro) null else app.promoCodeRepository.getActiveRedemption(userId)
            _isPro.value = billingStatus.isPro || redemption != null
            _proExpiresAtLabel.value = when {
                billingStatus is com.gcordero.gymtracker.domain.model.SubscriptionStatus.Pro ->
                    billingStatus.expirationDateMillis?.let { dateOnlyFormatter.format(java.util.Date(it)) }
                redemption != null -> dateOnlyFormatter.format(redemption.expiresAt.toDate())
                else -> null
            }
            _aiQuotaRemaining.value = if (_isPro.value) null else aiUsageRepo.remainingQuota(userId)
        }
    }

    private fun loadManualMacrosFromPrefs(): MacroRecommendation? {
        if (!prefs.getBoolean("macros_is_manual", false)) return null
        return MacroRecommendation(
            proteinG = prefs.getInt("macros_override_protein", 0),
            carbsG   = prefs.getInt("macros_override_carbs", 0),
            fatG     = prefs.getInt("macros_override_fat", 0),
            calories = prefs.getInt("macros_override_calories", 0)
        )
    }

    /** Guarda macros editadas a mano por el usuario (ej. indicación de su nutricionista). */
    fun setManualMacros(macros: MacroRecommendation) {
        _manualMacros.value = macros
        prefs.edit()
            .putBoolean("macros_is_manual", true)
            .putInt("macros_override_protein", macros.proteinG)
            .putInt("macros_override_carbs", macros.carbsG)
            .putInt("macros_override_fat", macros.fatG)
            .putInt("macros_override_calories", macros.calories)
            .apply()
    }

    /** Vuelve a usar el cálculo automático de la app, descartando la edición manual. */
    fun clearManualMacros() {
        _manualMacros.value = null
        prefs.edit().putBoolean("macros_is_manual", false).apply()
    }

    /**
     * Infiere el nivel de actividad de la frecuencia real de entrenamiento (sesiones de las
     * últimas 4 semanas), en vez de asumir "moderado" fijo para todos los usuarios. Persistido
     * en prefs para que NutritionViewModel (que no comparte instancia de este ViewModel) pueda
     * leer el mismo valor al calcular sus objetivos diarios.
     */
    private fun loadActivityLevel() {
        viewModelScope.launch {
            runCatching { workoutRepo.getSessions(userId).first() }
                .onSuccess { sessions ->
                    val level = ActivityLevel.fromRecentSessions(sessions.map { it.startTime.seconds })
                    _activityLevel.value = level
                    prefs.edit().putString("activity_level", level.name).apply()
                }
        }
    }

    private fun loadMetrics() {
        val uid = auth.currentUser?.uid ?: "test_user"
        viewModelScope.launch {
            _isLoading.value = true
            repository.getBodyMetrics(uid).collect {
                _metrics.value = it
                _compositionProgress.value = computeCompositionProgress(it)
                _isLoading.value = false
                persistLatestLeanMass(it.firstOrNull())
            }
        }
    }

    /**
     * Cachea la masa magra estimada (Katch-McArdle) en prefs para que NutritionViewModel
     * (que no comparte instancia de este ViewModel) pueda usarla al calcular sus objetivos
     * diarios sin tener que repetir la fórmula de %grasa US Navy aquí.
     */
    private fun persistLatestLeanMass(latest: BodyMetric?) {
        val leanMass = latest?.let { calculateBodyAnalysis(it, _heightCm.value, _isMale.value).leanMassKg }
        if (leanMass != null) {
            prefs.edit().putFloat("latest_lean_mass_kg", leanMass.toFloat()).apply()
        } else {
            prefs.edit().remove("latest_lean_mass_kg").apply()
        }
    }

    /**
     * Filtra a los últimos 30 días con % grasa Y % músculo disponibles, calcula
     * muscleKg/fatKg por punto y el delta neto de la ventana. Veredicto
     * RECOMPOSITION solo cuando músculo sube Y grasa baja simultáneamente
     * (el resto de combinaciones no muestra veredicto, per diseño).
     */
    private fun computeCompositionProgress(metrics: List<BodyMetric>): CompositionProgress? {
        val cutoffSeconds = (System.currentTimeMillis() / 1000) - 30L * 24 * 3600
        val points = metrics
            .filter {
                it.timestamp.seconds >= cutoffSeconds &&
                    it.fatPercentage != null && it.musclePercentage != null
            }
            .sortedBy { it.timestamp.seconds }
            .map {
                CompositionPoint(
                    timestamp = it.timestamp,
                    muscleKg  = it.weightKg * (it.musclePercentage!! / 100.0),
                    fatKg     = it.weightKg * (it.fatPercentage!! / 100.0)
                )
            }

        if (points.size < 2) return null

        val muscleDelta = points.last().muscleKg - points.first().muscleKg
        val fatDelta    = points.last().fatKg - points.first().fatKg
        val verdict     = if (muscleDelta > 0 && fatDelta < 0) CompositionVerdict.RECOMPOSITION else null

        return CompositionProgress(
            points        = points,
            muscleDeltaKg = muscleDelta,
            fatDeltaKg    = fatDelta,
            verdict       = verdict
        )
    }

    fun updateProfile(heightCm: Int, age: Int, isMale: Boolean) {
        _heightCm.value = heightCm
        _age.value = age
        _isMale.value = isMale
        _isProfileSet.value = true
        prefs.edit()
            .putInt("height_cm", heightCm)
            .putInt("age", age)
            .putBoolean("is_male", isMale)
            .putBoolean("profile_set", true)
            .apply()
    }

    fun setGoal(goal: String) {
        // Se guarda cuándo cambió realmente el objetivo (no en cada tap, incluso si el usuario
        // vuelve a tocar el mismo que ya tenía seleccionado) para que el análisis de progreso con
        // IA no compare días de un objetivo anterior contra las macros del objetivo nuevo — ver
        // ProgressInsightViewModel.analyze().
        if (goal != _goal.value) {
            prefs.edit().putLong("goal_changed_at", System.currentTimeMillis()).apply()
        }
        _goal.value = goal
        prefs.edit().putString("goal", goal).apply()
    }

    fun addMetric(
        weight: Double, fat: Double?, muscle: Double?,
        neck: Double? = null, chest: Double? = null, waist: Double? = null,
        hip: Double? = null, bicep: Double? = null, forearm: Double? = null,
        thigh: Double? = null, calf: Double? = null
    ) {
        val uid     = auth.currentUser?.uid ?: "test_user"
        val heightM = if (_heightCm.value > 0) _heightCm.value / 100.0 else 1.75
        val imc     = weight / (heightM * heightM)
        prefs.edit().putFloat("latest_weight_kg", weight.toFloat()).apply()
        viewModelScope.launch {
            repository.addBodyMetric(
                BodyMetric(
                    userId           = uid,
                    weightKg         = weight,
                    fatPercentage    = fat,
                    musclePercentage = muscle,
                    imc              = imc,
                    neckCm           = neck,
                    chestCm          = chest,
                    waistCm          = waist,
                    hipCm            = hip,
                    bicepCm          = bicep,
                    forearmCm        = forearm,
                    thighCm          = thigh,
                    calfCm           = calf
                )
            )
        }
    }

    fun updateMetric(
        metric: BodyMetric, weight: Double, fat: Double?, muscle: Double?,
        neck: Double? = null, chest: Double? = null, waist: Double? = null,
        hip: Double? = null, bicep: Double? = null, forearm: Double? = null,
        thigh: Double? = null, calf: Double? = null
    ) {
        val heightM = if (_heightCm.value > 0) _heightCm.value / 100.0 else 1.75
        val imc     = weight / (heightM * heightM)
        val updated = metric.copy(
            weightKg         = weight,
            fatPercentage    = fat,
            musclePercentage = muscle,
            imc              = imc,
            neckCm           = neck,
            chestCm          = chest,
            waistCm          = waist,
            hipCm            = hip,
            bicepCm          = bicep,
            forearmCm        = forearm,
            thighCm          = thigh,
            calfCm           = calf
        )
        if (_metrics.value.firstOrNull()?.id == metric.id) {
            prefs.edit().putFloat("latest_weight_kg", weight.toFloat()).apply()
        }
        viewModelScope.launch { repository.updateBodyMetric(updated) }
    }

    fun deleteMetric(metricId: String) {
        viewModelScope.launch { repository.deleteBodyMetric(metricId) }
    }

    // ── Análisis de consistencia de macros por IA ─────────────────────────────

    private val consistencyModel by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI())
            .generativeModel(CONSISTENCY_MODEL, generationConfig = deterministicJson)
    }

    private val aiUsageRepo = AiUsageRepository()

    fun dismissMacroAnalysis() {
        _macroAnalysisState.value = MacroAnalysisState.Idle
    }

    /**
     * Cruza el objetivo de macros vigente (calculado o editado a mano) contra el historial real
     * de entrenamiento, tendencia de peso y adherencia al registro nutricional, y le pide a Gemini
     * que evalúe consistencia siguiendo un semáforo de severidad (nunca lenguaje diagnóstico).
     */
    fun analyzeMacroConsistency(
        effectiveMacros: MacroRecommendation,
        calculatedMacros: MacroRecommendation,
        isManualOverride: Boolean,
        goal: String
    ) {
        _macroAnalysisState.value = MacroAnalysisState.Loading
        viewModelScope.launch {
            runCatching {
                val uid = auth.currentUser?.uid ?: "test_user"
                val nowSec = System.currentTimeMillis() / 1000
                val cutoff28 = nowSec - 28L * 24 * 3600

                val sessions = runCatching { workoutRepo.getSessions(uid).first() }.getOrDefault(emptyList())
                val sessions28 = sessions.filter { it.startTime.seconds >= cutoff28 }
                val sessionsPerWeek = sessions28.size / 4.0
                val daysSinceLastSession = sessions.maxOfOrNull { it.startTime.seconds }
                    ?.let { (nowSec - it) / 86400.0 }

                val metrics = _metrics.value
                val recentMetrics = metrics
                    .filter { it.timestamp.seconds >= cutoff28 }
                    .sortedBy { it.timestamp.seconds }
                val weightTrendText = if (recentMetrics.size >= 2) {
                    val deltaKg = recentMetrics.last().weightKg - recentMetrics.first().weightKg
                    val weeks = ((recentMetrics.last().timestamp.seconds - recentMetrics.first().timestamp.seconds) / (7.0 * 24 * 3600))
                        .coerceAtLeast(0.5)
                    "cambio de %.1f kg en %.1f semanas (%.2f kg/semana)".format(deltaKg, weeks, deltaKg / weeks)
                } else "datos insuficientes (menos de 2 mediciones en las últimas 4 semanas)"

                val today = Calendar.getInstance()
                val keys14 = (0 until 14).map { daysAgo ->
                    val c = today.clone() as Calendar
                    c.add(Calendar.DAY_OF_YEAR, -daysAgo)
                    dateKeyFormatter.format(c.time)
                }
                val logs14 = runCatching {
                    nutritionRepo.getLogsForPeriod(uid, keys14.last(), keys14.first())
                }.getOrDefault(emptyList())
                val daysLogged = logs14.map { it.dateKey }.distinct().size
                val adherencePct = (daysLogged / 14.0 * 100).roundToInt()

                val latestMetric = metrics.firstOrNull()
                val leanMassKg = latestMetric?.let {
                    calculateBodyAnalysis(it, _heightCm.value, _isMale.value).leanMassKg
                }
                val maintenanceMacros = calculateMacros(
                    latestMetric?.weightKg ?: 75.0,
                    _heightCm.value, _age.value, _isMale.value, "maintain",
                    leanMassKg, _activityLevel.value.multiplier
                )
                val deficitPct = ((maintenanceMacros.calories - effectiveMacros.calories).toDouble() /
                    maintenanceMacros.calories * 100).roundToInt()

                val goalLabel = when (goal) {
                    "muscle" -> "ganar músculo"
                    "cut"    -> "perder grasa"
                    else     -> "mantenimiento"
                }

                val datos = buildString {
                    appendLine("- Edad: ${_age.value.takeIf { it > 0 } ?: "no indicada"}, sexo: ${if (_isMale.value) "masculino" else "femenino"}")
                    appendLine("- Objetivo declarado: $goalLabel")
                    appendLine("- Macros actuales en uso: ${effectiveMacros.calories} kcal, ${effectiveMacros.proteinG}g proteína, ${effectiveMacros.carbsG}g carbohidratos, ${effectiveMacros.fatG}g grasa")
                    appendLine("- ¿Son macros editados manualmente por el usuario?: ${if (isManualOverride) "sí" else "no, son el cálculo automático de la app"}")
                    if (isManualOverride) {
                        appendLine("- Macros que la app habría calculado automáticamente para comparar: ${calculatedMacros.calories} kcal, ${calculatedMacros.proteinG}g proteína, ${calculatedMacros.carbsG}g carbohidratos, ${calculatedMacros.fatG}g grasa")
                    }
                    appendLine("- Déficit/superávit estimado vs. mantenimiento: ${if (deficitPct > 0) "-$deficitPct% (déficit)" else "+${-deficitPct}% (superávit)"}")
                    appendLine("- Frecuencia real de entrenamiento (últimas 4 semanas): %.1f sesiones/semana".format(sessionsPerWeek))
                    if (daysSinceLastSession != null && daysSinceLastSession > 14) {
                        appendLine("- Alerta: sin sesiones registradas en los últimos %.0f días".format(daysSinceLastSession))
                    }
                    appendLine("- Tendencia de peso corporal real: $weightTrendText")
                    appendLine("- Adherencia al registro nutricional (últimos 14 días): $adherencePct% de los días con al menos una comida registrada")
                    appendLine("- ¿El cálculo automático tuvo que aplicar el piso de seguridad calórica mínima?: ${if (calculatedMacros.isSafetyFloorApplied) "sí" else "no"}")
                    appendLine("- ¿Los carbohidratos tuvieron que forzarse a un piso mínimo por falta de margen calórico?: ${if (calculatedMacros.isCarbsFloorApplied) "sí" else "no"}")
                }

                if (!getApplication<com.gcordero.gymtracker.GymTrackerApp>().isCurrentUserPro(uid)) {
                    aiUsageRepo.consumeQuota(uid).getOrThrow()
                }
                val response = consistencyModel.generateContent(content { text(buildConsistencyPrompt(datos)) })
                parseConsistencyResponse(response.text?.trim() ?: throw Exception("Respuesta vacía"))
            }.onSuccess { _macroAnalysisState.value = MacroAnalysisState.Success(it) }
             .onFailure {
                 Log.e("BodyMetricsViewModel", "checkMacroConsistency failed (model=$CONSISTENCY_MODEL)", it)
                 val quotaInfo = (it as? AiQuotaExceededException)?.quotaInfo
                 _macroAnalysisState.value = MacroAnalysisState.Error(
                     message = friendlyAnalysisError(it),
                     quotaInfo = quotaInfo
                 )
             }
            loadProStatus() // refresca el contador de cuota tras el intento (éxito o no)
        }
    }

    private fun buildConsistencyPrompt(datos: String): String = """
        Eres un asistente que analiza patrones en los propios datos de entrenamiento y nutrición de
        un usuario de una app de fitness, para detectar si su objetivo de macros/calorías actual es
        coherente con el resto de su comportamiento registrado. NO eres nutricionista ni médico, y
        NUNCA debes actuar como si dieras un diagnóstico.

        REGLAS DURAS (nunca las rompas):
        1. Prohibido usar lenguaje diagnóstico ("podrías tener un trastorno alimentario", "esto es
           RED-S", "esto parece anorexia"). Habla siempre del PATRÓN de datos, nunca de la persona.
        2. Si detectas señales de riesgo (nivel "naranja" o "rojo"), NUNCA sugieras bajar más las
           calorías, restringir más, ni "trucos" para acelerar resultados. Solo puedes: nombrar el
           patrón en términos neutros, explicar en 1-2 frases por qué importa según ciencia
           deportiva básica, y sugerir conversar con un nutricionista deportivo o médico.
        3. Si la adherencia al registro nutricional es menor a 40-50%, dilo explícitamente primero
           y baja la confianza de cualquier otra conclusión — no hay suficiente dato para ser
           categórico.
        4. Ninguna señal aislada activa el nivel más alto. Solo la persistencia de una señal o la
           co-ocurrencia de 2-3 señales simultáneas justifica "naranja" o "rojo".
        5. Si los macros son editados manualmente, trata la diferencia con el cálculo automático
           como una PREGUNTA respetuosa ("¿esto viene de un profesional que te acompaña?"), nunca
           como una acusación de mala fe.
        6. Tono cálido y colaborativo ("noté algo que vale la pena mirar juntos"), nunca de
           acusación ("detecté una inconsistencia en tu comportamiento").
        7. Cuando el nivel sea distinto de "verde", termina siempre el mensaje con una frase breve
           tipo: "Esto es un análisis de patrones en tus propios datos, no un diagnóstico médico ni
           nutricional. Si te preocupa, coméntalo con un/a nutricionista deportivo/a o médico/a."

        CHEQUEOS A CONSIDERAR (con los datos que se te dan más abajo):
        - Déficit calórico agresivo (>20-25% bajo mantenimiento) combinado con alta frecuencia de
          entrenamiento de fuerza (≥4-5 sesiones/semana): riesgo de recuperación pobre o pérdida de
          masa magra — mensaje de optimización, tono normal de coaching, nivel amarillo.
        - Objetivo "ganar músculo" con frecuencia de entrenamiento real baja (<2 sesiones/semana) o
          inactividad reciente prolongada: un superávit sin suficiente estímulo tiende a sumar
          grasa, no músculo — mensaje práctico, nivel amarillo/informativo.
        - Peso real que no se mueve en la dirección/magnitud esperada por el déficit o superávit
          calculado durante varias semanas: puede ser que el gasto real sea distinto al estimado, o
          que falte registro — preséntalo como dos hipótesis neutrales, nunca acuses de no ser
          honesto. Nivel amarillo.
        - Carbohidratos bajos (aprox. <2-3 g/kg de peso corporal) combinado con alta frecuencia de
          entrenamiento: puede limitar recuperación/rendimiento — marco de rendimiento, no de
          restricción. Nivel amarillo.
        - Macros manuales muy por debajo (>20-25%) de lo que la app calculó, sin confirmar que
          vienen de un profesional: nivel naranja, tono de pregunta respetuosa, nunca acusatorio.
        - Piso de seguridad calórica o piso de carbohidratos activado en el cálculo automático:
          menciónalo con naturalidad como parte del contexto, no como alarma en sí mismo.
        - Combinación persistente de 2-3 de las señales anteriores: el único caso que amerita nivel
          "rojo", con lenguaje algo más directo pero igual de respetuoso, siempre sugiriendo hablar
          pronto con un profesional.
        - Si no encuentras ninguna señal relevante, nivel "verde": un mensaje breve y positivo
          confirmando que el objetivo actual es coherente con el resto de los datos, sin forzar
          hallazgos que no existen.

        Datos del usuario:
        $datos

        Devuelve SOLO este JSON (nada de texto fuera del JSON):
        {"nivel":"verde|amarillo|naranja|rojo","confianza_baja":true|false,"sugerir_profesional":true|false,"mensaje":"<2-4 frases en español, tono cálido, dirigido directamente al usuario de tú>"}
    """.trimIndent()

    private fun parseConsistencyResponse(raw: String): MacroConsistencyResult {
        val json = raw.removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
        val obj = JSONObject(json)
        return MacroConsistencyResult(
            severity = obj.optString("nivel", "verde"),
            message = obj.optString("mensaje", "No se encontraron inconsistencias relevantes."),
            suggestProfessional = obj.optBoolean("sugerir_profesional", false),
            lowConfidence = obj.optBoolean("confianza_baja", false)
        )
    }

    private fun friendlyAnalysisError(t: Throwable): String {
        val msg = t.message ?: "Error desconocido"
        return when {
            "network" in msg.lowercase() || "unable to resolve host" in msg.lowercase() ->
                "Sin conexión. Revisa tu internet e inténtalo de nuevo."
            else -> "No se pudo completar el análisis. Inténtalo de nuevo más tarde."
        }
    }

    // ── Herramientas de desarrollo (solo visibles para la cuenta de Gerson) ────────
    // Antes esto solo se disparaba desde `OnboardingViewModel.loadTemplatesAndCatalog()`,
    // así que cuentas que ya pasaron el onboarding antes de que existieran estas colecciones
    // (`exercise_catalog`, `program_templates`) se quedaban sin forma de poblarlas.
    val isDevUser: Boolean = auth.currentUser?.email == "gerson.cordero.x@gmail.com"

    private val _devToolsMessage = MutableStateFlow<String?>(null)
    val devToolsMessage: StateFlow<String?> = _devToolsMessage.asStateFlow()

    private val _isDevToolsRunning = MutableStateFlow(false)
    val isDevToolsRunning: StateFlow<Boolean> = _isDevToolsRunning.asStateFlow()

    /** Puebla `exercise_catalog/` y luego `program_templates/` si están vacíos (el catálogo
     * debe existir primero: los programas curados resuelven sus ejercicios por nombre contra
     * él). Ambos `seedIfEmpty` son no-op si la colección ya tiene datos. */
    fun seedCatalogAndPrograms() {
        viewModelScope.launch {
            _isDevToolsRunning.value = true
            val catalogRepo = ExerciseCatalogRepository()
            val templateRepo = ProgramTemplateRepository()
            runCatching {
                ExerciseCatalogSeeder.seedIfEmpty(catalogRepo).getOrThrow()
                ExerciseCatalogSeeder.enrichPrescriptionIfNeeded(catalogRepo).getOrThrow()
                ProgramTemplateSeeder.seedIfEmpty(catalogRepo, templateRepo).getOrThrow()
            }.onSuccess {
                templateRepo.invalidateCache()
                _devToolsMessage.value = "Catálogo y programas curados poblados (o ya estaban al día)."
            }.onFailure {
                _devToolsMessage.value = "Error al poblar: ${it.message}"
            }
            _isDevToolsRunning.value = false
        }
    }

    /** Reemplaza las rutinas del usuario actual por las 5 del PDF vía `DataPopulator` — acción
     * destructiva: borra rutinas y ejercicios propios existentes antes de insertar las demo. */
    fun populateDemoRoutines() {
        viewModelScope.launch {
            _isDevToolsRunning.value = true
            DataPopulator.populateInitialData(userId)
                .onSuccess { _devToolsMessage.value = "Rutinas demo del PDF cargadas." }
                .onFailure { _devToolsMessage.value = "Error al cargar rutinas demo: ${it.message}" }
            _isDevToolsRunning.value = false
        }
    }

    fun dismissDevToolsMessage() {
        _devToolsMessage.value = null
    }

    // ── Generación de códigos de promo (maqueta de pago, roadmap "Fase C") ─────────
    // Mismo gating que el resto de HERRAMIENTAS DE DESARROLLO (isDevUser) — reemplaza tener
    // que crear cada código a mano en Firebase Console.
    private val promoCodeRepo get() = getApplication<com.gcordero.gymtracker.GymTrackerApp>().promoCodeRepository

    private val _promoCodes = MutableStateFlow<List<com.gcordero.gymtracker.domain.model.PromoCodeInfo>>(emptyList())
    val promoCodes: StateFlow<List<com.gcordero.gymtracker.domain.model.PromoCodeInfo>> = _promoCodes.asStateFlow()

    fun loadPromoCodes() {
        viewModelScope.launch { _promoCodes.value = promoCodeRepo.listCodes() }
    }

    fun createPromoCode(code: String, durationDays: Long, maxRedemptions: Long) {
        viewModelScope.launch {
            _isDevToolsRunning.value = true
            promoCodeRepo.createCode(code, durationDays, maxRedemptions)
                .onSuccess {
                    _devToolsMessage.value = "Código \"${code.trim().uppercase()}\" creado — $durationDays días, " +
                        if (maxRedemptions > 0) "hasta $maxRedemptions usos." else "usos ilimitados."
                    loadPromoCodes()
                }
                .onFailure { _devToolsMessage.value = it.message ?: "No se pudo crear el código." }
            _isDevToolsRunning.value = false
        }
    }

    fun togglePromoCodeActive(code: String, active: Boolean) {
        viewModelScope.launch {
            promoCodeRepo.setActive(code, active).onSuccess { loadPromoCodes() }
        }
    }

    companion object {

        // Texto: cruzar señales numéricas ya computadas y redactar el mensaje es una tarea de
        // razonamiento moderado, no de estimación desde cero → el tier barato basta.
        // gemini-2.5-flash-lite se apaga el 16-oct-2026 (Firebase AI Logic) → migrado a 3.5.
        private const val CONSISTENCY_MODEL = "gemini-3.5-flash-lite"
        private val deterministicJson = generationConfig {
            temperature = 0f
            responseMimeType = "application/json"
        }

        // Fracción del peso corporal ganada/perdida por semana según objetivo (Garthe et al.
        // 2011; ISSN Position Stand 2017; Helms/Aragon/Schoenfeld 2014) en vez de un delta de
        // kcal fijo — un delta fijo castiga proporcionalmente más a personas de menor peso.
        private const val WEEKLY_RATE_CUT    = -0.006   // -0.6% peso/semana
        private const val WEEKLY_RATE_MUSCLE = 0.0035   //  +0.35% peso/semana
        private const val KCAL_PER_KG_TISSUE = 7700.0

        /**
         * @param leanMassKg masa magra estimada (US Navy + antropometría, ver [calculateBodyAnalysis]).
         *   Cuando está disponible se usa Katch-McArdle (más preciso en población entrenada) y
         *   la proteína se calcula sobre masa magra en vez de peso total (Helms 2014, Morton 2018).
         * @param activityMultiplier factor de actividad para el TDEE. Por defecto asume actividad
         *   moderada, pero el llamador debería pasar el valor inferido de la frecuencia real de
         *   entrenamiento ([ActivityLevel]) cuando esté disponible.
         */
        fun calculateMacros(
            weightKg: Double,
            heightCm: Int,
            age: Int,
            isMale: Boolean,
            goal: String,
            leanMassKg: Double? = null,
            activityMultiplier: Double = ActivityLevel.MODERATE.multiplier
        ): MacroRecommendation {
            val h = if (heightCm > 0) heightCm else 175
            val a = if (age > 0) age else 25

            val bmr = if (leanMassKg != null && leanMassKg > 0) {
                370 + 21.6 * leanMassKg
            } else if (isMale) {
                (10 * weightKg) + (6.25 * h) - (5 * a) + 5
            } else {
                (10 * weightKg) + (6.25 * h) - (5 * a) - 161
            }

            val tdee = bmr * activityMultiplier

            val weeklyRatePct = when (goal) {
                "muscle" -> WEEKLY_RATE_MUSCLE
                "cut"    -> WEEKLY_RATE_CUT
                else     -> 0.0
            }
            val dailyDeltaKcal = (weightKg * weeklyRatePct * KCAL_PER_KG_TISSUE) / 7.0
            val rawTargetCal = tdee + dailyDeltaKcal

            // Piso de seguridad: nunca por debajo de 1200 kcal (mujeres) / 1500 kcal (hombres),
            // ni por debajo de 0.8×BMR — evita objetivos compatibles con baja disponibilidad
            // energética (consenso IOC 2023 sobre REDs) que la fórmula anterior podía generar
            // sin ningún aviso, especialmente en mujeres de baja estatura/peso.
            val absoluteFloor = if (isMale) 1500.0 else 1200.0
            val safetyFloor = maxOf(absoluteFloor, bmr * 0.8)
            val isSafetyFloorApplied = rawTargetCal < safetyFloor
            val targetCal = maxOf(rawTargetCal, safetyFloor)

            // Proteína sobre masa magra cuando se conoce (evita sobreestimar en % de grasa alto);
            // sobre peso total como fallback cuando no hay medición de composición corporal.
            val proteinBaseKg = leanMassKg?.takeIf { it > 0 } ?: weightKg
            val proteinPerKg = when (goal) {
                "muscle" -> 2.0
                "cut"    -> 2.2
                else     -> 1.8
            }
            val proteinG = (proteinBaseKg * proteinPerKg).roundToInt().coerceAtLeast(50)

            // Piso de grasa en g/kg de peso corporal (salud hormonal) en vez de un mínimo
            // absoluto de 30g, que es demasiado bajo para personas grandes y demasiado alto
            // (relativamente) para personas pequeñas.
            val fatFromPct = (targetCal * 0.25) / 9.0
            val fatFloorGrams = weightKg * 0.8
            val fatG = maxOf(fatFromPct, fatFloorGrams).roundToInt()

            // Piso funcional de carbohidratos (~100g/día, mínimo sin entrar en cetosis) para que
            // el "resto" nunca se exprima en silencio cuando proteína+grasa ya consumen casi todo
            // el objetivo calórico. Si se activa, las kcal finales se recalculan desde los macros
            // reales para que siempre sumen exacto (antes podían quedar inconsistentes).
            val carbFloorG = 100
            val remaining = targetCal - (proteinG * 4) - (fatG * 9)
            val rawCarbsG = (remaining / 4).roundToInt()
            val isCarbsFloorApplied = rawCarbsG < carbFloorG
            val carbsG = rawCarbsG.coerceAtLeast(carbFloorG)

            val finalCalories = (proteinG * 4) + (carbsG * 4) + (fatG * 9)

            return MacroRecommendation(
                proteinG = proteinG,
                carbsG = carbsG,
                fatG = fatG,
                calories = finalCalories,
                isSafetyFloorApplied = isSafetyFloorApplied,
                isCarbsFloorApplied = isCarbsFloorApplied
            )
        }

        /**
         * Derives all body analysis metrics from a [BodyMetric] record.
         * All results are null if the required measurements aren't available.
         */
        fun calculateBodyAnalysis(
            metric: BodyMetric,
            heightCm: Int,
            isMale: Boolean
        ): BodyAnalysis {
            val h = heightCm.toDouble().takeIf { it > 0 } ?: return BodyAnalysis()
            val hM = h / 100.0

            // ── 1. US Navy Body Fat % ─────────────────────────────────────
            val navyFat: Double? = run {
                val neck  = metric.neckCm ?: return@run null
                val waist = metric.waistCm ?: return@run null
                if (isMale) {
                    val diff = waist - neck
                    if (diff <= 0) return@run null
                    (86.010 * log10(diff) - 70.041 * log10(h) + 36.76)
                        .coerceIn(1.0, 60.0)
                } else {
                    val hip  = metric.hipCm ?: return@run null
                    val sum  = waist + hip - neck
                    if (sum <= 0) return@run null
                    (163.205 * log10(sum) - 97.684 * log10(h) - 78.387)
                        .coerceIn(1.0, 60.0)
                }
            }

            // ── 2. Relación Cintura-Cadera (RCC) ─────────────────────────
            val rcc: Double? = run {
                val waist = metric.waistCm ?: return@run null
                val hip   = metric.hipCm   ?: return@run null
                waist / hip
            }

            // ── 3. Relación Cintura-Estatura (RCE) ───────────────────────
            val rce: Double? = metric.waistCm?.let { it / h }

            // ── 4. FFMI + Lean Mass ───────────────────────────────────────
            // Use navyFat if available, else manual fat%
            val fatPctForCalc = navyFat ?: metric.fatPercentage
            val (ffmi, leanMass) = if (fatPctForCalc != null) {
                val lean = metric.weightKg * (1.0 - fatPctForCalc / 100.0)
                val f    = lean / (hM * hM)
                // Normalized FFMI accounts for height differences
                val fNorm = f + 6.1 * (1.8 - hM)
                Pair(fNorm, lean)
            } else Pair(null, null)

            // ── 5. Proporciones estéticas ─────────────────────────────────
            val chestToWaist: Double? = run {
                val chest = metric.chestCm ?: return@run null
                val waist = metric.waistCm ?: return@run null
                chest / waist
            }
            val bicepToNeck: Double? = run {
                val bicep = metric.bicepCm ?: return@run null
                val neck  = metric.neckCm  ?: return@run null
                bicep / neck
            }
            val thighToCalf: Double? = run {
                val thigh = metric.thighCm ?: return@run null
                val calf  = metric.calfCm  ?: return@run null
                thigh / calf
            }

            // ── 6. Clasificación de silueta ───────────────────────────────
            val bodyShape: BodyShape? = run {
                val chest = metric.chestCm ?: return@run null
                val waist = metric.waistCm ?: return@run null
                val hip   = metric.hipCm   ?: return@run null
                val chestVsHip    = (chest - hip) / hip          // positive → chest bigger
                val waistVsHip    = waist / hip
                val waistVsChest  = waist / chest
                when {
                    // Reloj de arena: pecho ≈ cadera, cintura << ambos
                    !isMale && kotlin.math.abs(chestVsHip) < 0.05 && waistVsHip < 0.75 ->
                        BodyShape.HOURGLASS
                    // V-shape: pecho bastante > cadera, cintura estrecha
                    chestVsHip > 0.10 && waistVsChest < 0.82 ->
                        BodyShape.V_SHAPE
                    // Pera: cadera bastante > pecho
                    chestVsHip < -0.10 ->
                        BodyShape.PEAR
                    // Manzana: cintura ancha relativa a cadera
                    waistVsHip > 0.93 ->
                        BodyShape.APPLE
                    else ->
                        BodyShape.RECTANGLE
                }
            }

            return BodyAnalysis(
                navyFatPct   = navyFat,
                rcc          = rcc,
                rce          = rce,
                ffmi         = ffmi,
                leanMassKg   = leanMass,
                chestToWaist = chestToWaist,
                bicepToNeck  = bicepToNeck,
                thighToCalf  = thighToCalf,
                bodyShape    = bodyShape
            )
        }
    }
}
