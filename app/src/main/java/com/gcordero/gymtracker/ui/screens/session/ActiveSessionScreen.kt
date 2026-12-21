package com.gcordero.gymtracker.ui.screens.session

import com.gcordero.gymtracker.domain.util.formatWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.SpanStyle
import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gcordero.gymtracker.data.repository.personalBestScore
import com.gcordero.gymtracker.data.util.ExerciseLoggingTutorialPreferences
import com.gcordero.gymtracker.domain.model.CatalogExercise
import com.gcordero.gymtracker.domain.model.Exercise
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import com.gcordero.gymtracker.domain.model.ExerciseType
import com.gcordero.gymtracker.domain.model.SetRecord
import com.gcordero.gymtracker.domain.model.TrainingLevel
import com.gcordero.gymtracker.domain.util.DeloadSignal
import com.gcordero.gymtracker.domain.util.ExerciseSessionLog
import com.gcordero.gymtracker.domain.util.ProgressionSuggestion
import com.gcordero.gymtracker.ui.components.GlassCard
import com.gcordero.gymtracker.ui.components.MuscleGroupThumbnail
import com.gcordero.gymtracker.ui.components.MusicControlBubble
import com.gcordero.gymtracker.ui.components.ProgressRing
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
import com.gcordero.gymtracker.ui.theme.SurfaceElevated
import com.gcordero.gymtracker.ui.theme.SurfaceModal
import com.gcordero.gymtracker.ui.theme.TextMuted
import com.gcordero.gymtracker.ui.theme.TextPrimary
import com.gcordero.gymtracker.ui.theme.TextSecondary
import com.gcordero.gymtracker.ui.theme.diagonalTexture
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

// El mapeo de color por tipo vive ahora en `SessionTokens.kt` (`ExerciseType.accent`), porque
// también lo necesitan RoutineDetail y SessionDetail.
private fun typeColor(type: ExerciseType): Color = type.accent

/**
 * Parsea un decimal tal como lo escribe el usuario.
 *
 * Con locale es-CL el teclado entrega **coma** como separador decimal, y `"22,5".toDecimalOrNull()`
 * devuelve `null` → el peso se guardaba como 0.0 en silencio y la serie se perdía. Cualquier campo
 * decimal de esta pantalla (peso, velocidad, inclinación, minutos) debe pasar por aquí.
 */
private fun String.toDecimalOrNull(): Double? = trim().replace(',', '.').toDoubleOrNull()

/**
 * Formato que aceptan los campos de peso/reps: peso hasta 9999,99 (coma o punto), reps y
 * segundos hasta 3 dígitos. Sin límite, un dígito de más (1233 en vez de 33) pasaba sin que
 * se viera y terminaba inflando volumen, récords y la progresión.
 */
private fun acceptsNumberInput(text: String, keyboardType: KeyboardType): Boolean =
    if (keyboardType == KeyboardType.Number) text.matches(Regex("\\d{0,3}"))
    else text.matches(Regex("\\d{0,4}([.,]\\d{0,2})?"))

/** Prellenado sin decimal inútil: 60.0 → "60", 22.5 → "22.5" (máx. 2 decimales, ver [formatWeight]). */
private fun Double.formatInput(): String = formatWeight(this)

/**
 * Escalón de carga del material, para los steppers de peso. Mismo criterio que usa
 * `ProgressionEngine` al dimensionar sus sugerencias: ofrecer un salto que el usuario no puede
 * ejecutar con el material que tiene enfrente es peor que no ofrecer ninguno.
 */
private fun plateStepFor(equipment: String): Double {
    val e = equipment.lowercase()
    return when {
        e.contains("mancuerna") || e.contains("dumbbell") -> 2.0
        e.contains("polea") || e.contains("máquina") || e.contains("maquina") ||
            e.contains("machine") || e.contains("cable") -> 5.0
        else -> 2.5
    }
}

