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
import com.gcordero.gymtracker.ui.design.BarlowCondensed
import com.gcordero.gymtracker.ui.design.BrasaColors
import com.gcordero.gymtracker.ui.design.BrasaTheme
import com.gcordero.gymtracker.ui.design.BrasaShapes
import com.gcordero.gymtracker.ui.design.BrasaType
import com.gcordero.gymtracker.ui.design.JetBrainsMono
import com.gcordero.gymtracker.ui.theme.diagonalTexture
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

// El mapeo de color por tipo vive ahora en `SessionTokens.kt` (`ExerciseType.accent`), porque
// también lo necesitan RoutineDetail y SessionDetail.
// Rediseño Brasa: en la sesión hay un solo acento, sea cual sea el tipo de ejercicio.
internal fun typeColor(@Suppress("UNUSED_PARAMETER") type: ExerciseType): Color = BrasaColors.Accent

/**
 * Parsea un decimal tal como lo escribe el usuario.
 *
 * Con locale es-CL el teclado entrega **coma** como separador decimal, y `"22,5".toDecimalOrNull()`
 * devuelve `null` → el peso se guardaba como 0.0 en silencio y la serie se perdía. Cualquier campo
 * decimal de esta pantalla (peso, velocidad, inclinación, minutos) debe pasar por aquí.
 */
internal fun String.toDecimalOrNull(): Double? = trim().replace(',', '.').toDoubleOrNull()

/**
 * Formato que aceptan los campos de peso/reps: peso hasta 9999,99 (coma o punto), reps y
 * segundos hasta 3 dígitos. Sin límite, un dígito de más (1233 en vez de 33) pasaba sin que
 * se viera y terminaba inflando volumen, récords y la progresión.
 */
internal fun acceptsNumberInput(text: String, keyboardType: KeyboardType): Boolean =
    if (keyboardType == KeyboardType.Number) text.matches(Regex("\\d{0,3}"))
    else text.matches(Regex("\\d{0,4}([.,]\\d{0,2})?"))

/** Prellenado sin decimal inútil: 60.0 → "60", 22.5 → "22.5" (máx. 2 decimales, ver [formatWeight]). */
internal fun Double.formatInput(): String = formatWeight(this)

/**
 * Escalón de carga del material, para los steppers de peso. Mismo criterio que usa
 * `ProgressionEngine` al dimensionar sus sugerencias: ofrecer un salto que el usuario no puede
 * ejecutar con el material que tiene enfrente es peor que no ofrecer ninguno.
 */
internal fun plateStepFor(equipment: String): Double {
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
            .background(BrasaColors.AccentDim)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Icon(Icons.Outlined.Timer, contentDescription = null, tint = BrasaColors.AccentText, modifier = Modifier.size(13.dp))
            Text(
                text = "%02d:%02d".format(mins, secs),
                color = BrasaColors.AccentText,
                fontFamily = JetBrainsMono,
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
    // Primera pantalla migrada al rediseño Brasa + Instrumento (docs/diseno/brasa-instrumento.md):
    // el tema también alcanza a los diálogos y hojas de Material que se abren desde aquí.
    BrasaTheme {
        ActiveSessionContent(routineId, onFinish, onAbandon, onOpenPaywall, viewModel)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ActiveSessionContent(
    routineId: String,
    onFinish: () -> Unit,
    onAbandon: () -> Unit,
    onOpenPaywall: () -> Unit,
    viewModel: ActiveSessionViewModel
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
            title = { Text("¿Abandonar entrenamiento?", color = BrasaColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Si salís ahora, el entrenamiento no se guardará.",
                    color = BrasaColors.TextSecondary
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
                    Text("Abandonar", color = BrasaColors.Danger, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAbandonDialog = false }) {
                    Text("Continuar entrenamiento", color = BrasaColors.AccentText)
                }
            },
            containerColor = BrasaColors.Block,
            tonalElevation = 0.dp
        )
    }

    budgetOffer?.let { offer ->
        AlertDialog(
            onDismissRequest = { viewModel.dismissBudgetOffer() },
            title = {
                Text(
                    "Esta rutina no cabe en tus ${offer.budgetMinutes} min",
                    color = BrasaColors.TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Completa te toma ~${offer.fullMinutes} min" +
                            (if (offer.isPersonalized) " (según tus sesiones anteriores)." else ".") +
                            " Versión ajustada, sin tocar los básicos:",
                        color = BrasaColors.TextSecondary
                    )
                    offer.fit.changes.forEach { change ->
                        Text("•  $change", color = BrasaColors.TextPrimary, fontSize = 13.sp)
                    }
                    Text(
                        if (offer.fit.fits) "Queda en ~${offer.fit.estimatedMinutes} min. Solo cambia hoy: tu rutina queda igual."
                        else "Aun así son ~${offer.fit.estimatedMinutes} min: los básicos solos ya pasan tu tiempo. Solo cambia hoy.",
                        color = if (offer.fit.fits) BrasaColors.TextSecondary else BrasaColors.AccentText,
                        fontSize = 13.sp
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { viewModel.acceptBudgetFit() }) {
                    Text("Usar versión ajustada", color = BrasaColors.TextPrimary, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissBudgetOffer() }) {
                    Text("Hacerla completa", color = BrasaColors.AccentText)
                }
            },
            containerColor = BrasaColors.Block,
            tonalElevation = 0.dp
        )
    }

    if (showFinishDialog) {
        val pending = exercises.size - exercisesWithWork
        AlertDialog(
            onDismissRequest = { showFinishDialog = false },
            title = { Text("¿Terminar el entrenamiento?", color = BrasaColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    if (pending > 0)
                        "Te quedan $pending ejercicio${if (pending == 1) "" else "s"} sin registrar. " +
                            "Las $setsWithWork series que ya anotaste se guardan igual."
                    else
                        "Se guardarán las $setsWithWork series que registraste.",
                    color = BrasaColors.TextSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showFinishDialog = false
                        viewModel.finishSession(routineId)
                    }
                ) {
                    Text("Terminar ahora", color = BrasaColors.TextPrimary, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showFinishDialog = false }) {
                    Text("Seguir entrenando", color = BrasaColors.AccentText)
                }
            },
            containerColor = BrasaColors.Block,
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
                            Icon(Icons.Filled.Close, contentDescription = "Abandonar entrenamiento", tint = BrasaColors.TextSecondary)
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
                                fontFamily = BarlowCondensed,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                color = BrasaColors.TextPrimary,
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
                                        withStyle(SpanStyle(color = BrasaColors.AccentText, fontWeight = FontWeight.SemiBold)) {
                                            append("faltan ~${paceNow.remainingMinutes} min · +${paceNow.overBudgetMinutes} de tu tiempo")
                                        }
                                    } else {
                                        append("faltan ~${paceNow.remainingMinutes} min")
                                    }
                                }
                                Text(
                                    subtitle,
                                    fontSize = 13.sp,
                                    color = BrasaColors.TextSecondary,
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
                                // 44 dp de alto: con 32 dp era el único botón de la pantalla bajo
                                // el mínimo táctil, y es el que cierra el entrenamiento.
                                modifier = Modifier.padding(end = 12.dp).height(44.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                                shape = BrasaShapes.small
                            ) {
                                if (isSessionSaved) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(14.dp),
                                        color = SessionTokens.Done,
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Text("Finalizar", style = BrasaType.button, color = SessionTokens.Done)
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
                        containerColor = BrasaColors.Block,
                        contentColor = BrasaColors.TextPrimary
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
                                        isActive -> BrasaColors.Accent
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
