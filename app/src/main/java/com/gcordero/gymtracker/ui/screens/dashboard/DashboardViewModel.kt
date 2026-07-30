package com.gcordero.gymtracker.ui.screens.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gcordero.gymtracker.data.repository.DashboardRepository
import com.gcordero.gymtracker.domain.model.BodyMetric
import com.gcordero.gymtracker.domain.model.Exercise
import com.gcordero.gymtracker.domain.model.MuscleGroups
import com.gcordero.gymtracker.domain.model.Routine
import com.gcordero.gymtracker.domain.model.SetRecord
import com.gcordero.gymtracker.domain.model.WorkoutSession
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Date

private val MUSCLE_DISPLAY_NAMES = mapOf(
    "back"       to "Espalda",
    "biceps"     to "Bíceps",
    "core"       to "Core / Abdomen",
    "quads"      to "Cuádriceps",
    "hamstrings" to "Isquiotibiales",
    "calves"     to "Gemelos",
    "glutes"     to "Glúteos",
    "shoulders"  to "Hombros",
    "chest"      to "Pecho",
    "triceps"    to "Tríceps"
)

// ── Regiones para la tarjeta de progreso por grupo muscular ───────────────────
private data class RegionDef(
    val id: String,
    val name: String,
    val muscles: Set<String>,                                    // muscle IDs internos
    val measurements: List<Pair<String, (BodyMetric) -> Double?>> // medidas de cinta asociadas
)

private val REGION_DEFS = listOf(
    RegionDef(
        "legs", "Piernas", setOf("quads", "hamstrings", "glutes", "calves"),
        listOf("Muslo" to BodyMetric::thighCm, "Pantorrilla" to BodyMetric::calfCm)
    ),
    RegionDef("back", "Espalda", setOf("back"), emptyList()),
    RegionDef(
        "chest", "Pecho", setOf("chest"),
        listOf("Pecho" to BodyMetric::chestCm)
    ),
    RegionDef("shoulders", "Hombros", setOf("shoulders"), emptyList()),
    RegionDef(
        "arms", "Brazos", setOf("biceps", "triceps"),
        listOf("Bíceps" to BodyMetric::bicepCm, "Antebrazo" to BodyMetric::forearmCm)
    ),
    RegionDef(
        "core", "Core", setOf("core"),
        listOf("Cintura" to BodyMetric::waistCm)
    )
)

// ── Ventanas de recuperación (horas) ──────────────────────────────────────────
private const val FATIGUE_HOURS = 24L               // trabajo directo muy reciente
private const val FULL_RECOVERY_HOURS = 48L         // trabajo directo
private const val SECONDARY_RECOVERY_HOURS = 24L    // trabajo indirecto
// Cuánto cuenta un músculo secundario respecto del principal, para el volumen.
private const val SECONDARY_MUSCLE_LOAD = 0.4

// Un set solo cuenta como entrenado si registró trabajo real. Al iniciar una
// sesión cada ejercicio arranca con una serie en cero que se guarda igual, así
// que sin este filtro un ejercicio saltado marcaría el músculo como fatigado.
private fun SetRecord.wasPerformed(): Boolean =
    reps > 0 || (durationSeconds ?: 0) > 0

/**
 * Regiones del mapa corporal que apunta la rutina de hoy (principales y
 * secundarias). Antes esto era una tabla fija por día de la semana copiada del
 * PDF original, así que cualquier usuario con otras rutinas veía "Hoy" en
 * músculos que no iba a entrenar.
 */
private fun todayMuscleIds(todayExercises: List<Exercise>): Set<String> =
    todayExercises.flatMap { ex -> listOf(ex.muscleGroup) + ex.secondaryMuscles }
        .mapNotNull { MuscleGroups.bodyMapId(it) }
        .toSet()

