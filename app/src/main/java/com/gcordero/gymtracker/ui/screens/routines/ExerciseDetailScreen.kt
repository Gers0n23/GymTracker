package com.gcordero.gymtracker.ui.screens.routines

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.ui.draw.clipToBounds
import com.gcordero.gymtracker.domain.model.MuscleGroups
import com.gcordero.gymtracker.ui.components.BodyFigure
import com.gcordero.gymtracker.ui.components.BodySide
import com.gcordero.gymtracker.ui.components.Ember
import com.gcordero.gymtracker.ui.components.MuscleGlow
import com.gcordero.gymtracker.ui.theme.PrimaryVariant
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.gcordero.gymtracker.domain.model.CatalogExercise
import com.gcordero.gymtracker.domain.model.ExerciseType
import com.gcordero.gymtracker.domain.model.MovementPattern
import com.gcordero.gymtracker.domain.model.Routine
import com.gcordero.gymtracker.domain.model.SkillLevel
import com.gcordero.gymtracker.ui.theme.AmberAccent
import com.gcordero.gymtracker.ui.theme.Background
import com.gcordero.gymtracker.ui.theme.Glass
import com.gcordero.gymtracker.ui.theme.GlassBorder
import com.gcordero.gymtracker.ui.theme.GreenAccent
import com.gcordero.gymtracker.ui.theme.Primary
import com.gcordero.gymtracker.ui.theme.PrimaryLight
import com.gcordero.gymtracker.ui.theme.RedAccent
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
        bottomBar = {
            if (exercise != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Background, Background)))
                        .navigationBarsPadding()
                        .padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(Brush.horizontalGradient(listOf(Primary, PrimaryVariant)))
                            .clickable { showAddSheet = true },
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, tint = Color.White)
                        Spacer(Modifier.width(8.dp))
                        Text("Agregar a una rutina", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color.White)
                    }
                }
            }
        },
        containerColor = Background,
        contentWindowInsets = WindowInsets(0)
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
                    ExerciseDetailContent(exercise, onBack)
                }
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .windowInsetsTopHeight(WindowInsets.statusBars)
                    .background(Background.copy(alpha = 0.92f))
            )
        }
    }

    if (showAddSheet && exercise != null) {
        AddToRoutineSheet(
            exercise = exercise,
            routines = routines,
            onDismiss = { showAddSheet = false },
            onConfirm = { routine, config ->
                viewModel.addToRoutine(routine.id, routine.name, exercise, config)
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
private fun ExerciseDetailContent(exercise: CatalogExercise, onBack: () -> Unit) {
    val typeLabel = when (exercise.type) {
        ExerciseType.CARDIO -> "Cardio"
        ExerciseType.TIMED -> "Por tiempo"
        else -> "Fuerza"
    }
    val skillLabel = when (exercise.skillLevelEnum) {
        SkillLevel.BEGINNER -> "Principiante"
        SkillLevel.INTERMEDIATE -> "Intermedio"
        SkillLevel.ADVANCED -> "Avanzado"
    }
    val skillDots = when (exercise.skillLevelEnum) {
        SkillLevel.BEGINNER -> 1
        SkillLevel.INTERMEDIATE -> 2
        SkillLevel.ADVANCED -> 3
    }
    val primaryRegion = remember(exercise.id) { regionOf(exercise.muscleGroup) }
    val secondaryRegions = remember(exercise.id) {
        exercise.secondaryMuscles.mapNotNull { regionOf(it) }.toSet() - setOfNotNull(primaryRegion)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        // ── Hero anatómico: qué trabaja, antes que cualquier texto ──
        Box(
            Modifier
                .fillMaxWidth()
                .height(270.dp)
                .clipToBounds()
                .background(Brush.verticalGradient(listOf(Color(0xFF1C130C), Background)))
        ) {
            Box(
                Modifier
                    .matchParentSize()
                    .background(
                        Brush.radialGradient(
                            listOf(Color(0x40F4600C), Color.Transparent),
                            center = androidx.compose.ui.geometry.Offset(540f, 420f),
                            radius = 620f
                        )
                    )
            )
            Row(
                Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                val glowOf: (String, Boolean) -> MuscleGlow? = { id, pressed ->
                    when (id) {
                        primaryRegion -> Ember.glow(pressed)
                        in secondaryRegions -> SecondaryEmber
                        else -> null
                    }
                }
                BodyFigure(BodySide.FRONT, glowOf, Modifier.size(width = 92.dp, height = 200.dp), restStyle = Ember.Rest)
                BodyFigure(BodySide.BACK, glowOf, Modifier.size(width = 92.dp, height = 200.dp), restStyle = Ember.Rest)
            }
            Box(
                Modifier
                    .statusBarsPadding()
                    .padding(12.dp)
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.35f))
                    .border(1.dp, GlassBorder, CircleShape)
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = TextPrimary, modifier = Modifier.size(20.dp))
            }
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(80.dp)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Background)))
            )
        }

        Column(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Título y clasificación en una línea de texto, no en tres cápsulas con borde.
            Column(Modifier.padding(horizontal = 4.dp)) {
                Text(
                    listOf(exercise.muscleGroup, typeLabel, if (exercise.isCompound) "Compuesto" else null)
                        .filterNotNull().filter { it.isNotBlank() }.joinToString(" · ").uppercase(),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp,
                    color = EmberText
                )
                Spacer(Modifier.height(6.dp))
                Text(exercise.name, fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold, fontSize = 28.sp, lineHeight = 32.sp, color = TextPrimary)
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    repeat(3) { i ->
                        Box(
                            Modifier
                                .padding(end = 3.dp)
                                .size(width = 14.dp, height = 5.dp)
                                .clip(RoundedCornerShape(50))
                                .background(if (i < skillDots) EmberText else Color.White.copy(alpha = 0.10f))
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(skillLabel, fontSize = 13.sp, color = TextSecondary)
                    Text("  ·  ${exercise.equipment.ifEmpty { "Sin equipo" }}", fontSize = 13.sp, color = TextSecondary, maxLines = 1)
                }
            }

            // GIF de ejecución específico del ejercicio. Se omite por completo mientras no exista
            // (nada de placeholder genérico) — la biblioteca se está armando aparte.
            if (exercise.gifUrl.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Surface)
                ) {
                    AsyncImage(
                        model = exercise.gifUrl,
                        contentDescription = "Ejecución de ${exercise.name}",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                }
            }

            if (exercise.mediaUrl.isNotEmpty()) {
                VideoThumbnail(exercise)
            }

            // ── Prescripción ──
            if (exercise.repMin != null || exercise.restSeconds != null || exercise.targetRir != null) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (exercise.repMin != null && exercise.repMax != null) {
                        StatTile(
                            label = "repeticiones",
                            value = if (exercise.repMin == exercise.repMax) "${exercise.repMin}" else "${exercise.repMin}–${exercise.repMax}",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (exercise.restSeconds != null) {
                        StatTile(label = "descanso", value = formatRestSeconds(exercise.restSeconds), modifier = Modifier.weight(1f))
                    }
                    if (exercise.targetRir != null) {
                        StatTile(label = "reps en reserva", value = "${exercise.targetRir}", modifier = Modifier.weight(1f))
                    }
                }
            }

            // ── Cómo hacerlo: pasos numerados ──
            val steps = remember(exercise.id) { techniqueSteps(exercise.notes) }
            if (exercise.setupNote.isNotEmpty() || steps.isNotEmpty()) {
                DetailCard(title = "Cómo hacerlo") {
                    if (exercise.setupNote.isNotEmpty()) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.White.copy(alpha = 0.04f))
                                .padding(12.dp)
                        ) {
                            Icon(Icons.Outlined.Tune, null, tint = TextMuted, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(exercise.setupNote, fontSize = 13.sp, color = TextSecondary, lineHeight = 19.sp)
                        }
                        if (steps.isNotEmpty()) Spacer(Modifier.height(14.dp))
                    }
                    steps.forEachIndexed { i, step ->
                        Row(Modifier.padding(bottom = if (i == steps.lastIndex) 0.dp else 12.dp)) {
                            Box(
                                Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(EmberText.copy(alpha = 0.15f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("${i + 1}", fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = EmberText)
                            }
                            Spacer(Modifier.width(12.dp))
                            Text(step, fontSize = 14.sp, color = TextPrimary, lineHeight = 20.sp, modifier = Modifier.padding(top = 2.dp))
                        }
                    }
                }
            }

            // ── Músculos ──
            DetailCard(title = "Músculos") {
                MuscleLine(exercise.muscleGroup, "Principal", 1f)
                exercise.secondaryMuscles.forEach { m ->
                    Spacer(Modifier.height(10.dp))
                    MuscleLine(m, "Secundario", 0.45f)
                }
            }

            // ── Ficha ──
            DetailCard(title = "Ficha") {
                DetailRow(label = "Equipo", value = exercise.equipment.ifEmpty { "No requiere equipo" })
                DetailRow(label = "Patrón", value = movementPatternLabel(exercise.movementPatternEnum))
                if (exercise.isUnilateral) {
                    DetailRow(label = "Ejecución", value = "Un lado a la vez")
                }
            }

            if (exercise.contraindicatedFor.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(AmberAccent.copy(alpha = 0.10f), RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(Icons.Default.Warning, contentDescription = null, tint = AmberAccent, modifier = Modifier.size(18.dp))
                    Text(
                        "Carga articular a considerar si tienes molestias de: ${exercise.contraindicatedFor.joinToString(", ")}. Ajusta el peso o consulta con un profesional si tienes dudas.",
                        fontSize = 13.sp,
                        color = TextSecondary,
                        lineHeight = 18.sp
                    )
                }
            }

            Spacer(Modifier.height(100.dp))
        }
    }
}

