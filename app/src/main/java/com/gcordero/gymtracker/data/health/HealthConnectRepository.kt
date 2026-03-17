package com.gcordero.gymtracker.data.health

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

// ── Availability states ───────────────────────────────────────────────────────

enum class HealthConnectAvailability {
    AVAILABLE,        // HC installed and accessible
    NOT_INSTALLED,    // HC app not found → show Play Store link
    NOT_SUPPORTED     // API < 28 → hide section entirely
}

// ── Data holders ─────────────────────────────────────────────────────────────

data class TodayHealthData(
    val stepsToday: Long? = null,
    val activeKcalToday: Double? = null,
    val distanceKmToday: Double? = null,
    val sleepLastNightMinutes: Int? = null
) {
    val hasAnyData: Boolean
        get() = stepsToday != null || activeKcalToday != null ||
                distanceKmToday != null || sleepLastNightMinutes != null
}

data class PeriodHealthData(
    val avgDailySteps: Long? = null,
    val avgDailyActiveKcal: Double? = null,
    val avgDailyDistanceKm: Double? = null,
    val avgNightlySleepMinutes: Int? = null
) {
    val hasAnyData: Boolean
        get() = avgDailySteps != null || avgDailyActiveKcal != null ||
                avgDailyDistanceKm != null || avgNightlySleepMinutes != null
}

// ── Required permissions ──────────────────────────────────────────────────────

val HEALTH_CONNECT_PERMISSIONS = setOf(
    HealthPermission.getReadPermission(StepsRecord::class),
    HealthPermission.getReadPermission(ActiveCaloriesBurnedRecord::class),
    HealthPermission.getReadPermission(DistanceRecord::class),
    HealthPermission.getReadPermission(SleepSessionRecord::class)
)

// ── Repository ────────────────────────────────────────────────────────────────

class HealthConnectRepository(private val context: Context) {

    private val client: HealthConnectClient? by lazy {
        if (checkAvailability() == HealthConnectAvailability.AVAILABLE)
            HealthConnectClient.getOrCreate(context)
        else null
    }

    fun checkAvailability(): HealthConnectAvailability {
        val status = HealthConnectClient.getSdkStatus(context)
        return when (status) {
            HealthConnectClient.SDK_AVAILABLE            -> HealthConnectAvailability.AVAILABLE
            HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED ->
                HealthConnectAvailability.NOT_INSTALLED
            else -> HealthConnectAvailability.NOT_SUPPORTED
        }
    }

    suspend fun hasAllPermissions(): Boolean {
        val c = client ?: return false
        return c.permissionController.getGrantedPermissions()
            .containsAll(HEALTH_CONNECT_PERMISSIONS)
    }

    // ── Today's data ─────────────────────────────────────────────────────────

    suspend fun getTodayData(): TodayHealthData {
        val c = client ?: return TodayHealthData()
        if (!hasAllPermissions()) return TodayHealthData()

        val zone      = ZoneId.systemDefault()
        val todayStart = LocalDate.now().atStartOfDay(zone).toInstant()
        val todayEnd   = Instant.now()

        // Steps + calories + distance → aggregate over today
        val todayRange = TimeRangeFilter.between(todayStart, todayEnd)
        val aggregate = runCatching {
            c.aggregate(
                AggregateRequest(
                    metrics   = setOf(
                        StepsRecord.COUNT_TOTAL,
                        ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL,
                        DistanceRecord.DISTANCE_TOTAL
                    ),
                    timeRangeFilter = todayRange
                )
            )
        }.getOrNull()

        val steps    = aggregate?.get(StepsRecord.COUNT_TOTAL)
        val kcal     = aggregate?.get(ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL)?.inKilocalories
        val distance = aggregate?.get(DistanceRecord.DISTANCE_TOTAL)?.inKilometers

        // Sleep: session that ended after 3 AM today (last night)
        val sleepMin = runCatching {
            val sleepStart = LocalDate.now().minusDays(1).atTime(18, 0)
                .atZone(zone).toInstant()
            val sleepEnd   = LocalDate.now().atTime(12, 0)
                .atZone(zone).toInstant()
            val sleepRange = TimeRangeFilter.between(sleepStart, sleepEnd)

            val sessions = c.readRecords(
                ReadRecordsRequest(SleepSessionRecord::class, timeRangeFilter = sleepRange)
            ).records

            if (sessions.isEmpty()) null
            else {
                // Pick the longest session (main sleep)
                val longest = sessions.maxByOrNull {
                    ChronoUnit.MINUTES.between(it.startTime, it.endTime)
                }!!
                ChronoUnit.MINUTES.between(longest.startTime, longest.endTime).toInt()
            }
        }.getOrNull()

        return TodayHealthData(
            stepsToday           = steps,
            activeKcalToday      = kcal,
            distanceKmToday      = distance,
            sleepLastNightMinutes = sleepMin
        )
    }

    // ── Period aggregates (for Gemini analysis) ───────────────────────────────

    suspend fun getPeriodData(startInstant: Instant, endInstant: Instant): PeriodHealthData {
        val c = client ?: return PeriodHealthData()
        if (!hasAllPermissions()) return PeriodHealthData()

        val periodDays = ChronoUnit.DAYS.between(startInstant, endInstant).coerceAtLeast(1)
        val range      = TimeRangeFilter.between(startInstant, endInstant)

        val aggregate = runCatching {
            c.aggregate(
                AggregateRequest(
                    metrics = setOf(
                        StepsRecord.COUNT_TOTAL,
                        ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL,
                        DistanceRecord.DISTANCE_TOTAL
                    ),
                    timeRangeFilter = range
                )
            )
        }.getOrNull()

        val totalSteps    = aggregate?.get(StepsRecord.COUNT_TOTAL)
        val totalKcal     = aggregate?.get(ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL)?.inKilocalories
        val totalDistance = aggregate?.get(DistanceRecord.DISTANCE_TOTAL)?.inKilometers

        // Sleep: average nightly duration over the period
        val avgSleepMin = runCatching {
            val zone       = ZoneId.systemDefault()
            // Expand range slightly to catch sessions spanning midnight
            val sleepStart = startInstant.minus(12, ChronoUnit.HOURS)
            val sessions   = c.readRecords(
                ReadRecordsRequest(
                    SleepSessionRecord::class,
                    timeRangeFilter = TimeRangeFilter.between(sleepStart, endInstant)
                )
            ).records

            if (sessions.isEmpty()) null
            else {
                val totalSleepMin = sessions.sumOf {
                    ChronoUnit.MINUTES.between(it.startTime, it.endTime)
                }
                // Use number of unique nights to compute average
                val nights = sessions.map {
                    it.startTime.atZone(zone).toLocalDate()
                }.distinct().size.coerceAtLeast(1)

                (totalSleepMin / nights).toInt()
            }
        }.getOrNull()

        return PeriodHealthData(
            avgDailySteps        = totalSteps?.let { it / periodDays },
            avgDailyActiveKcal   = totalKcal?.let { it / periodDays },
            avgDailyDistanceKm   = totalDistance?.let { it / periodDays },
            avgNightlySleepMinutes = avgSleepMin
        )
    }
}
