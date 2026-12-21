package com.gcordero.gymtracker.ui.screens.history

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DirectionsRun
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gcordero.gymtracker.domain.model.Muscle
import com.gcordero.gymtracker.domain.model.MuscleGroups
import com.gcordero.gymtracker.domain.model.SetRecord
import com.gcordero.gymtracker.domain.model.WorkoutSession
import com.gcordero.gymtracker.domain.util.formatWeight
import com.gcordero.gymtracker.ui.components.AnimatedCounter
import com.gcordero.gymtracker.ui.components.BodyFigure
import com.gcordero.gymtracker.ui.components.BodySide
import com.gcordero.gymtracker.ui.components.Ember
import com.gcordero.gymtracker.ui.components.GlassCard
import com.gcordero.gymtracker.ui.components.GymFab
import com.gcordero.gymtracker.ui.components.MuscleGlow
import com.gcordero.gymtracker.ui.theme.AmberAccent
import com.gcordero.gymtracker.ui.theme.Background
import com.gcordero.gymtracker.ui.theme.GlassBorder
import com.gcordero.gymtracker.ui.theme.Primary
import com.gcordero.gymtracker.ui.theme.PrimaryLight
import com.gcordero.gymtracker.ui.theme.Secondary
import com.gcordero.gymtracker.ui.theme.SpaceGrotesk
import com.gcordero.gymtracker.ui.theme.Success
import com.gcordero.gymtracker.ui.theme.SurfaceElevated
import com.gcordero.gymtracker.ui.theme.TextMuted
import com.gcordero.gymtracker.ui.theme.TextPrimary
import com.gcordero.gymtracker.ui.theme.TextSecondary
import com.gcordero.gymtracker.ui.theme.deltaColor
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Detalle de una sesión pasada. Antes abría directo en un formulario: cada serie era una fila
 * de tres campos de texto, sin jerarquía ni lectura ("¿me fue mejor que la vez anterior?").
 * Ahora se lee primero —volumen y su variación, esfuerzo, músculos trabajados, ritmo y cada
 * ejercicio con su mejor serie y 1RM estimado— y se edita sólo al tocar el lápiz.
 */
@Composable
fun SessionDetailScreen(
    session: WorkoutSession,
    onBackClick: () -> Unit,
    viewModel: SessionDetailViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val editableSets by viewModel.editableSets.collectAsState()
    val previousSets by viewModel.previousSets.collectAsState()
    var editing by remember { mutableStateOf(false) }

    LaunchedEffect(session.id) {
        viewModel.setSession(session)
        viewModel.loadSession(session.id)
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(uiState.saveSuccess) {
        if (uiState.saveSuccess) {
            editing = false
            snackbarHostState.showSnackbar("Cambios guardados")
            viewModel.clearSaveSuccess()
        }
    }

    val current = uiState.session ?: session
    // En lectura no se muestran las series vacías que siembra la sesión activa.
    val realSets = remember(editableSets) {
        editableSets.mapValues { (_, s) -> s.filter { it.hasRealWork } }.filterValues { it.isNotEmpty() }
    }
    val stats = remember(realSets, previousSets, current) { SessionStats.of(current, realSets, previousSets) }

    Scaffold(
        floatingActionButton = {
            if (editing && editableSets.isNotEmpty()) {
                GymFab(
                    icon = Icons.Default.Check,
                    contentDescription = "Guardar cambios",
                    label = if (uiState.isSaving) "Guardando…" else "Guardar cambios",
                    isLoading = uiState.isSaving,
                    onClick = { viewModel.saveChanges() }
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = Background,
        contentWindowInsets = WindowInsets(0)
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Resplandor de marca detrás del encabezado: da profundidad sin otra tarjeta más.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(360.dp)
                    .background(
                        Brush.radialGradient(
                            listOf(Primary.copy(alpha = 0.20f), Color.Transparent),
                            center = Offset(900f, 0f),
                            radius = 1000f
                        )
                    )
            )
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp, end = 16.dp,
                    top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 8.dp,
                    bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 110.dp
                ),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    DetailHeader(
                        session = current,
                        editing = editing,
                        canEdit = editableSets.isNotEmpty(),
                        onBack = onBackClick,
                        onToggleEdit = { editing = !editing }
                    )
                }
                when {
                    uiState.isLoading -> item {
                        Box(Modifier.fillMaxWidth().padding(top = 120.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = Primary)
                        }
                    }
                    editableSets.isEmpty() -> item {
                        Text(
                            "No hay series registradas en esta sesión.",
                            color = TextSecondary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(top = 80.dp)
                        )
                    }
                    editing -> {
                        item {
                            Text(
                                "Corrige peso, reps o RIR y guarda. El volumen se recalcula solo.",
                                fontSize = 13.sp,
                                color = TextSecondary
                            )
                        }
                        editableSets.entries.forEach { (exerciseName, sets) ->
                            item(key = "edit_$exerciseName") {
                                ExerciseEditCard(
                                    exerciseName = exerciseName,
                                    sets = sets,
                                    onWeightChange = { idx, w -> viewModel.updateSetWeight(exerciseName, idx, w) },
                                    onRepsChange = { idx, r -> viewModel.updateSetReps(exerciseName, idx, r) },
                                    onRirChange = { idx, rir -> viewModel.updateSetRir(exerciseName, idx, rir) }
                                )
                            }
                        }
                    }
                    else -> {
                        item { VolumeHeroCard(stats, uiState.previousSession) }
                        if (current.rpe != null || current.sleepQuality != null || current.energyLevel != null) {
                            item { EffortCard(current) }
                        }
                        if (stats.muscleSets.isNotEmpty()) {
                            item { MusclesWorkedCard(stats.muscleSets) }
                        }
                        if (stats.timeline.size >= 3) {
                            item { PaceCard(stats) }
                        }
                        if (current.comments.isNotBlank()) {
                            item { NotesCard(current.comments) }
                        }
                        item {
                            Text(
                                "Ejercicios",
                                fontFamily = SpaceGrotesk,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                color = TextPrimary,
                                modifier = Modifier.padding(top = 6.dp)
                            )
                        }
                        var index = 0
                        realSets.entries.forEach { (exerciseName, sets) ->
                            val i = ++index
                            item(key = "ex_$exerciseName") {
                                ExerciseReadCard(
                                    index = i,
                                    name = exerciseName,
                                    sets = sets,
                                    previous = previousSets[exerciseName].orEmpty()
                                )
                            }
                        }
                    }
                }
            }
            // Velo bajo la barra de estado: sin él el contenido se cruza con la hora al hacer scroll.
            Box(
                Modifier
                    .fillMaxWidth()
                    .windowInsetsTopHeight(WindowInsets.statusBars)
                    .background(Background.copy(alpha = 0.92f))
            )
        }
    }
}

