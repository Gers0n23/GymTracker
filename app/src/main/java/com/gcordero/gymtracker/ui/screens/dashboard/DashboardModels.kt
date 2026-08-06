package com.gcordero.gymtracker.ui.screens.dashboard

import com.gcordero.gymtracker.domain.util.WeeklyStreak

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
/**
 * Estado del hero. Antes solo había dos ("hay rutina" / "no hay rutina"), así que
 * a las 22:00 de un día que el usuario no entrenó la tarjeta seguía diciendo lo
 * mismo que a las 8:00, y el día de descanso era una pantalla muerta.
 */
enum class HeroState {
    /** Toca entrenar y todavía hay día por delante. */
    TRAIN,
    /** Toca entrenar, ya es tarde y no hay sesión registrada. Sin culpa y con salida. */
    TRAIN_LATE,
    /** Ya entrenó hoy. */
    DONE,
    /** Día de descanso — con función, no con vacío. */
    REST,
    /** Usuario nuevo: no hay ninguna sesión registrada todavía. */
    ONBOARDING
}

data class TodayWorkout(
    val routineId: String,
    val dayTag: String,
    val routineName: String,
    val exercises: List<String>,
    val extraCount: Int,
    val estimatedMinutes: Int,
    /** "Arrancas con Jalón al Pecho: 45 kg × 10-12" — baja la fricción de empezar. */
    val firstSetHint: String? = null
)

// ── Tu semana ─────────────────────────────────────────────────────────────────
enum class MetricTone { GOOD, WARN, BAD, NEUTRAL }

/** Series efectivas de un grupo muscular en una ventana rodante. */
data class MuscleSeries(val name: String, val series: Double)

/**
 * Reemplaza a la antigua `StatsRow` (sesiones/mes, PRs de la semana, días
 * activos). Las tres eran redundantes, se reseteaban el lunes o eran vanidad.
 * Lo que mira un entrenador antes de sentarse con un cliente: adherencia, dosis
 * y resultado.
 */
data class WeekSummary(
    val done: Int = 0,
    val goal: Int = 0,
    val required: Int = 0,
    val daysLeft: Int = 0,
    val isMet: Boolean = false,
    /** Cumplimiento del plan sobre 28 días móviles. null si no hay meta declarada. */
    val adherencePercent: Int? = null,
    val adherenceTone: MetricTone = MetricTone.NEUTRAL,
    val adherenceNote: String = "",
    /** Grupo con menos series de los que el usuario sí programó entrenar. */
    val lagging: MuscleSeries? = null,
    val leading: MuscleSeries? = null,
    /** Tendencia de fuerza (e1RM) sobre la ventana de 28 días. */
    val strengthChangePercent: Double? = null,
    val strengthImproving: Int = 0,
    val strengthTracked: Int = 0,
    val perfectWeeks: Int = 0
)

// ── Alerta del día ────────────────────────────────────────────────────────────
/**
 * Máximo una por día: cuatro advertencias equivalen a ninguna leída. Toda alerta
 * necesita umbral mínimo de datos y una acción; sin acción es solo ansiedad.
 */
enum class AlertKind { DELOAD, LAGGING_MUSCLE, PERFORMANCE_DROP, UNDER_STIMULUS }

data class DailyAlert(
    val kind: AlertKind,
    val title: String,
    val body: String
)

// ── Progreso por grupo muscular ───────────────────────────────────────────────
enum class RegionTrend { IMPROVING, STABLE, STAGNANT, DECLINING, NO_DATA }

/** Progreso de un ejercicio dentro de una región (últimas 4 semanas). */
data class ExerciseProgress(
    val name: String,
    val metricLabel: String,      // "fuerza estimada", "duración", "distancia", "reps"
    val firstDetail: String,      // mejor marca de la sesión más antigua, ej. "40 kg × 8"
    val lastDetail: String,       // mejor marca de la sesión más reciente, ej. "45 kg × 10"
    val changePercent: Double?,   // null si hay menos de 2 sesiones o si cambió la métrica
    val sessionsCount: Int,
    val status: RegionTrend,
    val suggestion: String? = null, // cuando está estancado o cayendo
    /** RIR medio reportado en la última sesión — null si no se registró. */
    val avgRir: Double? = null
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
    val streak: WeeklyStreak = WeeklyStreak(),
    val heroState: HeroState = HeroState.REST,
    val todayWorkout: TodayWorkout? = null,
    val weekSummary: WeekSummary = WeekSummary(),
    val dailyAlert: DailyAlert? = null,
    /**
     * Qué cambió desde ayer. La recuperación muscular es un reloj continuo que ya
     * se calcula y solo se pintaba como colores: convertirlo en frase hace que el
     * día de descanso tenga algo que mostrar, que es donde se gana la apertura
     * diaria. null cuando no hubo cambios — silencio antes que relleno.
     */
    val recoveryChange: String? = null,
    /** 7 barras rodantes: el índice 6 es siempre hoy. Nunca se resetea el lunes. */
    val weeklyBarHeights: List<Float> = List(7) { 0f },
    val weeklyDayLabels: List<String> = emptyList(),
    val weeklyTotalKg: Double = 0.0,
    val weeklyChangePercent: Double? = null,
    val muscleGroups: Map<String, MuscleGroup> = emptyMap(),
    /** Una sola recomendación, y solo si el historial la sostiene. */
    val smartTip: SmartTip? = null,
    val regionProgress: List<MuscleRegionProgress> = emptyList(),
    // Roadmap §5 (Fase F): entrada discreta al dashboard de correlación, visible
    // solo cuando hay suficiente historial real para que no se abra vacío.
    val showCorrelationBanner: Boolean = false,
    /**
     * Qué ilustración de cuerpo usar en el mapa de recuperación ("Anatomía Luminosa",
     * 05-Ago-2026): ámbar sobre el cuerpo masculino, turquesa sobre el femenino. Lee la misma
     * preferencia ("is_male") que guarda `BodyMetricsViewModel` en el onboarding — no hay un
     * campo de género en `User` todavía, así que esta es la única fuente hoy. Default true
     * (masculino) para no bloquear a quien nunca pasó por esa pantalla.
     */
    val isMale: Boolean = true
)
