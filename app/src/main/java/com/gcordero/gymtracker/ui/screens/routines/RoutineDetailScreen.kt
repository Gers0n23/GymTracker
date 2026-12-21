package com.gcordero.gymtracker.ui.screens.routines

import androidx.compose.animation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DirectionsRun
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import android.content.Intent
import android.net.Uri
import coil.compose.AsyncImage
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import com.gcordero.gymtracker.domain.model.Exercise
import com.gcordero.gymtracker.domain.model.ExerciseType
import com.gcordero.gymtracker.domain.model.Muscle
import com.gcordero.gymtracker.domain.model.MuscleGroups
import com.gcordero.gymtracker.ui.components.GlassCard
import com.gcordero.gymtracker.ui.theme.AmberAccent
import com.gcordero.gymtracker.ui.theme.Background
import com.gcordero.gymtracker.ui.theme.GlassBorder
import com.gcordero.gymtracker.ui.theme.GreenAccent
import com.gcordero.gymtracker.ui.theme.Primary
import com.gcordero.gymtracker.ui.theme.PrimaryDim
import com.gcordero.gymtracker.ui.theme.PrimaryLight
import com.gcordero.gymtracker.ui.theme.PrimaryVariant
import com.gcordero.gymtracker.ui.theme.RedAccent
import com.gcordero.gymtracker.ui.theme.Secondary
import com.gcordero.gymtracker.ui.theme.SpaceGrotesk
import com.gcordero.gymtracker.ui.theme.Surface
import com.gcordero.gymtracker.ui.theme.SurfaceElevated
import com.gcordero.gymtracker.ui.theme.SurfaceModal
import com.gcordero.gymtracker.ui.theme.TextMuted
import com.gcordero.gymtracker.ui.theme.TextPrimary
import com.gcordero.gymtracker.ui.theme.TextSecondary
import com.gcordero.gymtracker.ui.theme.diagonalTexture

