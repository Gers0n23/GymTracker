package com.gcordero.gymtracker.ui.screens.routines

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gcordero.gymtracker.domain.model.CatalogExercise
import com.gcordero.gymtracker.domain.model.ExerciseType
import com.gcordero.gymtracker.domain.model.MuscleGroups
import com.gcordero.gymtracker.ui.components.MuscleGroupBanner
import com.gcordero.gymtracker.ui.theme.AmberAccent
import com.gcordero.gymtracker.ui.theme.Glass
import com.gcordero.gymtracker.ui.theme.GlassBorder
import com.gcordero.gymtracker.ui.theme.Primary
import com.gcordero.gymtracker.ui.theme.Secondary
import com.gcordero.gymtracker.ui.theme.SpaceGrotesk
import com.gcordero.gymtracker.ui.theme.SurfaceModal
import com.gcordero.gymtracker.ui.theme.TextMuted
import com.gcordero.gymtracker.ui.theme.TextPrimary
import com.gcordero.gymtracker.ui.theme.TextSecondary

/**
 * BottomSheet modal para seleccionar un ejercicio del catálogo global.
 * Muestra una barra de búsqueda, chips de filtro por grupo muscular y una lista de resultados.
 * Al seleccionar un ejercicio pide configurar series y peso inicial antes de confirmar.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExercisePickerBottomSheet(
    exercises: List<CatalogExercise>,
    muscleGroups: List<String>,
    isLoading: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (exercise: CatalogExercise, config: ExerciseConfig) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedMuscle by remember { mutableStateOf<String?>(null) }
    var selectedExercise by remember { mutableStateOf<CatalogExercise?>(null) }

    val filteredExercises = remember(exercises, searchQuery, selectedMuscle) {
        val q = searchQuery.trim().lowercase()
        exercises.filter { ex ->
            val matchesMuscle = selectedMuscle == null
                || MuscleGroups.sameGroup(ex.muscleGroup, selectedMuscle)
            val matchesQuery = q.isEmpty()
                || ex.name.lowercase().contains(q)
                || ex.aliases.any { it.lowercase().contains(q) }
                || ex.muscleGroup.lowercase().contains(q)
                || ex.equipment.lowercase().contains(q)
            matchesMuscle && matchesQuery
        }.sortedWith(compareBy {
            if (q.isEmpty() || it.name.lowercase().contains(q)) "0_${it.name}" else "1_${it.name}"
        })
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = SurfaceModal,
        tonalElevation = 0.dp
    ) {
        if (selectedExercise != null) {
            ExerciseConfigPanel(
                exercise = selectedExercise!!,
                onBack = { selectedExercise = null },
                onConfirm = { config -> onConfirm(selectedExercise!!, config) }
            )
        } else {
            ExerciseListPanel(
                searchQuery = searchQuery,
                onSearchChange = { searchQuery = it },
                muscleGroups = muscleGroups,
                selectedMuscle = selectedMuscle,
                onMuscleSelected = { selectedMuscle = if (selectedMuscle == it) null else it },
                exercises = filteredExercises,
                isLoading = isLoading,
                onExerciseSelected = { selectedExercise = it }
            )
        }
    }
}

@Composable
private fun ExerciseListPanel(
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    muscleGroups: List<String>,
    selectedMuscle: String?,
    onMuscleSelected: (String) -> Unit,
    exercises: List<CatalogExercise>,
    isLoading: Boolean,
    onExerciseSelected: (CatalogExercise) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(0.9f)
    ) {
        // Título
        Text(
            "Seleccionar Ejercicio",
            fontFamily = SpaceGrotesk,
            fontWeight = FontWeight.Bold,
            fontSize = 17.sp,
            color = TextPrimary,
            modifier = Modifier.padding(horizontal = 20.dp).padding(bottom = 12.dp)
        )

        // Barra de búsqueda
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchChange,
            placeholder = { Text("Buscar por nombre, músculo o máquina…", color = TextMuted, fontSize = 14.sp) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = TextSecondary) },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Primary,
                unfocusedBorderColor = GlassBorder,
                focusedContainerColor = Glass,
                unfocusedContainerColor = Glass,
                focusedTextColor = TextPrimary,
                unfocusedTextColor = TextPrimary
            ),
            singleLine = true
        )

        Spacer(Modifier.height(12.dp))

        // Chips de grupos musculares
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            muscleGroups.forEach { muscle ->
                val isSelected = selectedMuscle == muscle
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(if (isSelected) Primary else Glass)
                        .border(1.dp, if (isSelected) Primary else GlassBorder, RoundedCornerShape(20.dp))
                        .clickable { onMuscleSelected(muscle) }
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                ) {
                    Text(
                        muscle,
                        color = if (isSelected) Color.White else TextSecondary,
                        fontSize = 13.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                    )
                }
            }
        }

        // "Anatomía Luminosa": una sola ilustración del grupo filtrado, arriba del listado.
        // Cambia (con crossfade) al tocar otro chip y desaparece en "Todos" o en Cardio.
        MuscleGroupBanner(
            muscleGroupLabel = selectedMuscle,
            fadeColor = SurfaceModal,
            height = 130.dp
        )

        Spacer(Modifier.height(12.dp))

        if (isLoading) {
            Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Primary)
            }
        } else if (exercises.isEmpty()) {
            Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                Text("No se encontraron ejercicios", color = TextSecondary)
            }
        } else {
            Text(
                "${exercises.size} ejercicio${if (exercises.size != 1) "s" else ""}",
                color = TextSecondary,
                fontSize = 12.sp,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
            )
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(exercises) { exercise ->
                    ExerciseCatalogItem(
                        exercise = exercise,
                        onClick = { onExerciseSelected(exercise) }
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))
    }
}

// No `private`: se reutiliza desde ExerciseLibraryScreen (roadmap §16.4 paso 2) —
// misma fila visual para el picker contextual y la biblioteca standalone.
@Composable
fun ExerciseCatalogItem(
    exercise: CatalogExercise,
    onClick: () -> Unit
) {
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

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Glass)
            .border(1.dp, GlassBorder, RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                exercise.name,
                fontFamily = SpaceGrotesk,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                buildString {
                    append(exercise.muscleGroup)
                    // "Cardio • Cardio": el equipo repetía el grupo en los ejercicios de cardio.
                    if (exercise.equipment.isNotEmpty() && !exercise.equipment.equals(exercise.muscleGroup, ignoreCase = true))
                        append(" • ${exercise.equipment}")
                },
                fontSize = 12.sp,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(typeColor.copy(alpha = 0.15f))
                .border(1.dp, typeColor.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                .padding(horizontal = 8.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(typeLabel, color = typeColor, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
    }
}

/** Lo que el usuario elige al añadir un ejercicio del catálogo. Reps nulas = las del catálogo. */
data class ExerciseConfig(
    val targetSets: Int,
    val initialWeight: Double,
    val repMin: Int? = null,
    val repMax: Int? = null,
    /** TIMED: segundos por serie. CARDIO: duración del bloque, en segundos. */
    val durationSeconds: Int? = null
)