// Fallback static tips per day (used when there's not enough history)
private val FALLBACK_TIPS_BY_DOW = mapOf(
    Calendar.MONDAY to listOf(
        SmartTip("Jalón al Pecho",      "Sube 2.5 kg — completa todas las reps para seguir progresando",  TipType.WEIGHT),
        SmartTip("Curl Bíceps",         "Aumenta a 12 reps — si llegas fácil, es hora de progresar",      TipType.REPS),
        SmartTip("Remo Sentado",        "Añade 1 serie extra — el volumen en espalda consolida la fuerza", TipType.SETS)
    ),
    Calendar.TUESDAY to listOf(
        SmartTip("Prensa de Piernas",       "Sube 5 kg — la prensa admite cargas altas con buena técnica",    TipType.WEIGHT),
        SmartTip("Extensión de Cuádriceps", "Aumenta a 12 reps — cuádriceps responden bien al alto volumen",  TipType.REPS),
        SmartTip("Curl Femoral",            "Añade 1 serie — los isquios necesitan volumen para desarrollarse",TipType.SETS)
    ),
    Calendar.WEDNESDAY to listOf(
        SmartTip("Plancha Frontal",     "Extiende a 45 s — tu resistencia de core ha mejorado notablemente", TipType.WEIGHT),
        SmartTip("Dead Bug",            "Aumenta a 10 reps por lado — controla bien la espalda baja",        TipType.REPS),
        SmartTip("Crunch en Polea",     "Añade 1 serie extra — mayor volumen abdominal refuerza la postura",  TipType.SETS)
    ),
    Calendar.THURSDAY to listOf(
        SmartTip("Chest Press en Máquina",      "Sube 2.5 kg — pecho responde bien a la progresión de carga",     TipType.WEIGHT),
        SmartTip("Press de Hombros en Máquina", "Aumenta a 10 reps — hombros resistentes protegen el manguito",   TipType.REPS),
        SmartTip("Extensión de Tríceps",        "Añade 1 serie extra — tríceps necesitan volumen para crecer",     TipType.SETS)
    ),
    Calendar.FRIDAY to listOf(
        SmartTip("Prensa (Pies Altos)",  "Sube 5 kg — mayor carga en glúteos con buena ejecución",             TipType.WEIGHT),
        SmartTip("Hip Thrust",           "Aumenta a 12 reps — glúteos responden especialmente bien al volumen", TipType.REPS),
        SmartTip("Curl Femoral",         "Añade 1 serie — la excéntrica del curl femoral es muy efectiva",      TipType.SETS)
    )
)

