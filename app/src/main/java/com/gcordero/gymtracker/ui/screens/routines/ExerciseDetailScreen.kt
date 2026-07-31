package com.gcordero.gymtracker.ui.screens.routines

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gcordero.gymtracker.domain.model.CatalogExercise
import com.gcordero.gymtracker.domain.model.ExerciseType
import com.gcordero.gymtracker.domain.model.Routine
import com.gcordero.gymtracker.ui.theme.AmberAccent
import com.gcordero.gymtracker.ui.theme.Background
import com.gcordero.gymtracker.ui.theme.Glass
import com.gcordero.gymtracker.ui.theme.GlassBorder
import com.gcordero.gymtracker.ui.theme.GreenAccent
import com.gcordero.gymtracker.ui.theme.Primary
import com.gcordero.gymtracker.ui.theme.PrimaryLight
import com.gcordero.gymtracker.ui.theme.Secondary
import com.gcordero.gymtracker.ui.theme.SpaceGrotesk
import com.gcordero.gymtracker.ui.theme.Surface
import com.gcordero.gymtracker.ui.theme.SurfaceModal
import com.gcordero.gymtracker.ui.theme.TextMuted
import com.gcordero.gymtracker.ui.theme.TextPrimary
import com.gcordero.gymtracker.ui.theme.TextSecondary