// ─── Datos derivados ────────────────────────────────────────────────────────────────────────

private val esCL = Locale("es", "CL")
private fun thousands(v: Int) = String.format(esCL, "%,d", v)

/** Peso con coma decimal, como el resto de las cifras de la pantalla (2.318 kg / 102,5 kg). */
private fun kg(v: Double) = formatWeight(v).replace('.', ',')

/** 1RM estimado (Epley). Fuera de 1–12 reps la fórmula pierde precisión: no se muestra. */
private fun e1rm(set: SetRecord): Double? =
    if (set.weight > 0 && set.reps in 1..12) set.weight * (1 + set.reps / 30.0) else null

private fun isCardio(sets: List<SetRecord>) = sets.any { it.speedKmh != null }
private fun isTimed(sets: List<SetRecord>) = !isCardio(sets) && sets.any { (it.durationSeconds ?: 0) > 0 && it.reps == 0 }

private fun formatDuration(seconds: Int): String {
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    val s = seconds % 60
    return when {
        h > 0 -> "${h} h ${m} min"
        m > 0 && s > 0 -> "${m}:${"%02d".format(s)} min"
        m > 0 -> "$m min"
        else -> "$s s"
    }
}

private data class TimelinePoint(val exerciseIndex: Int, val atMs: Long)

private data class SessionStats(
    val volume: Int,
    val previousVolume: Int?,
    val durationMin: Int?,
    val sets: Int,
    val reps: Int,
    val prCount: Int,
    val muscleSets: List<Pair<Muscle, Float>>,
    val timeline: List<TimelinePoint>,
    val startMs: Long,
    val endMs: Long,
    val avgRestSec: Int?
) {
    companion object {
        fun of(
            session: WorkoutSession,
            sets: Map<String, List<SetRecord>>,
            previous: Map<String, List<SetRecord>>
        ): SessionStats {
            val all = sets.values.flatten()
            val work = all.filter { !it.isWarmup }
            val volume = work.sumOf { it.weight * it.reps }.roundToInt()
            val prevVolume = previous.values.flatten().filter { !it.isWarmup }
                .sumOf { it.weight * it.reps }.roundToInt().takeIf { it > 0 }
            val duration = session.endTime?.let {
                ((it.toDate().time - session.startTime.toDate().time) / 60000L).toInt()
            }?.takeIf { it > 0 }

            // Series por músculo: el primario cuenta 1 y cada secundario 0,5 (convención de
            // volumen indirecto, la misma que usa el Dashboard).
            val perMuscle = mutableMapOf<Muscle, Float>()
            work.forEach { s ->
                MuscleGroups.normalize(s.muscleGroup)?.let { perMuscle[it] = (perMuscle[it] ?: 0f) + 1f }
                s.secondaryMuscles.mapNotNull { MuscleGroups.normalize(it) }.forEach {
                    perMuscle[it] = (perMuscle[it] ?: 0f) + 0.5f
                }
            }

            val start = session.startTime.toDate().time
            val end = session.endTime?.toDate()?.time ?: all.maxOfOrNull { it.timestamp.toDate().time } ?: start
            val names = sets.keys.toList()
            // Sólo cuentan las marcas de tiempo dentro de la sesión: las sesiones antiguas
            // guardaban todas las series con la hora de guardado, y esa línea de tiempo mentiría.
            val timeline = all
                .map { TimelinePoint(names.indexOf(it.exerciseName), it.timestamp.toDate().time) }
                .filter { it.atMs in start..end }
                .sortedBy { it.atMs }
            val distinct = timeline.map { it.atMs }.distinct()
            val usable = if (distinct.size >= 3) timeline else emptyList()

            val rests = sets.values.flatMap { list ->
                list.map { it.timestamp.toDate().time }.sorted().zipWithNext { a, b -> (b - a) / 1000 }
            }.filter { it in 20..600 }
            val avgRest = if (usable.isNotEmpty() && rests.size >= 2) rests.average().roundToInt() else null

            return SessionStats(
                volume = volume,
                previousVolume = prevVolume,
                durationMin = duration,
                sets = work.size,
                reps = work.sumOf { it.reps },
                prCount = all.count { it.isPersonalBest },
                muscleSets = perMuscle.entries.sortedByDescending { it.value }.map { it.key to it.value },
                timeline = usable,
                startMs = start,
                endMs = end,
                avgRestSec = avgRest
            )
        }
    }
}

