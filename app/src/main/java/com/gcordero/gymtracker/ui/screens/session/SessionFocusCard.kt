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
import com.gcordero.gymtracker.ui.design.JetBrainsMono
import com.gcordero.gymtracker.ui.design.BrasaShapes
import com.gcordero.gymtracker.ui.design.BrasaSizes
import com.gcordero.gymtracker.ui.design.BrasaType
import com.gcordero.gymtracker.ui.theme.diagonalTexture
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

// Tarjeta del ejercicio en curso: cabecera, registro de la serie, RIR y botón principal.

/**
 * Lo que el usuario hizo la última vez en este ejercicio, en una sola línea clickeable.
 *
 * Es la referencia que un entrenador mira antes de cargar la barra, y el dato que separa una app
 * de un cuaderno. Antes vivía dentro de una sección plegada con fondo propio; ahora es una línea
 * más —sin caja— que además abre el historial completo en modal al tocarla.
 */
@Composable
internal fun LastTimeRow(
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
        Icon(Icons.Outlined.History, contentDescription = null, tint = BrasaColors.TextSecondary, modifier = Modifier.size(14.dp))
        Text(relativeDayLabel(date), fontSize = 13.sp, color = BrasaColors.TextSecondary)
        Text(
            setsSummary(sets, type),
            fontSize = 13.sp,
            fontFamily = JetBrainsMono,
            fontWeight = FontWeight.SemiBold,
            color = BrasaColors.TextPrimary,
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = BrasaColors.AccentText, modifier = Modifier.size(16.dp))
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
internal fun PersonalRecordBanner(record: PersonalRecord) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(BrasaColors.AccentText.copy(alpha = 0.15f))
            .border(1.5.dp, BrasaColors.AccentText, RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            Icons.Filled.EmojiEvents,
            contentDescription = null,
            tint = BrasaColors.AccentText,
            modifier = Modifier.size(24.dp)
        )
        Column {
            Text(
                "RÉCORD PERSONAL",
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold,
                color = BrasaColors.AccentText,
                letterSpacing = 1.sp
            )
            Text(
                record.deltaLabel,
                fontSize = 16.sp,
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.Bold,
                color = BrasaColors.TextPrimary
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
internal fun ExerciseActionIcon(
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
                        .background(BrasaColors.AccentText)
                        .border(1.5.dp, BrasaColors.Block, CircleShape)
                )
            }
        }
        Text(label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = BrasaColors.TextSecondary, letterSpacing = 0.3.sp)
    }
}

/**
 * Coach en una línea: sugerencia de progresión o señal de descarga (roadmap §6), más el contexto
 * de la última sesión (volumen, RIR medio) y hacia dónde apunta la tendencia. Reemplaza los
 * banners separados `ProgressionSuggestionBanner`/`DeloadSignalBanner` — antes vivían siempre
 * visibles empujando el campo de peso; ahora es el contenido del ícono "Insights", colapsable.
 */
@Composable
internal fun InsightsPanel(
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
            Text(message, fontSize = 13.sp, color = BrasaColors.TextSecondary, lineHeight = 17.sp, modifier = Modifier.weight(1f))
            Icon(
                Icons.Filled.ExpandLess,
                contentDescription = "Ocultar",
                tint = BrasaColors.TextSecondary,
                modifier = Modifier.size(18.dp).clip(CircleShape).clickable { onCollapse() }
            )
        }
        if (volumeKg > 0 || avgRir != null || trendLabel != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                if (volumeKg > 0) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Volumen", fontSize = 13.sp, color = BrasaColors.TextSecondary)
                        Text("${volumeKg.formatInput()} kg", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = BrasaColors.TextPrimary)
                    }
                }
                if (avgRir != null) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("RIR medio", fontSize = 13.sp, color = BrasaColors.TextSecondary)
                        Text(avgRir.formatInput(), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = BrasaColors.TextPrimary)
                    }
                }
                if (trendLabel != null) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Icon(
                            if (trendUp) Icons.AutoMirrored.Filled.TrendingUp else Icons.AutoMirrored.Filled.TrendingDown,
                            contentDescription = null,
                            tint = if (trendUp) BrasaColors.TextPrimary else SessionTokens.Caution,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            trendLabel,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (trendUp) BrasaColors.TextPrimary else SessionTokens.Caution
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
internal fun RirSegmentedLane(selected: Int?, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(BrasaShapes.medium)
            .background(BrasaColors.Block)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        listOf(0, 1, 2, 3, 4).forEach { value ->
            val isSelected = selected == value
            // Elegido en blanco, no en naranja: el naranja queda para el botón que avanza.
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(BrasaSizes.touchLarge)
                    .clip(BrasaShapes.small)
                    .background(if (isSelected) BrasaColors.TextPrimary else BrasaColors.Control)
                    .clickable(role = androidx.compose.ui.semantics.Role.RadioButton) { onSelect(value) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    if (value == 4) "4+" else "$value",
                    color = if (isSelected) BrasaColors.Background else BrasaColors.TextSecondary,
                    style = BrasaType.dataLarge
                )
            }
        }
    }
}


