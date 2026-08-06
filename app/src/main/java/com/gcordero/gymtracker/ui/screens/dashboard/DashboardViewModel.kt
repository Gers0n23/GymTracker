package com.gcordero.gymtracker.ui.screens.dashboard

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import com.gcordero.gymtracker.data.repository.DashboardRepository
import com.gcordero.gymtracker.domain.model.BodyMetric
import com.gcordero.gymtracker.domain.model.Exercise
import com.gcordero.gymtracker.domain.model.ExerciseType
import com.gcordero.gymtracker.domain.model.MuscleGroups
import com.gcordero.gymtracker.domain.model.Routine
import com.gcordero.gymtracker.domain.model.SetRecord
import com.gcordero.gymtracker.domain.model.TrainingLevel
import com.gcordero.gymtracker.domain.model.WorkoutSession
import com.gcordero.gymtracker.domain.util.CORRELATION_REGIONS
import com.gcordero.gymtracker.domain.util.computeWeeklyStreak
import com.gcordero.gymtracker.domain.util.countsForVolume
import com.gcordero.gymtracker.domain.util.muscleLoadOf
import com.gcordero.gymtracker.domain.util.readiness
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

// ── Ventanas de recuperación (horas) ──────────────────────────────────────────
private const val FATIGUE_HOURS = 24L               // trabajo directo muy reciente
private const val FULL_RECOVERY_HOURS = 48L         // trabajo directo
private const val SECONDARY_RECOVERY_HOURS = 24L    // trabajo indirecto

// ── Ventanas de datos ─────────────────────────────────────────────────────────
/** Historial de sesiones que se carga: alcanza para una racha semanal larga. */
private const val STREAK_WINDOW_DAYS = 84
/**
 * Ventana de análisis. Los `set_records` solo se cargan para este rango: traer
 * 12 semanas de series multiplicaría las lecturas de Firestore sin mejorar las
 * señales, que se leen sobre 4 semanas.
 */
private const val ANALYSIS_WINDOW_DAYS = 28

/** Hora a partir de la cual un día de entrenamiento sin sesión cambia de tono. */
private const val LATE_HOUR = 20

/** Series semanales por grupo bajo las cuales se considera rezagado (ref. 10-20). */
private const val LAGGING_SERIES_THRESHOLD = 6.0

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