// ─── Encabezado ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun DetailHeader(
    session: WorkoutSession,
    editing: Boolean,
    canEdit: Boolean,
    onBack: () -> Unit,
    onToggleEdit: () -> Unit
) {
    val day = remember(session) {
        SimpleDateFormat("EEEE d 'de' MMMM", Locale("es", "ES")).format(session.startTime.toDate())
            .replaceFirstChar { it.uppercase() }
    }
    val hours = remember(session) {
        val f = SimpleDateFormat("HH:mm", Locale("es", "ES"))
        val start = f.format(session.startTime.toDate())
        session.endTime?.let { "$start – ${f.format(it.toDate())}" } ?: start
    }
    // "Día 1 · Torso A": el prefijo del plan va como sobretítulo y el nombre manda.
    val parts = session.routineName.split(" · ", limit = 2)
    val overline = if (parts.size == 2) parts[0] else null
    val title = parts.last()

    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RoundIconButton(Icons.AutoMirrored.Filled.ArrowBack, "Volver", onBack)
            Spacer(Modifier.weight(1f))
            if (canEdit) {
                RoundIconButton(
                    icon = if (editing) Icons.Outlined.Close else Icons.Outlined.Edit,
                    description = if (editing) "Cancelar edición" else "Editar series",
                    onClick = onToggleEdit,
                    highlighted = editing
                )
            }
        }
        Spacer(Modifier.height(18.dp))
        if (overline != null) {
            Text(
                overline.uppercase(),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.4.sp,
                color = PrimaryLight
            )
        }
        Text(
            title,
            fontFamily = SpaceGrotesk,
            fontWeight = FontWeight.Bold,
            fontSize = 30.sp,
            lineHeight = 34.sp,
            color = TextPrimary
        )
        Spacer(Modifier.height(4.dp))
        Text("$day · $hours", fontSize = 14.sp, color = TextSecondary)
    }
}

@Composable
private fun RoundIconButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    highlighted: Boolean = false
) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(if (highlighted) Primary.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.06f))
            .border(1.dp, GlassBorder, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = description, tint = TextPrimary, modifier = Modifier.size(20.dp))
    }
}

// ─── Volumen ────────────────────────────────────────────────────────────────────────────────

@Composable
private fun VolumeHeroCard(stats: SessionStats, previousSession: WorkoutSession?) {
    GlassCard(modifier = Modifier.fillMaxWidth(), padding = 20.dp, cornerRadius = 22.dp) {
        Column {
            Row(verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f)) {
                    Text("Volumen total", fontSize = 13.sp, color = TextSecondary)
                    Row(verticalAlignment = Alignment.Bottom) {
                        AnimatedCounter(
                            value = stats.volume,
                            format = ::thousands,
                            fontFamily = SpaceGrotesk,
                            fontWeight = FontWeight.Bold,
                            fontSize = 40.sp,
                            color = TextPrimary
                        )
                        Text(
                            " kg",
                            fontFamily = SpaceGrotesk,
                            fontSize = 18.sp,
                            color = TextSecondary,
                            modifier = Modifier.padding(bottom = 6.dp)
                        )
                    }
                }
                if (stats.prCount > 0) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(AmberAccent.copy(alpha = 0.14f))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Outlined.EmojiEvents, null, tint = AmberAccent, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            if (stats.prCount == 1) "1 récord" else "${stats.prCount} récords",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = AmberAccent
                        )
                    }
                }
            }

            val prev = stats.previousVolume
            if (prev != null && previousSession != null) {
                Spacer(Modifier.height(14.dp))
                VolumeComparison(stats.volume, prev, previousSession)
            }

            Spacer(Modifier.height(18.dp))
            HorizontalDivider(color = GlassBorder)
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth()) {
                MiniStat("Duración", stats.durationMin?.let { "$it" } ?: "—", if (stats.durationMin != null) "min" else "", Modifier.weight(1f))
                MiniStat("Series", "${stats.sets}", "", Modifier.weight(1f))
                MiniStat("Reps", thousands(stats.reps), "", Modifier.weight(1f))
                stats.avgRestSec?.let {
                    MiniStat("Descanso", "%d:%02d".format(it / 60, it % 60), "", Modifier.weight(1f))
                }
            }
        }
    }
}