private fun dayLabel(days: List<Int>): String {
    val name = when (days.firstOrNull()) {
        1 -> "Lunes"; 2 -> "Martes"; 3 -> "Miércoles"
        4 -> "Jueves"; 5 -> "Viernes"; 6 -> "Sábado"; 7 -> "Domingo"
        else -> return ""
    }
    return name.uppercase()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoutineDetailScreen(
    routineId: String,
    onBackClick: () -> Unit,
    onStartWorkout: (String) -> Unit,
    viewModel: RoutineDetailViewModel = viewModel()
) {
    val routine by viewModel.routine.collectAsState()
    val exercises by viewModel.exercises.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val catalogExercises by viewModel.catalogExercises.collectAsState()
    val catalogMuscleGroups by viewModel.catalogMuscleGroups.collectAsState()
    val isCatalogLoading by viewModel.isCatalogLoading.collectAsState()
    val analysisState by viewModel.analysisState.collectAsState()
    val applyFeedback by viewModel.applyFeedback.collectAsState()

    val context = LocalContext.current
    var showExercisePicker by remember { mutableStateOf(false) }
    var showEditRoutineDialog by remember { mutableStateOf(false) }
    var exerciseToEdit by remember { mutableStateOf<Exercise?>(null) }
    var showDeleteRoutineConfirm by remember { mutableStateOf(false) }
    var showHeaderMenu by remember { mutableStateOf(false) }
    var showAnalysisPrompt by remember { mutableStateOf(false) }

    LaunchedEffect(routineId) {
        viewModel.loadRoutineDetail(routineId)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        val day = dayLabel(routine?.daysOfWeek ?: emptyList())
                        if (day.isNotEmpty()) {
                            Text(
                                text = day,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = PrimaryLight,
                                letterSpacing = 1.2.sp
                            )
                        }
                        Text(
                            routine?.name ?: "Cargando...",
                            fontFamily = SpaceGrotesk,
                            color = TextPrimary,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold
                        )
                        if (routine?.description?.isNotEmpty() == true) {
                            Text(
                                routine?.description ?: "",
                                color = TextSecondary,
                                fontSize = 12.sp,
                                maxLines = 1
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Volver", tint = TextSecondary)
                    }
                },
                actions = {
                    IconButton(onClick = { showExercisePicker = true }) {
                        Icon(Icons.Default.Add, contentDescription = "Añadir Ejercicio", tint = Primary)
                    }
                    IconButton(onClick = { showAnalysisPrompt = true }) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = "Revisar esta rutina", tint = Primary)
                    }
                    Box {
                        IconButton(onClick = { showHeaderMenu = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "Opciones", tint = Primary)
                        }
                        DropdownMenu(
                            expanded = showHeaderMenu,
                            onDismissRequest = { showHeaderMenu = false },
                            containerColor = SurfaceModal
                        ) {
                            DropdownMenuItem(
                                text = { Text("Editar rutina", color = TextPrimary) },
                                leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null, tint = TextSecondary) },
                                onClick = {
                                    showHeaderMenu = false
                                    showEditRoutineDialog = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Exportar / Compartir", color = TextPrimary) },
                                leadingIcon = { Icon(Icons.Default.Share, contentDescription = null, tint = TextSecondary) },
                                onClick = {
                                    showHeaderMenu = false
                                    val exportText = viewModel.getExportText()
                                    if (exportText != null) {
                                        val intent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, exportText)
                                            putExtra(Intent.EXTRA_SUBJECT, "Rutina: ${routine?.name}")
                                        }
                                        context.startActivity(Intent.createChooser(intent, "Compartir rutina"))
                                    }
                                }
                            )
                            HorizontalDivider(color = GlassBorder)
                            DropdownMenuItem(
                                text = { Text("Eliminar rutina", color = RedAccent) },
                                leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = RedAccent) },
                                onClick = {
                                    showHeaderMenu = false
                                    showDeleteRoutineConfirm = true
                                }
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
        },
        bottomBar = {
            if (exercises.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Background)
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Button(
                        onClick = { onStartWorkout(routineId) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Primary),
                        shape = RoundedCornerShape(16.dp),
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.White)
                        Spacer(Modifier.width(8.dp))
                        Text("Empezar entrenamiento", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 14.sp)
                    }
                }
            }
        },
        containerColor = Background
    ) { padding ->
        Box(modifier = Modifier.padding(padding)) {
            if (isLoading) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center), color = Primary)
            } else if (exercises.isEmpty()) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.Default.Info, contentDescription = null, tint = TextMuted, modifier = Modifier.size(48.dp))
                    Spacer(Modifier.height(16.dp))
                    Text("No hay ejercicios en esta rutina", color = TextSecondary)
                    Text("¡Añade uno para empezar!", color = TextMuted, fontSize = 14.sp)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(exercises) { index, exercise ->
                        ExerciseItem(
                            exercise = exercise,
                            index = index,
                            onEdit = { exerciseToEdit = it },
                            onDelete = { viewModel.deleteExercise(it.id) }
                        )
                    }
                }
            }
        }
    }

    // Picker del catálogo global de ejercicios
    if (showExercisePicker) {
        ExercisePickerBottomSheet(
            exercises = catalogExercises,
            muscleGroups = catalogMuscleGroups,
            isLoading = isCatalogLoading,
            onDismiss = { showExercisePicker = false },
            onConfirm = { catalogExercise, config ->
                viewModel.addExerciseFromCatalog(routineId, catalogExercise, config)
                showExercisePicker = false
            }
        )
    }

    if (showEditRoutineDialog && routine != null) {
        EditRoutineDialog(
            routine = routine!!,
            onDismiss = { showEditRoutineDialog = false },
            onConfirm = { name, desc ->
                viewModel.updateRoutine(routineId, name, desc)
                showEditRoutineDialog = false
            }
        )
    }

    if (exerciseToEdit != null) {
        EditExerciseDialog(
            exercise = exerciseToEdit!!,
            onDismiss = { exerciseToEdit = null },
            onConfirm = { updatedExercise ->
                viewModel.updateExercise(updatedExercise)
                exerciseToEdit = null
            }
        )
    }

    if (showDeleteRoutineConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteRoutineConfirm = false },
            title = { Text("¿Eliminar Rutina?", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = { Text("Esta acción eliminará la rutina '${routine?.name}' definitivamente de Firestore. ¿Continuar?", color = TextSecondary) },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteRoutine(routineId, onSuccess = onBackClick)
                        showDeleteRoutineConfirm = false
                    }
                ) {
                    Text("Eliminar", color = RedAccent, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteRoutineConfirm = false }) {
                    Text("Cancelar", color = PrimaryLight)
                }
            },
            containerColor = SurfaceModal
        )
    }

    if (showAnalysisPrompt) {
        RoutineAnalysisPromptDialog(
            onDismiss = { showAnalysisPrompt = false },
            onConfirm = { note ->
                showAnalysisPrompt = false
                viewModel.analyzeRoutine(note)
            }
        )
    }

    // Diálogo de revisión de rutina
    when (val state = analysisState) {
        is RoutineAnalysisState.Loading -> {
            AlertDialog(
                onDismissRequest = {},
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Primary, strokeWidth = 2.dp)
                        Text("Revisando tu rutina…", color = TextPrimary)
                    }
                },
                text = { Text("Tarda unos segundos.", color = TextSecondary, fontSize = 13.sp) },
                confirmButton = {},
                containerColor = SurfaceModal
            )
        }
        is RoutineAnalysisState.Result -> {
            val proposal = state.proposal
            AlertDialog(
                onDismissRequest = { viewModel.dismissAnalysis() },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = Primary, modifier = Modifier.size(20.dp))
                        Text("Revisión de tu rutina", fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold, color = TextPrimary)
                    }
                },
                text = {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = state.text,
                            fontSize = 13.sp,
                            lineHeight = 20.sp,
                            color = TextSecondary
                        )
                        if (proposal != null && proposal.hasChanges) {
                            HorizontalDivider(color = GlassBorder)
                            Text(
                                "Cambios propuestos",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (proposal.nameChanged) {
                                    Text("• Nombre: \"${proposal.proposedName}\"", fontSize = 13.sp, color = AmberAccent)
                                }
                                if (proposal.descriptionChanged) {
                                    Text("• Descripción actualizada", fontSize = 13.sp, color = AmberAccent)
                                }
                                proposal.added.forEach {
                                    val videoTag = if (it.mediaUrl.isNotEmpty()) " 🎥" else ""
                                    Text("+ ${it.name} (${it.targetSets}×)$videoTag", fontSize = 13.sp, color = GreenAccent)
                                }
                                proposal.removed.forEach {
                                    Text("− ${it.name}", fontSize = 13.sp, color = RedAccent)
                                }
                                proposal.modified.forEach {
                                    Text("~ ${it.old.name}: ${it.summary}", fontSize = 13.sp, color = AmberAccent)
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    if (proposal != null && proposal.hasChanges) {
                        Button(
                            onClick = { viewModel.applyRoutineSuggestion() },
                            colors = ButtonDefaults.buttonColors(containerColor = GreenAccent)
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Aplicar cambios", color = Color.White)
                        }
                    } else {
                        Button(
                            onClick = { viewModel.dismissAnalysis() },
                            colors = ButtonDefaults.buttonColors(containerColor = Primary)
                        ) {
                            Text("Cerrar", color = Color.White)
                        }
                    }
                },
                dismissButton = {
                    if (proposal != null && proposal.hasChanges) {
                        TextButton(onClick = { viewModel.dismissAnalysis() }) {
                            Text("Ahora no", color = PrimaryLight)
                        }
                    }
                },
                containerColor = SurfaceModal
            )
        }
        is RoutineAnalysisState.Error -> {
            AlertDialog(
                onDismissRequest = { viewModel.dismissAnalysis() },
                title = { Text("Error al analizar", color = TextPrimary, fontWeight = FontWeight.Bold) },
                text = { Text(state.message, fontSize = 13.sp, color = TextSecondary) },
                confirmButton = {
                    TextButton(onClick = { viewModel.dismissAnalysis() }) { Text("OK", color = PrimaryLight) }
                },
                containerColor = SurfaceModal
            )
        }
        else -> {}
    }

    // Feedback tras aplicar (o deshacer) una propuesta de la IA
    when (val feedback = applyFeedback) {
        is ApplyFeedback.Applied -> {
            AlertDialog(
                onDismissRequest = { viewModel.dismissApplyFeedback() },
                title = { Text("Cambios aplicados", color = TextPrimary, fontWeight = FontWeight.Bold) },
                text = { Text("Tu rutina se actualizó con la propuesta de la IA.", fontSize = 13.sp, color = TextSecondary) },
                confirmButton = {
                    TextButton(onClick = { viewModel.dismissApplyFeedback() }) { Text("OK", color = PrimaryLight) }
                },
                dismissButton = {
                    TextButton(onClick = {
                        viewModel.undoLastApply()
                        viewModel.dismissApplyFeedback()
                    }) { Text("Deshacer", color = RedAccent) }
                },
                containerColor = SurfaceModal
            )
        }
        is ApplyFeedback.Undone -> {
            AlertDialog(
                onDismissRequest = { viewModel.dismissApplyFeedback() },
                title = { Text("Cambios revertidos", color = TextPrimary, fontWeight = FontWeight.Bold) },
                text = { Text("Tu rutina volvió a como estaba antes.", fontSize = 13.sp, color = TextSecondary) },
                confirmButton = {
                    TextButton(onClick = { viewModel.dismissApplyFeedback() }) { Text("OK", color = PrimaryLight) }
                },
                containerColor = SurfaceModal
            )
        }
        is ApplyFeedback.Error -> {
            AlertDialog(
                onDismissRequest = { viewModel.dismissApplyFeedback() },
                title = { Text("No se pudo aplicar", color = TextPrimary, fontWeight = FontWeight.Bold) },
                text = { Text(feedback.message, fontSize = 13.sp, color = TextSecondary) },
                confirmButton = {
                    TextButton(onClick = { viewModel.dismissApplyFeedback() }) { Text("OK", color = PrimaryLight) }
                },
                containerColor = SurfaceModal
            )
        }
        null -> {}
    }
}

