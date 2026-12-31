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

// Cronómetros y controles de los ejercicios por tiempo y de cardio.

/**
 * Cronómetro del ejercicio, para plancha/isométricos y bloques de cardio.
 *
 * Sustituye a "escribe a mano cuántos segundos aguantaste": nadie teclea "42" mientras sostiene
 * una plancha, así que ese dato era siempre una estimación de memoria. El campo manual sigue ahí
 * como salida de emergencia, pero en segundo plano.
 */
@Composable
internal fun ExerciseTimer(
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
internal fun CardioTimerBlock(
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
internal fun TimerMiniAction(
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
internal fun CardioDetailHeader(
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
internal fun CardioIntensitySlider(selected: Int?, accent: Color, onSelect: (Int) -> Unit) {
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
internal fun CardioDurationDialog(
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
internal fun InlineStepperRow(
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
