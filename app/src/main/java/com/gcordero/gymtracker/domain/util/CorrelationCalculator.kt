package com.gcordero.gymtracker.domain.util

import com.gcordero.gymtracker.domain.model.BodyMetric
import com.gcordero.gymtracker.domain.model.NutritionLog
import com.gcordero.gymtracker.domain.model.SetRecord
import com.gcordero.gymtracker.domain.model.WorkoutSession
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Funciones puras para el dashboard de correlación (roadmap §5, Fase F).
 * Sin Compose ni Firestore, igual que [com.gcordero.gymtracker.domain.model.ProgramMatcher] —
 * los llamadores (ViewModel) ya filtran los datos de entrada a la ventana de
 * análisis elegida (`AnalysisWindow`), así que estas funciones no vuelven a
 * filtrar por fecha salvo donde se indica explícitamente.
 *
 * Regla dura del roadmap: en ningún punto de este archivo se calcula ni se
 * expone un coeficiente de correlación numérico (r). Todo se devuelve como
 * series de tiempo para que la UI las dibuje como tendencias paralelas.
 */

private val DATE_KEY_FMT = SimpleDateFormat("yyyyMMdd", Locale.getDefault())
private const val DAY_MS = 24L * 60 * 60 * 1000

private fun startOfDay(date: Date): Date = Calendar.getInstance().apply {
    time = date
    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
}.time

private fun mondayOf(date: Date): Date = Calendar.getInstance().apply {
    time = startOfDay(date)
    val daysFromMonday = (get(Calendar.DAY_OF_WEEK) - Calendar.MONDAY + 7) % 7
    add(Calendar.DAY_OF_MONTH, -daysFromMonday)
}.time

private fun dateKeyToDate(dateKey: String): Date? =
    runCatching { DATE_KEY_FMT.parse(dateKey) }.getOrNull()

// ── Volumen semanal por músculo ────────────────────────────────────────────

data class WeeklyVolumePoint(
    val weekStart: Date,
    val directKg: Double,
    val indirectKg: Double,
    val directSets: Int
)

/** Lunes de cada una de las últimas [weeks] semanas (incluida la actual), ascendente. */
fun weekBucketStarts(weeks: Int): List<Date> {
    val thisWeekMonday = mondayOf(Date())
    return (weeks - 1 downTo 0).map { weeksAgo ->
        Calendar.getInstance().apply { time = thisWeekMonday; add(Calendar.DAY_OF_MONTH, -7 * weeksAgo) }.time
    }
}

/**
 * Volumen semanal por músculo, separando trabajo directo (músculo principal)
 * de indirecto (secundario, carga fraccional) — conteo "fraccional" respaldado
 * en Pelland et al. 2025, ya usado en el Dashboard vía [muscleLoadOf].
 *
 * Bucketiza en semanas reales (lunes a domingo) terminando en la semana
 * actual, no en índices relativos — a diferencia del `computeMuscleData` del
 * Dashboard, esto permite alinear el eje X contra la serie de medidas.
 */
fun weeklyVolumeByMuscle(
    sets: List<SetRecord>,
    sessions: List<WorkoutSession>,
    weeks: Int
): Map<String, List<WeeklyVolumePoint>> {
    val sessionDateMap: Map<String, Date> = sessions.associate { it.id to it.startTime.toDate() }
    val bucketStarts = weekBucketStarts(weeks)

    // muscleId -> bucketIndex -> (directKg, indirectKg, directSets)
    val accum = mutableMapOf<String, Array<DoubleArray>>()
    val directSetCounts = mutableMapOf<String, IntArray>()

    for (set in sets) {
        if (!set.countsForVolume()) continue
        val sessionDate = sessionDateMap[set.sessionId] ?: continue
        val setMonday = mondayOf(sessionDate)
        val bucketIdx = bucketStarts.indexOfFirst { it.time == setMonday.time }
        if (bucketIdx < 0) continue

        val volume = set.weight * set.reps
        for ((muscleId, load) in muscleLoadOf(set, emptyMap())) {
            val kgArr = accum.getOrPut(muscleId) { Array(weeks) { DoubleArray(2) } }
            val setsArr = directSetCounts.getOrPut(muscleId) { IntArray(weeks) }
            if (load >= 1.0) {
                kgArr[bucketIdx][0] += volume
                setsArr[bucketIdx] += 1
            } else {
                kgArr[bucketIdx][1] += volume * load
            }
        }
    }

    return accum.mapValues { (muscleId, kgArr) ->
        val setsArr = directSetCounts[muscleId] ?: IntArray(weeks)
        bucketStarts.indices.map { i ->
            WeeklyVolumePoint(
                weekStart  = bucketStarts[i],
                directKg   = kgArr[i][0],
                indirectKg = kgArr[i][1],
                directSets = setsArr[i]
            )
        }
    }
}

// ── Peso corporal suavizado (promedio móvil de 7 días de calendario) ──────

/**
 * Para cada medición de peso real, promedia todas las mediciones dentro de
 * los 7 días de calendario previos (incluyéndola). No es un promedio "por
 * día" porque la mayoría de usuarios no se pesa a diario — promediar por
 * entrada real evita que la serie quede casi toda vacía.
 */