@Composable
fun TimerBadge(seconds: Int) {
    val mins = seconds / 60
    val secs = seconds % 60
    Box(
        modifier = Modifier
            .padding(end = 8.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(PrimaryDim)
            .padding(horizontal = 10.dp, vertical = 6.dp)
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
    onOpenPaywall: () -> Unit = {},
    viewModel: ActiveSessionViewModel = viewModel(factory = ActiveSessionViewModel.Factory)
) {
    val exercises by viewModel.exercises.collectAsState()
    val sets by viewModel.sets.collectAsState()
    val timerSeconds by viewModel.timerSeconds.collectAsState()
    val restTimer by viewModel.restTimerSeconds.collectAsState()
    val restTotal by viewModel.restTotalSeconds.collectAsState()
    val isResting by viewModel.isResting.collectAsState()
    val currentIndex by viewModel.currentExerciseIndex.collectAsState()
    val currentSetNum by viewModel.currentSetNumber.collectAsState()
    val routineName by viewModel.routineName.collectAsState()
    val isSessionSaved by viewModel.isSessionSaved.collectAsState()
    val restNextAction by viewModel.restNextAction.collectAsState()
    val restMessage by viewModel.restMessage.collectAsState()
    val isDraftRestored by viewModel.isDraftRestored.collectAsState()
    val budgetOffer by viewModel.budgetOffer.collectAsState()
    val pace by viewModel.pace.collectAsState()
    val restCompleted by viewModel.restCompleted.collectAsState()
    val trainingLevel by viewModel.trainingLevel.collectAsState()
    val progressionSuggestions by viewModel.progressionSuggestions.collectAsState()
    val deloadSignals by viewModel.deloadSignals.collectAsState()
    val lastSessionSets by viewModel.lastSessionSets.collectAsState()
    val lastSessionDate by viewModel.lastSessionDate.collectAsState()
    val exerciseHistory by viewModel.exerciseHistory.collectAsState()
    val isLoadingHistory by viewModel.isLoadingHistory.collectAsState()
    val isProUser by viewModel.isProUser.collectAsState()
    val exerciseHistoryTotalCount by viewModel.exerciseHistoryTotalCount.collectAsState()
    val exerciseTimerSeconds by viewModel.exerciseTimerSeconds.collectAsState()
    val isExerciseTimerRunning by viewModel.isExerciseTimerRunning.collectAsState()

    // El cronómetro es del ejercicio y la serie en curso: al moverte, vuelve a cero para no
    // arrastrar el tiempo de la plancha anterior a la siguiente.
    LaunchedEffect(currentIndex, currentSetNum) {
        viewModel.resetExerciseTimer()
    }

    // El descanso entra directo a pantalla completa. Antes arrancaba colapsado en una barra
    // abajo y había que tocarla para llegar al temporizador de verdad: un toque extra en el
    // único momento del flujo en que el usuario no está haciendo nada más. La barra sigue
    // existiendo como estado secundario — "Minimizar" dentro del overlay la trae de vuelta.
    var restExpanded by remember { mutableStateOf(false) }
    LaunchedEffect(isResting) {
        restExpanded = isResting
    }

    // Récord recién conseguido. Se muestra sobre la card y se disuelve solo: celebrar no debería
    // costar un toque ni interrumpir la serie siguiente.
    var activeRecord by remember { mutableStateOf<PersonalRecord?>(null) }
    LaunchedEffect(Unit) {
        viewModel.personalRecordEvent.collect { record ->
            activeRecord = record
            kotlinx.coroutines.delay(4000)
            activeRecord = null
        }
    }

    val currentExercise = exercises.getOrNull(currentIndex)

    val context = LocalContext.current

    // Pistas contextuales en vez del tutorial modal de 4 pantallas: cada una aparece en el
    // momento en que su habilidad hace falta (Fogg: el prompt debe coincidir con el momento, no
    // precederlo). Nunca más de una a la vez.
    val pendingHints = remember {
        ExerciseLoggingTutorialPreferences.Hint.entries
            .filterNot { ExerciseLoggingTutorialPreferences.hasSeen(context, it) }
            .toMutableStateList()
    }
    fun dismissHint(hint: ExerciseLoggingTutorialPreferences.Hint) {
        ExerciseLoggingTutorialPreferences.markSeen(context, hint)
        pendingHints.remove(hint)
    }

    // Roadmap §6: la sugerencia se calcula una vez por ejercicio, al entrar a él — nunca en
    // Rutinas ("su momento es ActiveSession", rediseno-rutinas.md §3).
    LaunchedEffect(currentExercise?.id) {
        currentExercise?.let { viewModel.ensureProgressionSuggestion(it) }
    }
    val currentExerciseSets = currentExercise?.let { sets[it.id] } ?: emptyList()
    val currentSet = currentExerciseSets.getOrNull(currentSetNum - 1)

    // Mantiene la pantalla encendida durante TODA la sesión, no solo el descanso: registrar una
    // serie es justamente el momento en que estás mirando la pantalla con las manos ocupadas y
    // no puedes tocarla para despertarla.
    val view = LocalView.current
    DisposableEffect(isSessionSaved) {
        view.keepScreenOn = !isSessionSaved
        onDispose { view.keepScreenOn = false }
    }

    // Al volver a la app (p. ej. desde YouTube), corta la alarma en loop aunque
    // el modal de "Continuar" siga pidiendo confirmación explícita.
    // En ON_PAUSE se fuerza la escritura del borrador: el guardado normal está debounced, y este
    // es el instante en que Android puede matar el proceso.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> viewModel.stopRestAlarmIfPlaying()
                Lifecycle.Event.ON_PAUSE -> viewModel.flushDraft()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Historial del ejercicio en curso, en modal.
    var showHistorySheet by remember { mutableStateOf(false) }
    if (showHistorySheet && currentExercise != null) {
        ExerciseHistoryModal(
            exerciseName = currentExercise.name,
            type = currentExercise.type,
            history = exerciseHistory,
            isLoading = isLoadingHistory,
            isProUser = isProUser,
            totalSessionsCount = exerciseHistoryTotalCount,
            onUpgradeClick = {
                showHistorySheet = false
                onOpenPaywall()
            },
            onDismiss = { showHistorySheet = false }
        )
    }

    // Saltar a otro ejercicio de la sesión.
    var showExercisePicker by remember { mutableStateOf(false) }
    if (showExercisePicker) {
        ExercisePickerSheet(
            exercises = exercises,
            currentIndex = currentIndex,
            setsByExercise = sets,
            onSelect = { viewModel.selectExercise(it) },
            onDismiss = { showExercisePicker = false }
        )
    }

    // Sustitución de ejercicio en caliente ("la máquina está ocupada").
    val substitutes by viewModel.substitutes.collectAsState()
    var showSubstituteSheet by remember { mutableStateOf(false) }
    if (showSubstituteSheet && currentExercise != null) {
        SubstituteExerciseSheet(
            currentName = currentExercise.name,
            substitutes = substitutes,
            onSelect = {
                viewModel.replaceCurrentExercise(it)
                showSubstituteSheet = false
            },
            onDismiss = { showSubstituteSheet = false }
        )
    }

    // Diálogo de confirmación al presionar Atrás
    var showAbandonDialog by remember { mutableStateOf(false) }
    // Diálogo de confirmación al pulsar FINALIZAR con ejercicios sin trabajar
    var showFinishDialog by remember { mutableStateOf(false) }

    // Progreso real de la sesión: ejercicios con al menos una serie registrada de verdad.
    val exercisesWithWork = remember(sets, exercises) {
        exercises.count { ex -> sets[ex.id]?.any { it.hasRealWork } == true }
    }
    val setsWithWork = remember(sets) {
        sets.values.sumOf { list -> list.count { it.hasRealWork } }
    }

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

    budgetOffer?.let { offer ->
        AlertDialog(
            onDismissRequest = { viewModel.dismissBudgetOffer() },
            title = {
                Text(
                    "Esta rutina no cabe en tus ${offer.budgetMinutes} min",
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Completa te toma ~${offer.fullMinutes} min" +
                            (if (offer.isPersonalized) " (según tus sesiones anteriores)." else ".") +
                            " Versión ajustada, sin tocar los básicos:",
                        color = TextSecondary
                    )
                    offer.fit.changes.forEach { change ->
                        Text("•  $change", color = TextPrimary, fontSize = 13.sp)
                    }
                    Text(
                        if (offer.fit.fits) "Queda en ~${offer.fit.estimatedMinutes} min. Solo cambia hoy: tu rutina queda igual."
                        else "Aun así son ~${offer.fit.estimatedMinutes} min: los básicos solos ya pasan tu tiempo. Solo cambia hoy.",
                        color = if (offer.fit.fits) TextSecondary else AmberAccent,
                        fontSize = 12.sp
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { viewModel.acceptBudgetFit() }) {
                    Text("Usar versión ajustada", color = GreenAccent, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissBudgetOffer() }) {
                    Text("Hacerla completa", color = PrimaryLight)
                }
            },
            containerColor = SurfaceModal,
            tonalElevation = 0.dp
        )
    }

    if (showFinishDialog) {
        val pending = exercises.size - exercisesWithWork
        AlertDialog(
            onDismissRequest = { showFinishDialog = false },
            title = { Text("¿Terminar el entrenamiento?", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    if (pending > 0)
                        "Te quedan $pending ejercicio${if (pending == 1) "" else "s"} sin registrar. " +
                            "Las $setsWithWork series que ya anotaste se guardan igual."
                    else
                        "Se guardarán las $setsWithWork series que registraste.",
                    color = TextSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showFinishDialog = false
                        viewModel.finishSession(routineId)
                    }
                ) {
                    Text("Terminar ahora", color = GreenAccent, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showFinishDialog = false }) {
                    Text("Seguir entrenando", color = PrimaryLight)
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

    // "Tu entrenamiento sobrevive a un crash" es de las pocas promesas del producto respaldadas
    // por código real (borrador en SharedPreferences con TTL de 12h), pero el usuario no se
    // enteraba nunca de que había ocurrido: valor entregado y no comunicado.
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(isDraftRestored, setsWithWork) {
        if (isDraftRestored && setsWithWork > 0) {
            snackbarHostState.showSnackbar(
                "Recuperamos tu entrenamiento: $setsWithWork serie${if (setsWithWork == 1) "" else "s"} ya registrada${if (setsWithWork == 1) "" else "s"}."
            )
        }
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
                    navigationIcon = {
                        // Antes la única forma de salir sin guardar era el gesto de "atrás" del
                        // sistema, que el diálogo de confirmación ya manejaba pero que nadie
                        // encontraba: no había ningún elemento en pantalla que lo insinuara. Este
                        // botón dispara el mismo diálogo, visible desde el primer momento.
                        IconButton(
                            onClick = { showAbandonDialog = true },
                            enabled = !isSessionSaved
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "Abandonar entrenamiento", tint = TextSecondary)
                        }
                    },
                    title = {
                        // "Sesión Activa" era el segundo texto más grande de la pantalla y no
                        // aportaba nada: el usuario sabe que está entrenando. Ese espacio ahora
                        // lleva el nombre de la rutina y el progreso real, que es el único
                        // feedback de avance que tenía la sesión y no existía.
                        Column {
                            Text(
                                routineName.ifEmpty { "Entrenamiento" },
                                fontFamily = SpaceGrotesk,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                            )
                            if (exercises.isNotEmpty()) {
                                // Lo que falta, no solo lo hecho: con 1 hora para entrenar, saber
                                // a tiempo que vas atrasado permite decidir qué saltarse antes de
                                // quedarte sin los últimos 3 ejercicios.
                                val paceNow = pace
                                val subtitle = buildAnnotatedString {
                                    append("Ejercicio ${currentIndex + 1}/${exercises.size}  ·  ")
                                    if (paceNow == null) {
                                        append("$setsWithWork serie${if (setsWithWork == 1) "" else "s"}")
                                    } else if (paceNow.overBudgetMinutes > 0) {
                                        withStyle(SpanStyle(color = AmberAccent, fontWeight = FontWeight.SemiBold)) {
                                            append("faltan ~${paceNow.remainingMinutes} min · +${paceNow.overBudgetMinutes} de tu tiempo")
                                        }
                                    } else {
                                        append("faltan ~${paceNow.remainingMinutes} min")
                                    }
                                }
                                Text(
                                    subtitle,
                                    fontSize = 11.sp,
                                    color = TextSecondary,
                                    // Una línea: con fuente grande "series" saltaba a un segundo
                                    // renglón que la barra superior recortaba.
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                )
                            }
                        }
                    },
                    actions = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TimerBadge(seconds = timerSeconds)
                            Button(
                                // Nunca directo: es un botón rojo pequeño en la esquina donde
                                // aterriza el pulgar al reacomodar el agarre, y ejecutaba el
                                // guardado + borrado del borrador sin vuelta atrás. El botón
                                // Atrás ya confirmaba; esto era la inconsistencia inversa.
                                onClick = { showFinishDialog = true },
                                // Verde, no rojo. Terminar el entrenamiento es el momento más
                                // positivo del flujo y estaba pintado como un botón de borrar,
                                // contra la propia regla cromática de `SessionTokens` (rojo =
                                // destructivo). El rojo tenía sentido cuando la acción era
                                // inmediata; ahora hay diálogo de confirmación y ya no lo gana.
                                // Tono, no relleno: un verde sólido competía con el CTA principal
                                // de la serie. El verde sigue diciendo "terminar bien".
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = SessionTokens.Done.copy(alpha = 0.14f),
                                    disabledContainerColor = SessionTokens.Done.copy(alpha = 0.08f)
                                ),
                                enabled = !isSessionSaved,
                                modifier = Modifier.padding(end = 16.dp).height(32.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                if (isSessionSaved) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(14.dp),
                                        color = SessionTokens.Done,
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Text("Finalizar", style = MaterialTheme.typography.labelMedium, color = SessionTokens.Done, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
                )
            },
            snackbarHost = {
                SnackbarHost(snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = SurfaceModal,
                        contentColor = TextPrimary
                    )
                }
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
                // Progreso de la sesión: un carril fino por ejercicio (mockup 2a), no la fila de
                // píldoras con nombre que había antes — esa competía visualmente con la identidad
                // del ejercicio dentro de la card.
                //
                // Tocar un segmento saltaba directamente a ese ejercicio, pero a ciegas: seis
                // tramos idénticos sin nombre obligaban a acordarse del orden. Ahora el carril
                // entero abre la lista, donde sí se ve a dónde vas. Los tramos ya trabajados van
                // en gris claro, igual que el carril de series.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(999.dp))
                        .clickable { showExercisePicker = true }
                        .padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    exercises.forEachIndexed { index, ex ->
                        val isActive = index == currentIndex
                        val worked = sets[ex.id].orEmpty().any { it.hasRealWork }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(3.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(
                                    when {
                                        isActive -> Primary
                                        worked -> SessionTokens.ProgressTrackFilled
                                        else -> SessionTokens.ProgressTrack
                                    }
                                )
                        )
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
                        exerciseSets = currentExerciseSets,
                        currentSetRecord = currentSet,
                        previousSetRecord = previousSetRecord,
                        isLastExercise = isLastExercise,
                        trainingLevel = trainingLevel,
                        progressionSuggestion = progressionSuggestions[currentExercise.id],
                        deloadSignal = deloadSignals[currentExercise.id],
                        // Fallback por nombre: si la rutina se editó, el ID actual del ejercicio
                        // no calza con el de la última sesión guardada, pero el nombre sí.
                        lastSessionSets = lastSessionSets[currentExercise.id]
                            ?: lastSessionSets[currentExercise.name]
                            ?: emptyList(),
                        lastSessionDate = lastSessionDate,
                        activeRecord = activeRecord?.takeIf { it.exerciseId == currentExercise.id },
                        modifier = Modifier.weight(1f),
                        onSelectSet = { viewModel.selectSet(it) },
                        onReturnToLatest = { viewModel.returnToLatestSet() },
                        onToggleWarmup = { viewModel.toggleWarmup(currentExercise.id, it) },
                        onRemoveSet = { viewModel.removeSet(currentExercise.id, it) },
                        onAddSet = { viewModel.addSetManually() },
                        onRequestSubstitute = {
                            viewModel.loadSubstitutes(currentExercise)
                            showSubstituteSheet = true
                        },
                        onOpenHistory = {
                            viewModel.loadExerciseHistory(currentExercise)
                            showHistorySheet = true
                        },
                        onOpenExercisePicker = { showExercisePicker = true },
                        onUpdateStrengthSet = { weight, reps, rir ->
                            viewModel.updateSet(currentExercise.id, currentSetNum - 1, weight, reps, rir)
                        },
                        onUpdateTimedSet = { durationSeconds ->
                            viewModel.updateTimedSet(currentExercise.id, currentSetNum - 1, durationSeconds)
                        },
                        onUpdateCardioSet = { speedKmh, inclinePercent, durationSeconds, zone ->
                            viewModel.updateCardioSet(
                                currentExercise.id, currentSetNum - 1,
                                speedKmh, inclinePercent, durationSeconds, zone
                            )
                        },
                        timerSeconds = exerciseTimerSeconds,
                        isTimerRunning = isExerciseTimerRunning,
                        onStartTimer = { viewModel.startExerciseTimer() },
                        onStopTimer = { viewModel.stopExerciseTimer() },
                        onResetTimer = { viewModel.resetExerciseTimer() },
                        pendingHints = pendingHints,
                        onDismissHint = { dismissHint(it) },
                        onReady = {
                            viewModel.onSetCompleted(currentExercise.id)
                            viewModel.startRestTimer()
                        },
                        onFinishExercise = {
                            viewModel.onSetCompleted(currentExercise.id)
                            viewModel.nextExercise()
                        },
                        onFinishSession = {
                            viewModel.confirmCurrentSet()
                            viewModel.onSetCompleted(currentExercise.id)
                            showFinishDialog = true
                        }
                    )
                }
            }
        }

        // Descanso: barra anclada por defecto, pantalla completa a petición o al llegar a 0.
        if (isResting) {
            val nextExercise = exercises.getOrNull(currentIndex + 1)
            val nextSetInfo = when (currentExercise?.type) {
                ExerciseType.TIMED -> "Serie ${currentSetNum + 1} • ${currentSet?.durationSeconds ?: 0}s"
                ExerciseType.CARDIO -> currentExercise.name
                else -> "Serie ${currentSetNum + 1} · ${currentSet?.weight?.formatInput() ?: 0} kg × ${currentSet?.reps ?: 0}"
            }
            if (restExpanded || restCompleted) {
                RestOverlay(
                    secondsLeft = restTimer,
                    totalSeconds = restTotal,
                    restCompleted = restCompleted,
                    onContinue = { viewModel.confirmRestComplete() },
                    onSkip = { viewModel.skipRest() },
                    onCollapse = { restExpanded = false },
                    onAdjustTime = { delta -> viewModel.adjustRestTime(delta) },
                    nextSetInfo = nextSetInfo,
                    restNextAction = restNextAction,
                    onToggleNextAction = { viewModel.setRestNextAction(it) },
                    restMessage = restMessage,
                    nextExerciseName = nextExercise?.name ?: "",
                    nextExerciseMediaUrl = nextExercise?.mediaUrl ?: ""
                )
            } else {
                RestBar(
                    secondsLeft = restTimer,
                    totalSeconds = restTotal,
                    nextSetInfo = nextSetInfo,
                    onExpand = { restExpanded = true },
                    onAdjustTime = { delta -> viewModel.adjustRestTime(delta) },
                    onSkip = { viewModel.skipRest() },
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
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

/** "Hoy" / "Ayer" / "Hace N días", para no repetir fechas exactas en toda la pantalla. */
private fun relativeDayLabel(date: java.util.Date?): String {
    if (date == null) return ""
    val days = ((System.currentTimeMillis() - date.time) / 86_400_000L).toInt()
    return when {
        days <= 0 -> "Hoy"
        days == 1 -> "Ayer"
        else -> "Hace $days días"
    }
}

/** Una sola serie formateada ("24×20", "42s", "8.5 km/h · 20 min") según el tipo de ejercicio. */
private fun formatSet(set: SetRecord, type: ExerciseType): String = when (type) {
    ExerciseType.TIMED -> "${set.durationSeconds ?: 0}s"
    ExerciseType.CARDIO -> {
        val mins = (set.durationSeconds ?: 0) / 60
        listOfNotNull(
            set.speedKmh?.takeIf { it > 0 }?.let { "${it.formatInput()} km/h" },
            mins.takeIf { it > 0 }?.let { "$it min" }
        ).joinToString(" · ").ifEmpty { "—" }
    }
    ExerciseType.STRENGTH -> "${set.weight.formatInput()}×${set.reps}"
}

/** Resumen de series ("24×20 · 24×18 · ...") según el tipo de ejercicio. Sin calentamientos. */
private fun setsSummary(sets: List<SetRecord>, type: ExerciseType): String {
    val effective = sets.filterNot { it.isWarmup }.ifEmpty { sets }
    return effective.joinToString("  ·  ") { formatSet(it, type) }
}

/** Puntaje comparable de una sesión completa: volumen (STRENGTH), duración (TIMED) o distancia (CARDIO). */
private fun sessionScore(sets: List<SetRecord>, type: ExerciseType): Double {
    val effective = sets.filterNot { it.isWarmup }
    return when (type) {
        ExerciseType.STRENGTH -> effective.sumOf { it.weight * it.reps }
        ExerciseType.TIMED -> effective.sumOf { (it.durationSeconds ?: 0).toDouble() }
        ExerciseType.CARDIO -> effective.sumOf { it.distanceKm ?: 0.0 }
    }
}

private fun formatSessionScore(score: Double, type: ExerciseType): String = when (type) {
    // Volumen (kg×reps) promediado: los decimales no aportan y alargaban la cifra.
    ExerciseType.STRENGTH -> "${kotlin.math.round(score).toLong()} kg"
    ExerciseType.TIMED -> "${score.toInt()} s"
    ExerciseType.CARDIO -> "${"%.2f".format(score)} km"
}

/**
 * Lo que el usuario hizo la última vez en este ejercicio, en una sola línea clickeable.
 *
 * Es la referencia que un entrenador mira antes de cargar la barra, y el dato que separa una app
 * de un cuaderno. Antes vivía dentro de una sección plegada con fondo propio; ahora es una línea
 * más —sin caja— que además abre el historial completo en modal al tocarla.
 */
@Composable
private fun LastTimeRow(
    sets: List<SetRecord>,
    date: java.util.Date?,
    type: ExerciseType,
    onClick: () -> Unit
) {
    if (sets.isEmpty()) return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable { onClick() }
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(Icons.Outlined.History, contentDescription = null, tint = TextMuted, modifier = Modifier.size(14.dp))
        Text(relativeDayLabel(date), fontSize = 13.sp, color = TextMuted)
        Text(
            setsSummary(sets, type),
            fontSize = 13.sp,
            fontFamily = SpaceGrotesk,
            fontWeight = FontWeight.SemiBold,
            color = TextPrimary,
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = PrimaryLight, modifier = Modifier.size(16.dp))
    }
}

/**
 * Tira compacta y horizontal de las series del ejercicio en curso.
 *
 * Antes esto era una lista vertical de filas de 44dp con el detalle de cada serie (peso × reps,
 * RIR, check) — funcional, pero entre eso y "Última vez" + el banner de progresión, el campo de
 * peso quedaba varias pantallas más abajo y había que scrollear para llegar a lo único que
 * realmente hay que tocar en cada serie. Una fila de chips horizontal ocupa lo mismo sin importar
 * cuántas series tenga el ejercicio: tocar un chip selecciona esa serie y carga su detalle en el
 * input de abajo; mantener presionado abre marcar-calentamiento / borrar.
 */
/** Celebración de récord personal, inline y efímera: no bloquea ni exige un toque para cerrarse. */
@Composable
private fun PersonalRecordBanner(record: PersonalRecord) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(AmberAccent.copy(alpha = 0.15f))
            .border(1.5.dp, AmberAccent, RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            Icons.Filled.EmojiEvents,
            contentDescription = null,
            tint = AmberAccent,
            modifier = Modifier.size(24.dp)
        )
        Column {
            Text(
                "RÉCORD PERSONAL",
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                color = AmberAccent,
                letterSpacing = 1.sp
            )
            Text(
                record.deltaLabel,
                fontSize = 16.sp,
                fontFamily = SpaceGrotesk,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
        }
    }
}

/**
 * Botón de acción sin marco: ícono + etiqueta, sin caja ni borde. Vídeo / Técnica / Historial /
 * Insights viven todos como esta misma forma en vez de tres cajas + un menú desplegable — la
 * cabecera ya no compite en peso visual con el nombre del ejercicio.
 */
@Composable
private fun ExerciseActionIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    modifier: Modifier = Modifier,
    showDot: Boolean = false,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .width(58.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(24.dp))
            if (showDot) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 3.dp, y = (-2).dp)
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(AmberAccent)
                        .border(1.5.dp, SurfaceModal, CircleShape)
                )
            }
        }
        Text(label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = TextSecondary, letterSpacing = 0.3.sp)
    }
}