/** Dos barras, antes y ahora, para que la variación se vea antes de leer el porcentaje. */
@Composable
private fun VolumeComparison(current: Int, previous: Int, previousSession: WorkoutSession) {
    val delta = current - previous
    val pct = delta * 100f / previous
    val color = deltaColor(delta, higherIsBetter = true)
    val prevDate = remember(previousSession) {
        SimpleDateFormat("d MMM", Locale("es", "ES")).format(previousSession.startTime.toDate())
    }
    val max = maxOf(current, previous).toFloat()
    val grow = remember { Animatable(0f) }
    LaunchedEffect(Unit) { grow.animateTo(1f, tween(900, delayMillis = 150, easing = FastOutSlowInEasing)) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                when {
                    delta > 0 -> "+%.0f%%".format(pct)
                    delta < 0 -> "%.0f%%".format(pct)
                    else -> "Igual"
                },
                fontFamily = SpaceGrotesk,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = color
            )
            Spacer(Modifier.width(6.dp))
            Text("vs. la sesión del $prevDate", fontSize = 13.sp, color = TextSecondary)
        }
        ComparisonBar("Hoy", current / max * grow.value, thousands(current), Primary, TextPrimary)
        ComparisonBar(prevDate, previous / max * grow.value, thousands(previous), Color.White.copy(alpha = 0.16f), TextSecondary)
    }
}

@Composable
private fun ComparisonBar(label: String, fraction: Float, value: String, color: Color, textColor: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 12.sp, color = TextSecondary, modifier = Modifier.width(52.dp))
        Box(
            Modifier
                .weight(1f)
                .height(8.dp)
                .clip(RoundedCornerShape(50))
                .background(Color.White.copy(alpha = 0.05f))
        ) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(fraction.coerceIn(0.02f, 1f))
                    .clip(RoundedCornerShape(50))
                    .background(color)
            )
        }
        Text(
            value,
            fontSize = 12.sp,
            color = textColor,
            textAlign = TextAlign.End,
            modifier = Modifier.width(60.dp)
        )
    }
}

@Composable
private fun MiniStat(label: String, value: String, unit: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(value, fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = TextPrimary)
            if (unit.isNotEmpty()) {
                Text(" $unit", fontSize = 12.sp, color = TextSecondary, modifier = Modifier.padding(bottom = 3.dp))
            }
        }
        Text(label, fontSize = 12.sp, color = TextMuted)
    }
}

// ─── Esfuerzo ───────────────────────────────────────────────────────────────────────────────

@Composable
private fun EffortCard(session: WorkoutSession) {
    GlassCard(modifier = Modifier.fillMaxWidth(), padding = 18.dp, cornerRadius = 20.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            session.rpe?.let { rpe ->
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Speed, null, tint = AmberAccent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Esfuerzo percibido", fontSize = 14.sp, color = TextPrimary, modifier = Modifier.weight(1f))
                        Text(
                            "$rpe/10 · ${rpeWord(rpe)}",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = AmberAccent
                        )
                    }
                    SegmentMeter(value = rpe, max = 10, color = AmberAccent)
                }
            }
            if (session.sleepQuality != null || session.energyLevel != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    session.sleepQuality?.let {
                        DotRating(Icons.Outlined.Bedtime, "Sueño", it, Color(0xFF818CF8), Modifier.weight(1f))
                    }
                    session.energyLevel?.let {
                        DotRating(Icons.Outlined.Bolt, "Energía", it, Secondary, Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

private fun rpeWord(rpe: Int) = when {
    rpe <= 4 -> "suave"
    rpe <= 6 -> "moderado"
    rpe <= 8 -> "exigente"
    else -> "al límite"
}

/** Medidor segmentado que se enciende en cascada. */
@Composable
private fun SegmentMeter(value: Int, max: Int, color: Color) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(value) { progress.animateTo(value.toFloat(), tween(70 * value, easing = FastOutSlowInEasing)) }
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
        repeat(max) { i ->
            val on = (progress.value - i).coerceIn(0f, 1f)
            Box(
                Modifier
                    .weight(1f)
                    .height(8.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(Color.White.copy(alpha = 0.06f))
            ) {
                Box(Modifier.fillMaxSize().background(color.copy(alpha = on * (0.45f + 0.55f * (i + 1) / max))))
            }
        }
    }
}

@Composable
private fun DotRating(icon: ImageVector, label: String, value: Int, color: Color, modifier: Modifier) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.04f))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = color, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, fontSize = 13.sp, color = TextSecondary, modifier = Modifier.weight(1f))
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            repeat(5) { i ->
                Box(
                    Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (i < value) color else Color.White.copy(alpha = 0.10f))
                )
            }
        }
    }
}