/**
 * Roadmap §16.4 paso 1: antes solo se podía renderizar "${targetSets}×" porque el rango de
 * reps vivía como texto libre en `notes`. Usa el valor estructurado o el derivado por regex
 * (ver [Exercise.effectiveRepMin]) — nunca destruye `notes`, solo lo complementa.
 */
private fun prescriptionBadgeText(exercise: Exercise): String {
    // TIMED/CARDIO se prescriben por tiempo: antes la insignia decía "3×" a secas para la
    // plancha y el cardio no mostraba nada.
    val duration = exercise.effectiveDurationSeconds
    when (exercise.type) {
        ExerciseType.TIMED ->
            return if (duration != null) "${exercise.targetSets} × ${duration}s" else "${exercise.targetSets}×"
        ExerciseType.CARDIO ->
            return if (duration != null) "${(duration + 59) / 60} min" else "Cardio"
        else -> Unit
    }
    val min = exercise.effectiveRepMin
    val max = exercise.effectiveRepMax
    if (min == null || max == null) {
        return "${exercise.targetSets}×"
    }
    val repsLabel = if (min == max) "$min" else "$min-$max"
    return "${exercise.targetSets} × $repsLabel"
}

@Composable
private fun ExerciseItem(
    exercise: Exercise,
    index: Int,
    onEdit: (Exercise) -> Unit,
    onDelete: (Exercise) -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }
    var expanded by remember { mutableStateOf(false) }

    // Jerarquía visual: el ejercicio expandido/activo lleva acento indigo
    // (número en gradiente, borde, stat), el resto queda neutro/muted —
    // ver frame 4 de design-system/explorations/home-redesign-icon-exploration.html.
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        padding = 14.dp,
        cornerRadius = 18.dp,
        containerColor = if (expanded) SurfaceElevated else Surface,
        borderColor = if (expanded) Primary.copy(alpha = 0.3f) else GlassBorder,
        onClick = { expanded = !expanded }
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Badge numérico de orden
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .then(
                            if (expanded) Modifier.background(Brush.linearGradient(listOf(PrimaryLight, PrimaryVariant)))
                            else Modifier.background(Color.White.copy(alpha = 0.07f))
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "${index + 1}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (expanded) Color.White else TextSecondary
                    )
                }

                Spacer(Modifier.width(10.dp))

                // Nombre + grupo muscular + tipo
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = exercise.name,
                        fontFamily = SpaceGrotesk,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        // 3 líneas + elipsis: con fuente grande y 2 líneas a secas,
                        // "Elevaciones Laterales con Mancuernas" se mostraba como
                        // "Elevaciones Laterales con", sin señal de que faltaba texto.
                        maxLines = 3,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        lineHeight = 19.sp
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Una sola línea de meta, monocroma: antes un punto verde en todos los
                        // ejercicios (no significaba nada) y chips "⏱ Tiempo"/"🏃 Cardio" con
                        // emoji y colores propios; en cardio se leía "Cardio · Cardio".
                        val typeSuffix = when (exercise.type) {
                            ExerciseType.TIMED -> "por tiempo"
                            ExerciseType.CARDIO -> if (exercise.muscleGroup.equals("Cardio", ignoreCase = true)) null else "cardio"
                            ExerciseType.STRENGTH -> null
                        }
                        val meta = listOfNotNull(exercise.muscleGroup.takeIf { it.isNotEmpty() }, typeSuffix)
                            .joinToString(" · ")
                        if (meta.isNotEmpty()) {
                            if (exercise.type != ExerciseType.STRENGTH) {
                                Icon(
                                    if (exercise.type == ExerciseType.TIMED) Icons.Outlined.Timer else Icons.Outlined.DirectionsRun,
                                    contentDescription = null,
                                    tint = TextSecondary,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                            Text(text = meta, fontSize = 12.sp, color = TextSecondary)
                        }
                    }
                }

                Spacer(Modifier.width(6.dp))

                // Derecha: badge de series + flecha expand + menú
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (exercise.targetSets > 0 &&
                        (exercise.type != ExerciseType.CARDIO || exercise.effectiveDurationSeconds != null)
                    ) {
                        Surface(
                            color = if (expanded) PrimaryDim else Color.White.copy(alpha = 0.06f),
                            shape = RoundedCornerShape(9.dp)
                        ) {
                            Text(
                                text = prescriptionBadgeText(exercise),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (expanded) PrimaryLight else TextSecondary
                            )
                        }
                    }
                    Icon(
                        if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        contentDescription = null,
                        tint = TextMuted,
                        modifier = Modifier.size(18.dp)
                    )
                    Box {
                        IconButton(
                            onClick = { showMenu = true },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                Icons.Default.MoreVert,
                                contentDescription = "Opciones",
                                tint = TextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }, containerColor = SurfaceModal) {
                            DropdownMenuItem(
                                text = { Text("Editar", color = TextPrimary) },
                                leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null, tint = TextSecondary) },
                                onClick = { showMenu = false; onEdit(exercise) }
                            )
                            DropdownMenuItem(
                                text = { Text("Eliminar", color = RedAccent) },
                                leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = RedAccent) },
                                onClick = { showMenu = false; onDelete(exercise) }
                            )
                        }
                    }
                }
            }

            // Contenido expandible
            AnimatedVisibility(visible = expanded) {
                Column {
                    if (exercise.notes.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        HorizontalDivider(color = GlassBorder)
                        Spacer(Modifier.height(10.dp))
                        // Lista de indicaciones con puntos de acento, en vez de un
                        // párrafo plano (ver clases .cue/.cd en la exploración).
                        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            exercise.notes.split("\n").map { it.trim() }.filter { it.isNotEmpty() }.forEach { line ->
                                Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .padding(top = 6.dp)
                                            .size(5.dp)
                                            .clip(CircleShape)
                                            .background(PrimaryLight)
                                    )
                                    Text(
                                        text = line,
                                        fontSize = 13.sp,
                                        color = TextSecondary,
                                        lineHeight = 18.sp
                                    )
                                }
                            }
                        }
                    }

                    if (exercise.mediaUrl.isNotEmpty()) {
                        val context = LocalContext.current
                        val videoId = getYoutubeVideoId(exercise.mediaUrl)
                        val thumbnailUrl = if (videoId != null) {
                            "https://img.youtube.com/vi/$videoId/0.jpg"
                        } else {
                            exercise.mediaUrl
                        }

                        Spacer(Modifier.height(14.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(170.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Brush.linearGradient(listOf(Color(0xFF1A1A2E), Color(0xFF0E0E14))))
                                .diagonalTexture()
                                .clickable {
                                    try {
                                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(exercise.mediaUrl))
                                        context.startActivity(intent)
                                    } catch (e: Exception) {
                                        // URL inválida
                                    }
                                }
                        ) {
                            AsyncImage(
                                model = thumbnailUrl,
                                contentDescription = "Vista previa",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                            // Badge superior derecho
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(10.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color.Black.copy(alpha = 0.5f))
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text("VIDEO", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                            }
                            // Botón de reproducción flotante
                            Box(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .size(52.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.14f))
                                    .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Default.PlayArrow,
                                    contentDescription = "Reproducir",
                                    tint = Color.White,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            // Scrim inferior con caption
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .height(56.dp)
                                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.7f))))
                                    .padding(horizontal = 14.dp, vertical = 11.dp),
                                contentAlignment = Alignment.BottomStart
                            ) {
                                Text(
                                    "Ver demostración — ${exercise.name}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFFDDDDDD),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// Sin `private`: reutilizado también por ExerciseDetailScreen.kt para el mismo patrón de
// thumbnail + enlace externo (mismo paquete `ui.screens.routines`).
fun getYoutubeVideoId(url: String): String? {
    return try {
        val uri = Uri.parse(url)
        when {
            url.contains("youtu.be/") -> uri.pathSegments.firstOrNull()
            url.contains("youtube.com/watch") -> uri.getQueryParameter("v")
            else -> null
        }
    } catch (e: Exception) {
        null
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddExerciseDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String, String, Int, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var muscle by remember { mutableStateOf<Muscle?>(null) }
    var mediaUrl by remember { mutableStateOf("") }
    var targetSets by remember { mutableIntStateOf(3) }
    var selectedType by remember { mutableStateOf(ExerciseType.STRENGTH) }
    val canSave = name.isNotBlank() && muscle != null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nuevo ejercicio", color = TextPrimary, fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nombre del Ejercicio") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Primary, focusedLabelColor = Primary, focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary)
                )
                MuscleGroupSelector(selected = muscle, onSelected = { muscle = it })
                OutlinedTextField(
                    value = mediaUrl,
                    onValueChange = { mediaUrl = it },
                    label = { Text("URL de Video/Imagen (Opcional)") },
                    placeholder = { Text("https://...") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Primary, focusedLabelColor = Primary, focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary)
                )
                // Selector de tipo de ejercicio
                ExerciseTypeSelector(selectedType = selectedType, onTypeSelected = { selectedType = it })
                // Series objetivo (oculto para CARDIO, que siempre es 1 sesión)
                if (selectedType != ExerciseType.CARDIO) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Series objetivo", fontSize = 14.sp, color = TextPrimary)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { if (targetSets > 1) targetSets-- }, modifier = Modifier.size(36.dp)) {
                                Text("−", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Primary)
                            }
                            Text(
                                "$targetSets",
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary,
                                modifier = Modifier.width(32.dp),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                            IconButton(onClick = { if (targetSets < 8) targetSets++ }, modifier = Modifier.size(36.dp)) {
                                Icon(Icons.Default.Add, contentDescription = "Más series", tint = Primary)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val selectedMuscle = muscle ?: return@Button
                    val sets = if (selectedType == ExerciseType.CARDIO) 1 else targetSets
                    onConfirm(name, selectedMuscle.label, mediaUrl, sets, selectedType.name)
                },
                enabled = canSave,
                colors = ButtonDefaults.buttonColors(containerColor = Primary)
            ) {
                Text("Añadir", color = Color.White)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar", color = PrimaryLight) }
        },
        containerColor = SurfaceModal
    )
}