/**
 * Coach en una línea: sugerencia de progresión o señal de descarga (roadmap §6), más el contexto
 * de la última sesión (volumen, RIR medio) y hacia dónde apunta la tendencia. Reemplaza los
 * banners separados `ProgressionSuggestionBanner`/`DeloadSignalBanner` — antes vivían siempre
 * visibles empujando el campo de peso; ahora es el contenido del ícono "Insights", colapsable.
 */
@Composable
private fun InsightsPanel(
    message: String,
    accent: Color,
    volumeKg: Double,
    avgRir: Double?,
    trendLabel: String?,
    trendUp: Boolean,
    onCollapse: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(accent.copy(alpha = 0.08f))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            Icon(Icons.Filled.Insights, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
            Text(message, fontSize = 13.sp, color = TextSecondary, lineHeight = 17.sp, modifier = Modifier.weight(1f))
            Icon(
                Icons.Filled.ExpandLess,
                contentDescription = "Ocultar",
                tint = TextMuted,
                modifier = Modifier.size(18.dp).clip(CircleShape).clickable { onCollapse() }
            )
        }
        if (volumeKg > 0 || avgRir != null || trendLabel != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                if (volumeKg > 0) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Volumen", fontSize = 12.sp, color = TextMuted)
                        Text("${volumeKg.formatInput()} kg", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                    }
                }
                if (avgRir != null) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("RIR medio", fontSize = 12.sp, color = TextMuted)
                        Text(avgRir.formatInput(), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                    }
                }
                if (trendLabel != null) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Icon(
                            if (trendUp) Icons.AutoMirrored.Filled.TrendingUp else Icons.AutoMirrored.Filled.TrendingDown,
                            contentDescription = null,
                            tint = if (trendUp) GreenAccent else SessionTokens.Caution,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            trendLabel,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (trendUp) GreenAccent else SessionTokens.Caution
                        )
                    }
                }
            }
        }
    }
}

/**
 * RIR en un solo carril segmentado: un único contenedor redondeado con 5 tramos iguales, en vez
 * de 5 botones sueltos con espacio entre ellos (`RirFocusButton`, ahora retirado). Misma
 * interacción, una sola superficie continua — así aparece en el mockup 2a.
 */
@Composable
private fun RirSegmentedLane(selected: Int?, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(999.dp))
            .background(Glass)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        listOf(0, 1, 2, 3, 4).forEach { value ->
            val isSelected = selected == value
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (isSelected) Primary else Color.Transparent)
                    .clickable { onSelect(value) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    if (value == 4) "4+" else "$value",
                    color = if (isSelected) Color.White else TextSecondary,
                    fontFamily = SpaceGrotesk,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
            }
        }
    }
}

/**
 * Lista de los ejercicios de la sesión, para saltar directamente a cualquiera.
 *
 * El carril de progreso de arriba ya permitía saltar, pero a ciegas: son seis segmentos idénticos
 * sin nombre, así que había que acordarse del orden. El caso real —"la máquina que quería está
 * ocupada, hago otro y vuelvo"— es acceso aleatorio, no secuencial, y necesita ver los nombres.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExercisePickerSheet(
    exercises: List<Exercise>,
    currentIndex: Int,
    setsByExercise: Map<String, List<SetRecord>>,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    // `hasRealWork` y no "reps > 0 || weight > 0": el peso pre-rellenado de una serie que aún
    // no se hizo marcaba el ejercicio como 3/4 cuando solo había 2 series registradas.
    fun loggedSets(ex: Exercise) = setsByExercise[ex.id].orEmpty().count { it.hasRealWork }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = SurfaceModal) {
        // LazyColumn: antes era un Column sin scroll, así que con rutinas de 8+ ejercicios (o
        // fuente grande) los últimos quedaban fuera de pantalla y no había forma de elegirlos.
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            val doneCount = exercises.count { ex -> loggedSets(ex) >= ex.targetSets.coerceAtLeast(1) }
            item {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    "EJERCICIOS DE LA SESIÓN",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp,
                    color = TextSecondary
                )
                Text(
                    "$doneCount de ${exercises.size} completados",
                    fontFamily = SpaceGrotesk,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
            }
            }

            itemsIndexed(exercises, key = { _, ex -> ex.id }) { index, ex ->
                val target = ex.targetSets.coerceAtLeast(1)
                val logged = loggedSets(ex)
                val isCurrent = index == currentIndex
                val isDone = logged >= target
                val accent = when {
                    isCurrent -> typeColor(ex.type)
                    isDone -> SessionTokens.Done
                    else -> SessionTokens.Pending
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (isCurrent) typeColor(ex.type).copy(alpha = 0.12f) else Glass)
                        .border(
                            width = 1.dp,
                            color = if (isCurrent) typeColor(ex.type).copy(alpha = 0.5f) else GlassBorder,
                            shape = RoundedCornerShape(14.dp)
                        )
                        .clickable {
                            onSelect(index)
                            onDismiss()
                        }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = if (isCurrent) 1f else 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isDone && !isCurrent) {
                            Icon(Icons.Filled.Check, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                        } else {
                            Text(
                                "${index + 1}",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isCurrent) Color.White else accent
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            ex.name,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isCurrent) TextPrimary else TextSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (ex.muscleGroup.isNotEmpty()) {
                            Text(
                                ex.muscleGroup.uppercase(),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.6.sp,
                                color = TextMuted
                            )
                        }
                    }
                    Text(
                        "$logged/$target",
                        fontFamily = SpaceGrotesk,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = accent
                    )
                }
            }
        }
    }
}

/** Botón circular +/-, sin marco cuadrado — usado por [LineNumberStepper]. */
@Composable
private fun CircleStepButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    background: Color,
    tint: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(background)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(18.dp))
    }
}

/**
 * Peso/reps sin caja: el número vive centrado sobre la columna, con los steppers pegados a los
 * lados en vez de en una fila aparte debajo (reemplaza `FocusedInput` para estos dos campos).
 * El número sigue siendo editable a mano —tocar y escribir— para no perder precisión frente al
 * mockup, que solo anima los steppers.
 */
@Composable
private fun LineNumberStepper(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier,
    keyboardType: KeyboardType = KeyboardType.Decimal,
    step: Double,
    imeAction: ImeAction = ImeAction.Next,
    trailingAction: (() -> Unit)? = null
) {
    val haptic = LocalHapticFeedback.current
    val focusManager = LocalFocusManager.current

    fun bump(delta: Double) {
        val current = value.toDecimalOrNull() ?: 0.0
        val next = (current + delta).coerceAtLeast(0.0)
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        onValueChange(if (keyboardType == KeyboardType.Number) next.toInt().toString() else next.formatInput())
    }

    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        // TextMuted (#4A4A4A, el del mockup) se apoya en un fondo blanco-ish; sobre el #1E1E1E
        // de la zona de registro desaparece. Estas dos etiquetas son las que dicen qué número
        // estás tocando, así que van en TextSecondary.
        Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, color = TextSecondary)
        Spacer(Modifier.height(10.dp))
        // El número lleva `weight(1f)` y los botones un tamaño fijo, no al revés: con el número
        // en ancho fijo (74dp) la fila pedía 178dp dentro de una columna de ~156dp y el Row
        // aplastaba los extremos — de ahí que los círculos salieran ovalados. Ahora sobra o
        // falta espacio en el número, nunca en los botones.
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            CircleStepButton(Icons.Filled.Remove, "Restar", Glass, TextSecondary) { bump(-step) }
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                // Al número le quedan ~70dp entre los dos botones: a 32sp fijos "102,5" se
                // cortaba a "02,5". Se achica según cuántos caracteres hay que mostrar
                // (~0.62em por dígito en SpaceGrotesk Bold). El piso de 14sp alcanza para el
                // valor más largo que acepta [acceptsNumberInput] ("9999,99"): si no cabe, el
                // campo se desplaza y oculta los primeros dígitos — 1233 se leía como "33".
                val density = LocalDensity.current
                val chars = value.length.coerceAtLeast(2)
                val fitted = with(density) { (maxWidth / (chars * 0.62f)).toSp() }
                val numberSize = fitted.value.coerceIn(14f, 32f).sp
                if (value.isEmpty()) {
                    Text("0", fontFamily = SpaceGrotesk, fontSize = 32.sp, fontWeight = FontWeight.Bold, color = TextMuted.copy(alpha = 0.4f))
                }
                BasicTextField(
                    value = value,
                    onValueChange = { if (acceptsNumberInput(it, keyboardType)) onValueChange(it) },
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = androidx.compose.ui.text.TextStyle(
                        fontFamily = SpaceGrotesk,
                        fontSize = numberSize,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        textAlign = TextAlign.Center
                    ),
                    cursorBrush = SolidColor(Primary),
                    keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction),
                    keyboardActions = KeyboardActions(
                        onNext = { focusManager.moveFocus(FocusDirection.Next) },
                        onDone = { focusManager.clearFocus() }
                    ),
                    singleLine = true
                )
            }
            CircleStepButton(Icons.Filled.Add, "Sumar", Primary.copy(alpha = 0.15f), PrimaryLight) { bump(step) }
        }
        if (trailingAction != null) {
            Spacer(Modifier.height(4.dp))
            TextButton(onClick = trailingAction) {
                Text("¿Qué discos pongo?", color = TextSecondary, fontSize = 12.sp)
            }
        }
    }
}

