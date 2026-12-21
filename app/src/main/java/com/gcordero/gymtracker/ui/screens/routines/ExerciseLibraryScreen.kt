package com.gcordero.gymtracker.ui.screens.routines

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gcordero.gymtracker.domain.model.CatalogExercise
import com.gcordero.gymtracker.domain.model.MuscleGroups
import com.gcordero.gymtracker.ui.components.MuscleGroupBanner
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
 *
 * El encabezado se quedó en lo mínimo a propósito: la búsqueda vive detrás de una lupa y el
 * carrusel de grupos musculares desapareció. El selector de grupo es el cuerpo de Explorar,
 * así que repetirlo aquí era ofrecer dos veces la misma decisión y empujar la lista —lo que
 * el usuario vino a ver— por debajo del pliegue.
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
    var isSearchOpen by remember { mutableStateOf(false) }
    val selectedMuscle = remember(initialMuscleGroup) {
        initialMuscleGroup?.takeIf { it.isNotBlank() }
    }

    val filteredExercises = remember(allExercises, searchQuery, selectedMuscle) {
        val q = searchQuery.trim().lowercase()
        allExercises.filter { ex ->
            val matchesMuscle = selectedMuscle == null || MuscleGroups.sameGroup(ex.muscleGroup, selectedMuscle)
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
                        fontSize = 17.sp
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Volver", tint = TextSecondary)
                    }
                },
                actions = {
                    IconButton(onClick = {
                        isSearchOpen = !isSearchOpen
                        if (!isSearchOpen) searchQuery = ""
                    }) {
                        Icon(
                            if (isSearchOpen) Icons.Default.Close else Icons.Default.Search,
                            contentDescription = if (isSearchOpen) "Cerrar búsqueda" else "Buscar",
                            tint = if (isSearchOpen) Primary else TextSecondary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
        },
        containerColor = Background
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            if (isSearchOpen) {
                SlimSearchField(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 4.dp)
                )
            }

            // "Anatomía Luminosa": una sola ilustración del grupo abierto, arriba del listado.
            // Repetirla en cada fila no aportaba nada — todas serían la misma.
            MuscleGroupBanner(
                muscleGroupLabel = selectedMuscle,
                fadeColor = Background,
                height = 160.dp
            )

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

/**
 * Campo de búsqueda de una sola línea, de la altura de una fila del listado. El
 * `OutlinedTextField` de Material impone 56 dp de alto y su propio marco, que era justamente
 * lo que hacía que la búsqueda pesara más que los ejercicios.
 */
@Composable
private fun SlimSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    Row(
        modifier = modifier
            .height(40.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(Glass)
            .border(1.dp, GlassBorder, RoundedCornerShape(20.dp))
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            Icons.Default.Search,
            contentDescription = null,
            tint = TextSecondary,
            modifier = Modifier.size(16.dp)
        )
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (query.isEmpty()) {
                Text("Buscar ejercicio o máquina…", color = TextMuted, fontSize = 13.sp)
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = TextStyle(color = TextPrimary, fontSize = 13.sp),
                cursorBrush = SolidColor(Primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
            )
        }
        if (query.isNotEmpty()) {
            Icon(
                Icons.Default.Close,
                contentDescription = "Limpiar",
                tint = TextSecondary,
                modifier = Modifier
                    .size(16.dp)
                    .clickable { onQueryChange("") }
            )
        }
    }
}
