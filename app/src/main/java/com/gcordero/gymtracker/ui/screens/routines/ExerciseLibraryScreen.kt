package com.gcordero.gymtracker.ui.screens.routines

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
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
import com.gcordero.gymtracker.domain.model.MuscleGroups
import com.gcordero.gymtracker.ui.theme.Background
import com.gcordero.gymtracker.ui.theme.Glass
import com.gcordero.gymtracker.ui.theme.GlassBorder
import com.gcordero.gymtracker.ui.theme.Primary
import com.gcordero.gymtracker.ui.theme.SpaceGrotesk
import com.gcordero.gymtracker.ui.theme.TextMuted
import com.gcordero.gymtracker.ui.theme.TextPrimary
import com.gcordero.gymtracker.ui.theme.TextSecondary

/**
 * Roadmap §16.4 paso 2: biblioteca de ejercicios navegable por grupo muscular, alcanzable
 * desde el sub-tab "Explorar" de Rutinas. Antes de esto los 106 ejercicios del catálogo
 * (rediseno-rutinas.md §8) solo eran visibles como ModalBottomSheet dentro de una rutina
 * ya creada — aquí se puede "ver qué hay" sin contexto de rutina.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExerciseLibraryScreen(
    initialMuscleGroup: String?,
    onBack: () -> Unit,
    onExerciseClick: (CatalogExercise) -> Unit,
    viewModel: ExerciseLibraryViewModel = viewModel()
) {
    val allExercises by viewModel.allExercises.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()

    var searchQuery by remember { mutableStateOf("") }
    var selectedMuscle by remember { mutableStateOf(initialMuscleGroup?.takeIf { it.isNotBlank() }) }

    val muscleGroups = remember(allExercises) {
        val present = allExercises.map { it.muscleGroup }.toSet()
        MuscleGroups.LABELS.filter { it in present }
    }

    val filteredExercises = remember(allExercises, searchQuery, selectedMuscle) {
        val q = searchQuery.trim().lowercase()
        allExercises.filter { ex ->
            val matchesMuscle = selectedMuscle == null || ex.muscleGroup.equals(selectedMuscle, ignoreCase = true)
            val matchesQuery = q.isEmpty()
                || ex.name.lowercase().contains(q)
                || ex.aliases.any { it.lowercase().contains(q) }
                || ex.muscleGroup.lowercase().contains(q)
                || ex.equipment.lowercase().contains(q)
            matchesMuscle && matchesQuery
        }.sortedWith(
            compareBy(
                // Compuestos primero dentro de cada grupo (rediseno-rutinas.md §8: "orden dentro
                // de cada grupo: compuestos primero" — evita que un novato arme un día entero
                // de aislamiento).
                { if (it.isCompound) 0 else 1 },
                { if (q.isEmpty() || it.name.lowercase().contains(q)) "0_${it.name}" else "1_${it.name}" }
            )
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        selectedMuscle ?: "Biblioteca de ejercicios",
                        fontFamily = SpaceGrotesk,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        fontSize = 18.sp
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
        containerColor = Background
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Buscar por nombre, músculo o máquina…", color = TextMuted, fontSize = 14.sp) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = TextSecondary) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(top = 8.dp),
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

            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MuscleChip(
                    label = "Todos",
                    isSelected = selectedMuscle == null,
                    onClick = { selectedMuscle = null }
                )
                muscleGroups.forEach { muscle ->
                    MuscleChip(
                        label = muscle,
                        isSelected = selectedMuscle == muscle,
                        onClick = { selectedMuscle = if (selectedMuscle == muscle) null else muscle }
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            when {
                isLoading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Primary)
                    }
                }
                filteredExercises.isEmpty() -> {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Default.SearchOff, contentDescription = null, tint = TextMuted, modifier = Modifier.size(40.dp))
                        Spacer(Modifier.height(8.dp))
                        Text("No se encontraron ejercicios", color = TextSecondary)
                    }
                }
                else -> {
                    Text(
                        "${filteredExercises.size} ejercicio${if (filteredExercises.size != 1) "s" else ""}",
                        color = TextSecondary,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
                    )
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        items(filteredExercises, key = { it.id }) { exercise ->
                            ExerciseCatalogItem(
                                exercise = exercise,
                                onClick = { onExerciseClick(exercise) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MuscleChip(label: String, isSelected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(if (isSelected) Primary else Glass)
            .border(1.dp, if (isSelected) Primary else GlassBorder, RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp)
    ) {
        Text(
            label,
            color = if (isSelected) Color.White else TextSecondary,
            fontSize = 13.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
        )
    }
}