class DashboardViewModel(
    application: Application,
    private val repo: DashboardRepository = DashboardRepository(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) : AndroidViewModel(application) {

    private val userId get() = auth.currentUser?.uid ?: "test_user"

    private val prefs
        get() = getApplication<Application>()
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    // Mismo archivo y misma clave que `BodyMetricsViewModel` ("body_prefs_$userId" / "is_male"),
    // para que el cuerpo del mapa de recuperación coincida con el sexo biológico declarado en
    // el onboarding sin duplicar el dato en Firestore.
    private val bodyPrefs
        get() = getApplication<Application>()
            .getSharedPreferences("body_prefs_$userId", Context.MODE_PRIVATE)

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

    /**
     * "Moverlo a mañana": no es un descarte, es una acción real. Marca la rutina
     * de hoy como aplazada solo por hoy, así el hero pasa a descanso en vez de
     * quedarse toda la noche pidiendo un entrenamiento que ya no va a pasar.
     *
     * Se guarda en local a propósito: no toca `daysOfWeek` de la rutina, porque
     * un aplazamiento de un día no debe reescribir el plan del usuario.
     */
    fun deferTodayWorkout(routineId: String) {
        if (routineId.isBlank()) return
        prefs.edit().putLong(deferKey(routineId), stripToDate(Date()).time).apply()
        refresh()
    }

    private fun deferKey(routineId: String) = "deferred_$routineId"

    private fun isDeferredToday(routineId: String): Boolean =
        prefs.getLong(deferKey(routineId), 0L) == stripToDate(Date()).time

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
            val level = user?.trainingLevelEnum ?: TrainingLevel.INTERMEDIATE

            // 2. Greeting
            val greeting = computeGreeting(now.get(Calendar.HOUR_OF_DAY))

            // 3. Sesiones: 12 semanas para la racha, 4 para todo lo demás.
            val streakSince = addDays(Date(), -STREAK_WINDOW_DAYS)
            val allSessions = repo.getRecentSessions(userId, Timestamp(streakSince))
            val analysisSince = addDays(Date(), -ANALYSIS_WINDOW_DAYS)
            val recentSessions = allSessions.filter { it.startTime.toDate() >= analysisSince }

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

            // ── Sesión "efectiva" ─────────────────────────────────────────────
            // Abrir y cerrar una sesión no puede sumar racha ni adherencia: al
            // iniciar, cada ejercicio arranca con una serie en cero que se guarda
            // igual. Fuera de la ventana de análisis no hay series cargadas con
            // qué verificarlo, así que ahí se da por buena.
            val idsWithRealWork = allSetRecords
                .filter { it.countsForVolume() }
                .map { it.sessionId }
                .toSet()
            val isEffective: (WorkoutSession) -> Boolean = { s ->
                if (s.startTime.toDate() >= analysisSince) s.id in idsWithRealWork else true
            }

            // 8. Compute everything
            val goalSessions = routines.flatMap { it.daysOfWeek }.distinct().size
            val streak = computeWeeklyStreak(allSessions, goalSessions, isEffective)

            val (muscleGroups, becameReady) = computeMuscleData(
                sessions       = recentSessions,
                setRecords     = allSetRecords,
                exercises      = allExercises,
                todayMuscles   = todayMuscleIds(todayExercises)
            )

            val rolling = computeRollingVolume(recentSessions)

            val sessionDateMap = recentSessions.associate { it.id to it.startTime.toDate() }
            val exerciseProgress = computeExerciseProgressList(
                setRecords     = allSetRecords,
                sessionDateMap = sessionDateMap,
                exercises      = allExercises
            )

            val regionProgress = computeRegionProgress(
                progressByMuscle = exerciseProgress,
                setRecords       = allSetRecords,
                exercises        = allExercises,
                sessionDateMap   = sessionDateMap,
                bodyMetrics      = bodyMetrics
            )

            // Series efectivas por grupo, ventana rodante de 7 días. Se limita a
            // los músculos que el usuario sí programó entrenar: marcar "gemelos:
            // 0" a quien nunca los entrenó es ruido, no una señal.
            val plannedMuscles = allExercises
                .flatMap { listOf(it.muscleGroup) + it.secondaryMuscles }
                .mapNotNull { MuscleGroups.bodyMapId(it) }
                .toSet()
            val series7d = computeMuscleSeries(allSetRecords, sessionDateMap, allExercises, 7)
            val series14d = computeMuscleSeries(allSetRecords, sessionDateMap, allExercises, 14)

            val weekSummary = buildWeekSummary(
                streak          = streak,
                sessions        = recentSessions,
                isEffective     = isEffective,
                goalSessions    = goalSessions,
                series7d        = series7d,
                plannedMuscles  = plannedMuscles,
                progress        = exerciseProgress.map { it.second }
            )

            val trainedToday = allSessions.any {
                stripToDate(it.startTime.toDate()) == stripToDate(Date()) && isEffective(it)
            }
            val hasAnySession = allSessions.any(isEffective)
            val deferred = todayRoutine != null && isDeferredToday(todayRoutine.id)

            val heroState = when {
                !hasAnySession                         -> HeroState.ONBOARDING
                trainedToday                           -> HeroState.DONE
                todayRoutine == null || deferred       -> HeroState.REST
                now.get(Calendar.HOUR_OF_DAY) >= LATE_HOUR -> HeroState.TRAIN_LATE
                else                                   -> HeroState.TRAIN
            }

            val todayWorkout = buildTodayWorkout(
                calDow      = calDow,
                routine     = todayRoutine,
                exercises   = todayExercises,
                setRecords  = allSetRecords
            )

            val smartTip = computeSmartTip(
                allSetRecords  = allSetRecords,
                sessionDateMap = sessionDateMap,
                todayExercises = todayExercises.map { it.name }
            )

            val alert = computeDailyAlert(
                progress       = exerciseProgress.map { it.second },
                setRecords     = allSetRecords,
                sessionDateMap = sessionDateMap,
                sessions       = recentSessions,
                isEffective    = isEffective,
                series7d       = series7d,
                series14d      = series14d,
                plannedMuscles = plannedMuscles,
                level          = level
            )

            // Reutiliza las sesiones/mediciones ya cargadas arriba — sin queries nuevas.
            val showCorrelationBanner = readiness(recentSessions, bodyMetrics).isReady

            _uiState.value = DashboardUiState(
                isLoading           = false,
                userName            = userName,
                greeting            = greeting,
                streak              = streak,
                heroState           = heroState,
                todayWorkout        = todayWorkout,
                weekSummary         = weekSummary,
                dailyAlert          = alert,
                recoveryChange      = buildRecoveryChange(becameReady),
                weeklyBarHeights    = rolling.bars,
                weeklyDayLabels     = rolling.labels,
                weeklyTotalKg       = rolling.totalKg,
                weeklyChangePercent = rolling.changePercent,
                muscleGroups        = muscleGroups,
                smartTip            = smartTip,
                regionProgress      = regionProgress,
                showCorrelationBanner = showCorrelationBanner,
                isMale              = bodyPrefs.getBoolean("is_male", true)
            )
        }
    }

    // ── Computation helpers ───────────────────────────────────────────────────

    private fun computeGreeting(hour: Int): String = when {
        hour < 12 -> "Buenos días"
        hour < 19 -> "Buenas tardes"
        else      -> "Buenas noches"
    }

    private data class RollingVolume(
        val bars: List<Float>,
        val labels: List<String>,
        val totalKg: Double,
        val changePercent: Double?
    )

    /**
     * Volumen de los últimos 7 días **terminando hoy**, no de la semana
     * calendario. La versión anterior se reseteaba a vacío cada lunes, así que
     * la tarjeta mentía 1 de cada 7 días — y el propio título ya decía "últimos
     * 7 días". La fisiología no sabe qué día es lunes: el estímulo de un grupo
     * muscular vive 48-72 h y una ventana que se corta a las 00:00 del lunes
     * borra el jueves y viernes anteriores, que el mapa de recuperación sí sigue
     * contando. El índice 6 es siempre hoy.
     */
    private fun computeRollingVolume(sessions: List<WorkoutSession>): RollingVolume {
        val today = stripToDate(Date())
        val days = (0..6).map { addDays(today, it - 6) }
        val windowStart = days.first()
        val prevStart = addDays(windowStart, -7)

        val volumeByDay = MutableList(7) { 0.0 }
        var total = 0.0
        var prevTotal = 0.0

        for (session in sessions) {
            val day = stripToDate(session.startTime.toDate())
            when {
                day >= windowStart -> {
                    val idx = days.indexOfFirst { it == day }
                    if (idx >= 0) {
                        volumeByDay[idx] += session.totalWeightLifted
                        total += session.totalWeightLifted
                    }
                }
                day >= prevStart -> prevTotal += session.totalWeightLifted
            }
        }

        val max = volumeByDay.maxOrNull()?.takeIf { it > 0.0 } ?: 1.0
        val changePercent = if (prevTotal > 0) (total - prevTotal) / prevTotal * 100.0 else null

        return RollingVolume(
            bars          = volumeByDay.map { (it / max).toFloat() },
            labels        = days.map { dayInitial(it) },
            totalKg       = total,
            changePercent = changePercent
        )
    }

    private fun dayInitial(date: Date): String =
        when (Calendar.getInstance().apply { time = date }.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY    -> "L"
            Calendar.TUESDAY   -> "M"
            Calendar.WEDNESDAY -> "X"
            Calendar.THURSDAY  -> "J"
            Calendar.FRIDAY    -> "V"
            Calendar.SATURDAY  -> "S"
            else               -> "D"
        }

    /**
     * @return el mapa de grupos musculares y los que **terminaron de recuperarse
     * en las últimas 24 h**, que es el único dato del Dashboard que cambia solo,
     * sin que el usuario haga nada.
     */
    private fun computeMuscleData(
        sessions: List<WorkoutSession>,
        setRecords: List<SetRecord>,
        exercises: List<Exercise>,
        todayMuscles: Set<String>
    ): Pair<Map<String, MuscleGroup>, List<String>> {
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
            if (!setRecord.countsForVolume()) continue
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

        val becameReady = mutableListOf<String>()

        val groups = MUSCLE_DISPLAY_NAMES.map { (muscleId, displayName) ->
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

            // Cruzó el umbral de recuperación dentro de las últimas 24 h: eso es
            // lo que "cambió desde ayer" y hace que el día de descanso tenga algo
            // que mostrar. Solo cuenta si de verdad se entrenó ese músculo.
            if (primaryMs != null && hoursToFullRecovery in -24L..0L) {
                becameReady.add(displayName)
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

        return groups to becameReady
    }

    private fun buildRecoveryChange(becameReady: List<String>): String? = when {
        becameReady.isEmpty() -> null   // silencio antes que relleno
        becameReady.size == 1 -> "${becameReady[0]} terminó de recuperarse. Ya está listo."
        becameReady.size == 2 ->
            "${becameReady[0]} y ${becameReady[1].lowercase()} terminaron de recuperarse."
        else -> "${becameReady.size} grupos musculares terminaron de recuperarse."
    }

    // ── Hero ──────────────────────────────────────────────────────────────────

    private fun buildTodayWorkout(
        calDow: Int,
        routine: Routine?,
        exercises: List<Exercise>,
        setRecords: List<SetRecord>
    ): TodayWorkout? {
        if (routine == null) return null
        val dayNames = mapOf(
            Calendar.MONDAY    to "LUNES",
            Calendar.TUESDAY   to "MARTES",
            Calendar.WEDNESDAY to "MIÉRCOLES",
            Calendar.THURSDAY  to "JUEVES",
            Calendar.FRIDAY    to "VIERNES",
            Calendar.SATURDAY  to "SÁBADO",
            Calendar.SUNDAY    to "DOMINGO"
        )
        val dayTag = "${dayNames[calDow] ?: "HOY"} · HOY"
        val exerciseNames = exercises.map { it.name }
        val shown = exerciseNames.take(3)
        val extra = maxOf(0, exerciseNames.size - 3)

        return TodayWorkout(
            routineId        = routine.id,
            dayTag           = dayTag,
            routineName      = routine.name,
            exercises        = shown,
            extraCount       = extra,
            estimatedMinutes = estimateMinutes(exercises),
            firstSetHint     = buildFirstSetHint(exercises, setRecords)
        )
    }

    /**
     * Antes eran 7 min fijos por ejercicio, así que 4 ejercicios pesados con 180 s
     * de descanso "duraban" lo mismo que 4 accesorios con 60 s. Se estima con la
     * prescripción real (series × (descanso + trabajo)) + calentamiento.
     *
     * Dos huecos que hacían que esto subestimara sistemáticamente:
     * 1) CARDIO usaba un bloque fijo de 8 min sin mirar la duración real prescrita
     *    (ej. "Trotadora: 15–20 minutos" terminaba contando como si fueran 8).
     * 2) No sumaba nada por caminar a la máquina, ajustar peso/asiento o esperar
     *    turno entre un ejercicio y el siguiente — con 7-9 ejercicios por rutina
     *    eso son varios minutos reales que no existían en la cuenta.
     */
    private fun estimateMinutes(exercises: List<Exercise>): Int {
        if (exercises.isEmpty()) return 30
        val transitionSeconds = 60 // cambio de máquina/ajuste de peso entre ejercicios
        val seconds = exercises.sumOf { ex ->
            val sets = ex.targetSets.coerceAtLeast(1)
            transitionSeconds + when (ex.type) {
                ExerciseType.CARDIO -> ex.effectiveDurationSeconds ?: (15 * 60)
                ExerciseType.TIMED  -> sets * (ex.effectiveRestSeconds + (ex.effectiveDurationSeconds ?: 45))
                else                -> sets * (ex.effectiveRestSeconds + 40)
            }
        }
        return (seconds / 60 + 5).coerceAtLeast(15)
    }

    /**
     * La primera serie concreta, no el índice de la rutina: "7 ejercicios" es un
     * recordatorio, "arrancas con 45 kg × 10-12" es un punto de partida. Solo se
     * devuelve cuando hay algo real que decir — nunca se inventa una carga.
     */
    private fun buildFirstSetHint(exercises: List<Exercise>, setRecords: List<SetRecord>): String? {
        val first = exercises.firstOrNull() ?: return null
        val lastSet = setRecords
            .filter { it.exerciseName == first.name && it.countsForVolume() && !it.isWarmup }
            .maxByOrNull { it.timestamp.toDate() }

        val repRange = when {
            first.type != ExerciseType.STRENGTH -> null
            first.effectiveRepMin != null && first.effectiveRepMax != null ->
                "${first.effectiveRepMin}-${first.effectiveRepMax}"
            else -> null
        }

        return when {
            lastSet != null && lastSet.weight > 0 -> {
                val reps = repRange ?: "${lastSet.reps}"
                "Arrancas con ${first.name}: ${formatKg(lastSet.weight)} × $reps"
            }
            lastSet != null && (lastSet.durationSeconds ?: 0) > 0 ->
                "Arrancas con ${first.name}: ${lastSet.durationSeconds} s"
            repRange != null -> "Arrancas con ${first.name}: $repRange reps"
            else -> null
        }
    }

    // ── Tu semana ─────────────────────────────────────────────────────────────

    /**
     * Reemplaza a `StatsRow`. Adherencia (lo único que predice resultado a 12
     * semanas), dosis (series por grupo, no kilos) y resultado (tendencia de
     * fuerza). El tonelaje no está: cambia con el split, premia el día de piernas
     * y sube si haces más reps con menos peso.
     */
    private fun buildWeekSummary(
        streak: com.gcordero.gymtracker.domain.util.WeeklyStreak,
        sessions: List<WorkoutSession>,
        isEffective: (WorkoutSession) -> Boolean,
        goalSessions: Int,
        series7d: Map<String, Double>,
        plannedMuscles: Set<String>,
        progress: List<ExerciseProgress>
    ): WeekSummary {
        // Cumplimiento sobre 28 días móviles, no mes calendario: el día 1 del mes
        // marcaba 0 y era el mismo bug del lunes.
        val since = addDays(Date(), -ANALYSIS_WINDOW_DAYS)
        val daysTrained = sessions
            .filter { isEffective(it) && it.startTime.toDate() >= since }
            .map { stripToDate(it.startTime.toDate()) }
            .distinct()
            .size

        val target = goalSessions * 4
        val adherence = if (target > 0) (daysTrained * 100.0 / target).toInt() else null

        val tone = when {
            adherence == null -> MetricTone.NEUTRAL
            adherence >= 85   -> MetricTone.GOOD
            adherence >= 60   -> MetricTone.WARN
            else              -> MetricTone.BAD
        }
        val note = when (tone) {
            MetricTone.GOOD -> "A este ritmo vas a ver resultados."
            MetricTone.WARN -> "El plan pide un poco más de lo que te da la semana."
            // Ante baja adherencia se ajusta el plan a la vida, no al revés. Solo
            // se sugiere bajar si queda un número al que bajar.
            MetricTone.BAD  -> if (goalSessions >= 3)
                "Quizá el plan es muy ambicioso — prueba bajar a ${goalSessions - 1} días por semana."
            else
                "Un plan que cumples vale más que uno perfecto que abandonas."
            MetricTone.NEUTRAL -> "Programa tus días para medir cumplimiento."
        }

        val trackedSeries = series7d.filterKeys { it in plannedMuscles }
        val lagging = trackedSeries.minByOrNull { it.value }
            ?.let { MuscleSeries(MUSCLE_DISPLAY_NAMES[it.key] ?: it.key, it.value) }
        val leading = trackedSeries.maxByOrNull { it.value }
            ?.let { MuscleSeries(MUSCLE_DISPLAY_NAMES[it.key] ?: it.key, it.value) }

        // Solo ejercicios con al menos 2 sesiones comparables: contar los que solo
        // tienen una inflaría el denominador de "3 de 8 subiendo" con ejercicios
        // sobre los que todavía no se puede decir nada.
        val comparable = progress.filter { it.changePercent != null }
        val avgChange = comparable.map { it.changePercent!! }.averageOrNull()

        return WeekSummary(
            done             = streak.doneThisWeek,
            goal             = streak.goalSessions,
            required         = streak.requiredSessions,
            daysLeft         = streak.daysLeftInWeek,
            isMet            = streak.isCurrentWeekMet,
            adherencePercent = adherence,
            adherenceTone    = tone,
            adherenceNote    = note,
            lagging          = lagging,
            leading          = leading,
            strengthChangePercent = avgChange,
            strengthImproving = comparable.count { it.status == RegionTrend.IMPROVING },
            strengthTracked   = comparable.size,
            perfectWeeks      = streak.perfectWeeks
        )
    }

    private fun List<Double>.averageOrNull(): Double? = if (isEmpty()) null else average()

    /**
     * Series efectivas por grupo muscular en una ventana rodante.
     *
     * Series, no kilos: **el volumen semanal por grupo es lo que hace crecer un
     * músculo**, y un día de piernas siempre le gana en tonelaje a uno de brazos
     * sin que eso signifique nada. Los secundarios cuentan media serie — un remo
     * trabaja bíceps, pero no como un curl directo.
     */
    private fun computeMuscleSeries(
        setRecords: List<SetRecord>,
        sessionDateMap: Map<String, Date>,
        exercises: List<Exercise>,
        days: Int
    ): Map<String, Double> {
        val since = addDays(Date(), -days)
        val exerciseByName = exercises.associateBy { it.name }
        val result = mutableMapOf<String, Double>()

        for (set in setRecords) {
            if (!set.countsForVolume()) continue
            val date = sessionDateMap[set.sessionId] ?: continue
            if (date < since) continue
            for ((muscleId, load) in muscleLoadOf(set, exerciseByName)) {
                result[muscleId] = (result[muscleId] ?: 0.0) + if (load >= 1.0) 1.0 else 0.5
            }
        }
        return result
    }

    // ── Recomendación del día ─────────────────────────────────────────────────

    /**
     * Una sola recomendación, y solo si el historial la sostiene.
     *
     * Antes había una tabla fija por día de la semana (`FALLBACK_TIPS_BY_DOW`)
     * que se disparaba justo cuando **no** había historial, bajo el encabezado
     * "Según tu historial": le afirmaba a un usuario nuevo que "su resistencia de
     * core había mejorado notablemente" en un ejercicio que podía ni estar en su
     * rutina. Decir por qué no se sugiere nada es más creíble que sugerir mal.
     */
    private fun computeSmartTip(
        allSetRecords: List<SetRecord>,
        sessionDateMap: Map<String, Date>,
        todayExercises: List<String>
    ): SmartTip? {
        if (todayExercises.isEmpty()) return null

        // (prioridad, tip) — se queda la de mayor prioridad, no las tres primeras.
        val candidates = mutableListOf<Pair<Int, SmartTip>>()

        for (exerciseName in todayExercises) {
            val bySession = allSetRecords
                .filter { it.exerciseName == exerciseName && it.countsForVolume() }
                .groupBy { it.sessionId }
                .mapNotNull { (sid, sets) ->
                    val date = sessionDateMap[sid] ?: return@mapNotNull null
                    date to sets
                }
                .sortedByDescending { it.first }

            if (bySession.size < 2) continue

            val lastSets = bySession[0].second
            val lastMaxWeight = lastSets.maxOf { it.weight }
            val lastAvgReps = lastSets.map { it.reps }.filter { it > 0 }.averageOrNullInt()
                ?: continue

            when {
                // Mismo peso 3 sesiones seguidas y las reps ya están altas.
                bySession.size >= 3 &&
                    bySession[2].second.maxOf { it.weight } == lastMaxWeight &&
                    lastMaxWeight > 0 && lastAvgReps >= 10.0 ->
                    candidates += 3 to SmartTip(
                        exercise = exerciseName,
                        message  = "Llevas 3 sesiones con ${formatKg(lastMaxWeight)} — intenta subir 2.5 kg hoy",
                        type     = TipType.WEIGHT
                    )

                lastAvgReps >= 12.0 ->
                    candidates += 2 to SmartTip(
                        exercise = exerciseName,
                        message  = "Promedio ${lastAvgReps.toInt()} reps — considera subir peso o añadir una serie",
                        type     = TipType.REPS
                    )
            }
        }

        return candidates.maxByOrNull { it.first }?.second
    }

    private fun List<Int>.averageOrNullInt(): Double? = if (isEmpty()) null else average()

    // ── Alerta del día ────────────────────────────────────────────────────────

    /**
     * Máximo una alerta por día, la de mayor prioridad, con cooldown de 7 días por
     * tipo aunque la condición persista. Cuatro advertencias equivalen a ninguna
     * leída, y una alerta sin acción es solo ansiedad.
     *
     * Falta a propósito el desbalance empuje/tracción: `MovementPattern` solo
     * existe en el catálogo, no en `Exercise` ni en `SetRecord`, así que hoy no
     * es computable sin un join nuevo.
     */
    private fun computeDailyAlert(
        progress: List<ExerciseProgress>,
        setRecords: List<SetRecord>,
        sessionDateMap: Map<String, Date>,
        sessions: List<WorkoutSession>,
        isEffective: (WorkoutSession) -> Boolean,
        series7d: Map<String, Double>,
        series14d: Map<String, Double>,
        plannedMuscles: Set<String>,
        level: TrainingLevel
    ): DailyAlert? {
        val effectiveSessions = sessions.count(isEffective)
        val candidates = mutableListOf<DailyAlert>()

        // ── 1. Necesitas una semana ligera ────────────────────────────────────
        // El RIR del principiante es un dato poco fiable y envenenaría la señal,
        // así que esta alerta solo existe desde nivel intermedio.
        if (level != TrainingLevel.BEGINNER && effectiveSessions >= 8 && progress.size >= 4) {
            val stalled = progress.count { it.status != RegionTrend.IMPROVING }
            val rirSets = setRecords.filter { it.countsForVolume() && it.rir != null }
            val totalSets = setRecords.count { it.countsForVolume() }
            val coverage = if (totalSets > 0) rirSets.size.toDouble() / totalSets else 0.0
            // Con menos del 60% de las series con RIR reportado, la media miente.
            val avgRir = rirSets.mapNotNull { it.rir }.averageOrNullInt()

            if (stalled * 2 >= progress.size && coverage >= 0.6 && avgRir != null && avgRir <= 1.0) {
                candidates += DailyAlert(
                    AlertKind.DELOAD,
                    "Te vendría bien una semana ligera",
                    "Llevas varias sesiones llegando cerca del fallo sin que suban las cargas. " +
                        "Esta semana baja a 2 series por ejercicio con el mismo peso."
                )
            }
        }

        // ── 2. Grupo muscular rezagado ────────────────────────────────────────
        val lagging = plannedMuscles
            .map { it to (series7d[it] ?: 0.0) }
            .filter { (id, s7) ->
                s7 < LAGGING_SERIES_THRESHOLD &&
                    (series14d[id] ?: 0.0) / 2.0 < LAGGING_SERIES_THRESHOLD
            }
            .minByOrNull { it.second }

        if (lagging != null && effectiveSessions >= 4) {
            val name = MUSCLE_DISPLAY_NAMES[lagging.first] ?: lagging.first
            val series = lagging.second
            candidates += DailyAlert(
                AlertKind.LAGGING_MUSCLE,
                "$name se está quedando atrás",
                if (series <= 0.0)
                    "No registras series de $name en dos semanas, aunque está en tu rutina. " +
                        "Con 2 ejercicios a la semana alcanza para sostenerlo."
                else
                    "${formatSeries(series)} series esta semana. La referencia son 10 a 20 " +
                        "por grupo para que crezca."
            )
        }

        // ── 3. Caída de rendimiento ───────────────────────────────────────────
        // La app pregunta en vez de sentenciar: `sleepQuality` y `energyLevel` ya
        // existen en WorkoutSession y hasta ahora no alimentaban ninguna señal.
        progress.firstOrNull { it.status == RegionTrend.DECLINING }?.let { dropped ->
            candidates += DailyAlert(
                AlertKind.PERFORMANCE_DROP,
                "Bajó tu rendimiento en ${dropped.name}",
                "Dos sesiones seguidas por debajo de tu mejor marca del mes. " +
                    "¿Dormiste mal o comiste poco esta semana? Suele ser eso antes que el entrenamiento."
            )
        }

        // ── 4. Estancamiento por sub-estímulo ─────────────────────────────────
        if (level != TrainingLevel.BEGINNER) {
            progress.firstOrNull { p ->
                p.status == RegionTrend.STAGNANT && p.avgRir != null && p.avgRir >= 3.0
            }?.let { under ->
                candidates += DailyAlert(
                    AlertKind.UNDER_STIMULUS,
                    "Te sobran reps en ${under.name}",
                    "Reportas RIR alto y la carga no se mueve. Súbele 2.5 kg la próxima vez."
                )
            }
        }

        // Se muestra la de mayor prioridad que no esté en enfriamiento. Si la
        // primera está silenciada, pasa la siguiente — no se pierde el día.
        return candidates.firstOrNull { canShow(it.kind) }?.also { markShown(it.kind) }
    }

    /**
     * Cooldown de 7 días por tipo, aunque la condición persista. Se permite el
     * mismo día para que la alerta no desaparezca al refrescar la pantalla.
     */
    private fun canShow(kind: AlertKind): Boolean {
        val today = stripToDate(Date()).time
        val lastShown = prefs.getLong("alert_${kind.name}", 0L)
        val cooldownMs = 7L * 24 * 60 * 60 * 1000
        return lastShown == today || today - lastShown >= cooldownMs
    }

    private fun markShown(kind: AlertKind) {
        val today = stripToDate(Date()).time
        val key = "alert_${kind.name}"
        if (prefs.getLong(key, 0L) != today) prefs.edit().putLong(key, today).apply()
    }

    private fun formatSeries(s: Double): String =
        if (s % 1.0 == 0.0) "${s.toInt()}" else "%.1f".format(s)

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
     *
     * Epley pierde validez por encima de ~12 reps, así que el e1RM solo se calcula
     * sobre series en ese rango; si el ejercicio se entrena siempre en reps altas
     * se puntúa por volumen de la mejor serie, y la comparación entre sesiones se
     * bloquea si la métrica cambia (ver [buildExerciseProgress]).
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
        if (strength.all { it.weight <= 0.0 }) {
            val best = strength.maxOf { it.reps }
            return SessionScore(best.toDouble(), "$best reps", "reps")
        }
        val epleyRange = strength.filter { it.weight > 0.0 && it.reps <= 12 }
        if (epleyRange.isNotEmpty()) {
            val best = epleyRange.maxByOrNull { it.weight * (1 + it.reps / 30.0) }!!
            val e1rm = best.weight * (1 + best.reps / 30.0)
            return SessionScore(e1rm, "${formatKg(best.weight)} × ${best.reps}", "fuerza estimada")
        }
        val best = strength.maxByOrNull { it.weight * it.reps }!!
        return SessionScore(
            best.weight * best.reps,
            "${formatKg(best.weight)} × ${best.reps}",
            "volumen por serie"
        )
    }

    private fun formatKg(w: Double): String =
        if (w % 1.0 == 0.0) "${w.toInt()} kg" else "%.1f kg".format(w)

    /**
     * Progreso de cada ejercicio con su músculo principal, calculado una sola vez
     * y reutilizado por el resumen semanal, la alerta del día y las tarjetas por
     * región (que antes recortaban a 4 y dejaban fuera el resto).
     */
    private fun computeExerciseProgressList(
        setRecords: List<SetRecord>,
        sessionDateMap: Map<String, Date>,
        exercises: List<Exercise>
    ): List<Pair<String, ExerciseProgress>> {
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

        return setRecords
            .filter { it.countsForVolume() }
            .groupBy { it.exerciseName }
            .mapNotNull { (name, sets) ->
                val muscleId = sets.firstNotNullOfOrNull { muscleIdOf(it) } ?: return@mapNotNull null
                val progress = buildExerciseProgress(name, sets, sessionDateMap)
                    ?: return@mapNotNull null
                muscleId to progress
            }
    }

    private fun computeRegionProgress(
        progressByMuscle: List<Pair<String, ExerciseProgress>>,
        setRecords: List<SetRecord>,
        exercises: List<Exercise>,
        sessionDateMap: Map<String, Date>,
        bodyMetrics: List<BodyMetric>   // más reciente primero
    ): List<MuscleRegionProgress> {
        val exerciseNameToMuscleId: Map<String, String> = exercises
            .mapNotNull { ex ->
                val mid = MuscleGroups.bodyMapId(ex.muscleGroup) ?: return@mapNotNull null
                ex.name to mid
            }
            .toMap()

        fun muscleIdOf(set: SetRecord): String? =
            MuscleGroups.bodyMapId(set.muscleGroup) ?: exerciseNameToMuscleId[set.exerciseName]

        val performedSets = setRecords.filter { it.countsForVolume() }

        return CORRELATION_REGIONS.map { def ->
            val regionSets = performedSets.filter { muscleIdOf(it) in def.muscles }
            val sessionsCount = regionSets.map { it.sessionId }.distinct()
                .count { sessionDateMap.containsKey(it) }

            val exerciseProgress = progressByMuscle
                .filter { it.first in def.muscles }
                .map { it.second }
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
                exerciseProgress.any { it.status == RegionTrend.DECLINING } -> RegionTrend.DECLINING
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
                RegionTrend.DECLINING -> {
                    val worst = exerciseProgress.first { it.status == RegionTrend.DECLINING }
                    "Bajó el rendimiento en ${worst.name}"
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
                    .firstOrNull { it.suggestion != null }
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

        val scores = bySession.map { it.second }
        val first = scores.first()
        val last = scores.last()
        val n = scores.size

        // Media de las primeras contra media de las últimas, no primera-vs-última:
        // con el criterio anterior, un solo día malo arruinaba el porcentaje de
        // todo el mes.
        val baseCount = if (n >= 4) 2 else 1
        val recentCount = if (n >= 3) 2 else 1
        val baseline = scores.take(baseCount).map { it.score }.average()
        val recent = scores.takeLast(recentCount).map { it.score }.average()

        // Si el ejercicio cambió de métrica entre extremos (p. ej. pasó de reps
        // altas a rango de fuerza), los números no son comparables.
        val comparable = first.metricLabel == last.metricLabel
        val changePercent = if (n >= 2 && comparable && baseline > 0)
            (recent - baseline) / baseline * 100.0
        else null

        // Estancado: 3+ sesiones y ninguna de las 2 últimas supera a la antepenúltima
        val recentScores = scores.takeLast(3).map { it.score }
        val isStagnant = n >= 3 && comparable &&
            recentScores.drop(1).max() <= recentScores.first() * 1.005

        // Caída: las 2 últimas por debajo del 92% del mejor registro anterior.
        val isDeclining = n >= 3 && comparable && run {
            val previousBest = scores.dropLast(2).maxOf { it.score }
            previousBest > 0 && scores.takeLast(2).all { it.score < previousBest * 0.92 }
        }

        val status = when {
            isDeclining -> RegionTrend.DECLINING
            isStagnant  -> RegionTrend.STAGNANT
            changePercent != null && changePercent > 1.0 -> RegionTrend.IMPROVING
            else -> RegionTrend.STABLE
        }

        val avgRir = bySession.last().third.mapNotNull { it.rir }
            .takeIf { it.isNotEmpty() }?.average()

        val suggestion = when {
            isDeclining ->
                "$name: dos sesiones por debajo de tu mejor marca — revisa descanso, sueño y comida antes de tocar el entrenamiento"
            isStagnant && avgRir != null && avgRir >= 3.0 ->
                "$name: reportas RIR alto — te quedan reps en el tanque, intenta añadir 1-2 reps por serie"
            isStagnant && avgRir != null && avgRir <= 1.0 ->
                "$name: llegas cerca del fallo sin mejorar — prueba una variante más difícil o revisa descanso y sueño"
            isStagnant ->
                "$name: $n sesiones sin mejora — cambia el estímulo (más reps, variante más difícil o una serie extra)"
            else -> null
        }

        return ExerciseProgress(
            name          = name,
            metricLabel   = last.metricLabel,
            firstDetail   = first.detail,
            lastDetail    = last.detail,
            changePercent = changePercent,
            sessionsCount = n,
            status        = status,
            suggestion    = suggestion,
            avgRir        = avgRir
        )
    }

    // ── Date helpers ──────────────────────────────────────────────────────────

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

    companion object {
        private const val PREFS_NAME = "gymtracker_dashboard"

        val Factory: ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
                val application =
                    checkNotNull(extras[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY])
                return DashboardViewModel(application) as T
            }
        }
    }
}
