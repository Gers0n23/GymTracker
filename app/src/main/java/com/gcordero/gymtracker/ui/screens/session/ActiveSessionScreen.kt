package com.gcordero.gymtracker.ui.screens.session

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gcordero.gymtracker.domain.model.Exercise
import com.gcordero.gymtracker.domain.model.ExerciseType
import com.gcordero.gymtracker.domain.model.SetRecord
import com.gcordero.gymtracker.domain.model.TrainingLevel
import com.gcordero.gymtracker.domain.util.DeloadSignal
import com.gcordero.gymtracker.domain.util.ProgressionSuggestion
import com.gcordero.gymtracker.ui.components.GlassCard
import com.gcordero.gymtracker.ui.components.MusicControlBubble
import com.gcordero.gymtracker.ui.theme.AmberAccent
import com.gcordero.gymtracker.ui.theme.Background
import com.gcordero.gymtracker.ui.theme.Glass
import com.gcordero.gymtracker.ui.theme.GlassBorder
import com.gcordero.gymtracker.ui.theme.GreenAccent
import com.gcordero.gymtracker.ui.theme.Primary
import com.gcordero.gymtracker.ui.theme.PrimaryDim
import com.gcordero.gymtracker.ui.theme.PrimaryLight
import com.gcordero.gymtracker.ui.theme.RedAccent
import com.gcordero.gymtracker.ui.theme.Secondary
import com.gcordero.gymtracker.ui.theme.SpaceGrotesk
import com.gcordero.gymtracker.ui.theme.SurfaceModal
import com.gcordero.gymtracker.ui.theme.TextMuted
import com.gcordero.gymtracker.ui.theme.TextPrimary
import com.gcordero.gymtracker.ui.theme.TextSecondary
import com.gcordero.gymtracker.ui.theme.diagonalTexture

// Mapeo único de color por tipo de ejercicio, consistente en todo el archivo
// (selector pill, badge de tipo en la card de foco, etc).
private fun typeColor(type: ExerciseType): Color = when (type) {
    ExerciseType.STRENGTH -> Primary
    ExerciseType.TIMED -> AmberAccent
    ExerciseType.CARDIO -> Secondary
}

