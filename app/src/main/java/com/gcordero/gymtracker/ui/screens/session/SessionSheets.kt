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

// Hojas inferiores de la sesión: elegir ejercicio, historial, sustituto y calculadora de discos.

/**
 * Lista de los ejercicios de la sesión, para saltar directamente a cualquiera.
 *
 * El carril de progreso de arriba ya permitía saltar, pero a ciegas: son seis segmentos idénticos
 * sin nombre, así que había que acordarse del orden. El caso real —"la máquina que quería está
 * ocupada, hago otro y vuelvo"— es acceso aleatorio, no secuencial, y necesita ver los nombres.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ExercisePickerSheet(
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
internal fun ExerciseHistoryModal(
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
internal fun SubstituteExerciseSheet(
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
internal fun PlateCalculatorSheet(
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