@Composable
fun ActiveExerciseFocusCard(
    exercise: Exercise,
    setNumber: Int,
    totalSets: Int,
    actualSetsCount: Int,
    /** Series ya registradas en este ejercicio durante la sesión — alimenta el log strip. */
    exerciseSets: List<SetRecord> = emptyList(),
    currentSetRecord: SetRecord?,
    previousSetRecord: SetRecord? = null,
    isLastExercise: Boolean = false,
    trainingLevel: TrainingLevel = TrainingLevel.INTERMEDIATE,
    progressionSuggestion: ProgressionSuggestion? = null,
    deloadSignal: DeloadSignal? = null,
    lastSessionSets: List<SetRecord> = emptyList(),
    lastSessionDate: java.util.Date? = null,
    activeRecord: PersonalRecord? = null,
    /** Cronómetro de ejercicio (TIMED / CARDIO). */
    timerSeconds: Int = 0,
    isTimerRunning: Boolean = false,
    onStartTimer: () -> Unit = {},
    onStopTimer: () -> Int = { 0 },
    onResetTimer: () -> Unit = {},
    /** Pistas contextuales aún no vistas, y cómo marcarlas como leídas. */
    pendingHints: List<ExerciseLoggingTutorialPreferences.Hint> = emptyList(),
    onDismissHint: (ExerciseLoggingTutorialPreferences.Hint) -> Unit = {},
    modifier: Modifier = Modifier,
    onSelectSet: (Int) -> Unit = {},
    onReturnToLatest: () -> Unit = {},
    onToggleWarmup: (Int) -> Unit = {},
    onRemoveSet: (Int) -> Unit = {},
    onAddSet: () -> Unit = {},
    onRequestSubstitute: () -> Unit = {},
    onOpenHistory: () -> Unit = {},
    onOpenExercisePicker: () -> Unit = {},
    onUpdateStrengthSet: (weight: Double, reps: Int, rir: Int?) -> Unit = { _, _, _ -> },
    onUpdateTimedSet: (durationSeconds: Int) -> Unit = { _ -> },
    onUpdateCardioSet: (speedKmh: Double, inclinePercent: Double, durationSeconds: Int, cardioZone: Int?) -> Unit = { _, _, _, _ -> },
    onReady: () -> Unit,
    onFinishExercise: () -> Unit,
    onFinishSession: () -> Unit = {}
) {
    val context = LocalContext.current
    // Con las manos sudadas y ruido ambiente, la háptica es el único canal de confirmación
    // fiable de que el toque se registró.
    val haptic = LocalHapticFeedback.current
    val exerciseType = exercise.type
    val targetSets = exercise.targetSets.coerceAtLeast(1)
    val isEditingPastSet = setNumber < actualSetsCount

    // ---- Estado para STRENGTH ----
    val initialWeight = currentSetRecord?.weight?.takeIf { it > 0 }
        ?: previousSetRecord?.weight?.takeIf { it > 0 } ?: 0.0
    val initialReps = currentSetRecord?.reps?.takeIf { it > 0 }
        ?: previousSetRecord?.reps?.takeIf { it > 0 } ?: 0
    var weightText by remember(exercise.id, setNumber) {
        mutableStateOf(if (initialWeight > 0) initialWeight.formatInput() else "")
    }
    var repsText by remember(exercise.id, setNumber) {
        mutableStateOf(if (initialReps > 0) initialReps.toString() else "")
    }
    // Roadmap §6 / rediseno-rutinas.md §4: RIR oculto para BEGINNER — piden dato que no saben
    // estimar todavía y eso envenenaría el propio motor de progresión.
    //
    // Arranca en `null` a propósito: antes se sembraba un 2 que se guardaba aunque el usuario
    // nunca tocara el selector. ProgressionEngine documenta que "solo se usa RIR si hay dato
    // real, nunca se inventa un valor faltante" — pero la UI se lo inventaba antes de que el
    // motor lo viera, con lo cual `avgRirLast3 <= 1.0` no se cumplía nunca y la autorregulación
    // por RIR (y la detección de descarga) estaban muertas en la práctica.
    var rir by remember(exercise.id, setNumber) {
        mutableStateOf(if (trainingLevel == TrainingLevel.BEGINNER) null else currentSetRecord?.rir)
    }

    // ---- Estado para TIMED ----
    val initialDuration = currentSetRecord?.durationSeconds
        ?: previousSetRecord?.durationSeconds ?: 0
    var durationText by remember(exercise.id, setNumber) {
        mutableStateOf(if (initialDuration > 0) initialDuration.toString() else "")
    }

    // ---- Estado para CARDIO ----
    // OJO con las unidades: el modelo guarda SEGUNDOS (`SetRecord.durationSeconds`) pero el campo
    // que ve el usuario está en MINUTOS. Antes se inicializaba el texto con los segundos crudos,
    // así que bastaba salir del ejercicio y volver para que 20 min (=1200 s) se mostrara como
    // "1200" y al guardar se convirtiera en 72.000 s = 20 horas, arrasando el cálculo ACSM de
    // calorías y el balance calórico de nutrición.
    val initialSpeed = currentSetRecord?.speedKmh ?: previousSetRecord?.speedKmh ?: 0.0
    val initialIncline = currentSetRecord?.inclinePercent ?: previousSetRecord?.inclinePercent ?: 0.0
    val initialCardioMinutes =
        (currentSetRecord?.durationSeconds ?: previousSetRecord?.durationSeconds ?: 0) / 60.0
    var speedText by remember(exercise.id, setNumber) {
        mutableStateOf(if (initialSpeed > 0) initialSpeed.formatInput() else "")
    }
    var inclineText by remember(exercise.id, setNumber) {
        mutableStateOf(if (initialIncline > 0) initialIncline.formatInput() else "")
    }
    var cardioDurationText by remember(exercise.id, setNumber) {
        mutableStateOf(if (initialCardioMinutes > 0) initialCardioMinutes.formatInput() else "")
    }
    var cardioZone by remember(exercise.id, setNumber) {
        mutableStateOf(currentSetRecord?.cardioZone ?: previousSetRecord?.cardioZone)
    }
    // Velocidad+inclinación e intensidad son el MISMO dato contado de dos formas, y solo una
    // aplica según la máquina: en cinta el par km/h + % es objetivo y medible; en bici, elíptica,
    // remo o escaladora no hay km/h comparable y lo único honesto es la percepción (Z1–Z5).
    // Mostrar ambos a la vez era pedir el doble de trabajo para registrar una sola cosa.
    val isTreadmill = remember(exercise.equipment, exercise.name) {
        val text = "${exercise.equipment} ${exercise.name}".lowercase()
        listOf("cinta", "trotadora", "caminadora", "treadmill", "cinta de correr")
            .any { text.contains(it) }
    }
    var treadmillMode by remember(exercise.id, setNumber) {
        mutableStateOf(isTreadmill || initialSpeed > 0 || initialIncline > 0)
    }
    // La duración ya no tiene campo propio: el cronómetro ES la duración. Este diálogo es la
    // salida de emergencia para el caso "hice los 20 min sin la app abierta".
    var showCardioDurationDialog by remember(exercise.id, setNumber) { mutableStateOf(false) }
    var showTimedDurationDialog by remember(exercise.id, setNumber) { mutableStateOf(false) }

    var showTechnique by remember(exercise.id) { mutableStateOf(false) }
    // Replegado por defecto (a diferencia del mockup): abrirlo automáticamente ocupaba demasiado
    // espacio antes de llegar al campo de peso, que es lo único que hay que tocar en cada serie.
    var insightsOpen by remember(exercise.id, setNumber) { mutableStateOf(false) }
    var showPlateCalculator by remember { mutableStateOf(false) }

    // Solo se ofrece la calculadora donde tiene sentido: con barra, el número que ves NO es lo
    // que cargas en cada lado.
    val usesBarbell = remember(exercise.equipment) {
        exercise.equipment.lowercase().let { it.contains("barra") || it.contains("barbell") }
    }

    if (showPlateCalculator) {
        PlateCalculatorSheet(
            totalKg = weightText.toDecimalOrNull() ?: 0.0,
            onDismiss = { showPlateCalculator = false }
        )
    }

    // La card se parte en dos: contenido que scrollea y una zona de acción anclada abajo.
    //
    // Antes todo vivía dentro de un único `Column` con `verticalScroll`, con el CTA al final: en un
    // ejercicio con banner de progresión + fila RIR + registro, y con el teclado abierto tapando
    // media pantalla, el botón "LISTO" quedaba bajo el fold y había que scrollear a ciegas para
    // cerrar una serie. `imePadding()` en la zona de acción la levanta con el teclado.
    GlassCard(modifier = modifier.fillMaxWidth(), padding = 0.dp, cornerRadius = 18.dp) {
        Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Identidad del ejercicio: icono de tipo + nombre + grupo muscular/equipo, en vez del
            // bloque centrado con subtítulo separado + menú de opciones que había antes.
            // Proporciones del mockup: icono de 46-48dp, nombre de 19sp con interlineado corto y
            // subtítulo pegado (3-4dp). Con el nombre a 22sp y 7dp de separación, dos líneas de
            // título medían ~73dp contra un icono de 52dp y el bloque se leía desbalanceado.
            // El icono de tipo tampoco se repite ya en el subtítulo: era el mismo glifo dos veces
            // en 60dp de ancho.
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // "Anatomía Luminosa": la miniatura muestra el grupo muscular que este
                // ejercicio enciende, en vez del ícono genérico de tipo (fuerza/tiempo/cardio).
                // Cardio no tiene grupo objetivo, así que ahí se conserva el ícono de tipo.
                MuscleGroupThumbnail(
                    muscleGroupLabel = exercise.muscleGroup,
                    size = 48.dp,
                    cornerRadius = 15.dp,
                    accent = typeColor(exerciseType)
                ) {
                    Icon(exerciseType.icon, contentDescription = null, tint = typeColor(exerciseType), modifier = Modifier.size(25.dp))
                }
                // El nombre abre la lista de ejercicios: es el elemento que ya identifica "en qué
                // ejercicio estoy", así que es el sitio natural para "llévame a otro". El chevron
                // existe solo para que se vea que es tocable.
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onOpenExercisePicker() }
                        .padding(vertical = 2.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            exercise.name,
                            fontFamily = SpaceGrotesk,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                            lineHeight = 23.sp,
                            letterSpacing = (-0.2).sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Icon(
                            Icons.Filled.ExpandMore,
                            contentDescription = "Cambiar de ejercicio",
                            tint = TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    // En cardio, `muscleGroup` y `equipment` valen los dos "Cardio", así que el
                    // subtítulo se leía literalmente "CARDIO · CARDIO". El equipo solo aporta algo
                    // cuando dice algo distinto del grupo.
                    val equipmentLabel = exercise.equipment
                        .takeIf { !it.equals(exercise.muscleGroup, ignoreCase = true) }
                        .orEmpty()
                    if (exercise.muscleGroup.isNotEmpty() || equipmentLabel.isNotEmpty()) {
                        // Dos tonos, como en el mockup: el grupo muscular lleva el color de
                        // acento del tipo de ejercicio, el equipo va en gris.
                        Row {
                            if (exercise.muscleGroup.isNotEmpty()) {
                                Text(
                                    exercise.muscleGroup.uppercase(),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 0.8.sp,
                                    color = typeColor(exerciseType)
                                )
                            }
                            if (exercise.muscleGroup.isNotEmpty() && equipmentLabel.isNotEmpty()) {
                                Text(" · ", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = TextMuted)
                            }
                            if (equipmentLabel.isNotEmpty()) {
                                Text(
                                    equipmentLabel.uppercase(),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 0.8.sp,
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                }
            }

            // Fila de acciones sin marco: Vídeo, Técnica, Historial e Insights. Reemplaza el menú
            // de opciones y la sección "Historial y consejos" plegada — las acciones ahora son
            // visibles de entrada en vez de estar un toque más abajo.
            // El mockup muestra el ícono de Insights siempre, no solo en la serie 1: la
            // sugerencia es del ejercicio, no de una serie puntual, y el ícono desapareciendo al
            // avanzar de serie se leía como un bug.
            val hasInsight = exerciseType != ExerciseType.CARDIO &&
                (deloadSignal != null || progressionSuggestion != null)
            // Distribuidos en todo el ancho, no apilados a la izquierda: con `spacedBy` quedaban
            // pegados al borde y sobraba media card de espacio vacío a la derecha.
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                if (exercise.mediaUrl.isNotEmpty()) {
                    ExerciseActionIcon(
                        icon = Icons.Filled.Videocam,
                        label = "Vídeo",
                        // Monocromo: eran cinco colores (índigo, ámbar, cian, gris) sin significado;
                        // el color queda para lo que está activo o tiene novedad.
                        tint = TextSecondary,
                        onClick = {
                            try {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(exercise.mediaUrl)))
                            } catch (_: Exception) {}
                        }
                    )
                }
                if (exercise.notes.isNotEmpty()) {
                    ExerciseActionIcon(
                        icon = Icons.Outlined.Lightbulb,
                        label = "Técnica",
                        tint = if (showTechnique) PrimaryLight else TextSecondary,
                        onClick = { showTechnique = !showTechnique }
                    )
                }
                ExerciseActionIcon(
                    icon = Icons.Outlined.History,
                    label = "Historial",
                    tint = TextSecondary,
                    onClick = onOpenHistory
                )
                if (hasInsight) {
                    ExerciseActionIcon(
                        icon = Icons.Filled.Insights,
                        label = "Insights",
                        tint = if (insightsOpen) PrimaryLight else TextSecondary,
                        showDot = !insightsOpen,
                        onClick = { insightsOpen = !insightsOpen }
                    )
                }
                // "Cambiar" vivía junto al nombre, robándole 52dp de ancho a un texto que ya se
                // parte en dos líneas. Aquí comparte estética con el resto de acciones del
                // ejercicio, que es lo que es.
                ExerciseActionIcon(
                    icon = Icons.Filled.SwapHoriz,
                    label = "Cambiar",
                    tint = TextSecondary,
                    onClick = onRequestSubstitute
                )
            }

            if (showTechnique && exercise.notes.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(AmberAccent.copy(alpha = 0.08f))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    Icon(Icons.Outlined.Lightbulb, contentDescription = null, tint = AmberAccent, modifier = Modifier.size(16.dp))
                    Text(exercise.notes, fontSize = 13.sp, color = TextSecondary, lineHeight = 17.sp, modifier = Modifier.weight(1f))
                }
            }

            if (hasInsight && insightsOpen) {
                val lastEffectiveSets = lastSessionSets.filterNot { it.isWarmup }
                val lastVolumeKg = lastEffectiveSets.sumOf { it.weight * it.reps }
                val lastAvgRir = lastEffectiveSets.mapNotNull { it.rir }
                    .let { if (it.isNotEmpty()) it.average() else null }
                InsightsPanel(
                    message = deloadSignal?.message ?: progressionSuggestion?.message ?: "",
                    accent = if (deloadSignal != null) SessionTokens.Caution else AmberAccent,
                    volumeKg = lastVolumeKg,
                    avgRir = lastAvgRir,
                    trendUp = deloadSignal == null && (progressionSuggestion is ProgressionSuggestion.IncreaseWeight ||
                        progressionSuggestion is ProgressionSuggestion.IncreaseReps),
                    trendLabel = when {
                        deloadSignal != null -> "Toca descargar"
                        progressionSuggestion is ProgressionSuggestion.IncreaseWeight ||
                            progressionSuggestion is ProgressionSuggestion.IncreaseReps -> "Listo para subir"
                        else -> null
                    },
                    onCollapse = { insightsOpen = false }
                )
            }

            // ============================
            // ZONA DE REGISTRO — superficie propia, elevada sobre la cabecera, deslizable
            // ============================
            // Antes cabecera y registro compartían el mismo fondo y la misma jerarquía: el nombre
            // del ejercicio, los iconos de acción y los kilos que estás metiendo se leían como una
            // sola lista. La zona donde de verdad trabajas es una tarjeta de nivel 2 (#1E1E1E),
            // sin marco: el cambio de fondo ya la separa y el borde de acento solo la encajonaba.
            //
            // Arrastrarla a los lados salta de serie —izquierda a la siguiente, derecha a la
            // anterior— que es como se vuelve a una serie ya cerrada para corregirla. El carril
            // de puntos junto a "SERIE X DE Y" hace de indicador de página.
            val setPages = maxOf(targetSets, totalSets)
            // Dos desplazamientos separados a propósito: `dragOffset` sigue al dedo y se escribe
            // de forma síncrona desde `rememberDraggableState`, y `settleOffset` es el único que
            // se anima. Con un solo `Animatable` había que lanzar una corrutina por cada evento
            // de arrastre y los `snapTo` se cancelaban entre sí, así que el gesto no llegaba
            // nunca al umbral y la tarjeta no se movía.
            var dragOffset by remember { mutableFloatStateOf(0f) }
            val settleOffset = remember { Animatable(0f) }
            val swipeScope = rememberCoroutineScope()
            var zoneWidthPx by remember { mutableFloatStateOf(0f) }
            val swipeThresholdPx = with(LocalDensity.current) { 56.dp.toPx() }

            /** Suelta el arrastre: si [target] no es null salta a esa serie y la trae desde el lado opuesto. */
            suspend fun settle(target: Int?, fromRight: Boolean) {
                val from = if (target == null) dragOffset
                           else if (fromRight) zoneWidthPx * 0.35f else -zoneWidthPx * 0.35f
                dragOffset = 0f
                if (target != null) onSelectSet(target)
                settleOffset.snapTo(from)
                settleOffset.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow))
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .onSizeChanged { zoneWidthPx = it.width.toFloat() }
                    .offset { IntOffset((dragOffset + settleOffset.value).roundToInt(), 0) }
                    .clip(RoundedCornerShape(18.dp))
                    .background(SurfaceElevated)
                    .draggable(
                        orientation = Orientation.Horizontal,
                        state = rememberDraggableState { delta ->
                            // En los extremos la tarjeta cede solo un tercio: se nota que no hay
                            // nada más a ese lado sin que el gesto parezca roto.
                            val atStart = setNumber <= 1 && delta > 0
                            val atEnd = setNumber >= setPages && delta < 0
                            dragOffset += delta * if (atStart || atEnd) 0.3f else 1f
                        },
                        onDragStopped = {
                            when {
                                dragOffset <= -swipeThresholdPx && setNumber < setPages ->
                                    settle(setNumber + 1, fromRight = true)
                                dragOffset >= swipeThresholdPx && setNumber > 1 ->
                                    settle(setNumber - 1, fromRight = false)
                                else -> settle(null, fromRight = false)
                            }
                        }
                    )
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
            // Badge de serie y selector.
            when (exerciseType) {
                // Cardio no emite nada aquí: su estado vive dentro del bloque del cronómetro,
                // en la columna que antes era espacio muerto a la derecha del anillo. Una fila
                // propia para dos palabras costaba 30dp de una pantalla que no cabía.
                ExerciseType.CARDIO -> Unit
                else -> {
                    val typeAccent = typeColor(exerciseType)
                    val labelColor = if (!isEditingPastSet && setNumber >= targetSets) GreenAccent
                                      else if (isEditingPastSet) AmberAccent else typeAccent
                    val totalDots = maxOf(targetSets, totalSets)
                    // Etiqueta de texto plano en vez de pastilla de color sólido (mockup 2a): el
                    // estado se sigue comunicando por color, pero sin la caja rellena que competía
                    // visualmente con el resto de la cabecera, ya despojada de marcos. El carril de
                    // puntos a la derecha —que se había perdido al quitar la pastilla— vuelve tal
                    // como está en el mockup.
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            // "SERIE 2" no dice cuánto falta. `totalSets` ya se calculaba y se
                            // pasaba a esta card, pero no se usaba en ninguna parte.
                            (if (isEditingPastSet) "EDITANDO SERIE $setNumber"
                            else if (setNumber > targetSets) "SERIE EXTRA $setNumber"
                            else "SERIE $setNumber DE $totalDots").uppercase(),
                            color = labelColor,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            letterSpacing = 1.2.sp
                        )
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.End)
                        ) {
                            repeat(totalDots) { i ->
                                // Tres estados, no dos: la serie en curso, las que ya tienen
                                // datos y las que siguen vacías. Con solo dos no había forma de
                                // ver de un vistazo cuántas series llevabas hechas.
                                // hasRealWork: un peso pre-rellenado sin reps (o la serie copiada
                                // tras el descanso) no es una serie hecha.
                                val logged = exerciseSets.getOrNull(i)?.hasRealWork == true
                                Box(
                                    modifier = Modifier
                                        .width(22.dp)
                                        .height(5.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(
                                            when {
                                                i + 1 == setNumber -> labelColor
                                                logged -> SessionTokens.ProgressTrackFilled
                                                else -> SessionTokens.ProgressTrack
                                            }
                                        )
                                )
                            }
                        }
                    }
                }
            }

            // Récord recién batido — por encima de todo lo demás, es la única celebración del flujo.
            if (activeRecord != null) {
                PersonalRecordBanner(activeRecord)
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
                        Text(targetRepsLabel, fontSize = 12.sp, color = TextSecondary, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(6.dp))
                    }
                    // "¿Cuánto peso uso?" — solo cuando el campo está vacío porque no hay
                    // histórico, que es el instante exacto de la duda. Antes esto era la
                    // pantalla 3 de 4 de un tutorial que se veía antes de llegar al ejercicio.
                    if (ExerciseLoggingTutorialPreferences.Hint.FIRST_WEIGHT in pendingHints &&
                        weightText.isEmpty() && lastSessionSets.isEmpty()
                    ) {
                        CoachMark(
                            "Empieza conservador. Si al terminar la serie sientes que te quedaban " +
                                "2 o 3 repeticiones antes de fallar, vas bien."
                        ) { onDismissHint(ExerciseLoggingTutorialPreferences.Hint.FIRST_WEIGHT) }
                    }

                    // Peso y reps sin caja: el número vive sobre una línea, no dentro de un marco
                    // anidado dentro de la card. Los steppers ahora van pegados al número en vez
                    // de en una fila aparte debajo.
                    // 16dp entre peso y reps: con 8dp el "+" del peso tocaba el "−" de reps y los
                    // dos steppers se leían como una sola fila de cuatro botones.
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        LineNumberStepper(
                            label = "PESO · KG",
                            value = weightText,
                            onValueChange = {
                                weightText = it
                                onUpdateStrengthSet(it.toDecimalOrNull() ?: 0.0, repsText.toIntOrNull() ?: 0, rir)
                            },
                            modifier = Modifier.weight(1f),
                            // Escalón real del material: no sirve ofrecer ±2.5 kg en mancuernas
                            // que van de 2 en 2, ni ±1.25 en una polea cuyo stack se mueve de 5 en 5.
                            step = plateStepFor(exercise.equipment),
                            trailingAction = if (usesBarbell) {
                                { showPlateCalculator = true }
                            } else null
                        )
                        LineNumberStepper(
                            label = "REPS",
                            value = repsText,
                            onValueChange = {
                                repsText = it
                                onUpdateStrengthSet(weightText.toDecimalOrNull() ?: 0.0, it.toIntOrNull() ?: 0, rir)
                            },
                            modifier = Modifier.weight(1f),
                            keyboardType = KeyboardType.Number,
                            step = 1.0,
                            imeAction = ImeAction.Done
                        )
                    }
                    HorizontalDivider(color = GlassBorder)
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
                            if (ExerciseLoggingTutorialPreferences.Hint.RIR in pendingHints) {
                                CoachMark(
                                    "RIR es cuántas repeticiones te sobraron al terminar la serie. " +
                                        "Se usa para saber cuándo subir el peso."
                                ) { onDismissHint(ExerciseLoggingTutorialPreferences.Hint.RIR) }
                                Spacer(Modifier.height(8.dp))
                            }
                            // Un solo carril segmentado en vez de 5 botones sueltos con espacio
                            // entre ellos: el mismo control, pero una única superficie continua.
                            RirSegmentedLane(
                                selected = rir,
                                onSelect = { value ->
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    rir = value
                                    onUpdateStrengthSet(weightText.toDecimalOrNull() ?: 0.0, repsText.toIntOrNull() ?: 0, value)
                                }
                            )
                        }
                    }
                }

                ExerciseType.TIMED -> {
                    // La sugerencia de progresión (TIMED también progresa, por tiempo) vive en el
                    // panel de Insights de arriba, igual que en STRENGTH.
                    if (ExerciseLoggingTutorialPreferences.Hint.TIMED in pendingHints) {
                        CoachMark("Pulsa EMPEZAR cuando arranques. Nosotros contamos el tiempo.") {
                            onDismissHint(ExerciseLoggingTutorialPreferences.Hint.TIMED)
                        }
                    }
                    // Un solo número en pantalla, como en cardio: el anillo muestra lo cronometrado
                    // o, parado, lo escrito a mano. Antes debajo había además un campo de 80dp con
                    // −/+ que repetía el mismo dato y empujaba el CTA fuera de la pantalla.
                    val timedAccent = typeColor(ExerciseType.TIMED)
                    val shownSeconds = if (isTimerRunning || timerSeconds > 0) timerSeconds
                                       else durationText.toIntOrNull() ?: 0
                    if (showTimedDurationDialog) {
                        CardioDurationDialog(
                            title = "Duración de la serie",
                            hint = "En segundos. Sustituye al cronómetro.",
                            suffix = "s",
                            initialValue = if (shownSeconds > 0) shownSeconds.toString() else "",
                            accent = timedAccent,
                            onDismiss = { showTimedDurationDialog = false },
                            onConfirm = { value ->
                                showTimedDurationDialog = false
                                val secs = value.roundToInt().coerceIn(0, 3600)
                                durationText = if (secs > 0) secs.toString() else ""
                                onResetTimer()
                                onUpdateTimedSet(secs)
                            }
                        )
                    }
                    ExerciseTimer(
                        seconds = shownSeconds,
                        isRunning = isTimerRunning,
                        targetSeconds = exercise.effectiveDurationSeconds,
                        accent = timedAccent,
                        onStart = onStartTimer,
                        onStop = {
                            val elapsed = onStopTimer()
                            if (elapsed > 0) {
                                durationText = elapsed.toString()
                                onUpdateTimedSet(elapsed)
                            }
                        },
                        onReset = {
                            onResetTimer()
                            durationText = ""
                            onUpdateTimedSet(0)
                        },
                        onEdit = { showTimedDurationDialog = true },
                        canResume = timerSeconds > 0
                    )
                }

                ExerciseType.CARDIO -> {
                    if (ExerciseLoggingTutorialPreferences.Hint.CARDIO in pendingHints) {
                        CoachMark(
                            "Toca el círculo para arrancar y para pausar. Al terminar el cardio, " +
                                "el botón de abajo guarda el tiempo que marque el cronómetro."
                        ) { onDismissHint(ExerciseLoggingTutorialPreferences.Hint.CARDIO) }
                    }

                    val cardioAccent = typeColor(ExerciseType.CARDIO)
                    // El cronómetro es la duración: mientras corre manda él; parado, manda el
                    // valor que el usuario haya escrito a mano (que pone el cronómetro a cero
                    // justamente para que no haya dos números distintos diciendo lo mismo).
                    val typedCardioSeconds = ((cardioDurationText.toDecimalOrNull() ?: 0.0) * 60).toInt()
                    val cardioSeconds = if (isTimerRunning || timerSeconds > 0) timerSeconds
                                        else typedCardioSeconds

                    if (showCardioDurationDialog) {
                        CardioDurationDialog(
                            initialValue = if (cardioSeconds > 0) (cardioSeconds / 60.0).formatInput() else "",
                            accent = cardioAccent,
                            onDismiss = { showCardioDurationDialog = false },
                            onConfirm = { minutes ->
                                showCardioDurationDialog = false
                                cardioDurationText = minutes.formatInput()
                                // Sin esto quedarían dos duraciones en pantalla: la del anillo
                                // (cronómetro) y la escrita. El anillo pasa a mostrar la escrita.
                                onResetTimer()
                                onUpdateCardioSet(
                                    speedText.toDecimalOrNull() ?: 0.0,
                                    inclineText.toDecimalOrNull() ?: 0.0,
                                    (minutes * 60).toInt(),
                                    cardioZone
                                )
                            }
                        )
                    }

                    val speedVal = speedText.toDecimalOrNull() ?: 0.0
                    CardioTimerBlock(
                        seconds = cardioSeconds,
                        canResume = timerSeconds > 0,
                        isRunning = isTimerRunning,
                        targetSeconds = exercise.effectiveDurationSeconds,
                        accent = cardioAccent,
                        statusLabel = when {
                            isEditingPastSet -> "EDITANDO"
                            isTimerRunning -> "EN CURSO"
                            cardioSeconds > 0 -> "REGISTRADO"
                            else -> "SIN EMPEZAR"
                        },
                        // La distancia solo existe en cinta, y es derivada: nunca ocupa una fila
                        // propia — se cuela en el hueco que dejaba el anillo.
                        detailLabel = if (treadmillMode && speedVal > 0 && cardioSeconds > 0)
                            "≈ ${"%.2f".format(speedVal * (cardioSeconds / 3600.0))} km"
                        else null,
                        onToggle = {
                            if (isTimerRunning) {
                                val elapsed = onStopTimer()
                                if (elapsed > 0) {
                                    cardioDurationText = (elapsed / 60.0).formatInput()
                                    onUpdateCardioSet(
                                        speedText.toDecimalOrNull() ?: 0.0,
                                        inclineText.toDecimalOrNull() ?: 0.0,
                                        elapsed,
                                        cardioZone
                                    )
                                }
                            } else {
                                onStartTimer()
                            }
                        },
                        onEditDuration = { showCardioDurationDialog = true },
                        onReset = {
                            onResetTimer()
                            cardioDurationText = ""
                            onUpdateCardioSet(
                                speedText.toDecimalOrNull() ?: 0.0,
                                inclineText.toDecimalOrNull() ?: 0.0,
                                0,
                                cardioZone
                            )
                        }
                    )

                    // Un bloque u otro, nunca los dos: en cinta el dato objetivo (km/h + %) manda
                    // y la percepción sobra; fuera de la cinta pasa exactamente lo contrario.
                    //
                    // Cabecera y filas van en una sola Column con su propio espaciado corto: como
                    // hermanos sueltos de la zona de registro heredaban los 14dp de separación
                    // entre TODOS ellos, y el bloque se abría un boquete bajo el rótulo "CINTA".
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        CardioDetailHeader(
                            title = if (treadmillMode) "CINTA" else "INTENSIDAD",
                            actionLabel = if (treadmillMode) "No es cinta" else "Es cinta",
                            accent = cardioAccent,
                            onToggle = {
                                treadmillMode = !treadmillMode
                                // Al cambiar de modo se limpia el dato del modo que se abandona: si
                                // no, se guardaría una velocidad de una bici o una zona de una cinta
                                // que el usuario nunca vio en pantalla.
                                if (treadmillMode) {
                                    cardioZone = null
                                } else {
                                    speedText = ""
                                    inclineText = ""
                                }
                                onUpdateCardioSet(
                                    if (treadmillMode) speedText.toDecimalOrNull() ?: 0.0 else 0.0,
                                    if (treadmillMode) inclineText.toDecimalOrNull() ?: 0.0 else 0.0,
                                    cardioSeconds,
                                    if (treadmillMode) null else cardioZone
                                )
                            }
                        )

                        if (treadmillMode) {
                            InlineStepperRow(
                                label = "Velocidad · km/h",
                                value = speedText,
                                step = 0.5,
                                accent = cardioAccent,
                                onValueChange = {
                                    speedText = it
                                    onUpdateCardioSet(
                                        it.toDecimalOrNull() ?: 0.0,
                                        inclineText.toDecimalOrNull() ?: 0.0,
                                        cardioSeconds,
                                        cardioZone
                                    )
                                }
                            )
                            InlineStepperRow(
                                label = "Inclinación · %",
                                value = inclineText,
                                step = 0.5,
                                accent = cardioAccent,
                                onValueChange = {
                                    inclineText = it
                                    onUpdateCardioSet(
                                        speedText.toDecimalOrNull() ?: 0.0,
                                        it.toDecimalOrNull() ?: 0.0,
                                        cardioSeconds,
                                        cardioZone
                                    )
                                }
                            )
                        } else {
                            CardioIntensitySlider(
                                selected = cardioZone,
                                accent = cardioAccent,
                                onSelect = { zone ->
                                    cardioZone = zone
                                    onUpdateCardioSet(
                                        speedText.toDecimalOrNull() ?: 0.0,
                                        inclineText.toDecimalOrNull() ?: 0.0,
                                        cardioSeconds,
                                        zone
                                    )
                                }
                            )
                        }
                    }
                }
            }
            } // fin de la zona de registro

            // "Última vez" en una sola línea, clickeable: reemplaza la sección plegada de antes.
            // La sugerencia de progresión ahora vive arriba, en el panel de Insights; las notas
            // técnicas, bajo el ícono "Técnica". Esto es lo único que queda aquí.
            if (lastSessionSets.isNotEmpty()) {
                LastTimeRow(
                    sets = lastSessionSets,
                    date = lastSessionDate,
                    type = exerciseType,
                    onClick = onOpenHistory
                )
            }
        }

        // ============================
        // ZONA DE ACCIONES — anclada, nunca scrollea, sube con el teclado
        // ============================
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            when {
                exerciseType == ExerciseType.CARDIO -> {
                    // Un único botón, no tres. Antes convivían "PARAR" (cronómetro), "TERMINAR
                    // CARDIO" y "Saltar ejercicio": los dos últimos llevaban literalmente al mismo
                    // sitio (`onFinishExercise`) y solo se diferenciaban en que uno guardaba. Ahora
                    // el mismo botón cambia de identidad según haya algo que guardar o no.
                    val typedCardioSeconds = ((cardioDurationText.toDecimalOrNull() ?: 0.0) * 60).toInt()
                    val hasCardioWork = isTimerRunning || timerSeconds > 0 || typedCardioSeconds > 0

                    /**
                     * Vuelca lo que haya en pantalla a la serie. Con el cronómetro corriendo, el
                     * dato bueno es el tiempo transcurrido: antes se guardaba `cardioDurationText`,
                     * que solo se escribía al pulsar PARAR — así que terminar el cardio sin pausar
                     * primero registraba una sesión de 0 minutos.
                     */
                    fun commitCardio() {
                        val elapsed = if (isTimerRunning) onStopTimer() else 0
                        val seconds = when {
                            elapsed > 0 -> elapsed
                            timerSeconds > 0 -> timerSeconds
                            else -> typedCardioSeconds
                        }
                        if (elapsed > 0) cardioDurationText = (elapsed / 60.0).formatInput()
                        onUpdateCardioSet(
                            speedText.toDecimalOrNull() ?: 0.0,
                            inclineText.toDecimalOrNull() ?: 0.0,
                            seconds,
                            cardioZone
                        )
                    }

                    when {
                        isEditingPastSet -> SessionCta(
                            text = "GUARDAR CAMBIOS",
                            icon = Icons.Filled.Check,
                            containerColor = SessionTokens.Now,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                commitCardio()
                                onReturnToLatest()
                            }
                        )

                        // Sin nada registrado no hay nada que "terminar": lo honesto es ofrecer
                        // saltarlo, y en gris, no con el peso visual de la acción principal.
                        !hasCardioWork && !isLastExercise -> SessionCta(
                            text = "SALTAR EJERCICIO",
                            icon = Icons.Filled.SkipNext,
                            containerColor = Glass,
                            contentColor = TextSecondary,
                            onClick = { onFinishExercise() }
                        )

                        else -> SessionCta(
                            text = if (isLastExercise) "FIN ENTRENAMIENTO" else "TERMINAR CARDIO",
                            icon = if (isLastExercise) Icons.Filled.Flag else Icons.Filled.Check,
                            containerColor = if (isLastExercise) SessionTokens.Done else Secondary,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                commitCardio()
                                if (isLastExercise) onFinishSession() else onFinishExercise()
                            }
                        )
                    }
                }

                isEditingPastSet -> {
                    // Editar una serie pasada es "ahora", no una advertencia: iba en ámbar, que
                    // ahora está reservado en exclusiva para el récord personal.
                    SessionCta(
                        text = "GUARDAR CAMBIOS",
                        icon = Icons.Filled.Check,
                        containerColor = SessionTokens.Now,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            if (exerciseType == ExerciseType.TIMED)
                                onUpdateTimedSet(durationText.toIntOrNull() ?: 0)
                            else
                                onUpdateStrengthSet(weightText.toDecimalOrNull() ?: 0.0, repsText.toIntOrNull() ?: 0, rir)
                            onReturnToLatest()
                        }
                    )
                }

                isLastExercise && setNumber >= targetSets -> {
                    SessionCta(
                        text = "FIN ENTRENAMIENTO",
                        icon = Icons.Filled.Flag,
                        containerColor = SessionTokens.Done,
                        height = 64.dp,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            if (exerciseType == ExerciseType.TIMED)
                                onUpdateTimedSet(durationText.toIntOrNull() ?: 0)
                            else
                                onUpdateStrengthSet(weightText.toDecimalOrNull() ?: 0.0, repsText.toIntOrNull() ?: 0, rir)
                            onFinishSession()
                        }
                    )
                    TextButton(
                        onClick = {
                            if (exerciseType == ExerciseType.TIMED)
                                onUpdateTimedSet(durationText.toIntOrNull() ?: 0)
                            else
                                onUpdateStrengthSet(weightText.toDecimalOrNull() ?: 0.0, repsText.toIntOrNull() ?: 0, rir)
                            onReady()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Hacer otra serie (iniciar descanso)", color = TextSecondary, fontSize = 13.sp)
                    }
                }

                else -> {
                    if (ExerciseLoggingTutorialPreferences.Hint.REST in pendingHints) {
                        CoachMark(
                            "Al cerrar la serie arranca el descanso. Te avisamos aunque salgas de " +
                                "la app, y puedes seguir corrigiendo mientras tanto."
                        ) { onDismissHint(ExerciseLoggingTutorialPreferences.Hint.REST) }
                    }
                    fun commitCurrentSet() {
                        if (exerciseType == ExerciseType.TIMED)
                            onUpdateTimedSet(durationText.toIntOrNull() ?: 0)
                        else
                            onUpdateStrengthSet(weightText.toDecimalOrNull() ?: 0.0, repsText.toIntOrNull() ?: 0, rir)
                    }
                    // Saltar + CTA en una sola barra horizontal (mockup 2a) en vez de botón
                    // primario + TextButton apilados: el salto al siguiente ejercicio deja de
                    // sentirse como una salida secundaria y pasa a vivir junto a la acción principal.
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (!isLastExercise) {
                            // Solo el icono: la palabra "SALTAR" a 9sp bajo el glifo era ilegible
                            // y desalineaba la altura del texto contra el CTA de al lado.
                            Box(
                                modifier = Modifier
                                    .size(58.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(Glass)
                                    .border(1.dp, GlassBorder, RoundedCornerShape(18.dp))
                                    .clickable {
                                        commitCurrentSet()
                                        onFinishExercise()
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Filled.SkipNext,
                                    contentDescription = "Saltar al siguiente ejercicio",
                                    tint = TextSecondary,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                        // Reloj, no check: lo que pasa al tocar es que arranca el descanso, y ese
                        // es el icono con el que el mockup marca el tiempo de descanso.
                        SessionCta(
                            text = "SERIE HECHA · ${exercise.effectiveRestSeconds}s",
                            icon = Icons.Outlined.Timer,
                            containerColor = SessionTokens.Now,
                            height = 58.dp,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                commitCurrentSet()
                                onReady()
                            }
                        )
                    }
                }
            }
        }
        }
    }
}