// No `private`: se reutiliza desde ExerciseDetailScreen (roadmap §16.4 paso 2) para el
// flujo "Agregar a una rutina" fuera del contexto de una rutina ya abierta.
@Composable
fun ExerciseConfigPanel(
    exercise: CatalogExercise,
    onBack: () -> Unit,
    onConfirm: (ExerciseConfig) -> Unit
) {
    var targetSets by remember { mutableIntStateOf(3) }
    var initialWeightText by remember { mutableStateOf("") }
    // Antes no se podían ver ni ajustar las reps al añadir: quedaban las del catálogo y solo
    // se descubrían después en "Editar". Se prellenan con la prescripción del catálogo.
    var repMin by remember { mutableIntStateOf(exercise.repMin ?: 8) }
    var repMax by remember { mutableIntStateOf(exercise.repMax ?: 12) }
    // TIMED/CARDIO se prescriben por tiempo y el panel no lo pedía: la plancha quedaba sin
    // duración objetivo. Se prellena con lo que diga la nota del catálogo.
    val catalogDuration = remember(exercise.id) {
        if (exercise.type == ExerciseType.STRENGTH) null
        else com.gcordero.gymtracker.domain.model.PrescriptionParser.parseDurationSeconds(exercise.notes)
    }
    var timedSeconds by remember { mutableIntStateOf(catalogDuration ?: 30) }
    var cardioMinutes by remember { mutableIntStateOf(((catalogDuration ?: 1200) / 60).coerceAtLeast(5)) }

    // Scroll + imePadding: los botones deben seguir alcanzables con el teclado abierto
    // (campo de peso) y en pantallas bajas / fuente grande.
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // Header
        Column {
            Text("Configurar ejercicio", fontSize = 13.sp, color = TextSecondary, letterSpacing = 1.sp)
            Spacer(Modifier.height(4.dp))
            Text(exercise.name, fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold, fontSize = 22.sp, color = TextPrimary)
            Text(
                buildString {
                    append(exercise.muscleGroup)
                    // "Cardio • Cardio": el equipo repetía el grupo en los ejercicios de cardio.
                    if (exercise.equipment.isNotEmpty() && !exercise.equipment.equals(exercise.muscleGroup, ignoreCase = true))
                        append(" • ${exercise.equipment}")
                },
                fontSize = 13.sp,
                color = TextSecondary
            )
        }

        HorizontalDivider(color = GlassBorder)

        // Series objetivo (no en CARDIO: es un bloque continuo, se guarda como 1)
        if (exercise.type != ExerciseType.CARDIO) Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text("Series objetivo", fontSize = 14.sp, color = TextPrimary, fontWeight = FontWeight.Medium)
                Text("Cuántas veces repetirás el ejercicio", fontSize = 12.sp, color = TextSecondary)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                IconButton(onClick = { if (targetSets > 1) targetSets-- }, modifier = Modifier.size(40.dp)) {
                    Text("−", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Primary)
                }
                Text(
                    "$targetSets",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    modifier = Modifier.width(36.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
                IconButton(onClick = { if (targetSets < 10) targetSets++ }, modifier = Modifier.size(40.dp)) {
                    Text("+", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Primary)
                }
            }
        }

        // Rango de repeticiones (solo fuerza: en TIMED/CARDIO la prescripción es tiempo)
        if (exercise.type == ExerciseType.STRENGTH) {
            // Título arriba y los dos steppers rotulados debajo: en una sola fila el guion
            // separador quedaba pegado a los "−" y se leía como un botón más.
            Column(modifier = Modifier.fillMaxWidth()) {
                Text("Repeticiones", fontSize = 14.sp, color = TextPrimary, fontWeight = FontWeight.Medium)
                Text("Rango objetivo por serie", fontSize = 12.sp, color = TextSecondary)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Mín", fontSize = 12.sp, color = TextSecondary)
                        ConfigStepper(
                            value = repMin,
                            onDecrement = { if (repMin > 1) repMin-- },
                            onIncrement = { if (repMin < 30) { repMin++; if (repMax < repMin) repMax = repMin } }
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Máx", fontSize = 12.sp, color = TextSecondary)
                        ConfigStepper(
                            value = repMax,
                            onDecrement = { if (repMax > 1) { repMax--; if (repMin > repMax) repMin = repMax } },
                            onIncrement = { if (repMax < 30) repMax++ }
                        )
                    }
                }
            }
        }

        if (exercise.type == ExerciseType.TIMED || exercise.type == ExerciseType.CARDIO) {
            val isTimed = exercise.type == ExerciseType.TIMED
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        if (isTimed) "Duración por serie (seg)" else "Duración (min)",
                        fontSize = 14.sp, color = TextPrimary, fontWeight = FontWeight.Medium
                    )
                    Text(
                        if (isTimed) "Cuánto sostienes cada serie" else "Tiempo total del bloque",
                        fontSize = 12.sp, color = TextSecondary
                    )
                }
                if (isTimed) {
                    ConfigStepper(
                        value = timedSeconds,
                        onDecrement = { if (timedSeconds > 5) timedSeconds -= 5 },
                        onIncrement = { if (timedSeconds < 600) timedSeconds += 5 }
                    )
                } else {
                    ConfigStepper(
                        value = cardioMinutes,
                        onDecrement = { if (cardioMinutes > 5) cardioMinutes -= 5 },
                        onIncrement = { if (cardioMinutes < 120) cardioMinutes += 5 }
                    )
                }
            }
        }

        // Peso inicial (solo para ejercicios de fuerza)
        if (exercise.type == ExerciseType.STRENGTH) {
            Column {
                Text("Peso inicial (kg)", fontSize = 14.sp, color = TextPrimary, fontWeight = FontWeight.Medium)
                Text("Opcional. Se usará en tu primera sesión con este ejercicio", fontSize = 12.sp, color = TextSecondary)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = initialWeightText,
                    onValueChange = { initialWeightText = it },
                    placeholder = { Text("0.0", color = TextMuted) },
                    suffix = { Text("kg", color = TextSecondary) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Primary,
                        unfocusedBorderColor = GlassBorder,
                        focusedContainerColor = Glass,
                        unfocusedContainerColor = Glass,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = onBack,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = TextPrimary),
                border = androidx.compose.foundation.BorderStroke(1.dp, GlassBorder)
            ) {
                Text("← Volver")
            }
            Button(
                onClick = {
                    val isStrength = exercise.type == ExerciseType.STRENGTH
                    onConfirm(
                        ExerciseConfig(
                            targetSets = if (exercise.type == ExerciseType.CARDIO) 1 else targetSets,
                            // Acepta "12,5": el teclado decimal en español usa coma y antes
                            // toDoubleOrNull() devolvía null → se guardaba 0 kg sin aviso.
                            initialWeight = initialWeightText.trim().replace(',', '.').toDoubleOrNull() ?: 0.0,
                            repMin = if (isStrength) repMin else null,
                            repMax = if (isStrength) repMax else null,
                            durationSeconds = when (exercise.type) {
                                ExerciseType.TIMED -> timedSeconds
                                ExerciseType.CARDIO -> cardioMinutes * 60
                                else -> null
                            }
                        )
                    )
                },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Primary)
            ) {
                Text("Añadir a rutina", color = Color.White, fontWeight = FontWeight.Bold)
            }
        }

        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun ConfigStepper(value: Int, onDecrement: () -> Unit, onIncrement: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onDecrement, modifier = Modifier.size(36.dp)) {
            Text("−", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Primary)
        }
        Text(
            "$value",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = TextPrimary,
            modifier = Modifier.width(28.dp),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
        IconButton(onClick = onIncrement, modifier = Modifier.size(36.dp)) {
            Text("+", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Primary)
        }
    }
}