@Composable
fun TimerBadge(seconds: Int) {
    val mins = seconds / 60
    val secs = seconds % 60
    Box(
        modifier = Modifier
            .padding(end = 16.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(PrimaryDim)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Icon(Icons.Outlined.Timer, contentDescription = null, tint = PrimaryLight, modifier = Modifier.size(13.dp))
            Text(
                text = "%02d:%02d".format(mins, secs),
                color = PrimaryLight,
                fontFamily = SpaceGrotesk,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActiveSessionScreen(
    routineId: String,
    onFinish: () -> Unit,
    onAbandon: () -> Unit = {},
    viewModel: ActiveSessionViewModel = viewModel(factory = ActiveSessionViewModel.Factory)
) {
    val exercises by viewModel.exercises.collectAsState()
    val sets by viewModel.sets.collectAsState()
    val timerSeconds by viewModel.timerSeconds.collectAsState()
    val restTimer by viewModel.restTimerSeconds.collectAsState()
    val isResting by viewModel.isResting.collectAsState()
    val currentIndex by viewModel.currentExerciseIndex.collectAsState()
    val currentSetNum by viewModel.currentSetNumber.collectAsState()
    val routineName by viewModel.routineName.collectAsState()
    val isSessionSaved by viewModel.isSessionSaved.collectAsState()
    val restNextAction by viewModel.restNextAction.collectAsState()
    val restMessage by viewModel.restMessage.collectAsState()
    val isDraftRestored by viewModel.isDraftRestored.collectAsState()
    val restCompleted by viewModel.restCompleted.collectAsState()
    val trainingLevel by viewModel.trainingLevel.collectAsState()
    val progressionSuggestions by viewModel.progressionSuggestions.collectAsState()
    val deloadSignals by viewModel.deloadSignals.collectAsState()

    val currentExercise = exercises.getOrNull(currentIndex)

    // Roadmap §6: la sugerencia se calcula una vez por ejercicio, al entrar a él — nunca en
    // Rutinas ("su momento es ActiveSession", rediseno-rutinas.md §3).
    LaunchedEffect(currentExercise?.id) {
        currentExercise?.let { viewModel.ensureProgressionSuggestion(it) }
    }
    val currentExerciseSets = currentExercise?.let { sets[it.id] } ?: emptyList()
    val currentSet = currentExerciseSets.getOrNull(currentSetNum - 1)

    // Mantiene la pantalla encendida durante el descanso para no perder la cuenta atrás
    val view = LocalView.current
    DisposableEffect(isResting) {
        view.keepScreenOn = isResting
        onDispose { view.keepScreenOn = false }
    }

    // Al volver a la app (p. ej. desde YouTube), corta la alarma en loop aunque
    // el modal de "Continuar" siga pidiendo confirmación explícita
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.stopRestAlarmIfPlaying()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Diálogo de confirmación al presionar Atrás
    var showAbandonDialog by remember { mutableStateOf(false) }

    BackHandler(enabled = !isSessionSaved) {
        showAbandonDialog = true
    }

    if (showAbandonDialog) {
        AlertDialog(
            onDismissRequest = { showAbandonDialog = false },
            title = { Text("¿Abandonar entrenamiento?", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Si salís ahora, el entrenamiento no se guardará.",
                    color = TextSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showAbandonDialog = false
                        viewModel.abandonSession()
                        onAbandon()
                    }
                ) {
                    Text("Abandonar", color = RedAccent, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAbandonDialog = false }) {
                    Text("Continuar entrenamiento", color = PrimaryLight)
                }
            },
            containerColor = SurfaceModal,
            tonalElevation = 0.dp
        )
    }

    // Solicitar permiso de notificaciones (Android 13+)
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* no action needed — notification will fire if granted */ }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // La vibración y notificación se manejan directamente desde el ViewModel (funciona en background)
    // El LaunchedEffect ya no es necesario para esto.

    LaunchedEffect(routineId) {
        viewModel.startSession(routineId)
    }

    // Navegar al resumen solo cuando el guardado en Firestore esté completo
    LaunchedEffect(isSessionSaved) {
        if (isSessionSaved) {
            onFinish()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(routineName, fontSize = 10.sp, color = TextSecondary)
                            Text(
                                "Sesión Activa",
                                fontFamily = SpaceGrotesk,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            )
                        }
                    },
                    actions = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TimerBadge(seconds = timerSeconds)
                            Button(
                                onClick = { viewModel.finishSession(routineId) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = RedAccent,
                                    disabledContainerColor = RedAccent.copy(alpha = 0.5f)
                                ),
                                enabled = !isSessionSaved,
                                modifier = Modifier.padding(end = 16.dp).height(32.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                if (isSessionSaved) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(14.dp),
                                        color = Color.White,
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Text("FINALIZAR", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                }
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
                )
            },
            containerColor = MaterialTheme.colorScheme.background
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Exercise Selector Card (altura fija)
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    padding = 10.dp
                ) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        exercises.forEachIndexed { index, ex ->
                            val currentSets = sets[ex.id] ?: emptyList()
                            val isDone = currentSets.isNotEmpty() && index != currentIndex
                            val isActive = index == currentIndex
                            ExerciseSelectorPill(
                                name = ex.name,
                                isActive = isActive,
                                isDone = isDone,
                                onClick = { viewModel.selectExercise(index) }
                            )
                        }
                    }
                }

                if (currentExercise != null) {
                    val targetSets = currentExercise.targetSets.coerceAtLeast(1)
                    val totalSets = maxOf(currentExerciseSets.size, currentSetNum, targetSets)
                    val previousSetRecord = currentExerciseSets.getOrNull(currentSetNum - 2)
                    val isLastExercise = currentIndex == exercises.size - 1
                    // Tarjeta principal ocupa todo el espacio restante
                    ActiveExerciseFocusCard(
                        exercise = currentExercise,
                        setNumber = currentSetNum,
                        totalSets = totalSets,
                        actualSetsCount = currentExerciseSets.size,
                        currentSetRecord = currentSet,
                        previousSetRecord = previousSetRecord,
                        isLastExercise = isLastExercise,
                        trainingLevel = trainingLevel,
                        progressionSuggestion = progressionSuggestions[currentExercise.id],
                        deloadSignal = deloadSignals[currentExercise.id],
                        modifier = Modifier.weight(1f),
                        onSelectSet = { viewModel.selectSet(it) },
                        onReturnToLatest = { viewModel.returnToLatestSet() },
                        onUpdateStrengthSet = { weight, reps, rir ->
                            viewModel.updateSet(currentExercise.id, currentSetNum - 1, weight, reps, rir)
                        },
                        onUpdateTimedSet = { durationSeconds ->
                            viewModel.updateTimedSet(currentExercise.id, currentSetNum - 1, durationSeconds)
                        },
                        onUpdateCardioSet = { speedKmh, inclinePercent, durationSeconds ->
                            viewModel.updateCardioSet(currentExercise.id, currentSetNum - 1, speedKmh, inclinePercent, durationSeconds)
                        },
                        onReady = { viewModel.startRestTimer() },
                        onFinishExercise = { viewModel.nextExercise() },
                        onFinishSession = { viewModel.finishSession(routineId) }
                    )
                }
            }
        }

        // Rest Overlay
        if (isResting) {
            val nextExercise = exercises.getOrNull(currentIndex + 1)
            RestOverlay(
                secondsLeft = restTimer,
                restCompleted = restCompleted,
                onContinue = { viewModel.confirmRestComplete() },
                onSkip = { viewModel.skipRest() },
                onAdjustTime = { delta -> viewModel.adjustRestTime(delta) },
                nextSetInfo = when (currentExercise?.type) {
                    ExerciseType.TIMED -> "Serie ${currentSetNum + 1} • ${currentSet?.durationSeconds ?: 0}s"
                    ExerciseType.CARDIO -> currentExercise.name
                    else -> "Serie ${currentSetNum + 1} • ${currentSet?.weight ?: 0}kg"
                },
                restNextAction = restNextAction,
                onToggleNextAction = { viewModel.setRestNextAction(it) },
                restMessage = restMessage,
                nextExerciseName = nextExercise?.name ?: "",
                nextExerciseMediaUrl = nextExercise?.mediaUrl ?: ""
            )
        }

        // Burbuja de control de música: flota sobre todo (incluso el descanso) y solo
        // aparece mientras algo esté sonando.
        MusicControlBubble(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 6.dp)
        )
    }
}