@Composable
fun FocusedInput(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier,
    // Decimal por defecto: con `Number` varios teclados no ofrecen separador decimal, así que
    // medios kilos (22.5) quedaban imposibles de escribir. Reps y segundos sí son enteros.
    keyboardType: KeyboardType = KeyboardType.Decimal,
    // Paso del stepper. `null` oculta los botones (campos donde no hay incremento natural).
    step: Double? = null,
    imeAction: ImeAction = ImeAction.Next,
    /** Acción secundaria bajo el campo (hoy: abrir la calculadora de discos). */
    trailingAction: (() -> Unit)? = null
) {
    val haptic = LocalHapticFeedback.current
    val focusManager = LocalFocusManager.current

    fun bump(delta: Double) {
        val current = value.toDecimalOrNull() ?: 0.0
        val next = (current + delta).coerceAtLeast(0.0)
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        onValueChange(if (keyboardType == KeyboardType.Number) next.toInt().toString() else next.formatInput())
    }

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
                // El número que estás por escribir es lo único que miras: tiene que dominar la
                // pantalla, no competir de tú a tú con el nombre del ejercicio.
                fontSize = 44.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            ),
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction),
            keyboardActions = KeyboardActions(
                onNext = { focusManager.moveFocus(FocusDirection.Next) },
                onDone = { focusManager.clearFocus() }
            ),
            singleLine = true
        )
        // Steppers: el 90% de los cambios reales son un escalón arriba o abajo, y hacerlos por
        // teclado costaba abrir el teclado, borrar dígito a dígito y volver a escribir.
        if (step != null) {
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StepperButton(Icons.Filled.Remove, "Restar", Modifier.weight(1f)) { bump(-step) }
                StepperButton(Icons.Filled.Add, "Sumar", Modifier.weight(1f)) { bump(step) }
            }
        }
        if (trailingAction != null) {
            TextButton(onClick = trailingAction) {
                Text("¿Qué discos pongo?", color = TextSecondary, fontSize = 12.sp)
            }
        }
    }
}