// ─── Músculos ───────────────────────────────────────────────────────────────────────────────

private val DimEmberGlow = MuscleGlow(
    hi = Color(0xFF9A4A1A),
    lo = Color(0xFF2A1208),
    mid = Color(0xFF5E2A0E),
    outline = Color(0xFF1A0702),
    fibers = true
)

/**
 * Frente y espalda con el mismo lenguaje de brasa que Explorar: el músculo más trabajado
 * arde, el secundario queda tibio y el resto es grafito. Al lado, las series por grupo.
 */
@Composable
private fun MusclesWorkedCard(muscleSets: List<Pair<Muscle, Float>>) {
    val byRegion = remember(muscleSets) {
        muscleSets.mapNotNull { (m, n) -> m.bodyMapId?.let { it to n } }.toMap()
    }
    val top = muscleSets.maxOfOrNull { it.second } ?: 1f
    val glowOf: (String, Boolean) -> MuscleGlow? = { regionId, pressed ->
        val n = byRegion[regionId] ?: 0f
        when {
            n <= 0f -> null
            pressed || n >= top * 0.5f -> Ember.glow(pressed)
            else -> DimEmberGlow
        }
    }
    GlassCard(modifier = Modifier.fillMaxWidth(), padding = 18.dp, cornerRadius = 20.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("Músculos trabajados", fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = TextPrimary)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(150.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        BodyFigure(BodySide.FRONT, glowOf, Modifier.weight(1f).height(170.dp), restStyle = Ember.Rest)
                        BodyFigure(BodySide.BACK, glowOf, Modifier.weight(1f).height(170.dp), restStyle = Ember.Rest)
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    muscleSets.take(6).forEachIndexed { i, (muscle, n) ->
                        MuscleBar(muscle.label, n, n / top, delay = i * 70)
                    }
                    if (muscleSets.size > 6) {
                        Text("+${muscleSets.size - 6} más", fontSize = 11.sp, color = TextMuted)
                    }
                }
            }
            Text(
                "Series efectivas; un músculo secundario suma media serie.",
                fontSize = 11.sp,
                color = TextMuted
            )
        }
    }
}

@Composable
private fun MuscleBar(label: String, sets: Float, fraction: Float, delay: Int) {
    val grow = remember { Animatable(0f) }
    LaunchedEffect(fraction) { grow.animateTo(fraction, tween(700, delayMillis = delay, easing = FastOutSlowInEasing)) }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row {
            Text(label, fontSize = 12.sp, color = TextPrimary, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                if (sets % 1f == 0f) "${sets.toInt()}" else "%.1f".format(esCL, sets),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextSecondary
            )
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(RoundedCornerShape(50))
                .background(Color.White.copy(alpha = 0.05f))
        ) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(grow.value.coerceIn(0f, 1f))
                    .clip(RoundedCornerShape(50))
                    .background(Brush.horizontalGradient(listOf(Color(0xFF6E1703), Color(0xFFF4600C), Color(0xFFFFC072))))
            )
        }
    }
}

// ─── Ritmo ──────────────────────────────────────────────────────────────────────────────────

private val ExercisePalette = listOf(
    Color(0xFF818CF8), Color(0xFF22D3EE), Color(0xFF34D399),
    Color(0xFFFBBF24), Color(0xFFF472B6), Color(0xFFA78BFA), Color(0xFFFB923C)
)

/**
 * Línea de tiempo de la sesión: cada punto es una serie, coloreada por ejercicio. Deja ver de
 * un vistazo dónde se fueron los minutos (un descanso largo, un ejercicio que se estiró).
 */