@Composable
fun ExerciseSelectorPill(
    name: String,
    isActive: Boolean,
    isDone: Boolean,
    onClick: () -> Unit
) {
    val bgColor = when {
        isActive -> Primary.copy(alpha = 0.1f)
        isDone -> GreenAccent.copy(alpha = 0.05f)
        else -> Glass
    }
    val borderColor = when {
        isActive -> Primary
        isDone -> GreenAccent.copy(alpha = 0.4f)
        else -> GlassBorder
    }
    val textColor = when {
        isActive -> TextPrimary
        isDone -> GreenAccent.copy(alpha = 0.7f)
        else -> TextMuted
    }

    Box(
        modifier = Modifier
            .width(100.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(vertical = 10.dp, horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = name,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = textColor,
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

/** Sugerencia del motor de progresión RIR (roadmap §6) — color según qué tan accionable es. */
@Composable
private fun ProgressionSuggestionBanner(suggestion: ProgressionSuggestion) {
    val accent = when (suggestion) {
        is ProgressionSuggestion.IncreaseWeight -> GreenAccent
        is ProgressionSuggestion.IncreaseReps -> PrimaryLight
        is ProgressionSuggestion.HoldWeight -> TextSecondary
        is ProgressionSuggestion.NoHistory, is ProgressionSuggestion.TooFewSessions -> TextMuted
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(accent.copy(alpha = 0.08f))
            .border(1.dp, accent.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(Icons.Outlined.Lightbulb, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
        Text(suggestion.message, fontSize = 12.sp, color = TextSecondary, lineHeight = 16.sp)
    }
}

/** Señal de descarga (roadmap §6) — siempre ámbar, es una advertencia, no una sugerencia de carga. */
@Composable
private fun DeloadSignalBanner(signal: DeloadSignal) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(AmberAccent.copy(alpha = 0.1f))
            .border(1.dp, AmberAccent.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(Icons.Outlined.Lightbulb, contentDescription = null, tint = AmberAccent, modifier = Modifier.size(16.dp))
        Text(signal.message, fontSize = 12.sp, color = TextSecondary, lineHeight = 16.sp)
    }
}

@Composable
fun ActiveExerciseFocusCard(
    exercise: Exercise,
    setNumber: Int,
    totalSets: Int,
    actualSetsCount: Int,
    currentSetRecord: SetRecord?,
    previousSetRecord: SetRecord? = null,
    isLastExercise: Boolean = false,
    trainingLevel: TrainingLevel = TrainingLevel.INTERMEDIATE,
    progressionSuggestion: ProgressionSuggestion? = null,
    deloadSignal: DeloadSignal? = null,
    modifier: Modifier = Modifier,
    onSelectSet: (Int) -> Unit = {},
    onReturnToLatest: () -> Unit = {},
    onUpdateStrengthSet: (weight: Double, reps: Int, rir: Int?) -> Unit = { _, _, _ -> },
    onUpdateTimedSet: (durationSeconds: Int) -> Unit = { _ -> },
    onUpdateCardioSet: (speedKmh: Double, inclinePercent: Double, durationSeconds: Int) -> Unit = { _, _, _ -> },
    onReady: () -> Unit,
    onFinishExercise: () -> Unit,
    onFinishSession: () -> Unit = {}
) {
    val context = LocalContext.current
    val exerciseType = exercise.type
    val targetSets = exercise.targetSets.coerceAtLeast(1)
    val isEditingPastSet = setNumber < actualSetsCount

    // ---- Estado para STRENGTH ----
    val initialWeight = currentSetRecord?.weight?.takeIf { it > 0 }
        ?: previousSetRecord?.weight?.takeIf { it > 0 } ?: 0.0
    val initialReps = currentSetRecord?.reps?.takeIf { it > 0 }
        ?: previousSetRecord?.reps?.takeIf { it > 0 } ?: 0
    var weightText by remember(exercise.id, setNumber) {
        mutableStateOf(if (initialWeight > 0) initialWeight.toString() else "")
    }
    var repsText by remember(exercise.id, setNumber) {
        mutableStateOf(if (initialReps > 0) initialReps.toString() else "")
    }
    // Roadmap §6 / rediseno-rutinas.md §4: RIR oculto para BEGINNER — piden dato que no saben
    // estimar todavía y eso envenenaría el propio motor de progresión.
    var rir by remember(exercise.id, setNumber) {
        mutableStateOf(if (trainingLevel == TrainingLevel.BEGINNER) null else (currentSetRecord?.rir ?: 2))
    }

    // ---- Estado para TIMED ----
    val initialDuration = currentSetRecord?.durationSeconds
        ?: previousSetRecord?.durationSeconds ?: 0
    var durationText by remember(exercise.id, setNumber) {
        mutableStateOf(if (initialDuration > 0) initialDuration.toString() else "")
    }

    // ---- Estado para CARDIO ----
    val initialSpeed = currentSetRecord?.speedKmh ?: previousSetRecord?.speedKmh ?: 0.0
    val initialIncline = currentSetRecord?.inclinePercent ?: previousSetRecord?.inclinePercent ?: 0.0
    val initialCardioDuration = currentSetRecord?.durationSeconds ?: previousSetRecord?.durationSeconds ?: 0
    var speedText by remember(exercise.id, setNumber) {
        mutableStateOf(if (initialSpeed > 0) initialSpeed.toString() else "")
    }
    var inclineText by remember(exercise.id, setNumber) {
        mutableStateOf(if (initialIncline > 0) initialIncline.toString() else "")
    }
    var cardioDurationText by remember(exercise.id, setNumber) {
        mutableStateOf(if (initialCardioDuration > 0) initialCardioDuration.toString() else "")
    }

    var showTips by remember(exercise.id) { mutableStateOf(false) }

    GlassCard(modifier = modifier.fillMaxWidth(), padding = 0.dp, cornerRadius = 18.dp) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header: subtítulo + nombre + botón de video
            Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                val subtitle = buildList<String> {
                    if (exercise.equipment.isNotEmpty()) add(exercise.equipment)
                    if (exercise.muscleGroup.isNotEmpty()) add(exercise.muscleGroup)
                }.joinToString(" – ")
                if (subtitle.isNotEmpty()) {
                    Text(subtitle.uppercase(), fontSize = 11.sp, color = TextSecondary, letterSpacing = 1.sp)
                }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        exercise.name,
                        fontFamily = SpaceGrotesk,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (exercise.notes.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (showTips) Primary else Glass)
                                    .clickable { showTips = !showTips }
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Outlined.Lightbulb,
                                    contentDescription = "Consejos",
                                    tint = if (showTips) Color.White else TextSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        if (exercise.mediaUrl.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xFFFF0000))
                                    .clickable {
                                        try {
                                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(exercise.mediaUrl))
                                            context.startActivity(intent)
                                        } catch (_: Exception) {}
                                    }
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = "Ver video", tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
                if (showTips && exercise.notes.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Primary.copy(alpha = 0.15f))
                            .border(1.dp, Primary.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                            .padding(12.dp)
                    ) {
                        Text(
                            text = exercise.notes,
                            color = TextPrimary.copy(alpha = 0.9f),
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                            textAlign = TextAlign.Start
                        )
                    }
                }
            }

            // Badge de serie y selector (CARDIO muestra "SESIÓN DE CARDIO")
            when (exerciseType) {
                ExerciseType.CARDIO -> {
                    Surface(color = typeColor(ExerciseType.CARDIO), shape = RoundedCornerShape(10.dp)) {
                        Text(
                            "🏃  SESIÓN DE CARDIO",
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                }
                else -> {
                    val typeAccent = typeColor(exerciseType)
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Surface(
                            color = if (!isEditingPastSet && setNumber >= targetSets) GreenAccent
                                    else if (isEditingPastSet) AmberAccent else typeAccent,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                if (isEditingPastSet) "EDITANDO SERIE $setNumber"
                                else if (setNumber >= targetSets) "★  SERIE $setNumber" else "SERIE $setNumber",
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
                                color = if (!isEditingPastSet && setNumber >= targetSets) Color.White
                                        else if (isEditingPastSet) Color.White
                                        else if (typeAccent == AmberAccent) Color.Black else Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }

                        // Serie Selector
                        if (actualSetsCount > 0) {
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                for (i in 1..actualSetsCount + 1) {
                                    val isCurrentActive = i == setNumber
                                    val isFuture = i > actualSetsCount
                                    val circleBg = when {
                                        isCurrentActive && isFuture -> typeAccent
                                        isCurrentActive -> AmberAccent
                                        isFuture -> Glass
                                        else -> typeAccent.copy(alpha = 0.3f)
                                    }
                                    val circleTextColor = if (circleBg == AmberAccent) Color.Black else Color.White

                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(circleBg)
                                            .border(
                                                1.dp,
                                                if (isCurrentActive) Color.White else Color.Transparent,
                                                CircleShape
                                            )
                                            .clickable(enabled = !isCurrentActive) {
                                                if (isFuture) onReturnToLatest() else onSelectSet(i)
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            if (isFuture) "+" else "$i",
                                            color = circleTextColor,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // ============================
            // INPUTS SEGÚN TIPO
            // ============================
            when (exerciseType) {
                ExerciseType.STRENGTH -> {
                    // Roadmap §16.4 paso 1: la prescripción ("objetivo") ahora viene de datos
                    // estructurados (o derivados por regex de `notes` en rutinas migradas), no
                    // solo del texto libre que el usuario tenía que leer aparte.
                    val targetRepsLabel = exercise.effectiveRepMin?.let { min ->
                        val max = exercise.effectiveRepMax ?: min
                        if (min == max) "Objetivo: $min reps" else "Objetivo: $min–$max reps"
                    }
                    if (targetRepsLabel != null) {
                        Text(targetRepsLabel, fontSize = 12.sp, color = TextMuted, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(6.dp))
                    }
                    // Roadmap §6: sugerencia del motor de progresión, solo antes de empezar la
                    // serie 1 — no se repite en cada serie para no volverse ruido.
                    if (setNumber == 1 && progressionSuggestion != null) {
                        ProgressionSuggestionBanner(progressionSuggestion)
                        Spacer(Modifier.height(8.dp))
                    }
                    if (setNumber == 1 && deloadSignal != null) {
                        DeloadSignalBanner(deloadSignal)
                        Spacer(Modifier.height(8.dp))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        FocusedInput(
                            label = "PESO (kg)",
                            value = weightText,
                            onValueChange = {
                                weightText = it
                                onUpdateStrengthSet(it.toDoubleOrNull() ?: 0.0, repsText.toIntOrNull() ?: 0, rir)
                            },
                            modifier = Modifier.weight(1f)
                        )
                        FocusedInput(
                            label = "REPS",
                            value = repsText,
                            onValueChange = {
                                repsText = it
                                onUpdateStrengthSet(weightText.toDoubleOrNull() ?: 0.0, it.toIntOrNull() ?: 0, rir)
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    // RIR — oculto para BEGINNER (rediseno-rutinas.md §4: piden un dato que
                    // todavía no saben estimar y eso envenenaría el motor de progresión).
                    if (trainingLevel != TrainingLevel.BEGINNER) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("RIR — Esfuerzo sobrante", fontSize = 12.sp, color = TextSecondary)
                                if (exercise.targetRir != null) {
                                    Spacer(Modifier.width(6.dp))
                                    Text("· objetivo ${exercise.targetRir}", fontSize = 12.sp, color = TextMuted, fontWeight = FontWeight.SemiBold)
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(0, 1, 2, 3, 4).forEach { value ->
                                    RirFocusButton(
                                        value = value,
                                        isSelected = rir == value,
                                        onClick = {
                                            rir = value
                                            onUpdateStrengthSet(weightText.toDoubleOrNull() ?: 0.0, repsText.toIntOrNull() ?: 0, value)
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }

                ExerciseType.TIMED -> {
                    FocusedInput(
                        label = "DURACIÓN (segundos)",
                        value = durationText,
                        onValueChange = {
                            durationText = it
                            onUpdateTimedSet(it.toIntOrNull() ?: 0)
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                ExerciseType.CARDIO -> {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        FocusedInput(
                            label = "VELOCIDAD (km/h)",
                            value = speedText,
                            onValueChange = {
                                speedText = it
                                onUpdateCardioSet(
                                    it.toDoubleOrNull() ?: 0.0,
                                    inclineText.toDoubleOrNull() ?: 0.0,
                                    cardioDurationText.toIntOrNull() ?: 0
                                )
                            },
                            modifier = Modifier.weight(1f)
                        )
                        FocusedInput(
                            label = "INCLINACIÓN (%)",
                            value = inclineText,
                            onValueChange = {
                                inclineText = it
                                onUpdateCardioSet(
                                    speedText.toDoubleOrNull() ?: 0.0,
                                    it.toDoubleOrNull() ?: 0.0,
                                    cardioDurationText.toIntOrNull() ?: 0
                                )
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    FocusedInput(
                        label = "DURACIÓN (minutos)",
                        value = cardioDurationText,
                        onValueChange = {
                            cardioDurationText = it
                            onUpdateCardioSet(
                                speedText.toDoubleOrNull() ?: 0.0,
                                inclineText.toDoubleOrNull() ?: 0.0,
                                // Convertimos minutos a segundos al guardar
                                ((it.toDoubleOrNull() ?: 0.0) * 60).toInt()
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    // Distancia calculada
                    val speedVal = speedText.toDoubleOrNull() ?: 0.0
                    val durationMin = cardioDurationText.toDoubleOrNull() ?: 0.0
                    if (speedVal > 0 && durationMin > 0) {
                        val distKm = speedVal * (durationMin / 60.0)
                        Surface(
                            color = Secondary.copy(alpha = 0.15f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                "Distancia estimada: ${"%.2f".format(distKm)} km",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                color = Secondary,
                                fontSize = 13.sp,
                                fontFamily = SpaceGrotesk,
                                fontWeight = FontWeight.Medium,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            // ============================
            // ZONA DE ACCIONES
            // ============================
            when {
                exerciseType == ExerciseType.CARDIO -> {
                    Button(
                        onClick = {
                            onUpdateCardioSet(
                                speedText.toDoubleOrNull() ?: 0.0,
                                inclineText.toDoubleOrNull() ?: 0.0,
                                ((cardioDurationText.toDoubleOrNull() ?: 0.0) * 60).toInt()
                            )
                            if (isEditingPastSet) {
                                onReturnToLatest()
                            } else {
                                if (isLastExercise) onFinishSession() else onFinishExercise()
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(60.dp),
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isEditingPastSet) AmberAccent
                                             else if (isLastExercise) GreenAccent else Secondary
                        )
                    ) {
                        Text(
                            if (isEditingPastSet) "✓  GUARDAR CAMBIOS"
                            else if (isLastExercise) "🏁  FIN ENTRENAMIENTO" else "✓  TERMINAR CARDIO",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isEditingPastSet) Color.Black else Color.White
                        )
                    }
                    if (!isLastExercise && !isEditingPastSet) {
                        TextButton(
                            onClick = { onFinishExercise() },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Saltar ejercicio", color = TextMuted, fontSize = 13.sp)
                        }
                    }
                }

                isEditingPastSet -> {
                    Button(
                        onClick = {
                            if (exerciseType == ExerciseType.TIMED)
                                onUpdateTimedSet(durationText.toIntOrNull() ?: 0)
                            else
                                onUpdateStrengthSet(weightText.toDoubleOrNull() ?: 0.0, repsText.toIntOrNull() ?: 0, rir)
                            onReturnToLatest()
                        },
                        modifier = Modifier.fillMaxWidth().height(60.dp),
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AmberAccent)
                    ) {
                        Text("✓  GUARDAR CAMBIOS", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.Black)
                    }
                }

                isLastExercise && setNumber >= targetSets -> {
                    Button(
                        onClick = {
                            if (exerciseType == ExerciseType.TIMED)
                                onUpdateTimedSet(durationText.toIntOrNull() ?: 0)
                            else
                                onUpdateStrengthSet(weightText.toDoubleOrNull() ?: 0.0, repsText.toIntOrNull() ?: 0, rir)
                            onFinishSession()
                        },
                        modifier = Modifier.fillMaxWidth().height(64.dp),
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = GreenAccent)
                    ) {
                        Text("🏁  FIN ENTRENAMIENTO", fontFamily = SpaceGrotesk, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, letterSpacing = 0.5.sp)
                    }
                    TextButton(
                        onClick = {
                            if (exerciseType == ExerciseType.TIMED)
                                onUpdateTimedSet(durationText.toIntOrNull() ?: 0)
                            else
                                onUpdateStrengthSet(weightText.toDoubleOrNull() ?: 0.0, repsText.toIntOrNull() ?: 0, rir)
                            onReady()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Hacer otra serie (iniciar descanso)", color = TextMuted, fontSize = 13.sp)
                    }
                }

                else -> {
                    Button(
                        onClick = {
                            if (exerciseType == ExerciseType.TIMED)
                                onUpdateTimedSet(durationText.toIntOrNull() ?: 0)
                            else
                                onUpdateStrengthSet(weightText.toDoubleOrNull() ?: 0.0, repsText.toIntOrNull() ?: 0, rir)
                            onReady()
                        },
                        modifier = Modifier.fillMaxWidth().height(60.dp),
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Primary)
                    ) {
                        Text("✓  LISTO — INICIAR DESCANSO", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                    if (!isLastExercise) {
                        TextButton(
                            onClick = {
                                if (exerciseType == ExerciseType.TIMED)
                                    onUpdateTimedSet(durationText.toIntOrNull() ?: 0)
                                else
                                    onUpdateStrengthSet(weightText.toDoubleOrNull() ?: 0.0, repsText.toIntOrNull() ?: 0, rir)
                                onFinishExercise()
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Siguiente Ejercicio", color = TextMuted, fontSize = 13.sp)
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
fun FocusedInput(label: String, value: String, onValueChange: (String) -> Unit, modifier: Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, fontSize = 12.sp, color = TextSecondary)
        Spacer(Modifier.height(8.dp))
        TextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier
                .fillMaxWidth()
                .height(80.dp)
                .border(2.dp, GlassBorder, RoundedCornerShape(16.dp)),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = Glass,
                unfocusedContainerColor = Glass,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                focusedTextColor = TextPrimary,
                unfocusedTextColor = TextPrimary
            ),
            textStyle = androidx.compose.ui.text.TextStyle(
                fontFamily = SpaceGrotesk,
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            ),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true
        )
    }
}

@Composable
fun RirFocusButton(value: Int, isSelected: Boolean, onClick: () -> Unit, modifier: Modifier) {
    Box(
        modifier = modifier
            .height(50.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (isSelected) Primary else Glass)
            .border(1.dp, if (isSelected) Primary else GlassBorder, RoundedCornerShape(12.dp))
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = if (value == 4) "4+" else "$value",
            color = if (isSelected) Color.White else TextSecondary,
            fontFamily = SpaceGrotesk,
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp
        )
    }
}

@Composable
fun RestOverlay(
    secondsLeft: Int,
    restCompleted: Boolean = false,
    onContinue: () -> Unit = {},
    onSkip: () -> Unit,
    onAdjustTime: (Int) -> Unit = {},
    nextSetInfo: String,
    restNextAction: String = "serie",
    onToggleNextAction: (String) -> Unit = {},
    restMessage: String = "",
    nextExerciseName: String = "",
    nextExerciseMediaUrl: String = ""
) {
    val context = LocalContext.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Background.copy(alpha = 0.98f))
            .diagonalTexture()
    ) {
        // Glow sutil detrás del timer, mismo lenguaje visual que GradientHeroCard
        Box(
            modifier = Modifier
                .size(280.dp)
                .align(Alignment.TopCenter)
                .offset(y = 60.dp)
                .background(Brush.radialGradient(listOf(Primary.copy(alpha = 0.28f), Color.Transparent)), CircleShape)
        )

        if (restCompleted) {
            RestCompletedContent(
                nextSetInfo = nextSetInfo,
                restNextAction = restNextAction,
                nextExerciseName = nextExerciseName,
                onContinue = onContinue
            )
        } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                "DESCANSANDO",
                fontSize = 14.sp,
                color = TextSecondary,
                letterSpacing = 3.sp
            )
            Text(
                "%02d:%02d".format(secondsLeft / 60, secondsLeft % 60),
                fontFamily = SpaceGrotesk,
                fontSize = 96.sp,
                fontWeight = FontWeight.ExtraBold,
                color = PrimaryLight
            )

            // Botones de ajuste de tiempo
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = { onAdjustTime(-30) },
                    shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = TextPrimary),
                    border = androidx.compose.foundation.BorderStroke(1.dp, GlassBorder)
                ) {
                    Text("-30s", fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = { onAdjustTime(30) },
                    shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = TextPrimary),
                    border = androidx.compose.foundation.BorderStroke(1.dp, GlassBorder)
                ) {
                    Text("+30s", fontWeight = FontWeight.Bold)
                }
            }

            // Mensaje motivacional / de estado
            if (restMessage.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                val msgColor = when {
                    restMessage.contains("Terminaste") -> GreenAccent
                    restMessage.contains("Falta") -> AmberAccent
                    else -> Primary
                }
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    padding = 14.dp,
                    containerColor = msgColor.copy(alpha = 0.1f),
                    borderColor = msgColor.copy(alpha = 0.4f)
                ) {
                    Text(
                        restMessage,
                        color = msgColor,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Spacer(Modifier.height(16.dp))
            } else {
                Spacer(Modifier.height(32.dp))
            }

            // Toggle: ¿Qué hacemos al terminar el descanso?
            GlassCard(modifier = Modifier.fillMaxWidth(), padding = 16.dp) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        "AL TERMINAR EL DESCANSO",
                        fontSize = 11.sp,
                        color = TextSecondary,
                        letterSpacing = 1.sp
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .clip(RoundedCornerShape(25.dp))
                            .background(Background.copy(alpha = 0.4f))
                            .border(1.dp, GlassBorder, RoundedCornerShape(25.dp))
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize()
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .padding(4.dp)
                                    .clip(RoundedCornerShape(21.dp))
                                    .background(if (restNextAction == "serie") Primary else Color.Transparent)
                                    .clickable { onToggleNextAction("serie") },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "💪  Otra serie",
                                    color = if (restNextAction == "serie") Color.White else TextSecondary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .padding(4.dp)
                                    .clip(RoundedCornerShape(21.dp))
                                    .background(if (restNextAction == "ejercicio") Secondary else Color.Transparent)
                                    .clickable { onToggleNextAction("ejercicio") },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "⏭  Sig. ejercicio",
                                    color = if (restNextAction == "ejercicio") Color.Black else TextSecondary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }
                }
            }

            // Preview del siguiente ejercicio (solo visible cuando el toggle es "ejercicio")
            if (restNextAction == "ejercicio" && nextExerciseName.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                GlassCard(modifier = Modifier.fillMaxWidth(), padding = 12.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "SIGUIENTE EJERCICIO",
                                fontSize = 10.sp,
                                color = Secondary,
                                letterSpacing = 1.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                nextExerciseName,
                                fontFamily = SpaceGrotesk,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            )
                        }
                        if (nextExerciseMediaUrl.isNotEmpty()) {
                            Spacer(Modifier.width(12.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xFFFF0000))
                                    .clickable {
                                        try {
                                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(nextExerciseMediaUrl))
                                            context.startActivity(intent)
                                        } catch (_: Exception) {}
                                    }
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Default.PlayArrow,
                                    contentDescription = "Ver video del siguiente ejercicio",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            TextButton(onClick = onSkip) {
                Text(
                    "Saltar descanso",
                    color = TextMuted,
                    textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline
                )
            }
        }
        }
    }
}

/**
 * Modal grande mostrado cuando el descanso llega a 0. Requiere que el usuario
 * confirme explícitamente "Continuar" para avanzar de serie — así no se pierde
 * el hilo si estaba en otra app (ej. YouTube) cuando sonó la alarma.
 */
@Composable
private fun RestCompletedContent(
    nextSetInfo: String,
    restNextAction: String,
    nextExerciseName: String,
    onContinue: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            Icons.Filled.CheckCircle,
            contentDescription = null,
            tint = GreenAccent,
            modifier = Modifier.size(88.dp)
        )
        Spacer(Modifier.height(20.dp))
        Text(
            "¡DESCANSO TERMINADO!",
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = TextSecondary,
            letterSpacing = 2.sp
        )
        Spacer(Modifier.height(8.dp))
        Text(
            if (restNextAction == "ejercicio") nextExerciseName else nextSetInfo,
            fontFamily = SpaceGrotesk,
            fontSize = 28.sp,
            fontWeight = FontWeight.ExtraBold,
            color = TextPrimary,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(40.dp))
        Button(
            onClick = onContinue,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = RoundedCornerShape(28.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Primary)
        ) {
            Text("Continuar", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = Color.White)
        }
    }
}