/** Botón circular +/-, sin marco cuadrado — usado por [LineNumberStepper]. */
@Composable
internal fun CircleStepButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    background: Color,
    tint: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(BrasaSizes.touchLarge)
            .clip(BrasaShapes.medium)
            .background(background)
            .clickable(role = androidx.compose.ui.semantics.Role.Button) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(26.dp))
    }
}

/**
 * Peso/reps sin caja: el número vive centrado sobre la columna, con los steppers pegados a los
 * lados en vez de en una fila aparte debajo (reemplaza `FocusedInput` para estos dos campos).
 * El número sigue siendo editable a mano —tocar y escribir— para no perder precisión frente al
 * mockup, que solo anima los steppers.
 */
@Composable
internal fun LineNumberStepper(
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
        Text(label, style = BrasaType.label, color = BrasaColors.TextSecondary, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(4.dp))
        // El número lleva `weight(1f)` y los botones un tamaño fijo, no al revés: con el número
        // en ancho fijo (74dp) la fila pedía 178dp dentro de una columna de ~156dp y el Row
        // aplastaba los extremos — de ahí que los círculos salieran ovalados. Ahora sobra o
        // falta espacio en el número, nunca en los botones.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(BrasaShapes.large)
                .background(BrasaColors.Block)
                .padding(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CircleStepButton(Icons.Filled.Remove, "Restar a $label", BrasaColors.Control, BrasaColors.TextPrimary) { bump(-step) }
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                // Al número le quedan ~70dp entre los dos botones: a 32sp fijos "102,5" se
                // cortaba a "02,5". Se achica según cuántos caracteres hay que mostrar
                // (~0.62em por dígito en BarlowCondensed Bold). El piso de 14sp alcanza para el
                // valor más largo que acepta [acceptsNumberInput] ("9999,99"): si no cabe, el
                // campo se desplaza y oculta los primeros dígitos — 1233 se leía como "33".
                val density = LocalDensity.current
                val chars = value.length.coerceAtLeast(2)
                val fitted = with(density) { (maxWidth / (chars * 0.62f)).toSp() }
                // A todo el ancho la cifra llega a la talla héroe de Brasa (64 sp) y solo se
                // achica con valores largos.
                val numberSize = fitted.value.coerceIn(28f, BrasaType.hero.fontSize.value).sp
                if (value.isEmpty()) {
                    Text("0", style = BrasaType.hero.copy(fontSize = numberSize), color = BrasaColors.TextDisabled)
                }
                BasicTextField(
                    value = value,
                    onValueChange = { if (acceptsNumberInput(it, keyboardType)) onValueChange(it) },
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = BrasaType.hero.copy(
                        fontSize = numberSize,
                        lineHeight = numberSize,
                        color = BrasaColors.TextPrimary,
                        textAlign = TextAlign.Center
                    ),
                    cursorBrush = SolidColor(BrasaColors.Accent),
                    keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction),
                    keyboardActions = KeyboardActions(
                        onNext = { focusManager.moveFocus(FocusDirection.Next) },
                        onDone = { focusManager.clearFocus() }
                    ),
                    singleLine = true
                )
            }
            CircleStepButton(Icons.Filled.Add, "Sumar a $label", BrasaColors.Control, BrasaColors.TextPrimary) { bump(step) }
        }
        if (trailingAction != null) {
            Spacer(Modifier.height(4.dp))
            TextButton(onClick = trailingAction) {
                Text("¿Qué discos pongo?", color = BrasaColors.TextSecondary, fontSize = 13.sp)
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
                            exercise.name.uppercase(),
                            style = BrasaType.headline,
                            color = BrasaColors.TextPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Icon(
                            Icons.Filled.ExpandMore,
                            contentDescription = "Cambiar de ejercicio",
                            tint = BrasaColors.TextSecondary,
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
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 0.8.sp,
                                    color = typeColor(exerciseType)
                                )
                            }
                            if (exercise.muscleGroup.isNotEmpty() && equipmentLabel.isNotEmpty()) {
                                Text(" · ", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = BrasaColors.TextSecondary)
                            }
                            if (equipmentLabel.isNotEmpty()) {
                                Text(
                                    equipmentLabel.uppercase(),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 0.8.sp,
                                    color = BrasaColors.TextSecondary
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
                        tint = BrasaColors.TextSecondary,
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
                        tint = if (showTechnique) BrasaColors.AccentText else BrasaColors.TextSecondary,
                        onClick = { showTechnique = !showTechnique }
                    )
                }
                ExerciseActionIcon(
                    icon = Icons.Outlined.History,
                    label = "Historial",
                    tint = BrasaColors.TextSecondary,
                    onClick = onOpenHistory
                )
                if (hasInsight) {
                    ExerciseActionIcon(
                        icon = Icons.Filled.Insights,
                        label = "Insights",
                        tint = if (insightsOpen) BrasaColors.AccentText else BrasaColors.TextSecondary,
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
                    tint = BrasaColors.TextSecondary,
                    onClick = onRequestSubstitute
                )
            }

            if (showTechnique && exercise.notes.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(BrasaColors.AccentText.copy(alpha = 0.08f))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    Icon(Icons.Outlined.Lightbulb, contentDescription = null, tint = BrasaColors.AccentText, modifier = Modifier.size(16.dp))
                    Text(exercise.notes, fontSize = 13.sp, color = BrasaColors.TextSecondary, lineHeight = 17.sp, modifier = Modifier.weight(1f))
                }
            }

            if (hasInsight && insightsOpen) {
                val lastEffectiveSets = lastSessionSets.filterNot { it.isWarmup }
                val lastVolumeKg = lastEffectiveSets.sumOf { it.weight * it.reps }
                val lastAvgRir = lastEffectiveSets.mapNotNull { it.rir }
                    .let { if (it.isNotEmpty()) it.average() else null }
                InsightsPanel(
                    message = deloadSignal?.message ?: progressionSuggestion?.message ?: "",
                    accent = if (deloadSignal != null) SessionTokens.Caution else BrasaColors.AccentText,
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
                    .background(BrasaColors.Control)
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
                    val labelColor = if (!isEditingPastSet && setNumber >= targetSets) BrasaColors.TextPrimary
                                      else if (isEditingPastSet) BrasaColors.AccentText else typeAccent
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
                            fontSize = 13.sp,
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
                        Text(targetRepsLabel, fontSize = 13.sp, color = BrasaColors.TextSecondary, fontWeight = FontWeight.SemiBold)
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
                    // Rediseño Brasa: peso y reps uno bajo el otro, a todo el ancho. Lado a lado
                    // no cabían los botones de 56 dp y la cifra grande en ~156 dp por columna.
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        LineNumberStepper(
                            label = "Peso · kg",
                            value = weightText,
                            onValueChange = {
                                weightText = it
                                onUpdateStrengthSet(it.toDecimalOrNull() ?: 0.0, repsText.toIntOrNull() ?: 0, rir)
                            },
                            modifier = Modifier.fillMaxWidth(),
                            // Escalón real del material: no sirve ofrecer ±2.5 kg en mancuernas
                            // que van de 2 en 2, ni ±1.25 en una polea cuyo stack se mueve de 5 en 5.
                            step = plateStepFor(exercise.equipment),
                            trailingAction = if (usesBarbell) {
                                { showPlateCalculator = true }
                            } else null
                        )
                        LineNumberStepper(
                            label = "Reps",
                            value = repsText,
                            onValueChange = {
                                repsText = it
                                onUpdateStrengthSet(weightText.toDecimalOrNull() ?: 0.0, it.toIntOrNull() ?: 0, rir)
                            },
                            modifier = Modifier.fillMaxWidth(),
                            keyboardType = KeyboardType.Number,
                            step = 1.0,
                            imeAction = ImeAction.Done
                        )
                    }
                    HorizontalDivider(color = BrasaColors.Line)
                    // RIR — oculto para BEGINNER (rediseno-rutinas.md §4: piden un dato que
                    // todavía no saben estimar y eso envenenaría el motor de progresión).
                    if (trainingLevel != TrainingLevel.BEGINNER) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("RIR — Esfuerzo sobrante", fontSize = 13.sp, color = BrasaColors.TextSecondary)
                                if (exercise.targetRir != null) {
                                    Spacer(Modifier.width(6.dp))
                                    Text("· objetivo ${exercise.targetRir}", fontSize = 13.sp, color = BrasaColors.TextSecondary, fontWeight = FontWeight.SemiBold)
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
                            text = "Guardar cambios",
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
                            text = "Saltar ejercicio",
                            icon = Icons.Filled.SkipNext,
                            containerColor = BrasaColors.Control,
                            contentColor = BrasaColors.TextSecondary,
                            onClick = { onFinishExercise() }
                        )

                        else -> SessionCta(
                            text = if (isLastExercise) "Terminar entrenamiento" else "Terminar cardio",
                            icon = if (isLastExercise) Icons.Filled.Flag else Icons.Filled.Check,
                            containerColor = if (isLastExercise) SessionTokens.Done else BrasaColors.TextPrimary,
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
                        text = "Guardar cambios",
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
                        text = "Terminar entrenamiento",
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
                        Text("Hacer otra serie (iniciar descanso)", color = BrasaColors.TextSecondary, fontSize = 13.sp)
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
                                    .clip(BrasaShapes.medium)
                                    .background(BrasaColors.Control)
                                    .clickable {
                                        commitCurrentSet()
                                        onFinishExercise()
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Filled.SkipNext,
                                    contentDescription = "Saltar al siguiente ejercicio",
                                    tint = BrasaColors.TextSecondary,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                        // Reloj, no check: lo que pasa al tocar es que arranca el descanso, y ese
                        // es el icono con el que el mockup marca el tiempo de descanso.
                        SessionCta(
                            text = "Serie hecha · ${formatRestLabel(exercise.effectiveRestSeconds)}",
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
        Text(label, fontSize = 13.sp, color = BrasaColors.TextSecondary)
        Spacer(Modifier.height(8.dp))
        TextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier
                .fillMaxWidth()
                .height(80.dp)
                .border(2.dp, BrasaColors.Line, RoundedCornerShape(16.dp)),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = BrasaColors.Control,
                unfocusedContainerColor = BrasaColors.Control,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                focusedTextColor = BrasaColors.TextPrimary,
                unfocusedTextColor = BrasaColors.TextPrimary
            ),
            textStyle = androidx.compose.ui.text.TextStyle(
                fontFamily = BarlowCondensed,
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
                Text("¿Qué discos pongo?", color = BrasaColors.TextSecondary, fontSize = 13.sp)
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
internal fun CoachMark(text: String, autoDismissMs: Long = 4500, onDismiss: () -> Unit) {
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
            tint = BrasaColors.AccentText,
            modifier = Modifier.size(16.dp)
        )
        Text(text, fontSize = 13.sp, color = BrasaColors.TextPrimary, lineHeight = 16.sp, modifier = Modifier.weight(1f))
        Icon(
            Icons.Filled.Check,
            contentDescription = "Entendido",
            tint = BrasaColors.TextSecondary,
            modifier = Modifier.size(16.dp)
        )
    }
}


/**
 * CTA de la zona de acción. Existe para que los botones primarios lleven icono Material y no
 * emoji: `NutritionTokens` y `SessionSummaryScreen` ya habían migrado, y la sesión activa era el
 * último sitio de la app con `✓`, `🏁`, `🏃`, `💪` y `⏭` dentro de botones.
 */
@Composable
internal fun SessionCta(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    containerColor: Color,
    contentColor: Color = BrasaColors.OnAccent,
    height: androidx.compose.ui.unit.Dp = 60.dp,
    modifier: Modifier = Modifier.fillMaxWidth(),
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        modifier = modifier.height(height),
        shape = BrasaShapes.medium,
        colors = ButtonDefaults.buttonColors(containerColor = containerColor)
    ) {
        Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Text(
            text,
            style = BrasaType.button,
            color = contentColor,
            // Una sola línea siempre: partido en dos, el CTA se veía roto.
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun StepperButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(BrasaColors.Control)
            .border(1.dp, BrasaColors.Line, RoundedCornerShape(12.dp))
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = contentDescription, tint = BrasaColors.TextPrimary, modifier = Modifier.size(20.dp))
    }
}

/** "1:30" para descansos de un minuto o más, "45 s" para los más cortos. */
internal fun formatRestLabel(seconds: Int): String =
    if (seconds >= 60) "%d:%02d".format(seconds / 60, seconds % 60) else "$seconds s"