private val EmberText = Color(0xFFFF9A4D)

private val SecondaryEmber = MuscleGlow(
    hi = Color(0xFF9A4A1A),
    lo = Color(0xFF2A1208),
    mid = Color(0xFF5E2A0E),
    outline = Color(0xFF1A0702),
    fibers = true
)

/** "Deltoides anterior" → hombros: si la etiqueta completa no es un sinónimo, prueba palabra a palabra. */
private fun regionOf(label: String): String? =
    (MuscleGroups.normalize(label) ?: label.split(" ").firstNotNullOfOrNull { MuscleGroups.normalize(it) })?.bodyMapId

/** La técnica viene como párrafo; en pasos se sigue mejor con el teléfono en la mano. */
private fun techniqueSteps(notes: String): List<String> =
    notes.split(Regex("(?<=\\.)\\s+"))
        .map { it.trim() }
        .filter { it.length > 2 }

@Composable
private fun DetailCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Surface)
            .border(1.dp, GlassBorder, RoundedCornerShape(20.dp))
            .padding(18.dp)
    ) {
        Text(title, fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = TextPrimary)
        Spacer(Modifier.height(14.dp))
        content()
    }
}

@Composable
private fun MuscleLine(label: String, role: String, fraction: Float) {
    val grow = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(fraction) {
        grow.animateTo(fraction, androidx.compose.animation.core.tween(800, easing = androidx.compose.animation.core.FastOutSlowInEasing))
    }
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row {
            Text(label, fontSize = 14.sp, color = TextPrimary, modifier = Modifier.weight(1f))
            Text(role, fontSize = 12.sp, color = TextMuted)
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(50))
                .background(Color.White.copy(alpha = 0.05f))
        ) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(grow.value)
                    .clip(RoundedCornerShape(50))
                    .background(Brush.horizontalGradient(listOf(Color(0xFF6E1703), Color(0xFFF4600C), Color(0xFFFFC072))))
            )
        }
    }
}