fun smoothedWeightSeries(bodyMetrics: List<BodyMetric>): List<Pair<Date, Double>> {
    val points = bodyMetrics
        .filter { it.weightKg > 0.0 }
        .map { it.timestamp.toDate() to it.weightKg }
        .sortedBy { it.first.time }
    return points.map { (date, _) ->
        val windowStart = date.time - 6 * DAY_MS
        val inWindow = points.filter { it.first.time in windowStart..date.time }
        date to inWindow.map { it.second }.average()
    }
}

// ── Calorías: suma diaria y promedio móvil de 7 días ───────────────────────

/** Suma de calorías por día (dateKey → kcal), solo días con al menos un registro. */
fun dailyCalorieSeries(logs: List<NutritionLog>): Map<String, Int> =
    logs.groupBy { it.dateKey }.mapValues { (_, dayLogs) -> dayLogs.sumOf { it.calories } }

/**
 * Promedio móvil de 7 días de calendario sobre los días CON registro (los
 * días sin registro no cuentan como 0 — eso sesgaría el promedio a la baja
 * en vez de reflejar el patrón real de consumo).
 */
fun sevenDayAvgCalories(logs: List<NutritionLog>): List<Pair<Date, Double>> {
    val daily = dailyCalorieSeries(logs)
        .mapNotNull { (dateKey, kcal) -> dateKeyToDate(dateKey)?.let { it to kcal } }
        .sortedBy { it.first.time }
    return daily.map { (date, _) ->
        val windowStart = date.time - 6 * DAY_MS
        val inWindow = daily.filter { it.first.time in windowStart..date.time }
        date to inWindow.map { it.second }.average()
    }
}

// ── Adherencia de registro nutricional ─────────────────────────────────────

/** % de días del rango [startDateKey, endDateKey] (ambos inclusive) con al menos un registro. */
fun adherencePercent(logs: List<NutritionLog>, startDateKey: String, endDateKey: String): Double {
    val start = dateKeyToDate(startDateKey) ?: return 0.0
    val end = dateKeyToDate(endDateKey) ?: return 0.0
    val totalDays = ((end.time - start.time) / DAY_MS).toInt() + 1
    if (totalDays <= 0) return 0.0
    val loggedDays = logs.map { it.dateKey }.distinct().count { it in startDateKey..endDateKey }
    return (loggedDays.toDouble() / totalDays * 100.0).coerceIn(0.0, 100.0)
}

// ── TDEE adaptativo ─────────────────────────────────────────────────────────

data class AdaptiveTdeeResult(
    val tdeeKcal: Int,
    val daysSpan: Int,
    val weightChangeKg: Double,
    val avgIntakeKcal: Int,
    val daysWithLogs: Int
)

private const val MIN_SPAN_DAYS = 10
private const val KCAL_PER_KG = 7700.0

/**
 * Estima el gasto calórico real del usuario a partir de su propio peso y
 * calorías registradas, en vez de una fórmula fija (Katch-McArdle/Mifflin) —
 * mismo enfoque que MacroFactor. Requiere un mínimo de datos reales; si no
 * se cumple, devuelve `null` en vez de inventar un número (nunca se debe
 * mostrar una estimación construida sobre 2-3 puntos de dato).
 */
fun estimateAdaptiveTdee(bodyMetrics: List<BodyMetric>, logs: List<NutritionLog>): AdaptiveTdeeResult? {
    val smoothed = smoothedWeightSeries(bodyMetrics)
    if (smoothed.size < 2) return null

    val first = smoothed.first()
    val last = smoothed.last()
    val daysSpan = ((last.first.time - first.first.time) / DAY_MS).toInt()
    if (daysSpan < MIN_SPAN_DAYS) return null

    val daily = dailyCalorieSeries(logs)
    val daysWithLogs = daily.size
    if (daysWithLogs < MIN_SPAN_DAYS) return null

    val avgIntake = daily.values.average()
    val weightChangeKg = last.second - first.second
    val tdee = avgIntake - (weightChangeKg * KCAL_PER_KG / daysSpan)

    return AdaptiveTdeeResult(
        tdeeKcal       = tdee.roundToInt(),
        daysSpan       = daysSpan,
        weightChangeKg = weightChangeKg,
        avgIntakeKcal  = avgIntake.roundToInt(),
        daysWithLogs   = daysWithLogs
    )
}

// ── Estado de suficiencia de datos (empty state global) ─────────────────────

data class ReadinessInfo(
    val daysSinceFirstDataPoint: Int,
    val requiredDays: Int,
    val isReady: Boolean
)

/**
 * Umbral global antes de mostrar cualquier gráfico: al menos [requiredDays]
 * desde el primer dato relevante (sesión o medición corporal). Pasado este
 * punto, cada sección de la pantalla valida su propia suficiencia por
 * separado — este check solo evita mostrar una pantalla vacía de entrada.
 */
fun readiness(
    sessions: List<WorkoutSession>,
    bodyMetrics: List<BodyMetric>,
    requiredDays: Int = 14
): ReadinessInfo {
    val earliestSession = sessions.minOfOrNull { it.startTime.toDate().time }
    val earliestMetric = bodyMetrics.minOfOrNull { it.timestamp.toDate().time }
    val earliest = listOfNotNull(earliestSession, earliestMetric).minOrNull()
        ?: return ReadinessInfo(0, requiredDays, false)

    val days = ((System.currentTimeMillis() - earliest) / DAY_MS).toInt().coerceAtLeast(0)
    return ReadinessInfo(days, requiredDays, days >= requiredDays)
}