@Composable
private fun PaceCard(stats: SessionStats) {
    val reveal = remember { Animatable(0f) }
    LaunchedEffect(Unit) { reveal.animateTo(1f, tween(1100, delayMillis = 200, easing = FastOutSlowInEasing)) }
    val fmt = remember { SimpleDateFormat("HH:mm", Locale("es", "ES")) }
    val span = (stats.endMs - stats.startMs).coerceAtLeast(1L).toFloat()

    GlassCard(modifier = Modifier.fillMaxWidth(), padding = 18.dp, cornerRadius = 20.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Timer, null, tint = Secondary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Ritmo de la sesión", fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = TextPrimary)
            }
            Canvas(Modifier.fillMaxWidth().height(36.dp)) {
                val y = size.height / 2
                drawLine(Color.White.copy(alpha = 0.07f), Offset(0f, y), Offset(size.width, y), strokeWidth = 4.dp.toPx(), cap = StrokeCap.Round)
                // Tramo por ejercicio, de su primera a su última serie.
                stats.timeline.groupBy { it.exerciseIndex }.forEach { (idx, pts) ->
                    val c = ExercisePalette[idx.coerceAtLeast(0) % ExercisePalette.size]
                    val x0 = (pts.first().atMs - stats.startMs) / span * size.width
                    val x1 = (pts.last().atMs - stats.startMs) / span * size.width
                    val visibleEnd = minOf(x1, size.width * reveal.value)
                    if (visibleEnd > x0) {
                        drawRoundRect(
                            c.copy(alpha = 0.28f),
                            topLeft = Offset(x0, y - 5.dp.toPx()),
                            size = Size(visibleEnd - x0, 10.dp.toPx()),
                            cornerRadius = CornerRadius(5.dp.toPx())
                        )
                    }
                }
                stats.timeline.forEach { p ->
                    val x = (p.atMs - stats.startMs) / span * size.width
                    if (x <= size.width * reveal.value) {
                        val c = ExercisePalette[p.exerciseIndex.coerceAtLeast(0) % ExercisePalette.size]
                        drawCircle(Background, radius = 6.dp.toPx(), center = Offset(x, y))
                        drawCircle(c, radius = 4.5.dp.toPx(), center = Offset(x, y))
                    }
                }
            }
            Row {
                Text(fmt.format(stats.startMs), fontSize = 11.sp, color = TextMuted)
                Spacer(Modifier.weight(1f))
                Text(fmt.format(stats.endMs), fontSize = 11.sp, color = TextMuted)
            }
        }
    }
}

@Composable
private fun NotesCard(text: String) {
    GlassCard(modifier = Modifier.fillMaxWidth(), padding = 18.dp, cornerRadius = 20.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Notas", fontSize = 12.sp, color = TextMuted, letterSpacing = 0.5.sp)
            Text(text, fontSize = 14.sp, color = TextPrimary, lineHeight = 20.sp)
        }
    }
}

// ─── Ejercicio (lectura) ────────────────────────────────────────────────────────────────────

@Composable
private fun ExerciseReadCard(index: Int, name: String, sets: List<SetRecord>, previous: List<SetRecord>) {
    val accent = ExercisePalette[(index - 1) % ExercisePalette.size]
    val muscle = sets.firstOrNull()?.muscleGroup?.takeIf { it.isNotBlank() }
    val hasPr = sets.any { it.isPersonalBest }

    GlassCard(modifier = Modifier.fillMaxWidth(), padding = 0.dp, cornerRadius = 20.dp) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("%02d".format(index), fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = accent)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(name, fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = TextPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (muscle != null) Text(muscle, fontSize = 12.sp, color = TextSecondary)
                }
                if (hasPr) {
                    Icon(Icons.Outlined.EmojiEvents, contentDescription = "Récord personal", tint = AmberAccent, modifier = Modifier.size(20.dp))
                }
            }
            when {
                isCardio(sets) -> CardioBody(sets)
                isTimed(sets) -> TimedBody(sets, previous, accent)
                else -> StrengthBody(sets, previous, accent)
            }
        }
    }
}

@Composable
private fun StrengthBody(sets: List<SetRecord>, previous: List<SetRecord>, accent: Color) {
    val best = sets.maxWithOrNull(compareBy<SetRecord> { e1rm(it) ?: it.weight }.thenBy { it.reps })
    val bestE1rm = sets.mapNotNull { e1rm(it) }.maxOrNull()
    val prevE1rm = previous.mapNotNull { e1rm(it) }.maxOrNull()
    val volume = sets.filter { !it.isWarmup }.sumOf { it.weight * it.reps }
    val bodyweight = sets.all { it.weight == 0.0 }

    Row(Modifier.fillMaxWidth()) {
        if (best != null && !bodyweight) {
            KeyFigure("Mejor serie", "${kg(best.weight)} × ${best.reps}", Modifier.weight(1.2f))
        } else {
            KeyFigure("Reps totales", "${sets.sumOf { it.reps }}", Modifier.weight(1.2f))
        }
        if (bestE1rm != null) {
            KeyFigure("1RM estimado", "${bestE1rm.roundToInt()} kg", Modifier.weight(1f))
        }
        if (volume > 0) {
            KeyFigure("Volumen", "${thousands(volume.roundToInt())} kg", Modifier.weight(1f))
        }
    }

    if (bestE1rm != null && prevE1rm != null) {
        val diff = bestE1rm - prevE1rm
        val color = deltaColor(diff, higherIsBetter = true)
        Text(
            when {
                diff >= 0.5 -> "▲ ${kg(Math.round(diff * 10) / 10.0)} kg de 1RM estimado vs. la vez anterior"
                diff <= -0.5 -> "▼ ${kg(Math.round(-diff * 10) / 10.0)} kg de 1RM estimado vs. la vez anterior"
                else -> "Igual que la vez anterior"
            },
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = color
        )
    }

    val maxVol = sets.maxOfOrNull { maxOf(it.weight, 1.0) * it.reps }?.takeIf { it > 0 } ?: 1.0
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        sets.forEachIndexed { i, s ->
            val prev = previous.getOrNull(i)
            SetLine(
                number = s.setNumber,
                main = if (s.weight > 0) "${kg(s.weight)} kg × ${s.reps}" else "${s.reps} reps",
                tag = when {
                    s.isWarmup -> "Calent."
                    s.rir != null -> "RIR ${s.rir}"
                    else -> null
                },
                fraction = (maxOf(s.weight, 1.0) * s.reps / maxVol).toFloat(),
                previous = prev?.let { if (it.weight > 0) "${kg(it.weight)} × ${it.reps}" else "${it.reps} reps" },
                isPr = s.isPersonalBest,
                accent = accent
            )
        }
    }
}