/**
 * Pista contextual: aparece anclada a lo que el usuario está a punto de usar y se desvanece
 * sola a los pocos segundos, además de poder tocarse para cerrarla antes.
 *
 * Antes se quedaba en pantalla indefinidamente hasta que el usuario la tocara explícitamente —
 * como nadie toca un texto informativo antes de ir al control real, terminaba sintiéndose "pegada"
 * en cada serie de cada ejercicio en vez de una pista que se ve una vez y desaparece.
 */
@Composable
private fun CoachMark(text: String, autoDismissMs: Long = 4500, onDismiss: () -> Unit) {
    LaunchedEffect(text) {
        kotlinx.coroutines.delay(autoDismissMs)
        onDismiss()
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(SessionTokens.Now.copy(alpha = 0.12f))
            .border(1.dp, SessionTokens.Now.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
            .clickable { onDismiss() }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            Icons.Outlined.Lightbulb,
            contentDescription = null,
            tint = PrimaryLight,
            modifier = Modifier.size(16.dp)
        )
        Text(text, fontSize = 12.sp, color = TextPrimary, lineHeight = 16.sp, modifier = Modifier.weight(1f))
        Icon(
            Icons.Filled.Check,
            contentDescription = "Entendido",
            tint = TextSecondary,
            modifier = Modifier.size(16.dp)
        )
    }
}

