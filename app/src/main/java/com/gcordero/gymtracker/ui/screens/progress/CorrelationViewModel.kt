package com.gcordero.gymtracker.ui.screens.progress

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.gcordero.gymtracker.data.repository.DashboardRepository
import com.gcordero.gymtracker.data.repository.NutritionRepository
import com.gcordero.gymtracker.domain.model.BodyMetric
import com.gcordero.gymtracker.domain.util.AdaptiveTdeeResult
import com.gcordero.gymtracker.domain.util.CORRELATION_REGIONS
import com.gcordero.gymtracker.domain.util.ReadinessInfo
import com.gcordero.gymtracker.domain.util.RegionDef
import com.gcordero.gymtracker.domain.util.WeeklyVolumePoint
import com.gcordero.gymtracker.domain.util.adherencePercent
import com.gcordero.gymtracker.domain.util.estimateAdaptiveTdee
import com.gcordero.gymtracker.domain.util.readiness
import com.gcordero.gymtracker.domain.util.sevenDayAvgCalories
import com.gcordero.gymtracker.domain.util.smoothedWeightSeries
import com.gcordero.gymtracker.domain.util.weeklyVolumeByMuscle
import com.gcordero.gymtracker.ui.screens.metrics.ActivityLevel
import com.gcordero.gymtracker.ui.screens.metrics.AnalysisWindow
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

// ── UI state ──────────────────────────────────────────────────────────────

data class RegionCorrelationUi(
    val id: String,
    val name: String,
    val weeklyDirectSets: List<Int>,
    val measurementLabel: String?,
    val measurementValues: List<Float>,
    val headline: String
)

data class CorrelationUiState(
    val isLoading: Boolean = true,
    val readiness: ReadinessInfo = ReadinessInfo(0, 14, false),
    val selectedWindow: AnalysisWindow = AnalysisWindow.MONTH_1,
    val regionCards: List<RegionCorrelationUi> = emptyList(),
    val weightTrend: List<Float> = emptyList(),
    val calorieTrend: List<Float> = emptyList(),
    val adherencePercent: Double = 0.0,
    val adaptiveTdee: AdaptiveTdeeResult? = null,
    val formulaTdeeKcal: Int? = null,
    val hasAnyNutritionData: Boolean = false,
    val hasAnyTrainingData: Boolean = false
)

class CorrelationViewModel(application: Application) : AndroidViewModel(application) {

    private val dashboardRepo = DashboardRepository()
    private val nutritionRepo = NutritionRepository()
    private val auth = FirebaseAuth.getInstance()
    private val userId get() = auth.currentUser?.uid ?: "test_user"
    private val prefs get() = getApplication<Application>()
        .getSharedPreferences("body_prefs_$userId", Context.MODE_PRIVATE)

    private val _uiState = MutableStateFlow(CorrelationUiState())
    val uiState: StateFlow<CorrelationUiState> = _uiState.asStateFlow()

    init { load() }

    fun selectWindow(window: AnalysisWindow) {
        if (window == _uiState.value.selectedWindow) return
        _uiState.value = _uiState.value.copy(selectedWindow = window)
        load()
    }

    fun load() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            val window = _uiState.value.selectedWindow

            val dateFmt = SimpleDateFormat("yyyyMMdd", Locale.getDefault())
            val calNow = Calendar.getInstance()
            val endDateKey = dateFmt.format(calNow.time)
            calNow.add(Calendar.DAY_OF_YEAR, -window.days)
            val startDateKey = dateFmt.format(calNow.time)
            val sinceTimestamp = Timestamp(calNow.time)

            val sessionsDeferred = async { dashboardRepo.getRecentSessions(userId, sinceTimestamp) }
            // Límite generoso: las mediciones corporales son mucho menos frecuentes que las
            // sesiones, así que 120 entradas cubre meses/años de uso real para casi cualquier
            // usuario sin tener que paginar.
            val bodyMetricsDeferred = async { dashboardRepo.getRecentBodyMetrics(userId, limit = 120L) }
            val nutritionDeferred = async { nutritionRepo.getLogsForPeriod(userId, startDateKey, endDateKey) }

            val sessions = sessionsDeferred.await()
            val bodyMetricsAll = bodyMetricsDeferred.await()
            val nutritionLogs = nutritionDeferred.await()
            val bodyMetrics = bodyMetricsAll.filter { it.timestamp.seconds >= sinceTimestamp.seconds }

            val sets = if (sessions.isNotEmpty()) {
                dashboardRepo.getSetRecordsForSessions(sessions.map { it.id })
            } else emptyList()

            val weeks = ((window.days + 6) / 7).coerceAtLeast(1)
            val volumeByMuscle = weeklyVolumeByMuscle(sets, sessions, weeks)

            val regionCards = CORRELATION_REGIONS
                .map { region -> buildRegionCard(region, volumeByMuscle, bodyMetrics, weeks) }
                .filter { it.weeklyDirectSets.any { count -> count > 0 } }

            val weightTrend = smoothedWeightSeries(bodyMetrics).map { it.second.toFloat() }
            val calorieTrend = sevenDayAvgCalories(nutritionLogs).map { it.second.toFloat() }

