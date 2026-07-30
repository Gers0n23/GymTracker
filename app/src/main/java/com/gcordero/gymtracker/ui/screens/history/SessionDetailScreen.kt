package com.gcordero.gymtracker.ui.screens.history

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gcordero.gymtracker.domain.model.SetRecord
import com.gcordero.gymtracker.domain.model.WorkoutSession
import com.gcordero.gymtracker.ui.components.GlassCard
import com.gcordero.gymtracker.ui.components.SectionHeader
import com.gcordero.gymtracker.ui.theme.AmberAccent
import com.gcordero.gymtracker.ui.theme.Background
import com.gcordero.gymtracker.ui.theme.GreenAccent
import com.gcordero.gymtracker.ui.theme.Primary
import com.gcordero.gymtracker.ui.theme.PrimaryLight
import com.gcordero.gymtracker.ui.theme.RedAccent
import com.gcordero.gymtracker.ui.theme.Secondary
import com.gcordero.gymtracker.ui.theme.SpaceGrotesk
import com.gcordero.gymtracker.ui.theme.TextMuted
import com.gcordero.gymtracker.ui.theme.TextPrimary
import com.gcordero.gymtracker.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SessionDetailScreen(
    session: WorkoutSession,
    onBackClick: () -> Unit,
    viewModel: SessionDetailViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val editableSets by viewModel.editableSets.collectAsState()
    val previousSets by viewModel.previousSets.collectAsState()

    LaunchedEffect(session.id) {
        viewModel.setSession(session)
        viewModel.loadSession(session.id)
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(uiState.saveSuccess) {
        if (uiState.saveSuccess) {
            snackbarHostState.showSnackbar("Cambios guardados correctamente")
            viewModel.clearSaveSuccess()
        }
    }

    val dateFormat = SimpleDateFormat("dd MMMM yyyy, HH:mm", Locale("es", "ES"))
    val dateStr = dateFormat.format(session.startTime.toDate())

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            session.routineName,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = Primary
                        )
                        Text(dateStr, fontSize = 12.sp, color = TextSecondary)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Volver", tint = Primary)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
        },
        floatingActionButton = {
            if (!uiState.isLoading && editableSets.isNotEmpty()) {
                ExtendedFloatingActionButton(
                    onClick = { viewModel.saveChanges() },
                    containerColor = Primary,
                    contentColor = Color.Black,
                    icon = {
                        if (uiState.isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = Color.Black,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(Icons.Default.Check, contentDescription = null)
                        }
                    },
                    text = {
                        Text(
                            if (uiState.isSaving) "Guardando..." else "Guardar Cambios",
                            fontWeight = FontWeight.Bold
                        )
                    }
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = Background
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when {
                uiState.isLoading -> {
                    CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.Center),
                        color = Primary
                    )
                }
                editableSets.isEmpty() -> {
                    Text(
                        "No hay series registradas en esta sesión.",
                        color = TextSecondary,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 100.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // Summary header
                        item {
                            SessionSummaryCard(session = uiState.session ?: session)
                        }

                        // Comparativa con sesión anterior
                        if (previousSets.isNotEmpty()) {
                            item {
                                SessionComparisonCard(
                                    editableSets = editableSets,
                                    previousSets = previousSets
                                )
                            }
                        }

                        // Exercise groups
                        editableSets.entries.forEach { (exerciseName, sets) ->
                            item {
                                ExerciseEditCard(
                                    exerciseName = exerciseName,
                                    sets = sets,
                                    previousSets = previousSets[exerciseName],
                                    onWeightChange = { idx, w ->
                                        viewModel.updateSetWeight(exerciseName, idx, w)
                                    },
                                    onRepsChange = { idx, r ->
                                        viewModel.updateSetReps(exerciseName, idx, r)
                                    },
                                    onRirChange = { idx, rir ->
                                        viewModel.updateSetRir(exerciseName, idx, rir)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SessionComparisonCard(
    editableSets: Map<String, List<SetRecord>>,
    previousSets: Map<String, List<SetRecord>>
) {
    // Para STRENGTH: peso × reps. Para CARDIO/TIMED: no aplica volumen en kg, se omite del comparativo.
    val currVolume = editableSets.values.flatten().sumOf { it.weight * it.reps }
    val prevVolume = previousSets.values.flatten().sumOf { it.weight * it.reps }
    val volDelta = currVolume - prevVolume
    val volDeltaPct = if (prevVolume > 0) (volDelta / prevVolume * 100) else 0.0

    val currSetsCount = editableSets.values.flatten().size
    val prevSetsCount = previousSets.values.flatten().size
    val setsCountDelta = currSetsCount - prevSetsCount

    val volColor = when {
        volDelta > 0 -> GreenAccent
        volDelta < 0 -> RedAccent
        else -> TextSecondary
    }
    val volArrow = when {
        volDelta > 0 -> "↑"
        volDelta < 0 -> "↓"
        else -> "→"
    }

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = volColor.copy(alpha = 0.06f),
        borderColor = volColor.copy(alpha = 0.35f)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionHeader("COMPARATIVA VS SESIÓN ANTERIOR")

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                // Volumen
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("VOLUMEN", fontSize = 10.sp, color = TextSecondary, letterSpacing = 1.sp)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "${prevVolume.toInt()} kg",
                        fontSize = 14.sp,
                        color = TextSecondary
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "$volArrow ${currVolume.toInt()} kg",
                            fontFamily = SpaceGrotesk,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = volColor
                        )
                    }
                    val pctText = if (volDeltaPct >= 0) "+%.1f%%".format(volDeltaPct)
                    else "%.1f%%".format(volDeltaPct)
                    Text(pctText, fontSize = 11.sp, color = volColor, fontWeight = FontWeight.Bold)
                }

                Box(
                    modifier = Modifier
                        .height(60.dp)
                        .width(1.dp)
                        .background(TextPrimary.copy(alpha = 0.1f))
                )

                // Series
                val setsColor = when {
                    setsCountDelta > 0 -> GreenAccent
                    setsCountDelta < 0 -> RedAccent
                    else -> TextSecondary
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("SERIES", fontSize = 10.sp, color = TextSecondary, letterSpacing = 1.sp)
                    Spacer(Modifier.height(4.dp))
                    Text("$prevSetsCount", fontSize = 14.sp, color = TextSecondary)
                    Text(
                        "→ $currSetsCount",
                        fontFamily = SpaceGrotesk,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = setsColor
                    )
                    val deltaText = if (setsCountDelta >= 0) "+$setsCountDelta" else "$setsCountDelta"
                    Text(deltaText, fontSize = 11.sp, color = setsColor, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun SessionSummaryCard(session: WorkoutSession) {
    val durationMinutes = if (session.endTime != null) {
        val diffMs = session.endTime.toDate().time - session.startTime.toDate().time
        (diffMs / 60000).toInt()
    } else null

    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionHeader("RESUMEN DE SESIÓN")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                SummaryStatItem(
                    label = "Volumen Total",
                    value = "${session.totalWeightLifted.toInt()} kg",
                    color = Primary
                )
                if (durationMinutes != null && durationMinutes > 0) {
                    SummaryStatItem(
                        label = "Duración",
                        value = "${durationMinutes} min",
                        color = Secondary
                    )
                }
                if (session.rpe != null) {
                    SummaryStatItem(
                        label = "RPE",
                        value = "${session.rpe}/10",
                        color = AmberAccent
                    )
                }
                if (session.caloriesBurned > 0) {
                    SummaryStatItem(
                        label = "Calorías",
                        value = "${session.caloriesBurned} kcal",
                        color = AmberAccent
                    )
                }
            }
            // Sleep & Energy
            if (session.sleepQuality != null || session.energyLevel != null) {
                Divider(color = TextPrimary.copy(alpha = 0.1f))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    if (session.sleepQuality != null) {
                        Text(
                            "😴 Sueño: ${session.sleepQuality}/5",
                            fontSize = 12.sp,
                            color = TextSecondary
                        )
                    }
                    if (session.energyLevel != null) {
                        Text(
                            "⚡ Energía: ${session.energyLevel}/5",
                            fontSize = 12.sp,
                            color = TextSecondary
                        )
                    }
                }
            }
            if (session.comments.isNotEmpty()) {
                Divider(color = TextPrimary.copy(alpha = 0.1f))
                Text(session.comments, fontSize = 13.sp, color = TextSecondary)
            }
        }
    }
}

@Composable
fun SummaryStatItem(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontFamily = SpaceGrotesk, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = color)
        Text(label, fontSize = 11.sp, color = TextSecondary)
    }
}

/** Convierte segundos a formato legible para la pantalla de detalle */
private fun formatDurationDetail(seconds: Int): String {
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    val s = seconds % 60
    return when {
        h > 0 -> "${h}h ${m}m"
        m > 0 -> "${m}m ${s}s"
        else  -> "${s}s"
    }
}

@Composable
fun ExerciseEditCard(
    exerciseName: String,
    sets: List<SetRecord>,
    previousSets: List<SetRecord>? = null,
    onWeightChange: (Int, Double) -> Unit,
    onRepsChange: (Int, Int) -> Unit,
    onRirChange: (Int, Int?) -> Unit
) {
    // Inferir tipo desde el primer set
    val firstSet = sets.firstOrNull()
    val isCardio = firstSet?.speedKmh != null
    val isTimed  = !isCardio && firstSet?.durationSeconds != null

    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Header: nombre del ejercicio
            Text(
                exerciseName,
                fontFamily = SpaceGrotesk,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )

            when {
                isCardio -> {
                    // CARDIO — mostrar tabla de velocidad/inclinación/duración
                    Divider(color = TextPrimary.copy(alpha = 0.1f))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("#",          fontSize = 11.sp, color = TextSecondary, modifier = Modifier.width(28.dp))
                        Text("Velocidad",  fontSize = 11.sp, color = TextSecondary, modifier = Modifier.weight(1f))
                        Text("Incl. %",   fontSize = 11.sp, color = TextSecondary, modifier = Modifier.weight(1f))
                        Text("Duración",  fontSize = 11.sp, color = TextSecondary, modifier = Modifier.weight(1f))
                        Text("Dist.",     fontSize = 11.sp, color = TextSecondary, modifier = Modifier.weight(1f))
                    }
                    sets.forEach { set ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Surface(
                                color = Primary.copy(alpha = 0.2f),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.width(28.dp)
                            ) {
                                Text(
                                    "${set.setNumber}",
                                    modifier = Modifier.padding(4.dp),
                                    color = PrimaryLight,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                            }
                            Text(
                                "${set.speedKmh ?: "-"} km/h",
                                fontSize = 13.sp,
                                color = TextPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                "${set.inclinePercent?.toInt() ?: 0}%",
                                fontSize = 13.sp,
                                color = TextPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                set.durationSeconds?.let { formatDurationDetail(it) } ?: "-",
                                fontSize = 13.sp,
                                color = TextPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                set.distanceKm?.let { "%.2f km".format(it) } ?: "-",
                                fontSize = 13.sp,
                                color = Secondary,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                isTimed -> {
                    // TIMED — mostrar solo duración por serie
                    Divider(color = TextPrimary.copy(alpha = 0.1f))
                    // Referencia anterior
                    val prevBestDur = previousSets?.mapNotNull { it.durationSeconds }?.maxOrNull()
                    if (prevBestDur != null) {
                        Text(
                            "Anterior: ${formatDurationDetail(prevBestDur)}",
                            fontSize = 11.sp,
                            color = TextSecondary
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Serie",    fontSize = 12.sp, color = TextSecondary, modifier = Modifier.width(40.dp))
                        Text("Duración", fontSize = 12.sp, color = TextSecondary)
                    }
                    sets.forEach { set ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Surface(
                                color = Secondary.copy(alpha = 0.2f),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.width(40.dp)
                            ) {
                                Text(
                                    "${set.setNumber}",
                                    modifier = Modifier.padding(6.dp),
                                    color = Secondary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                            }
                            Text(
                                set.durationSeconds?.let { formatDurationDetail(it) } ?: "-",
                                fontFamily = SpaceGrotesk,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            )
                        }
                    }
                }

                else -> {
                    // STRENGTH — comportamiento original con edición
                    val prevBestSet = previousSets
                        ?.filter { it.weight > 0 }
                        ?.maxByOrNull { it.weight }
                    val currBestWeight = sets.filter { it.weight > 0 }.maxOfOrNull { it.weight } ?: 0.0
                    val weightDelta = if (prevBestSet != null) currBestWeight - prevBestSet.weight else null

                    if (prevBestSet != null && weightDelta != null) {
                        val deltaColor = when {
                            weightDelta > 0 -> GreenAccent
                            weightDelta < 0 -> RedAccent
                            else -> TextSecondary
                        }
                        val deltaText = when {
                            weightDelta > 0 -> "+${weightDelta.toInt()}kg"
                            weightDelta < 0 -> "${weightDelta.toInt()}kg"
                            else -> "="
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(
                                "Anterior: ${prevBestSet.weight.toInt()}kg × ${prevBestSet.reps}" +
                                    if (prevBestSet.rir != null) " · RIR ${prevBestSet.rir}" else "",
                                fontSize = 11.sp,
                                color = TextSecondary
                            )
                            Text(deltaText, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = deltaColor)
                        }
                    }

                    Divider(color = TextPrimary.copy(alpha = 0.1f))

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Serie",    fontSize = 12.sp, color = TextSecondary, modifier = Modifier.width(40.dp))
                        Text("Peso (kg)",fontSize = 12.sp, color = TextSecondary, modifier = Modifier.width(80.dp))
                        Text("Reps",     fontSize = 12.sp, color = TextSecondary, modifier = Modifier.width(60.dp))
                        Text("RIR",      fontSize = 12.sp, color = TextSecondary, modifier = Modifier.width(50.dp))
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
    }
}

@Composable
fun EditableSetRow(
    setNumber: Int,
    weight: Double,
    reps: Int,
    rir: Int?,
    onWeightChange: (Double) -> Unit,
    onRepsChange: (Int) -> Unit,
    onRirChange: (Int?) -> Unit
) {
    var weightText by remember(weight) { mutableStateOf(if (weight > 0) weight.toString() else "") }
    var repsText by remember(reps) { mutableStateOf(if (reps > 0) reps.toString() else "") }
    var rirText by remember(rir) { mutableStateOf(rir?.toString() ?: "") }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // Set number badge
        Surface(
            color = Primary.copy(alpha = 0.2f),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.width(40.dp)
        ) {
            Text(
                text = "$setNumber",
                modifier = Modifier.padding(6.dp),
                color = Primary,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
            )
        }

        // Weight field
        OutlinedTextField(
            value = weightText,
            onValueChange = { v ->
                weightText = v
                v.toDoubleOrNull()?.let { onWeightChange(it) }
            },
            modifier = Modifier.width(80.dp),
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Primary,
                unfocusedBorderColor = TextMuted.copy(alpha = 0.6f),
                focusedTextColor = TextPrimary,
                unfocusedTextColor = TextPrimary
            ),
            textStyle = androidx.compose.ui.text.TextStyle(fontSize = 14.sp)
        )

        // Reps field
        OutlinedTextField(
            value = repsText,
            onValueChange = { v ->
                repsText = v
                v.toIntOrNull()?.let { onRepsChange(it) }
            },
            modifier = Modifier.width(60.dp),
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Secondary,
                unfocusedBorderColor = TextMuted.copy(alpha = 0.6f),
                focusedTextColor = TextPrimary,
                unfocusedTextColor = TextPrimary
            ),
            textStyle = androidx.compose.ui.text.TextStyle(fontSize = 14.sp)
        )

        // RIR field
        OutlinedTextField(
            value = rirText,
            onValueChange = { v ->
                rirText = v
                onRirChange(v.toIntOrNull())
            },
            modifier = Modifier.width(50.dp),
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = AmberAccent,
                unfocusedBorderColor = TextMuted.copy(alpha = 0.6f),
                focusedTextColor = TextPrimary,
                unfocusedTextColor = TextPrimary
            ),
            textStyle = androidx.compose.ui.text.TextStyle(fontSize = 14.sp),
            placeholder = { Text("-", color = TextMuted, fontSize = 14.sp) }
        )
    }
}