@Composable
private fun TimedBody(sets: List<SetRecord>, previous: List<SetRecord>, accent: Color) {
    val total = sets.sumOf { it.durationSeconds ?: 0 }
    val best = sets.maxOfOrNull { it.durationSeconds ?: 0 } ?: 0
    Row(Modifier.fillMaxWidth()) {
        KeyFigure("Mejor serie", formatDuration(best), Modifier.weight(1f))
        KeyFigure("Tiempo total", formatDuration(total), Modifier.weight(1f))
    }
    val max = best.coerceAtLeast(1)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        sets.forEachIndexed { i, s ->
            SetLine(
                number = s.setNumber,
                main = formatDuration(s.durationSeconds ?: 0),
                tag = null,
                fraction = (s.durationSeconds ?: 0) / max.toFloat(),
                previous = previous.getOrNull(i)?.durationSeconds?.let { formatDuration(it) },
                isPr = s.isPersonalBest,
                accent = accent
            )
        }
    }
}

@Composable
private fun CardioBody(sets: List<SetRecord>) {
    val seconds = sets.sumOf { it.durationSeconds ?: 0 }
    val km = sets.sumOf { it.distanceKm ?: 0.0 }
    val speed = sets.mapNotNull { it.speedKmh }.average().takeIf { !it.isNaN() }
    val incline = sets.mapNotNull { it.inclinePercent }.average().takeIf { !it.isNaN() && it > 0 }
    Row(Modifier.fillMaxWidth()) {
        KeyFigure("Tiempo", formatDuration(seconds), Modifier.weight(1f))
        if (km > 0) KeyFigure("Distancia", "%.2f km".format(esCL, km), Modifier.weight(1f))
        speed?.let { KeyFigure("Velocidad", "%.1f km/h".format(esCL, it), Modifier.weight(1f)) }
    }
    if (incline != null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.DirectionsRun, null, tint = TextMuted, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Inclinación media ${incline.roundToInt()}%", fontSize = 12.sp, color = TextSecondary)
        }
    }
}

@Composable
private fun KeyFigure(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(value, fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = TextPrimary, maxLines = 1)
        Text(label, fontSize = 11.sp, color = TextMuted)
    }
}

/**
 * Una serie: número, carga, una barra con su peso relativo dentro del ejercicio y, a la
 * derecha, lo que hiciste en la misma serie la vez anterior.
 */
@Composable
private fun SetLine(
    number: Int,
    main: String,
    tag: String?,
    fraction: Float,
    previous: String?,
    isPr: Boolean,
    accent: Color
) {
    val grow = remember { Animatable(0f) }
    LaunchedEffect(fraction) { grow.animateTo(fraction, tween(600, delayMillis = number * 60, easing = FastOutSlowInEasing)) }
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(SurfaceElevated.copy(alpha = 0.55f))
    ) {
        // Barra de fondo: la serie "llena" su fila según cuánto pesó respecto de la mejor.
        Box(
            Modifier
                .matchParentSize()
                .fillMaxWidth()
        ) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(grow.value.coerceIn(0f, 1f))
                    .background(
                        Brush.horizontalGradient(listOf(accent.copy(alpha = 0.04f), accent.copy(alpha = 0.16f)))
                    )
            )
        }
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("$number", fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = accent, modifier = Modifier.width(20.dp))
            Text(main, fontFamily = SpaceGrotesk, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = TextPrimary)
            if (tag != null) {
                Spacer(Modifier.width(8.dp))
                Text(tag, fontSize = 11.sp, color = TextSecondary)
            }
            if (isPr) {
                Spacer(Modifier.width(6.dp))
                Text("PR", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = AmberAccent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(AmberAccent.copy(alpha = 0.15f))
                        .padding(horizontal = 5.dp, vertical = 1.dp))
            }
            Spacer(Modifier.weight(1f))
            if (previous != null) {
                Text("antes $previous", fontSize = 11.sp, color = TextMuted)
            }
        }
    }
}

// ─── Ejercicio (edición) ────────────────────────────────────────────────────────────────────