            _uiState.value = _uiState.value.copy(
                isLoading            = false,
                readiness            = readiness(sessions, bodyMetricsAll),
                regionCards          = regionCards,
                weightTrend          = weightTrend,
                calorieTrend         = calorieTrend,
                adherencePercent     = adherencePercent(nutritionLogs, startDateKey, endDateKey),
                adaptiveTdee         = estimateAdaptiveTdee(bodyMetrics, nutritionLogs),
                formulaTdeeKcal      = formulaTdeeFromPrefs(),
                hasAnyNutritionData  = nutritionLogs.isNotEmpty(),
                hasAnyTrainingData   = sessions.isNotEmpty()
            )
        }
    }

    /**
     * TDEE de mantenimiento por fórmula (Katch-McArdle si hay masa magra conocida,
     * si no Mifflin-St Jeor), para comparar contra el adaptativo. Deliberadamente
     * NO reutiliza `BodyMetricsViewModel.calculateMacros`: esa función devuelve el
     * objetivo calórico ya ajustado al déficit/superávit de la meta del usuario,
     * no el mantenimiento puro — compararlos sería comparar cosas distintas.
     */
    private fun formulaTdeeFromPrefs(): Int? {
        val weightKg = prefs.getFloat("latest_weight_kg", 0f).toDouble()
        if (weightKg <= 0.0) return null
        val heightCm = prefs.getInt("height_cm", 0).takeIf { it > 0 } ?: 175
        val age = prefs.getInt("age", 0).takeIf { it > 0 } ?: 25
        val isMale = prefs.getBoolean("is_male", true)
        val leanMassKg = prefs.getFloat("latest_lean_mass_kg", -1f).toDouble().takeIf { it > 0 }
        val activityMultiplier = ActivityLevel.entries
            .firstOrNull { it.name == prefs.getString("activity_level", null) }
            ?.multiplier ?: ActivityLevel.MODERATE.multiplier

        val bmr = if (leanMassKg != null) 370 + 21.6 * leanMassKg
        else if (isMale) (10 * weightKg) + (6.25 * heightCm) - (5 * age) + 5
        else (10 * weightKg) + (6.25 * heightCm) - (5 * age) - 161

        return (bmr * activityMultiplier).roundToInt()
    }

    private fun buildRegionCard(
        region: RegionDef,
        volumeByMuscle: Map<String, List<WeeklyVolumePoint>>,
        bodyMetrics: List<BodyMetric>,
        weeks: Int
    ): RegionCorrelationUi {
        val directSetsPerWeek = IntArray(weeks)
        val totalKgPerWeek = DoubleArray(weeks)
        region.muscles.forEach { muscleId ->
            volumeByMuscle[muscleId]?.forEachIndexed { i, pt ->
                directSetsPerWeek[i] += pt.directSets
                totalKgPerWeek[i] += pt.directKg + pt.indirectKg
            }
        }

        val measurement = region.measurements.firstOrNull { (_, selector) ->
            bodyMetrics.any { selector(it) != null }
        }
        val measurementLabel = measurement?.first
        val measurementValues = measurement?.second?.let { selector ->
            bodyMetrics.sortedBy { it.timestamp.seconds }.mapNotNull { selector(it)?.toFloat() }
        } ?: emptyList()

        return RegionCorrelationUi(
            id                = region.id,
            name              = region.name,
            weeklyDirectSets  = directSetsPerWeek.toList(),
            measurementLabel  = measurementLabel,
            measurementValues = measurementValues,
            headline          = buildRegionHeadline(region.name, totalKgPerWeek.toList(), measurementLabel, measurementValues)
        )
    }

    private fun buildRegionHeadline(
        name: String,
        weeklyKg: List<Double>,
        measurementLabel: String?,
        measurementValues: List<Float>
    ): String {
        val withData = weeklyKg.withIndex().filter { it.value > 0.0 }
        val measurementDelta = if (measurementValues.size >= 2)
            measurementValues.last() - measurementValues.first() else null

        if (withData.size < 2) {
            return if (withData.size == 1) "$name: primera semana con datos — vuelve pronto para ver la tendencia."
            else "$name: sin entrenamientos en este periodo."
        }

        val firstV = withData.first().value
        val lastV = withData.last().value
        val trendUp = lastV > firstV * 1.1
        val trendDown = lastV < firstV * 0.9

        return when {
            trendUp && measurementDelta != null && measurementDelta > 0.05 ->
                "Tu volumen de $name subió y tu $measurementLabel creció %.1f cm en el mismo periodo.".format(measurementDelta)
            trendUp && measurementDelta != null ->
                "$name: el volumen subió, pero la medida aún no lo refleja — el músculo tarda semanas en notarse en la cinta."
            trendUp ->
                "Tu volumen de $name subió este periodo — sin medidas de cinta recientes para comparar."
            trendDown ->
                "Tu volumen de $name bajó este periodo."
            else ->
                "Volumen de $name estable este periodo."
        }
    }
}