/**
 * Modal de historial: últimas sesiones registradas de este ejercicio, con un resumen
 * (mejor serie, volumen medio, sesiones) arriba y el detalle por sesión abajo. Reemplaza al
 * "Última vez" de una sola serie que había antes — ahora esa fila es la puerta de entrada a este
 * detalle completo.
 *
 * Free ve las últimas [ActiveSessionViewModel.FREE_HISTORY_SESSIONS] sesiones (ya recortadas en
 * [history] por el ViewModel); si hay más ([totalSessionsCount] mayor a lo mostrado), se ofrece
 * el resto detrás del CTA de Premium en vez de truncar en silencio.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExerciseHistoryModal(
    exerciseName: String,
    type: ExerciseType,
    history: List<ExerciseSessionLog>,
    isLoading: Boolean,
    isProUser: Boolean,
    totalSessionsCount: Int,
    onUpgradeClick: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = SurfaceModal) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        "HISTORIAL DEL EJERCICIO",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                        color = PrimaryLight
                    )
                    Text(
                        exerciseName,
                        fontFamily = SpaceGrotesk,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        lineHeight = 22.sp
                    )
                }
                Icon(
                    Icons.Filled.Close,
                    contentDescription = "Cerrar",
                    tint = TextSecondary,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Glass)
                        .clickable { onDismiss() }
                        .padding(9.dp)
                )
            }

            when {
                isLoading -> {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = PrimaryLight, modifier = Modifier.size(28.dp), strokeWidth = 3.dp)
                    }
                }
                history.isEmpty() -> {
                    Text(
                        "Todavía no hay series registradas de este ejercicio en sesiones anteriores.",
                        fontSize = 13.sp,
                        color = TextSecondary,
                        modifier = Modifier.padding(vertical = 16.dp)
                    )
                }
                else -> {
                    val allSets = history.flatMap { it.sets }
                    val bestSet = allSets.maxByOrNull { personalBestScore(it) ?: -1.0 }
                    val avgScore = history.map { log -> sessionScore(log.sets, type) }.average()

                    // Columnas con peso y una línea: con anchos libres, un valor largo empujaba
                    // "SESIONES" fuera de la pantalla.
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Column(modifier = Modifier.weight(1.2f)) {
                            Text("MEJOR SERIE", fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp, color = TextMuted, maxLines = 1)
                            Text(
                                bestSet?.let { formatSet(it, type) } ?: "—",
                                fontSize = 16.sp, fontWeight = FontWeight.Bold, color = TextPrimary,
                                maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                        }
                        Column(modifier = Modifier.weight(1.2f)) {
                            Text(
                                if (type == ExerciseType.STRENGTH) "VOLUMEN MEDIO" else "PROMEDIO",
                                fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp, color = TextMuted, maxLines = 1
                            )
                            Text(
                                formatSessionScore(avgScore, type), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = TextPrimary,
                                maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                        }
                        Column(modifier = Modifier.weight(0.8f)) {
                            Text("SESIONES", fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp, color = TextMuted)
                            Text("$totalSessionsCount", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                        }
                    }

                    Column(modifier = Modifier.fillMaxWidth()) {
                        HorizontalDivider(color = GlassBorder)
                        history.forEachIndexed { index, log ->
                            val isPr = log.sets.any { it.isPersonalBest }
                            val rirs = log.sets.mapNotNull { it.rir }.distinct()
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 13.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    java.text.SimpleDateFormat("d MMM", java.util.Locale("es")).format(java.util.Date(log.timestampMs)),
                                    fontSize = 12.sp,
                                    color = TextSecondary,
                                    modifier = Modifier.width(52.dp)
                                )
                                Text(
                                    setsSummary(log.sets, type),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (isPr) {
                                    Text("PR", fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp, color = GreenAccent)
                                } else if (type == ExerciseType.STRENGTH && rirs.size == 1) {
                                    Text("RIR ${rirs.first()}", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = TextMuted)
                                }
                            }
                            if (index != history.lastIndex) HorizontalDivider(color = GlassBorder)
                        }
                    }

                    if (!isProUser && totalSessionsCount > history.size) {
                        val hiddenCount = totalSessionsCount - history.size
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Brush.linearGradient(listOf(Primary.copy(alpha = 0.16f), AmberAccent.copy(alpha = 0.14f))))
                                .clickable { onUpgradeClick() }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                Icons.Outlined.WorkspacePremium,
                                contentDescription = null,
                                tint = AmberAccent,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                "Hazte Premium para ver $hiddenCount ${if (hiddenCount == 1) "sesión más" else "sesiones más"} de este ejercicio",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = TextPrimary,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Sustitución de ejercicio a mitad de sesión.
 *
 * "La máquina está ocupada" es la situación más común del gimnasio real, y hasta ahora la única
 * salida era saltar el ejercicio y perder el registro del día. El cambio vale solo para esta
 * sesión: no reescribe la rutina.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SubstituteExerciseSheet(
    currentName: String,
    substitutes: List<CatalogExercise>,
    onSelect: (CatalogExercise) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = SurfaceModal) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                "Cambiar $currentName",
                fontFamily = SpaceGrotesk,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
                color = TextPrimary
            )
            Text(
                "Solo por hoy. Tu rutina no cambia.",
                fontSize = 12.sp,
                color = TextSecondary
            )
            if (substitutes.isEmpty()) {
                Text(
                    "No encontramos alternativas para este grupo muscular en el catálogo.",
                    fontSize = 13.sp,
                    color = TextSecondary,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            } else {
                substitutes.forEach { alt ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Glass)
                            .clickable { onSelect(alt) }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                alt.name,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = TextPrimary
                            )
                            if (alt.equipment.isNotEmpty()) {
                                Text(alt.equipment, fontSize = 11.sp, color = TextSecondary)
                            }
                        }
                        Icon(
                            Icons.Filled.SwapHoriz,
                            contentDescription = null,
                            tint = SessionTokens.Now,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Calculadora de discos: qué poner en cada lado de la barra.
 *
 * Elimina el cálculo mental entre series, que es cuando peor se piensa. Solo tiene sentido con
 * barra — en mancuernas o máquina el número que ves ya es el peso.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlateCalculatorSheet(
    totalKg: Double,
    onDismiss: () -> Unit
) {
    // Discos de un gimnasio chileno estándar, de mayor a menor.
    val availablePlates = listOf(20.0, 15.0, 10.0, 5.0, 2.5, 1.25)
    val barWeight = 20.0

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = SurfaceModal) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                "Discos por lado",
                fontFamily = SpaceGrotesk,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
                color = TextPrimary
            )
            Text(
                "Barra de ${barWeight.formatInput()} kg · total ${totalKg.formatInput()} kg",
                fontSize = 12.sp,
                color = TextSecondary
            )

            val perSide = (totalKg - barWeight) / 2.0
            if (perSide <= 0) {
                Text(
                    "Con ${totalKg.formatInput()} kg no hace falta cargar discos.",
                    fontSize = 14.sp,
                    color = TextSecondary,
                    textAlign = TextAlign.Center
                )
            } else {
                // Greedy de mayor a menor: es exactamente cómo se carga una barra en la práctica.
                var remaining = perSide
                val plates = buildList {
                    availablePlates.forEach { plate ->
                        while (remaining >= plate - 0.001) {
                            add(plate)
                            remaining -= plate
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        plates.joinToString("  +  ") { it.formatInput() },
                        fontFamily = SpaceGrotesk,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = SessionTokens.Now,
                        textAlign = TextAlign.Center
                    )
                }
                if (remaining > 0.01) {
                    Text(
                        "Faltan ${remaining.formatInput()} kg por lado: no hay disco para esa fracción.",
                        fontSize = 12.sp,
                        color = SessionTokens.Caution,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

/**
 * Cronómetro del ejercicio, para plancha/isométricos y bloques de cardio.
 *
 * Sustituye a "escribe a mano cuántos segundos aguantaste": nadie teclea "42" mientras sostiene
 * una plancha, así que ese dato era siempre una estimación de memoria. El campo manual sigue ahí
 * como salida de emergencia, pero en segundo plano.
 */
@Composable
private fun ExerciseTimer(
    seconds: Int,
    isRunning: Boolean,
    targetSeconds: Int?,
    accent: Color,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onReset: () -> Unit,
    onEdit: () -> Unit,
    // Hay tiempo CRONOMETRADO que reanudar. Distinto de `seconds > 0`: un valor escrito a mano
    // también se muestra en el anillo, pero el cronómetro arrancaría desde cero.
    canResume: Boolean = seconds > 0
) {
    val haptic = LocalHapticFeedback.current
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ProgressRing(
            progress = if (targetSeconds != null && targetSeconds > 0)
                seconds.toFloat() / targetSeconds else 0f,
            color = accent,
            strokeWidth = 12.dp,
            animated = false,
            modifier = Modifier.size(180.dp)
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    "%02d:%02d".format(seconds / 60, seconds % 60),
                    fontFamily = SpaceGrotesk,
                    fontSize = 44.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = TextPrimary
                )
                if (targetSeconds != null && targetSeconds > 0) {
                    Text("objetivo ${targetSeconds}s", fontSize = 11.sp, color = TextSecondary)
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(56.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (isRunning) SessionTokens.Caution else accent)
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        if (isRunning) onStop() else onStart()
                    },
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        if (isRunning) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        if (isRunning) "PARAR" else if (canResume) "SEGUIR" else "EMPEZAR",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = Color.White
                    )
                }
            }
        }
        // Acciones secundarias, chicas: corregir a mano o empezar de cero. Con el cronómetro
        // corriendo no hay nada que editar y la fila desaparece.
        if (!isRunning) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TimerMiniAction(Icons.Filled.Edit, "Escribir", Modifier.width(120.dp), onEdit)
                if (seconds > 0) {
                    TimerMiniAction(Icons.Filled.Refresh, "Reiniciar", Modifier.width(120.dp), onReset)
                }
            }
        }
    }
}

/**
 * Cronómetro de cardio: el anillo ES el control.
 *
 * Antes debajo del anillo había un botón grande que decía "PARAR" mientras corría. Ese botón
 * ocupaba 68dp de una pantalla que ya no cabía, y sobre todo repetía un concepto: en la misma
 * vista convivían "PARAR", "TERMINAR CARDIO" y "Saltar ejercicio", y el usuario no tenía forma de
 * saber cuál de los tres cerraba el ejercicio. Al meter el control dentro del anillo queda una
 * sola cosa que se lee como cronómetro (arrancar/pausar) y una sola que cierra el ejercicio.
 *
 * "Pausar" y no "parar": parar suena a terminal, y no lo es — el tiempo sigue ahí y se puede
 * reanudar. Reiniciar y editar a mano flanquean el anillo, así que no cuestan altura.
 */
@Composable
private fun CardioTimerBlock(
    seconds: Int,
    isRunning: Boolean,
    targetSeconds: Int?,
    accent: Color,
    statusLabel: String,
    detailLabel: String?,
    onToggle: () -> Unit,
    onEditDuration: () -> Unit,
    onReset: () -> Unit,
    // Ver ExerciseTimer: lo escrito a mano se muestra, pero no se "sigue" cronometrando.
    canResume: Boolean = seconds > 0
) {
    val haptic = LocalHapticFeedback.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Anillo a la izquierda, no centrado. Centrado dejaba dos columnas de aire de ~70dp a
        // cada lado que no hacían nada, mientras la pantalla no cabía a lo alto: el ancho
        // sobrante es exactamente donde caben los controles que antes iban debajo.
        ProgressRing(
            progress = if (targetSeconds != null && targetSeconds > 0)
                seconds.toFloat() / targetSeconds else 0f,
            color = accent,
            strokeWidth = 9.dp,
            animated = false,
            modifier = Modifier
                .size(124.dp)
                .clip(CircleShape)
                .clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onToggle()
                }
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    "%02d:%02d".format(seconds / 60, seconds % 60),
                    fontFamily = SpaceGrotesk,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = TextPrimary
                )
                if (targetSeconds != null && targetSeconds > 0) {
                    Text(
                        "obj. ${targetSeconds / 60} min",
                        fontSize = 11.sp,
                        color = TextSecondary
                    )
                }
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    statusLabel,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    color = if (isRunning) accent else TextSecondary
                )
                if (detailLabel != null) {
                    Text("·", fontSize = 11.sp, color = TextMuted)
                    Text(
                        detailLabel,
                        fontSize = 11.sp,
                        fontFamily = SpaceGrotesk,
                        fontWeight = FontWeight.Medium,
                        color = accent
                    )
                }
            }
            // Botón real y etiquetado, además del anillo tocable: "PAUSAR" dentro de un círculo
            // de 124dp quedaba apretado contra el tiempo y no se leía como un control.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (isRunning) Glass else accent)
                    .border(1.dp, if (isRunning) GlassBorder else Color.Transparent, RoundedCornerShape(14.dp))
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onToggle()
                    },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    if (isRunning) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = null,
                    tint = if (isRunning) TextPrimary else Color.White,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    if (isRunning) "PAUSAR" else if (canResume) "SEGUIR" else "EMPEZAR",
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    letterSpacing = 0.8.sp,
                    color = if (isRunning) TextPrimary else Color.White
                )
            }
            // Con el cronómetro corriendo no hay nada que reiniciar ni que escribir a mano: la
            // fila desaparece y el bloque no cambia de altura porque el anillo ya la fija.
            if (!isRunning) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TimerMiniAction(Icons.Filled.Edit, "Escribir", Modifier.weight(1f), onEditDuration)
                    if (seconds > 0) {
                        TimerMiniAction(Icons.Filled.Refresh, "Reiniciar", Modifier.weight(1f), onReset)
                    }
                }
            }
        }
    }
}