@Composable
private fun ExerciseEditCard(
    exerciseName: String,
    sets: List<SetRecord>,
    onWeightChange: (Int, Double) -> Unit,
    onRepsChange: (Int, Int) -> Unit,
    onRirChange: (Int, Int?) -> Unit
) {
    val editable = !isCardio(sets) && !isTimed(sets)
    GlassCard(modifier = Modifier.fillMaxWidth(), padding = 18.dp, cornerRadius = 20.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(exerciseName, fontFamily = SpaceGrotesk, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
            if (!editable) {
                Text("Las series por tiempo y de cardio no se editan aquí.", fontSize = 12.sp, color = TextMuted)
                return@Column
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(SET_ROW_GAP)) {
                Text("#", fontSize = 12.sp, color = TextMuted, modifier = Modifier.width(SET_BADGE_WIDTH), textAlign = TextAlign.Center)
                Text("Peso (kg)", fontSize = 12.sp, color = TextMuted, modifier = Modifier.weight(WEIGHT_COL), textAlign = TextAlign.Center)
                Text("Reps", fontSize = 12.sp, color = TextMuted, modifier = Modifier.weight(REPS_COL), textAlign = TextAlign.Center)
                Text("RIR", fontSize = 12.sp, color = TextMuted, modifier = Modifier.weight(RIR_COL), textAlign = TextAlign.Center)
            }
            sets.forEachIndexed { index, set ->
                EditableSetRow(
                    setNumber = set.setNumber,
                    weight = set.weight,
                    reps = set.reps,
                    rir = set.rir,
                    onWeightChange = { onWeightChange(index, it) },
                    onRepsChange = { onRepsChange(index, it) },
                    onRirChange = { onRirChange(index, it) }
                )
            }
        }
    }
}

// Columnas proporcionales: con anchos fijos (80dp para el peso) y el padding interno de
// OutlinedTextField, "1233.33" o "102.25" se cortaban en el historial.
private val SET_BADGE_WIDTH = 28.dp
private val SET_ROW_GAP = 8.dp
private const val WEIGHT_COL = 1.5f
private const val REPS_COL = 1f
private const val RIR_COL = 1f

@Composable
private fun EditableSetRow(
    setNumber: Int,
    weight: Double,
    reps: Int,
    rir: Int?,
    onWeightChange: (Double) -> Unit,
    onRepsChange: (Int) -> Unit,
    onRirChange: (Int?) -> Unit
) {
    var weightText by remember(weight) { mutableStateOf(if (weight > 0) formatWeight(weight) else "") }
    var repsText by remember(reps) { mutableStateOf(if (reps > 0) reps.toString() else "") }
    var rirText by remember(rir) { mutableStateOf(rir?.toString() ?: "") }
    val fieldText = androidx.compose.ui.text.TextStyle(fontSize = 15.sp, textAlign = TextAlign.Center, color = TextPrimary)
    val colors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = Primary,
        unfocusedBorderColor = Color.Transparent,
        focusedContainerColor = SurfaceElevated,
        unfocusedContainerColor = SurfaceElevated,
        focusedTextColor = TextPrimary,
        unfocusedTextColor = TextPrimary
    )
    val shape = RoundedCornerShape(12.dp)

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(SET_ROW_GAP)
    ) {
        Text(
            text = "$setNumber",
            modifier = Modifier.width(SET_BADGE_WIDTH),
            color = PrimaryLight,
            fontFamily = SpaceGrotesk,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
            textAlign = TextAlign.Center
        )
        // Mismos límites que en la sesión activa (hasta 9999,99)
        OutlinedTextField(
            value = weightText,
            onValueChange = { v ->
                if (!v.matches(Regex("\\d{0,4}([.,]\\d{0,2})?"))) return@OutlinedTextField
                weightText = v
                // Teclado en español escribe "12,5": sin normalizar, la edición se ignoraba.
                v.trim().replace(',', '.').toDoubleOrNull()?.let { onWeightChange(it) }
            },
            modifier = Modifier.weight(WEIGHT_COL),
            singleLine = true,
            shape = shape,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            colors = colors,
            textStyle = fieldText
        )
        OutlinedTextField(
            value = repsText,
            onValueChange = { v ->
                if (!v.matches(Regex("\\d{0,3}"))) return@OutlinedTextField
                repsText = v
                v.toIntOrNull()?.let { onRepsChange(it) }
            },
            modifier = Modifier.weight(REPS_COL),
            singleLine = true,
            shape = shape,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            colors = colors,
            textStyle = fieldText
        )
        OutlinedTextField(
            value = rirText,
            onValueChange = { v ->
                if (!v.matches(Regex("\\d{0,2}"))) return@OutlinedTextField
                rirText = v
                onRirChange(v.toIntOrNull())
            },
            modifier = Modifier.weight(RIR_COL),
            singleLine = true,
            shape = shape,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            colors = colors,
            textStyle = fieldText,
            placeholder = { Text("–", color = TextMuted, fontSize = 15.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) }
        )
    }
}