/**
 * Demostración. Con ID de YouTube se muestra la miniatura real; si el enlace es una búsqueda
 * (no hay video fijo) es una fila de acción: antes era un marco de video con rayas diagonales
 * y un play que prometía un video que no estaba.
 */
@Composable
private fun VideoThumbnail(exercise: CatalogExercise) {
    val context = LocalContext.current
    val videoId = getYoutubeVideoId(exercise.mediaUrl)
    val open = {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(exercise.mediaUrl)))
        } catch (e: Exception) {
            // URL inválida
        }
    }
    if (videoId == null) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Surface)
                .border(1.dp, GlassBorder, RoundedCornerShape(16.dp))
                .clickable { open() }
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFFF3B30).copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color(0xFFFF5A4F), modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Ver demostración", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                Text("Videos de la técnica en YouTube", fontSize = 12.sp, color = TextMuted)
            }
            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, tint = TextMuted, modifier = Modifier.size(18.dp))
        }
        return
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(190.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(Surface)
            .clickable { open() }
    ) {
        AsyncImage(
            model = "https://img.youtube.com/vi/$videoId/hqdefault.jpg",
            contentDescription = "Vista previa del video",
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.65f)))))
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .size(56.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.18f))
                .border(1.dp, Color.White.copy(alpha = 0.3f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.PlayArrow, contentDescription = "Reproducir", tint = Color.White, modifier = Modifier.size(26.dp))
        }
        Text(
            "Ver demostración",
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
            modifier = Modifier.align(Alignment.BottomStart).padding(14.dp)
        )
    }
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Surface)
            .border(1.dp, GlassBorder, RoundedCornerShape(16.dp))
            .padding(vertical = 14.dp, horizontal = 12.dp)
    ) {
        Text(value, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = TextPrimary, fontFamily = SpaceGrotesk, maxLines = 1)
        Text(label, fontSize = 12.sp, color = TextMuted, maxLines = 1)
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, fontSize = 14.sp, color = TextSecondary)
        Text(value, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
    }
}