/** Acción secundaria del cronómetro. Vive en la columna a la derecha del anillo. */
@Composable
private fun TimerMiniAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .height(32.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable { onClick() },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(4.dp))
        Text(label, fontSize = 11.sp, color = TextSecondary, maxLines = 1)
    }
}

/** Cabecera del bloque de detalle del cardio, con el conmutador cinta ⇄ intensidad. */
@Composable
private fun CardioDetailHeader(
    title: String,
    actionLabel: String,
    accent: Color,
    onToggle: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            title,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp,
            color = TextSecondary,
            modifier = Modifier.weight(1f)
        )
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .clickable { onToggle() }
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(Icons.Filled.SwapHoriz, contentDescription = null, tint = accent, modifier = Modifier.size(14.dp))
            Text(actionLabel, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = accent)
        }
    }
}

/**
 * Intensidad percibida del cardio (Z1–Z5), en deslizador.
 *
 * Es el dato que un entrenador exige: sin él no se distingue un LISS de recuperación de un cardio
 * duro, y la propia rutina puede pedir "intensidad moderada" sin que haya dónde registrar si se
 * cumplió. Es RPE aplicado a cardio: no necesita pulsómetro.
 *
 * Antes eran cinco botones en fila, con la etiqueta a 8sp para que cupiera — ilegible, y con cinco
 * dianas estrechas donde el pulgar acierta mal. En un deslizador la etiqueta se lee entera porque
 * solo hay una en pantalla, y el gesto es continuo: no hay que apuntar.
 */
@Composable
private fun CardioIntensitySlider(selected: Int?, accent: Color, onSelect: (Int) -> Unit) {
    val haptic = LocalHapticFeedback.current
    val labels = mapOf(
        1 to "Muy suave · puedes cantar",
        2 to "Suave · conversas sin esfuerzo",
        3 to "Moderado · te cuesta hablar",
        4 to "Fuerte · solo frases cortas",
        5 to "Máximo · no puedes hablar"
    )
    // Sin dato aún, el pulgar se apoya en el centro pero el color y el texto dejan claro que no
    // hay nada registrado: sembrar un 3 real falsearía la intensidad de todas las sesiones en las
    // que el usuario ni tocó el control.
    val position = (selected ?: 3).toFloat()
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                selected?.let { "Z$it" } ?: "—",
                fontFamily = SpaceGrotesk,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = if (selected != null) accent else TextMuted
            )
            Text(
                labels[selected] ?: "Desliza para marcar el esfuerzo",
                fontSize = 12.sp,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Slider(
            value = position,
            onValueChange = { value ->
                val zone = value.roundToInt().coerceIn(1, 5)
                if (zone != selected) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSelect(zone)
                }
            },
            valueRange = 1f..5f,
            steps = 3,
            colors = SliderDefaults.colors(
                thumbColor = if (selected != null) accent else TextSecondary,
                activeTrackColor = if (selected != null) accent else TextMuted,
                inactiveTrackColor = SessionTokens.ProgressTrack,
                activeTickColor = Color.Transparent,
                inactiveTickColor = Color.Transparent
            )
        )
    }
}

/**
 * Salida de emergencia para la duración: "hice 25 minutos de bici sin abrir la app".
 *
 * Vive en un diálogo y no en un campo permanente porque en el flujo normal el cronómetro ya
 * responde esa pregunta, y el campo —etiqueta + caja de 80dp + fila de steppers— costaba 154dp
 * de scroll para un caso minoritario.
 */
@Composable
private fun CardioDurationDialog(
    initialValue: String,
    accent: Color,
    onDismiss: () -> Unit,
    onConfirm: (Double) -> Unit,
    // También lo usa TIMED (segundos por serie): misma salida de emergencia, otra unidad.
    title: String = "Duración del cardio",
    hint: String = "En minutos. Sustituye al cronómetro.",
    suffix: String = "min"
) {
    var text by remember { mutableStateOf(initialValue) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, color = TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column {
                Text(
                    hint,
                    color = TextSecondary,
                    fontSize = 13.sp
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = true,
                    suffix = { Text(suffix, color = TextSecondary) },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Done
                    ),
                    textStyle = androidx.compose.ui.text.TextStyle(
                        fontFamily = SpaceGrotesk,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accent,
                        unfocusedBorderColor = GlassBorder
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm((text.toDecimalOrNull() ?: 0.0).coerceAtLeast(0.0)) }
            ) {
                Text("Guardar", color = accent, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar", color = TextSecondary) }
        },
        containerColor = SurfaceModal,
        tonalElevation = 0.dp
    )
}

/**
 * Campo numérico en una línea: etiqueta a la izquierda, −/valor/+ a la derecha.
 *
 * `FocusedInput` mide ~154dp (etiqueta + caja de 80dp + fila de steppers debajo) y `LineNumberStepper`
 * ~58dp. Para los datos secundarios del cardio —los que no son la duración— eso era todo el
 * presupuesto vertical de la pantalla gastado en dos números que muchas veces ni se tocan.
 *
 * La altura de la fila es FIJA y el valor va en un `Box` con `fillMaxHeight`. Sin eso, el
 * `BasicTextField` imponía su propia altura intrínseca al `Row` y el número aparecía casi
 * cuarenta puntos por debajo de los botones −/+, en una fila aparente que no existía. La unidad
 * viaja en la etiqueta ("Velocidad · km/h") en vez de junto al número: un `Row` anidado con
 * alineación propia era justamente lo que descuadraba la línea base.
 */
@Composable
private fun InlineStepperRow(
    label: String,
    value: String,
    step: Double,
    accent: Color,
    onValueChange: (String) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val focusManager = LocalFocusManager.current

    fun bump(delta: Double) {
        val next = ((value.toDecimalOrNull() ?: 0.0) + delta).coerceAtLeast(0.0)
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        onValueChange(next.formatInput())
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(46.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            fontSize = 13.sp,
            color = TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        CircleStepButton(Icons.Filled.Remove, "Restar $label", Glass, TextSecondary) { bump(-step) }
        Box(
            modifier = Modifier
                .width(76.dp)
                .fillMaxHeight(),
            contentAlignment = Alignment.Center
        ) {
            if (value.isEmpty()) {
                Text(
                    "0",
                    fontFamily = SpaceGrotesk,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextMuted.copy(alpha = 0.5f)
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier.fillMaxWidth(),
                textStyle = androidx.compose.ui.text.TextStyle(
                    fontFamily = SpaceGrotesk,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    textAlign = TextAlign.Center
                ),
                cursorBrush = SolidColor(accent),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                singleLine = true
            )
        }
        CircleStepButton(Icons.Filled.Add, "Sumar $label", accent.copy(alpha = 0.15f), accent) { bump(step) }
    }
}

/**
 * CTA de la zona de acción. Existe para que los botones primarios lleven icono Material y no
 * emoji: `NutritionTokens` y `SessionSummaryScreen` ya habían migrado, y la sesión activa era el
 * último sitio de la app con `✓`, `🏁`, `🏃`, `💪` y `⏭` dentro de botones.
 */
@Composable
private fun SessionCta(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    containerColor: Color,
    contentColor: Color = Color.White,
    height: androidx.compose.ui.unit.Dp = 60.dp,
    modifier: Modifier = Modifier.fillMaxWidth(),
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        modifier = modifier.height(height),
        shape = RoundedCornerShape(18.dp),
        colors = ButtonDefaults.buttonColors(containerColor = containerColor)
    ) {
        Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Text(
            text,
            fontFamily = SpaceGrotesk,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = contentColor,
            letterSpacing = 0.3.sp,
            // Una sola línea siempre: partido en dos, el CTA se veía roto.
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun StepperButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Glass)
            .border(1.dp, GlassBorder, RoundedCornerShape(12.dp))
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = contentDescription, tint = TextPrimary, modifier = Modifier.size(20.dp))
    }
}

/**
 * Descanso en estado colapsado: una barra anclada abajo que NO bloquea la pantalla.
 *
 * El overlay a pantalla completa se comía entre 30 y 60 minutos acumulados por sesión en los que
 * no se podía corregir la serie recién registrada, revisar las notas del ejercicio ni mirar el
 * siguiente. Es también el momento exacto en que el usuario se va a otra app y no vuelve.
 *
 * La protección anti-desconexión se mantiene intacta: al llegar a 0 el descanso se expande solo a
 * pantalla completa y sigue exigiendo confirmación explícita.
 */
@Composable
private fun RestBar(
    secondsLeft: Int,
    totalSeconds: Int,
    nextSetInfo: String,
    onExpand: () -> Unit,
    onAdjustTime: (Int) -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier
) {
    val progress = if (totalSeconds > 0) secondsLeft.toFloat() / totalSeconds else 0f
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
            .background(SurfaceModal)
            .border(
                1.dp,
                GlassBorder,
                RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)
            )
            .clickable { onExpand() }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                "%02d:%02d".format(secondsLeft / 60, secondsLeft % 60),
                fontFamily = SpaceGrotesk,
                fontSize = 26.sp,
                fontWeight = FontWeight.ExtraBold,
                color = PrimaryLight
            )
            Text(
                nextSetInfo,
                fontSize = 12.sp,
                color = TextSecondary,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = { onAdjustTime(30) }) {
                Text("+30s", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
            TextButton(onClick = onSkip) {
                Text("Saltar", color = TextSecondary, fontSize = 13.sp)
            }
        }
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp)),
            color = PrimaryLight,
            trackColor = Glass,
            drawStopIndicator = {}
        )
    }
}

@Composable
fun RestOverlay(
    secondsLeft: Int,
    totalSeconds: Int = 0,
    restCompleted: Boolean = false,
    onContinue: () -> Unit = {},
    onSkip: () -> Unit,
    onCollapse: () -> Unit = {},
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
            // Fondo sólido: la textura de rayas diagonales y el 2% de transparencia dejaban ver
            // el ejercicio por detrás como un fantasma, y se leía barato.
            .background(Background)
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
            Spacer(Modifier.height(16.dp))
            // Anillo + número: antes era solo el número. Para saber si quedaban 20 s o 70 s había
            // que leer y procesar dígitos; un anillo se lee de reojo desde el banco.
            ProgressRing(
                progress = if (totalSeconds > 0) secondsLeft.toFloat() / totalSeconds else 0f,
                color = PrimaryLight,
                strokeWidth = 14.dp,
                animated = false,
                modifier = Modifier.size(240.dp)
            ) {
                Text(
                    "%02d:%02d".format(secondsLeft / 60, secondsLeft % 60),
                    fontFamily = SpaceGrotesk,
                    fontSize = 60.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = PrimaryLight
                )
            }
            Spacer(Modifier.height(20.dp))

            // Ajuste de tiempo: eran `OutlinedButton` de 40dp con borde al 7% de opacidad,
            // prácticamente invisibles. Ahora son targets de 56dp con fondo propio.
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                RestAdjustButton("−30s", Modifier.weight(1f)) { onAdjustTime(-30) }
                RestAdjustButton("+30s", Modifier.weight(1f)) { onAdjustTime(30) }
                RestAdjustButton("Minimizar", Modifier.weight(1f)) { onCollapse() }
            }

            // Mensaje de estado: texto plano. En cápsula con borde parecía un botón.
            if (restMessage.isNotEmpty()) {
                Spacer(Modifier.height(20.dp))
                Text(
                    restMessage,
                    color = TextPrimary,
                    fontFamily = SpaceGrotesk,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 17.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(20.dp))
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
                                    "Otra serie",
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
                                    "Sig. ejercicio",
                                    color = if (restNextAction == "ejercicio") Color.Black else TextSecondary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }
                }
            }

            // Lo más útil durante el descanso: qué viene. Con "Otra serie", la serie con su carga.
            if (restNextAction == "serie" && nextSetInfo.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                GlassCard(modifier = Modifier.fillMaxWidth(), padding = 14.dp) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "SIGUIENTE",
                            fontSize = 11.sp,
                            color = PrimaryLight,
                            letterSpacing = 1.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            nextSetInfo,
                            fontFamily = SpaceGrotesk,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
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
                                fontSize = 11.sp,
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
                                    .background(Glass)
                                    .border(1.dp, GlassBorder, RoundedCornerShape(8.dp))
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
                                    tint = TextPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            TextButton(onClick = onSkip) {
                Text("Saltar descanso", color = TextSecondary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            }
        }
        }
    }
}

@Composable
private fun RestAdjustButton(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .height(56.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Glass)
            .border(1.dp, GlassBorder, RoundedCornerShape(16.dp))
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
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
            fontSize = 26.sp,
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
