package com.gcordero.gymtracker.ui.screens.dashboard

// ── Muscle recovery ───────────────────────────────────────────────────────────
enum class MuscleStatus { TODAY, READY, RECOVERING, FATIGUED }

data class MuscleGroup(
    val id: String,
    val name: String,
    val status: MuscleStatus,
    val restInfo: String,
    val volumes: List<Int>      // kg·reps per week, last 4 weeks (oldest → newest)
)

// ── Smart tips ────────────────────────────────────────────────────────────────
enum class TipType { WEIGHT, REPS, SETS }

data class SmartTip(
    val exercise: String,
    val message: String,
    val type: TipType
)

// ── Hero card ─────────────────────────────────────────────────────────────────
data class TodayWorkout(
    val routineId: String,
    val dayTag: String,
    val routineName: String,
    val exercises: List<String>,
    val extraCount: Int,
    val estimatedMinutes: Int
)

// ── Progreso por grupo muscular ───────────────────────────────────────────────
enum class RegionTrend { IMPROVING, STABLE, STAGNANT, NO_DATA }

/** Progreso de un ejercicio dentro de una región (últimas 4 semanas). */
data class ExerciseProgress(
    val name: String,
    val metricLabel: String,      // "fuerza estimada", "duración", "distancia", "reps"
    val firstDetail: String,      // mejor marca de la sesión más antigua, ej. "40 kg × 8"
    val lastDetail: String,       // mejor marca de la sesión más reciente, ej. "45 kg × 10"
    val changePercent: Double?,   // null si hay menos de 2 sesiones
    val sessionsCount: Int,
    val status: RegionTrend,
    val suggestion: String? = null // solo cuando está estancado
)

/** Tendencia de una medida corporal asociada a la región (cinta métrica). */
data class MeasurementTrend(
    val label: String,            // "Muslo", "Bíceps"…
    val latestCm: Double,
    val deltaCm: Double?          // vs. la medición más antigua disponible
)

data class MuscleRegionProgress(
    val id: String,
    val name: String,
    val trend: RegionTrend,
    val headline: String,         // resumen de una línea para la tarjeta colapsada
    val sessionsCount: Int,
    val exercises: List<ExerciseProgress>,
    val measurements: List<MeasurementTrend>,
    val suggestion: String?       // sugerencia accionable si la región está estancada
)

// ── Dashboard UI state ────────────────────────────────────────────────────────
data class DashboardUiState(
    val isLoading: Boolean = true,
    val userName: String = "",
    val greeting: String = "Hola",
    val streak: Int = 0,
    val sessionsThisMonth: Int = 0,
    val prsThisWeek: Int = 0,
    val activeDaysThisWeek: Int = 0,
    val activeDaysTarget: Int = 5,          // working days per week
    val weeklyBarHeights: List<Float> = List(7) { 0f },
    val todayIdx: Int = 0,
    val weeklyTotalKg: Double = 0.0,
    val weeklyChangePercent: Double? = null,
    val muscleGroups: Map<String, MuscleGroup> = emptyMap(),
    val todayWorkout: TodayWorkout? = null,
    val smartTips: List<SmartTip> = emptyList(),
    val regionProgress: List<MuscleRegionProgress> = emptyList(),
    // Roadmap §5 (Fase F): entrada discreta al dashboard de correlación, visible
    // solo cuando hay suficiente historial real para que no se abra vacío.
    val showCorrelationBanner: Boolean = false
)