private fun formatRestSeconds(seconds: Int): String {
    if (seconds < 60) return "${seconds}s"
    val minutes = seconds / 60
    val remainder = seconds % 60
    return if (remainder == 0) "${minutes} min" else "${minutes}:${remainder.toString().padStart(2, '0')}"
}

private fun movementPatternLabel(pattern: MovementPattern): String = when (pattern) {
    MovementPattern.EMPUJE_HORIZONTAL -> "Empuje horizontal"
    MovementPattern.EMPUJE_VERTICAL -> "Empuje vertical"
    MovementPattern.TRACCION_HORIZONTAL -> "Tracción horizontal"
    MovementPattern.TRACCION_VERTICAL -> "Tracción vertical"
    MovementPattern.DOMINANTE_RODILLA -> "Dominante de rodilla"
    MovementPattern.DOMINANTE_CADERA -> "Dominante de cadera"
    MovementPattern.UNILATERAL_PIERNA -> "Unilateral de pierna"
    MovementPattern.ANTI_EXTENSION -> "Anti-extensión (core)"
    MovementPattern.ANTI_ROTACION -> "Anti-rotación (core)"
    MovementPattern.ANTI_FLEXION_LATERAL -> "Anti-flexión lateral (core)"
    MovementPattern.AISLAMIENTO -> "Aislamiento"
    MovementPattern.LOCOMOCION -> "Locomoción"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddToRoutineSheet(
    exercise: CatalogExercise,
    routines: List<Routine>,
    onDismiss: () -> Unit,
    onConfirm: (routine: Routine, config: ExerciseConfig) -> Unit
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
                    fontSize = 17.sp,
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
                        // Agrupadas por plan y en orden de programa: llegaban en el orden de
                        // Firestore y "Día 3 · Full Body C" quedaba antes que "Día 1".
                        val ordered = routines.sortedWith(
                            compareBy<Routine>({ it.plan.isEmpty() }, { it.plan.lowercase() }, { it.dayIndex }, { it.name })
                        )
                        items(ordered, key = { it.id }) { routine ->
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
                onConfirm = { config -> onConfirm(chosen, config) }
            )
        }
    }
}