/**
 * Selector cerrado de grupo muscular. Sustituye al campo de texto libre que
 * permitía guardar valores como "Pantorrillas" o "Piernas": el mapa de
 * recuperación del Dashboard solo entiende los grupos de [MuscleGroups], y
 * cualquier otro valor hacía que el ejercicio desapareciera del gráfico.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MuscleGroupSelector(
    selected: Muscle?,
    onSelected: (Muscle) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Grupo muscular", fontSize = 14.sp, color = TextSecondary)
            if (selected == null) {
                Text("Obligatorio", fontSize = 11.sp, color = AmberAccent)
            }
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MuscleGroups.ALL.forEach { muscle ->
                val isSelected = selected == muscle
                Surface(
                    modifier = Modifier.clickable { onSelected(muscle) },
                    color = if (isSelected) Primary.copy(alpha = 0.2f) else Color.White.copy(alpha = 0.05f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) Primary else GlassBorder
                    )
                ) {
                    Text(
                        text = muscle.label,
                        modifier = Modifier.padding(vertical = 7.dp, horizontal = 12.dp),
                        fontSize = 12.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        color = if (isSelected) Primary else TextSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun ExerciseTypeSelector(
    selectedType: ExerciseType,
    onTypeSelected: (ExerciseType) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Tipo de ejercicio", fontSize = 14.sp, color = TextSecondary)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                ExerciseType.STRENGTH to "💪 Fuerza",
                ExerciseType.TIMED to "⏱ Tiempo",
                ExerciseType.CARDIO to "🏃 Cardio"
            ).forEach { (type, label) ->
                val isSelected = selectedType == type
                val color = when (type) {
                    ExerciseType.STRENGTH -> Primary
                    ExerciseType.TIMED -> AmberAccent
                    ExerciseType.CARDIO -> Secondary
                }
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onTypeSelected(type) },
                    color = if (isSelected) color.copy(alpha = 0.2f) else Color.White.copy(alpha = 0.05f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) color else GlassBorder
                    )
                ) {
                    Text(
                        text = label,
                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                        fontSize = 11.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        color = if (isSelected) color else TextSecondary,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RoutineAnalysisPromptDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = Primary, modifier = Modifier.size(20.dp))
                Text("Revisar rutina", fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold, color = TextPrimary)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "¿Algo que la IA deba tener en cuenta? (opcional)",
                    fontSize = 13.sp,
                    color = TextSecondary
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    placeholder = { Text("Ej: quiero una rutina más corta los lunes, solo tengo 30 minutos") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Primary, focusedLabelColor = Primary, focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary)
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(note) },
                colors = ButtonDefaults.buttonColors(containerColor = Primary)
            ) {
                Text("Analizar", color = Color.White)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar", color = PrimaryLight) }
        },
        containerColor = SurfaceModal
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditRoutineDialog(
    routine: com.gcordero.gymtracker.domain.model.Routine,
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit
) {
    var name by remember { mutableStateOf(routine.name) }
    var description by remember { mutableStateOf(routine.description) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Editar rutina", color = TextPrimary, fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nombre") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Primary, focusedLabelColor = Primary, focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary)
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Descripción") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Primary, focusedLabelColor = Primary, focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary)
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { if (name.isNotBlank()) onConfirm(name, description) },
                colors = ButtonDefaults.buttonColors(containerColor = Primary)
            ) {
                Text("Guardar", color = Color.White)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar", color = PrimaryLight)
            }
        },
        containerColor = SurfaceModal
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditExerciseDialog(
    exercise: Exercise,
    onDismiss: () -> Unit,
    onConfirm: (Exercise) -> Unit
) {
    var name by remember { mutableStateOf(exercise.name) }
    // Se preselecciona el equivalente canónico, de modo que un ejercicio ya
    // guardado como "Pantorrillas" aparece como "Gemelos" y queda corregido en
    // Firestore al guardar. Si el valor no es reconocible queda sin selección y
    // el botón se deshabilita hasta que el usuario elija uno válido.
    var muscle by remember { mutableStateOf(MuscleGroups.normalize(exercise.muscleGroup)) }
    var notes by remember { mutableStateOf(exercise.notes) }
    var mediaUrl by remember { mutableStateOf(exercise.mediaUrl) }
    var targetSets by remember { mutableIntStateOf(exercise.targetSets.coerceAtLeast(1)) }
    var selectedType by remember { mutableStateOf(exercise.type) }
    var repMin by remember { mutableIntStateOf(exercise.effectiveRepMin ?: 8) }
    var repMax by remember { mutableIntStateOf(exercise.effectiveRepMax ?: 12) }
    var restSeconds by remember { mutableIntStateOf(exercise.effectiveRestSeconds) }
    var targetRir by remember { mutableIntStateOf(exercise.targetRir ?: 2) }
    var isUnilateral by remember { mutableStateOf(exercise.isUnilateral) }
    val canSave = name.isNotBlank() && muscle != null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Editar ejercicio", color = TextPrimary, fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nombre") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Primary, focusedLabelColor = Primary, focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary)
                )
                MuscleGroupSelector(selected = muscle, onSelected = { muscle = it })
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notas") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Primary, focusedLabelColor = Primary, focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary)
                )
                OutlinedTextField(
                    value = mediaUrl,
                    onValueChange = { mediaUrl = it },
                    label = { Text("URL de Video/Imagen") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Primary, focusedLabelColor = Primary, focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary)
                )
                ExerciseTypeSelector(selectedType = selectedType, onTypeSelected = { selectedType = it })
                if (selectedType != ExerciseType.CARDIO) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Series objetivo", fontSize = 14.sp, color = TextPrimary)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { if (targetSets > 1) targetSets-- }, modifier = Modifier.size(36.dp)) {
                                Text("−", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Primary)
                            }
                            Text(
                                "$targetSets",
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary,
                                modifier = Modifier.width(32.dp),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                            IconButton(onClick = { if (targetSets < 8) targetSets++ }, modifier = Modifier.size(36.dp)) {
                                Icon(Icons.Default.Add, contentDescription = "Más series", tint = Primary)
                            }
                        }
                    }
                }
                PrescriptionFields(
                    exerciseType = selectedType,
                    repMin = repMin,
                    onRepMinChange = { repMin = it },
                    repMax = repMax,
                    onRepMaxChange = { repMax = it },
                    restSeconds = restSeconds,
                    onRestSecondsChange = { restSeconds = it },
                    targetRir = targetRir,
                    onTargetRirChange = { targetRir = it },
                    isUnilateral = isUnilateral,
                    onUnilateralChange = { isUnilateral = it }
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val selectedMuscle = muscle ?: return@Button
                    val sets = if (selectedType == ExerciseType.CARDIO) 1 else targetSets
                    val isCardio = selectedType == ExerciseType.CARDIO
                    val isStrength = selectedType == ExerciseType.STRENGTH
                    onConfirm(exercise.copy(
                        name = name,
                        muscleGroup = selectedMuscle.label,
                        notes = notes,
                        mediaUrl = mediaUrl,
                        targetSets = sets,
                        exerciseType = selectedType.name,
                        repMin = if (isStrength) repMin else null,
                        repMax = if (isStrength) repMax else null,
                        restSeconds = if (isCardio) null else restSeconds,
                        targetRir = if (isStrength) targetRir else null,
                        isUnilateral = if (isCardio) false else isUnilateral
                    ))
                },
                enabled = canSave,
                colors = ButtonDefaults.buttonColors(containerColor = Primary)
            ) {
                Text("Guardar", color = Color.White)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar", color = PrimaryLight) }
        },
        containerColor = SurfaceModal
    )
}

@Composable
private fun NumberStepperRow(
    label: String,
    value: Int,
    onValueChange: (Int) -> Unit,
    range: IntRange,
    step: Int = 1
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, fontSize = 14.sp, color = TextPrimary)
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = { if (value - step >= range.first) onValueChange(value - step) },
                modifier = Modifier.size(36.dp)
            ) {
                Text("−", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Primary)
            }
            Text(
                "$value",
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary,
                modifier = Modifier.width(36.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            IconButton(
                onClick = { if (value + step <= range.last) onValueChange(value + step) },
                modifier = Modifier.size(36.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = "Aumentar $label", tint = Primary)
            }
        }
    }
}

/**
 * Roadmap §16.4 pasos 1/1b: prescripción como dato en vez de texto libre. Al abrir el diálogo
 * de edición se pre-llenan con el valor efectivo (explícito o derivado de `notes`), así que
 * guardar una vez basta para convertir un ejercicio migrado en uno con datos estructurados.
 * No aplica a CARDIO (sin reps ni series discretas que prescribir).
 */