class DashboardViewModel(
    private val repo: DashboardRepository = DashboardRepository(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) : ViewModel() {

    private val userId get() = auth.currentUser?.uid ?: "test_user"

    // ── Dashboard data state ──────────────────────────────────────────────────
    private val _uiState = MutableStateFlow(DashboardUiState())
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    init {
        loadDashboardData()
    }

    /**
     * Recarga silenciosa: mantiene en pantalla los datos actuales mientras llega
     * la respuesta, para no parpadear a spinner cada vez que se vuelve a Inicio.
     */
    fun refresh() = loadDashboardData(showSpinner = false)

    fun loadDashboardData(showSpinner: Boolean = true) {
        viewModelScope.launch {
            if (showSpinner) _uiState.value = _uiState.value.copy(isLoading = true)

            val now = Calendar.getInstance()
            val calDow = now.get(Calendar.DAY_OF_WEEK)  // Calendar.MONDAY = 2
            val routineDow = calDow - 1  // DataPopulator: 1=Mon … 5=Fri

            // 1. User name
            // Firestore puede tardar en crearse tras el primer login con Google,
            // usamos el displayName de Firebase Auth como fallback inmediato.
            val user = repo.getUser(userId)
            val userName = user?.name?.ifBlank { null }
                ?: auth.currentUser?.displayName?.ifBlank { null }
                ?: "Entrenador"

            // 2. Greeting
            val greeting = computeGreeting(now.get(Calendar.HOUR_OF_DAY))

            // 3. Sessions from last 28 days
            val since28 = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -28) }
            val since28Timestamp = Timestamp(since28.time)
            val recentSessions = repo.getRecentSessions(userId, since28Timestamp)

            // 4. Routines
            val routines = repo.getUserRoutines(userId)
            val todayRoutine = routines.firstOrNull { it.daysOfWeek.contains(routineDow) }

            // 5. All exercises (for muscleGroup mapping)
            val allRoutineIds = routines.map { it.id }.filter { it.isNotEmpty() }
            val allExercises = repo.getExercisesForRoutines(allRoutineIds)

            // 6. Exercises for today's routine (hero card)
            val todayExercises = if (todayRoutine != null) {
                allExercises.filter { it.routineId == todayRoutine.id }
                    .sortedBy { it.order }
            } else emptyList()

            // 7. Set records for all sessions
            val sessionIds = recentSessions.map { it.id }
            val allSetRecords = repo.getSetRecordsForSessions(sessionIds)

            // 7b. Body metrics (para tendencias de medidas por grupo muscular)
            val bodyMetrics = repo.getRecentBodyMetrics(userId)

            // 8. Compute everything
            val streak = computeStreak(recentSessions)
            val todayIdx = computeTodayIdx(calDow)
            val monday = getMondayOfCurrentWeek()

            val sessionsThisMonth = countSessionsThisMonth(recentSessions, now)
            val activeDaysThisWeek = countActiveDaysThisWeek(recentSessions, monday)
            val prsThisWeek = allSetRecords.count {
                it.isPersonalBest && it.timestamp.toDate() >= monday
            }

            val (weeklyBars, weeklyTotalKg, weeklyChangePercent) =
                computeWeeklyStats(recentSessions, calDow)

            val muscleGroups = computeMuscleData(
                sessions       = recentSessions,
                setRecords     = allSetRecords,
                exercises      = allExercises,
                todayMuscles   = todayMuscleIds(todayExercises)
            )

            val todayWorkout = buildTodayWorkout(calDow, todayRoutine, todayExercises)

            val smartTips = computeSmartTips(
                allSetRecords  = allSetRecords,
                sessions       = recentSessions,
                todayExercises = todayExercises.map { it.name },
                fallbackDow    = calDow
            )

            val regionProgress = computeRegionProgress(
                sessions    = recentSessions,
                setRecords  = allSetRecords,
                exercises   = allExercises,
                bodyMetrics = bodyMetrics
            )

            _uiState.value = DashboardUiState(
                isLoading           = false,
                userName            = userName,
                greeting            = greeting,
                streak              = streak,
                sessionsThisMonth   = sessionsThisMonth,
                prsThisWeek         = prsThisWeek,
                activeDaysThisWeek  = activeDaysThisWeek,
                activeDaysTarget    = 5,
                weeklyBarHeights    = weeklyBars,
                todayIdx            = todayIdx,
                weeklyTotalKg       = weeklyTotalKg,
                weeklyChangePercent = weeklyChangePercent,
                muscleGroups        = muscleGroups,
                todayWorkout        = todayWorkout,
                smartTips           = smartTips,
                regionProgress      = regionProgress
            )
        }
    }

    // ── Computation helpers ───────────────────────────────────────────────────

    private fun computeGreeting(hour: Int): String = when {
        hour < 12 -> "Buenos días"
        hour < 19 -> "Buenas tardes"
        else      -> "Buenas noches"
    }

    /**
     * Counts how many consecutive days ending today (or yesterday) had at least
     * one session. Walks backwards day by day.
     */
    private fun computeStreak(sessions: List<WorkoutSession>): Int {
        if (sessions.isEmpty()) return 0
        val sessionDays = sessions
            .map { stripToDate(it.startTime.toDate()) }
            .toSortedSet(reverseOrder())

        val today = stripToDate(Date())
        var current = today
        var streak = 0

        // Allow the streak to start from today or yesterday
        if (!sessionDays.contains(current)) {
            val yesterday = addDays(current, -1)
            if (!sessionDays.contains(yesterday)) return 0
            current = yesterday
        }

        while (sessionDays.contains(current)) {
            streak++
            current = addDays(current, -1)
        }
        return streak
    }

    /**
     * Returns a triple: (7-bar normalized heights, this-week total kg, % change vs last week)
     * Bars are indexed 0=Monday … 6=Sunday.
     */
    private fun computeWeeklyStats(
        sessions: List<WorkoutSession>,
        calDow: Int
    ): Triple<List<Float>, Double, Double?> {
        val monday = getMondayOfCurrentWeek()
        val lastMonday = addDays(monday, -7)

        // Volume per day index (0=Mon … 6=Sun)
        val volumeByDay = MutableList(7) { 0.0 }
        var thisWeekTotal = 0.0
        var lastWeekTotal = 0.0

        for (session in sessions) {
            val sessionDate = session.startTime.toDate()
            val sessionDow = Calendar.getInstance().apply { time = sessionDate }.get(Calendar.DAY_OF_WEEK)
            val dayIdx = (sessionDow - Calendar.MONDAY + 7) % 7  // 0=Mon … 6=Sun

            when {
                sessionDate >= monday -> {
                    volumeByDay[dayIdx] += session.totalWeightLifted
                    thisWeekTotal += session.totalWeightLifted
                }
                sessionDate >= lastMonday -> {
                    lastWeekTotal += session.totalWeightLifted
                }
            }
        }

        val max = volumeByDay.maxOrNull()?.takeIf { it > 0.0 } ?: 1.0
        val normalized = volumeByDay.mapIndexed { i, v ->
            val todayDayIdx = computeTodayIdx(calDow)
            if (i == todayDayIdx && v == 0.0) 0f  // today with no session → 0
            else (v / max).toFloat()
        }

        val changePercent = if (lastWeekTotal > 0)
            (thisWeekTotal - lastWeekTotal) / lastWeekTotal * 100.0
        else null

        return Triple(normalized, thisWeekTotal, changePercent)
    }

    /** 0 = Monday, 1 = Tuesday, … 6 = Sunday */
    private fun computeTodayIdx(calDow: Int): Int = (calDow - Calendar.MONDAY + 7) % 7

    private fun countSessionsThisMonth(
        sessions: List<WorkoutSession>,
        now: Calendar
    ): Int {
        val firstOfMonth = Calendar.getInstance().apply {
            set(now.get(Calendar.YEAR), now.get(Calendar.MONTH), 1, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.time
        return sessions.count { it.startTime.toDate() >= firstOfMonth }
    }

    private fun countActiveDaysThisWeek(
        sessions: List<WorkoutSession>,
        monday: Date
    ): Int {
        return sessions
            .filter { it.startTime.toDate() >= monday }
            .map { stripToDate(it.startTime.toDate()) }
            .distinct()
            .size
    }

    /**
     * Regiones del mapa corporal que trabaja un set, con su peso de carga.
     *
     * El grupo principal se lee del campo denormalizado en el propio [SetRecord]
     * (con fallback por nombre para documentos anteriores a esa denormalización),
     * y los músculos secundarios del ejercicio suman con carga reducida: un
     * remo trabaja bíceps, pero no los fatiga como un curl directo.
     */
    private fun muscleLoadOf(
        set: SetRecord,
        exerciseByName: Map<String, Exercise>
    ): Map<String, Double> {
        val exercise = exerciseByName[set.exerciseName]
        val primaryId = MuscleGroups.bodyMapId(set.muscleGroup)
            ?: MuscleGroups.bodyMapId(exercise?.muscleGroup)
        val secondaryIds = (set.secondaryMuscles.ifEmpty { exercise?.secondaryMuscles.orEmpty() })
            .mapNotNull { MuscleGroups.bodyMapId(it) }
            .filter { it != primaryId }
            .distinct()

        val load = mutableMapOf<String, Double>()
        primaryId?.let { load[it] = 1.0 }
        secondaryIds.forEach { load.putIfAbsent(it, SECONDARY_MUSCLE_LOAD) }
        return load
    }

    private fun computeMuscleData(
        sessions: List<WorkoutSession>,
        setRecords: List<SetRecord>,
        exercises: List<Exercise>,
        todayMuscles: Set<String>
    ): Map<String, MuscleGroup> {
        val nowMs = System.currentTimeMillis()
        val weekMs = 7 * 24 * 60_000L * 60

        // Fallback para sets antiguos sin muscleGroup denormalizado, y origen de
        // los músculos secundarios cuando el set tampoco los trae.
        val exerciseByName: Map<String, Exercise> = exercises.associateBy { it.name }

        // Build sessionId → startTime map for quick lookup
        val sessionTimeMap: Map<String, Long> = sessions.associate {
            it.id to it.startTime.toDate().time
        }

        // Última vez que se entrenó cada músculo, separando trabajo directo de
        // trabajo indirecto: los secundarios se recuperan bastante antes.
        val lastPrimaryMs = mutableMapOf<String, Long>()
        val lastSecondaryMs = mutableMapOf<String, Long>()
        // Compute volumes per muscle per week (4 buckets, 0=oldest, 3=this week)
        val weeklyVolumes = mutableMapOf<String, MutableList<Int>>()

        for (setRecord in setRecords) {
            if (!setRecord.wasPerformed()) continue
            val sessionMs = sessionTimeMap[setRecord.sessionId] ?: continue

            for ((muscleId, load) in muscleLoadOf(setRecord, exerciseByName)) {
                val target = if (load >= 1.0) lastPrimaryMs else lastSecondaryMs
                if (sessionMs > (target[muscleId] ?: 0L)) target[muscleId] = sessionMs

                // Weekly volume bucket
                val weeksAgo = ((nowMs - sessionMs) / weekMs).toInt()
                if (weeksAgo < 4) {
                    val bucketIdx = 3 - weeksAgo  // 0=3 weeks ago … 3=this week
                    val vol = weeklyVolumes.getOrPut(muscleId) { mutableListOf(0, 0, 0, 0) }
                    vol[bucketIdx] += (setRecord.weight * setRecord.reps * load).toInt()
                }
            }
        }

        return MUSCLE_DISPLAY_NAMES.map { (muscleId, displayName) ->
            val primaryMs = lastPrimaryMs[muscleId]
            val secondaryMs = lastSecondaryMs[muscleId]
            val primaryHoursAgo = primaryMs?.let { (nowMs - it) / 3_600_000L }
            val secondaryHoursAgo = secondaryMs?.let { (nowMs - it) / 3_600_000L }

            // Horas restantes hasta la recuperación completa según el trabajo que
            // se le dio: 48 h tras trabajo directo, 24 h tras trabajo indirecto.
            val hoursToFullRecovery = maxOf(
                primaryHoursAgo?.let { FULL_RECOVERY_HOURS - it } ?: 0L,
                secondaryHoursAgo?.let { SECONDARY_RECOVERY_HOURS - it } ?: 0L
            )
            val hoursSinceDirectWork = primaryHoursAgo

            val status = when {
                hoursSinceDirectWork != null && hoursSinceDirectWork < FATIGUE_HOURS ->
                    MuscleStatus.FATIGUED
                todayMuscles.contains(muscleId) -> MuscleStatus.TODAY
                hoursToFullRecovery <= 0L       -> MuscleStatus.READY
                else                            -> MuscleStatus.RECOVERING
            }

            val restInfo = when (status) {
                MuscleStatus.TODAY      -> "Objetivo de hoy — músculos frescos"
                MuscleStatus.READY      -> "Totalmente recuperado"
                MuscleStatus.RECOVERING -> "${hoursToFullRecovery}h para recuperación completa"
                MuscleStatus.FATIGUED   ->
                    "Entrena en ~${FATIGUE_HOURS - (hoursSinceDirectWork ?: 0)}h — no recomendado hoy"
            }

            muscleId to MuscleGroup(
                id       = muscleId,
                name     = displayName,
                status   = status,
                restInfo = restInfo,
                volumes  = weeklyVolumes[muscleId]?.toList() ?: listOf(0, 0, 0, 0)
            )
        }.toMap()
    }

    private fun buildTodayWorkout(
        calDow: Int,
        routine: Routine?,
        exercises: List<Exercise>
    ): TodayWorkout? {
        if (routine == null) return null
        val dayNames = mapOf(
            Calendar.MONDAY    to "LUNES",
            Calendar.TUESDAY   to "MARTES",
            Calendar.WEDNESDAY to "MIÉRCOLES",
            Calendar.THURSDAY  to "JUEVES",
            Calendar.FRIDAY    to "VIERNES"
        )
        val dayTag = "${dayNames[calDow] ?: "HOY"} · HOY"
        val exerciseNames = exercises.map { it.name }
        val shown = exerciseNames.take(3)
        val extra = maxOf(0, exerciseNames.size - 3)
        // Estimate 7 min per exercise on average
        val estimatedMin = (exercises.size * 7).coerceAtLeast(30)

        return TodayWorkout(
            routineId        = routine.id,
            dayTag           = dayTag,
            routineName      = routine.name,
            exercises        = shown,
            extraCount       = extra,
            estimatedMinutes = estimatedMin
        )
    }

    private fun computeSmartTips(
        allSetRecords: List<SetRecord>,
        sessions: List<WorkoutSession>,
        todayExercises: List<String>,
        fallbackDow: Int
    ): List<SmartTip> {
        if (todayExercises.isEmpty()) return emptyList()

        // Build sessionId → date map
        val sessionDateMap = sessions.associate { it.id to it.startTime.toDate() }

        val tips = mutableListOf<SmartTip>()

        for (exerciseName in todayExercises) {
            if (tips.size >= 3) break

            // Get all set records for this exercise, grouped by session, sorted by date desc
            val bySession = allSetRecords
                .filter { it.exerciseName == exerciseName }
                .groupBy { it.sessionId }
                .entries
                .mapNotNull { (sid, sets) ->
                    val date = sessionDateMap[sid] ?: return@mapNotNull null
                    date to sets
                }
                .sortedByDescending { it.first }

            if (bySession.size < 2) continue  // Need at least 2 sessions to compare

            val lastSets  = bySession[0].second
            val prevSets  = bySession[1].second

            val lastMaxWeight = lastSets.maxOf { it.weight }
            val prevMaxWeight = prevSets.maxOf { it.weight }
            val lastAvgReps   = lastSets.map { it.reps }.average()

            val tip = when {
                // Weight progressed in last session
                lastMaxWeight > prevMaxWeight -> SmartTip(
                    exercise = exerciseName,
                    message  = "Subiste ${(lastMaxWeight - prevMaxWeight).toInt()} kg en la última sesión — ¡sigue así!",
                    type     = TipType.WEIGHT
                )
                // Same weight for 2+ sessions AND reps are good → suggest progress
                bySession.size >= 3 &&
                bySession[2].second.maxOf { it.weight } == lastMaxWeight &&
                lastAvgReps >= 10.0 -> SmartTip(
                    exercise = exerciseName,
                    message  = "Llevas 3 sesiones con ${lastMaxWeight.toInt()} kg — intenta subir 2.5 kg hoy",
                    type     = TipType.WEIGHT
                )
                // High reps → suggest more reps or a set
                lastAvgReps >= 12.0 -> SmartTip(
                    exercise = exerciseName,
                    message  = "Promedio ${lastAvgReps.toInt()} reps — considera subir peso o añadir una serie",
                    type     = TipType.REPS
                )
                else -> null
            }
            tip?.let { tips.add(it) }
        }

        return if (tips.isNotEmpty()) tips
        else FALLBACK_TIPS_BY_DOW[fallbackDow] ?: emptyList()
    }

    // ── Progreso por grupo muscular ───────────────────────────────────────────

    /** Mejor marca de una sesión para un ejercicio, en una métrica comparable. */
    private data class SessionScore(
        val score: Double,       // valor comparable entre sesiones (e1RM, segundos, km, reps)
        val detail: String,      // texto legible: "45 kg × 10", "70 s", "5.2 km"
        val metricLabel: String  // "fuerza estimada", "duración", "distancia", "reps"
    )

    /**
     * Puntúa la mejor marca de un conjunto de sets (una sesión de un ejercicio).
     * - CARDIO  → distancia total estimada
     * - TIMED   → duración máxima
     * - Peso corporal (weight = 0) → reps máximas
     * - STRENGTH → e1RM estimado con fórmula de Epley: peso × (1 + reps/30)
     */
    private fun scoreSession(sets: List<SetRecord>): SessionScore? {
        val cardio = sets.filter { it.speedKmh != null && (it.durationSeconds ?: 0) > 0 }
        if (cardio.isNotEmpty()) {
            val km = cardio.sumOf { it.distanceKm ?: 0.0 }
            if (km <= 0.0) return null
            val topSpeed = cardio.maxOf { it.speedKmh ?: 0.0 }
            return SessionScore(km, "%.1f km · %.1f km/h".format(km, topSpeed), "distancia")
        }
        val timed = sets.filter { it.speedKmh == null && (it.durationSeconds ?: 0) > 0 }
        if (timed.isNotEmpty()) {
            val best = timed.maxOf { it.durationSeconds!! }
            return SessionScore(best.toDouble(), "$best s", "duración")
        }
        val strength = sets.filter { it.reps > 0 }
        if (strength.isEmpty()) return null
        return if (strength.all { it.weight <= 0.0 }) {
            val best = strength.maxOf { it.reps }
            SessionScore(best.toDouble(), "$best reps", "reps")
        } else {
            val best = strength.maxByOrNull { it.weight * (1 + it.reps / 30.0) }!!
            val e1rm = best.weight * (1 + best.reps / 30.0)
            SessionScore(e1rm, "${formatKg(best.weight)} × ${best.reps}", "fuerza estimada")
        }
    }

    private fun formatKg(w: Double): String =
        if (w % 1.0 == 0.0) "${w.toInt()} kg" else "%.1f kg".format(w)

    private fun computeRegionProgress(
        sessions: List<WorkoutSession>,
        setRecords: List<SetRecord>,
        exercises: List<Exercise>,
        bodyMetrics: List<BodyMetric>   // más reciente primero
    ): List<MuscleRegionProgress> {
        val sessionDateMap = sessions.associate { it.id to it.startTime.toDate() }

        // Fallback para sets antiguos sin muscleGroup denormalizado
        val exerciseNameToMuscleId: Map<String, String> = exercises
            .mapNotNull { ex ->
                val mid = MuscleGroups.bodyMapId(ex.muscleGroup) ?: return@mapNotNull null
                ex.name to mid
            }
            .toMap()

        // El progreso se atribuye solo al músculo principal: un remo no es un
        // dato de progreso de bíceps aunque los trabaje de forma secundaria.
        fun muscleIdOf(set: SetRecord): String? =
            MuscleGroups.bodyMapId(set.muscleGroup) ?: exerciseNameToMuscleId[set.exerciseName]

        // Solo sets con trabajo real (descarta placeholders en cero)
        val performedSets = setRecords.filter { it.wasPerformed() }

        return REGION_DEFS.map { def ->
            val regionSets = performedSets.filter { muscleIdOf(it) in def.muscles }
            val sessionsCount = regionSets.map { it.sessionId }.distinct()
                .count { sessionDateMap.containsKey(it) }

            // ── Progreso por ejercicio ────────────────────────────────────────
            val exerciseProgress = regionSets
                .groupBy { it.exerciseName }
                .mapNotNull { (name, sets) ->
                    buildExerciseProgress(name, sets, sessionDateMap)
                }
                .sortedWith(
                    compareBy(
                        { it.status != RegionTrend.STAGNANT },  // estancados primero
                        { -it.sessionsCount }
                    )
                )
                .take(4)

            // ── Medidas corporales asociadas ──────────────────────────────────
            val measurements = def.measurements.mapNotNull { (label, selector) ->
                val latest = bodyMetrics.firstOrNull { selector(it) != null } ?: return@mapNotNull null
                val oldest = bodyMetrics.lastOrNull { selector(it) != null }
                val latestVal = selector(latest)!!
                val delta = oldest
                    ?.takeIf { it.id != latest.id }
                    ?.let { latestVal - selector(it)!! }
                MeasurementTrend(label, latestVal, delta)
            }

            val trend = when {
                regionSets.isEmpty() -> RegionTrend.NO_DATA
                exerciseProgress.any { it.status == RegionTrend.STAGNANT } -> RegionTrend.STAGNANT
                exerciseProgress.any { it.status == RegionTrend.IMPROVING } -> RegionTrend.IMPROVING
                else -> RegionTrend.STABLE
            }

            val headline = when (trend) {
                RegionTrend.IMPROVING -> {
                    val best = exerciseProgress
                        .filter { it.status == RegionTrend.IMPROVING && it.changePercent != null }
                        .maxByOrNull { it.changePercent!! }
                    if (best != null) "+%.0f%% en %s".format(best.changePercent, best.name)
                    else "Mejorando este mes"
                }
                RegionTrend.STAGNANT -> {
                    val stuck = exerciseProgress.first { it.status == RegionTrend.STAGNANT }
                    "Sin mejora en ${stuck.name}"
                }
                RegionTrend.STABLE  -> "Progreso estable — sigue sumando sesiones"
                RegionTrend.NO_DATA -> "Sin entrenamientos en 4 semanas"
            }

            MuscleRegionProgress(
                id            = def.id,
                name          = def.name,
                trend         = trend,
                headline      = headline,
                sessionsCount = sessionsCount,
                exercises     = exerciseProgress,
                measurements  = measurements,
                suggestion    = exerciseProgress
                    .firstOrNull { it.status == RegionTrend.STAGNANT }
                    ?.suggestion
            )
        }
    }

    private fun buildExerciseProgress(
        name: String,
        sets: List<SetRecord>,
        sessionDateMap: Map<String, Date>
    ): ExerciseProgress? {
        // Una marca por sesión, ordenadas de más antigua a más reciente
        val bySession = sets.groupBy { it.sessionId }
            .mapNotNull { (sid, sessionSets) ->
                val date = sessionDateMap[sid] ?: return@mapNotNull null
                val score = scoreSession(sessionSets) ?: return@mapNotNull null
                Triple(date, score, sessionSets)
            }
            .sortedBy { it.first }
        if (bySession.isEmpty()) return null

        val first = bySession.first().second
        val last  = bySession.last().second

        val changePercent = if (bySession.size >= 2 && first.score > 0)
            (last.score - first.score) / first.score * 100.0
        else null

        // Estancado: 3+ sesiones y ninguna de las 2 últimas supera a la antepenúltima
        val recentScores = bySession.takeLast(3).map { it.second.score }
        val isStagnant = bySession.size >= 3 &&
            recentScores.drop(1).max() <= recentScores.first() * 1.005

        val status = when {
            isStagnant -> RegionTrend.STAGNANT
            changePercent != null && changePercent > 1.0 -> RegionTrend.IMPROVING
            else -> RegionTrend.STABLE
        }

        // Sugerencia según el RIR reportado en la última sesión
        val suggestion = if (isStagnant) {
            val lastRir = bySession.last().third.mapNotNull { it.rir }
                .takeIf { it.isNotEmpty() }?.average()
            when {
                lastRir != null && lastRir >= 3.0 ->
                    "$name: reportas RIR alto — te quedan reps en el tanque, intenta añadir 1-2 reps por serie"
                lastRir != null && lastRir <= 1.0 ->
                    "$name: llegas cerca del fallo sin mejorar — prueba una variante más difícil o revisa descanso y sueño"
                else ->
                    "$name: ${bySession.size} sesiones sin mejora — cambia el estímulo (más reps, variante más difícil o una serie extra)"
            }
        } else null

        return ExerciseProgress(
            name          = name,
            metricLabel   = last.metricLabel,
            firstDetail   = first.detail,
            lastDetail    = last.detail,
            changePercent = changePercent,
            sessionsCount = bySession.size,
            status        = status,
            suggestion    = suggestion
        )
    }

    // ── Date helpers ──────────────────────────────────────────────────────────

    private fun getMondayOfCurrentWeek(): Date {
        return Calendar.getInstance().apply {
            val daysFromMonday = (get(Calendar.DAY_OF_WEEK) - Calendar.MONDAY + 7) % 7
            add(Calendar.DAY_OF_MONTH, -daysFromMonday)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.time
    }

    private fun stripToDate(date: Date): Date {
        return Calendar.getInstance().apply {
            time = date
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.time
    }

    private fun addDays(date: Date, days: Int): Date {
        return Calendar.getInstance().apply {
            time = date
            add(Calendar.DAY_OF_MONTH, days)
        }.time
    }
}