/**
 * Ficha de un ejercicio del catálogo (roadmap §16.4 paso 2). Convierte la biblioteca de
 * selector pasivo en punto de entrada de creación: el botón "Agregar a una rutina" es lo
 * que le da a un novato una forma de armar su rutina sin enfrentar un formulario vacío
 * (rediseno-rutinas.md §3).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExerciseDetailScreen(
    catalogExerciseId: String,
    onBack: () -> Unit,
    viewModel: ExerciseLibraryViewModel = viewModel()
) {
    val allExercises by viewModel.allExercises.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val routines by viewModel.routines.collectAsState()
    val addResult by viewModel.addResult.collectAsState()

    val exercise = remember(allExercises, catalogExerciseId) {
        allExercises.firstOrNull { it.id == catalogExerciseId }
    }

    var showAddSheet by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        exercise?.name ?: "",
                        fontFamily = SpaceGrotesk,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        fontSize = 17.sp,
                        maxLines = 1
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Volver", tint = TextSecondary)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
        },
        bottomBar = {
            if (exercise != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Background)
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Button(
                        onClick = { showAddSheet = true },
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Primary),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, tint = Color.White)
                        Spacer(Modifier.width(8.dp))
                        Text("Agregar a una rutina", fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
            }
        },
        containerColor = Background
    ) { padding ->
        Box(modifier = Modifier.padding(padding).fillMaxSize()) {
            when {
                isLoading && exercise == null -> {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center), color = Primary)
                }
                exercise == null -> {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("No pudimos encontrar este ejercicio", color = TextSecondary)
                    }
                }
                else -> {
                    ExerciseDetailContent(exercise)
                }
            }
        }
    }

    if (showAddSheet && exercise != null) {
        AddToRoutineSheet(
            exercise = exercise,
            routines = routines,
            onDismiss = { showAddSheet = false },
            onConfirm = { routine, sets, weight ->
                viewModel.addToRoutine(routine.id, routine.name, exercise, sets, weight)
                showAddSheet = false
            }
        )
    }

    when (val result = addResult) {
        is AddToRoutineResult.Success -> {
            AlertDialog(
                onDismissRequest = { viewModel.dismissAddResult() },
                title = { Text("Agregado", color = TextPrimary, fontWeight = FontWeight.Bold) },
                text = { Text("Se agregó a \"${result.routineName}\".", fontSize = 13.sp, color = TextSecondary) },
                confirmButton = {
                    TextButton(onClick = { viewModel.dismissAddResult() }) { Text("OK", color = PrimaryLight) }
                },
                containerColor = SurfaceModal
            )
        }
        is AddToRoutineResult.Error -> {
            AlertDialog(
                onDismissRequest = { viewModel.dismissAddResult() },
                title = { Text("No se pudo agregar", color = TextPrimary, fontWeight = FontWeight.Bold) },
                text = { Text(result.message, fontSize = 13.sp, color = TextSecondary) },
                confirmButton = {
                    TextButton(onClick = { viewModel.dismissAddResult() }) { Text("OK", color = PrimaryLight) }
                },
                containerColor = SurfaceModal
            )
        }
        null -> {}
    }
}

@Composable
private fun ExerciseDetailContent(exercise: CatalogExercise) {
    val typeColor = when (exercise.type) {
        ExerciseType.CARDIO -> Secondary
        ExerciseType.TIMED -> AmberAccent
        else -> Primary
    }
    val typeLabel = when (exercise.type) {
        ExerciseType.CARDIO -> "Cardio"
        ExerciseType.TIMED -> "Tiempo"
        else -> "Fuerza"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Tag(text = exercise.muscleGroup, color = Primary)
            if (exercise.equipment.isNotEmpty()) Tag(text = exercise.equipment, color = TextSecondary)
            Tag(text = typeLabel, color = typeColor)
            if (exercise.isCompound) Tag(text = "Compuesto", color = GreenAccent)
        }

        if (exercise.secondaryMuscles.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("También trabaja", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = TextSecondary)
                Text(exercise.secondaryMuscles.joinToString(" · "), fontSize = 13.sp, color = TextMuted)
            }
        }

        if (exercise.notes.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Glass, RoundedCornerShape(14.dp))
                    .border(BorderStroke(1.dp, GlassBorder), RoundedCornerShape(14.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("Técnica", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                Text(exercise.notes, fontSize = 13.5.sp, color = TextSecondary, lineHeight = 20.sp)
            }
        }

        if (exercise.contraindicatedFor.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(AmberAccent.copy(alpha = 0.12f), RoundedCornerShape(14.dp))
                    .padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(Icons.Default.Warning, contentDescription = null, tint = AmberAccent, modifier = Modifier.size(18.dp))
                Text(
                    "Carga articular a considerar si tienes molestias de: ${exercise.contraindicatedFor.joinToString(", ")}. Ajusta el peso o consulta con un profesional si tienes dudas.",
                    fontSize = 12.5.sp,
                    color = TextSecondary,
                    lineHeight = 18.sp
                )
            }
        }

        Spacer(Modifier.height(60.dp))
    }
}

@Composable
private fun Tag(text: String, color: Color) {
    Box(
        modifier = Modifier
            .background(color.copy(alpha = 0.15f), RoundedCornerShape(8.dp))
            .border(androidx.compose.foundation.BorderStroke(1.dp, color.copy(alpha = 0.4f)), RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) {
        Text(text, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = color)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddToRoutineSheet(
    exercise: CatalogExercise,
    routines: List<Routine>,
    onDismiss: () -> Unit,
    onConfirm: (routine: Routine, targetSets: Int, initialWeight: Double) -> Unit
) {
    var selectedRoutine by remember { mutableStateOf<Routine?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = SurfaceModal,
        tonalElevation = 0.dp
    ) {
        val chosen = selectedRoutine
        if (chosen == null) {
            Column(
                modifier = Modifier.fillMaxWidth().fillMaxHeight(0.8f),
                verticalArrangement = Arrangement.Top
            ) {
                Text(
                    "Elige una rutina",
                    fontFamily = SpaceGrotesk,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = TextPrimary,
                    modifier = Modifier.padding(horizontal = 20.dp).padding(bottom = 12.dp)
                )
                if (routines.isEmpty()) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            "Todavía no tienes rutinas. Crea una primero desde \"Mis rutinas\".",
                            color = TextSecondary,
                            fontSize = 13.sp,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        items(routines, key = { it.id }) { routine ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Surface)
                                    .clickable { selectedRoutine = routine }
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(routine.name, fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = TextPrimary)
                                    if (routine.plan.isNotEmpty()) {
                                        Text(routine.plan, fontSize = 12.sp, color = TextSecondary)
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        } else {
            ExerciseConfigPanel(
                exercise = exercise,
                onBack = { selectedRoutine = null },
                onConfirm = { sets, weight -> onConfirm(chosen, sets, weight) }
            )
        }
    }
}