@Composable
private fun PrescriptionFields(
    exerciseType: ExerciseType,
    repMin: Int,
    onRepMinChange: (Int) -> Unit,
    repMax: Int,
    onRepMaxChange: (Int) -> Unit,
    restSeconds: Int,
    onRestSecondsChange: (Int) -> Unit,
    targetRir: Int,
    onTargetRirChange: (Int) -> Unit,
    isUnilateral: Boolean,
    onUnilateralChange: (Boolean) -> Unit
) {
    if (exerciseType == ExerciseType.CARDIO) return
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        HorizontalDivider(color = GlassBorder)
        Text("Prescripción", fontSize = 13.sp, color = TextSecondary, fontWeight = FontWeight.SemiBold)
        if (exerciseType == ExerciseType.STRENGTH) {
            NumberStepperRow("Reps mínimas", repMin, onRepMinChange, 1..30)
            NumberStepperRow("Reps máximas", repMax, onRepMaxChange, 1..30)
            NumberStepperRow("RIR objetivo", targetRir, onTargetRirChange, 0..5)
        }
        NumberStepperRow("Descanso (seg)", restSeconds, onRestSecondsChange, 0..300, step = 15)
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Checkbox(
                checked = isUnilateral,
                onCheckedChange = onUnilateralChange,
                colors = CheckboxDefaults.colors(checkedColor = Primary)
            )
            Text("Ejercicio unilateral (un lado a la vez)", fontSize = 13.sp, color = TextPrimary)
        }
    }
}
