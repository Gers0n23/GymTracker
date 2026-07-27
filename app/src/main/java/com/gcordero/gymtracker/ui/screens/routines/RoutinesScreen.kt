package com.gcordero.gymtracker.ui.screens.routines

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gcordero.gymtracker.domain.model.Routine
import com.gcordero.gymtracker.ui.components.GlassCard
import com.gcordero.gymtracker.ui.theme.Primary
import com.gcordero.gymtracker.ui.theme.PrimaryDim

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoutinesScreen(
    onRoutineClick: (String) -> Unit,
    viewModel: RoutinesViewModel = viewModel(),
    bottomBar: @Composable () -> Unit = {}
) {
    val context = LocalContext.current
    val routines by viewModel.routines.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val importState by viewModel.importState.collectAsState()
    val planAnalysisState by viewModel.planAnalysisState.collectAsState()
    val exportAllText by viewModel.exportAllText.collectAsState()

    var showAddDialog by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }
    var routineToEdit by remember { mutableStateOf<Routine?>(null) }
    var routineToDelete by remember { mutableStateOf<Routine?>(null) }

    // Filtro de plan: null = "Todas"; "" = grupo "General" (sin plan)
    var selectedPlan by remember { mutableStateOf<String?>(null) }
    // Planes colapsados en la vista agrupada
    var collapsedPlans by remember { mutableStateOf(setOf<String>()) }

    val sortedRoutines = remember(routines) {
        routines.sortedBy { it.daysOfWeek.firstOrNull() ?: 99 }
    }

    // Planes distintos, con "General" (vacío) al final
    val allPlans = remember(routines) {
        routines.map { it.plan }.distinct()
            .sortedWith(compareBy({ it.isEmpty() }, { it.lowercase() }))
    }
    val hasMultiplePlans = allPlans.size > 1

    // Si el plan seleccionado desaparece, volver a "Todas"
    LaunchedEffect(allPlans) {
        if (selectedPlan != null && selectedPlan !in allPlans) selectedPlan = null
    }

    val visibleRoutines = remember(sortedRoutines, selectedPlan) {
        if (selectedPlan == null) sortedRoutines
        else sortedRoutines.filter { it.plan == selectedPlan }
    }
    val groupedRoutines = remember(visibleRoutines) {
        visibleRoutines.groupBy { it.plan }
            .toList()
            .sortedWith(compareBy({ it.first.isEmpty() }, { it.first.lowercase() }))
    }

    // Análisis/exportar: sobre el plan activo cuando hay varios; sobre todo si solo hay uno
    val effectivePlan = if (hasMultiplePlans) selectedPlan else null
    val canRunPlanAction = !hasMultiplePlans || selectedPlan != null

    // Handle import result feedback
    LaunchedEffect(importState) {
        if (importState is ImportState.Success) {
            showImportDialog = false
            viewModel.clearImportState()
        }
    }

    // Launch share intent when export text is ready
    LaunchedEffect(exportAllText) {
        exportAllText?.let { text ->
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
                putExtra(Intent.EXTRA_SUBJECT, "Plan Semanal GymTracker")
            }
            context.startActivity(Intent.createChooser(intent, "Compartir plan semanal"))
            viewModel.clearExportAllText()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Mis Rutinas",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = Primary
                    )
                },
                actions = {
                    if (sortedRoutines.isNotEmpty()) {
                        IconButton(
                            onClick = { viewModel.analyzeWeeklyPlan(effectivePlan) },
                            enabled = canRunPlanAction
                        ) {
                            Icon(
                                Icons.Default.AutoAwesome,
                                contentDescription = "Analizar plan semanal con IA",
                                tint = Primary.copy(alpha = if (canRunPlanAction) 0.9f else 0.3f)
                            )
                        }
                        IconButton(
                            onClick = { viewModel.prepareExportAll(effectivePlan) },
                            enabled = canRunPlanAction
                        ) {
                            Icon(
                                Icons.Default.Upload,
                                contentDescription = "Exportar plan semanal",
                                tint = Primary.copy(alpha = if (canRunPlanAction) 0.8f else 0.3f)
                            )
                        }
                    }
                    IconButton(onClick = { showImportDialog = true }) {
                        Icon(
                            Icons.Default.Download,
                            contentDescription = "Importar rutina",
                            tint = Primary.copy(alpha = 0.8f)
                        )
                    }
                    FilledTonalButton(
                        onClick = { showAddDialog = true },
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = PrimaryDim,
                            contentColor = Primary
                        ),
                        modifier = Modifier.padding(end = 12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp)
                    ) {
                        Icon(
                            Icons.Default.Add,
                            contentDescription = "Añadir rutina",
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Nueva", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
        },
        bottomBar = bottomBar,
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Box(modifier = Modifier.padding(padding).fillMaxSize()) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center),
                    color = Primary
                )
            } else if (sortedRoutines.isEmpty()) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("No tienes rutinas aún", color = Color.Gray)
                    Text("¡Crea tu primera rutina para empezar!", color = Color.Gray, fontSize = 14.sp)
                }
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    if (hasMultiplePlans) {
                        PlanFilterRow(
                            plans = allPlans,
                            selectedPlan = selectedPlan,
                            onSelect = { selectedPlan = it }
                        )
                    }
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (hasMultiplePlans) {
                            groupedRoutines.forEach { (plan, routinesInPlan) ->
                                val collapsed = plan in collapsedPlans
                                item(key = "header_$plan") {
                                    PlanSectionHeader(
                                        plan = plan,
                                        count = routinesInPlan.size,
                                        collapsed = collapsed,
                                        onToggle = {
                                            collapsedPlans =
                                                if (collapsed) collapsedPlans - plan
                                                else collapsedPlans + plan
                                        }
                                    )
                                }
                                if (!collapsed) {
                                    items(routinesInPlan, key = { it.id }) { routine ->
                                        RoutineItem(
                                            routine = routine,
                                            onClick = { onRoutineClick(routine.id) },
                                            onEdit = { routineToEdit = it },
                                            onDelete = { routineToDelete = it }
                                        )
                                    }
                                }
                            }
                        } else {
                            items(visibleRoutines, key = { it.id }) { routine ->
                                RoutineItem(
                                    routine = routine,
                                    onClick = { onRoutineClick(routine.id) },
                                    onEdit = { routineToEdit = it },
                                    onDelete = { routineToDelete = it }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddRoutineDialog(
            existingPlans = allPlans.filter { it.isNotEmpty() },
            defaultPlan = selectedPlan ?: "",
            onDismiss = { showAddDialog = false },
            onConfirm = { name, desc, groups, plan ->
                viewModel.addRoutine(name, desc, groups, plan)
                showAddDialog = false
            }
        )
    }

    if (showImportDialog) {
        ImportRoutineDialog(
            importState = importState,
            onDismiss = {
                showImportDialog = false
                viewModel.clearImportState()
            },
            onConfirm = { text ->
                viewModel.importRoutine(text)
            }
        )
    }

    if (routineToEdit != null) {
        EditRoutineDialog(
            routine = routineToEdit!!,
            existingPlans = allPlans.filter { it.isNotEmpty() },
            onDismiss = { routineToEdit = null },
            onConfirm = { updatedRoutine ->
                viewModel.updateRoutine(updatedRoutine)
                routineToEdit = null
            }
        )
    }

    if (routineToDelete != null) {
        AlertDialog(
            onDismissRequest = { routineToDelete = null },
            title = { Text("¿Eliminar Rutina?") },
            text = { Text("¿Estás seguro de que quieres eliminar '${routineToDelete?.name}'? Esta acción no se puede deshacer.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteRoutine(routineToDelete!!.id)
                        routineToDelete = null
                    }
                ) {
                    Text("Eliminar", color = Color.Red)
                }
            },
            dismissButton = {
                TextButton(onClick = { routineToDelete = null }) {
                    Text("Cancelar")
                }
            }
        )
    }

    // Plan analysis dialog
    if (planAnalysisState !is RoutineAnalysisState.Idle) {
        AlertDialog(
            onDismissRequest = { if (planAnalysisState !is RoutineAnalysisState.Loading) viewModel.dismissPlanAnalysis() },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = Primary, modifier = Modifier.size(20.dp))
                    Text("Análisis del Plan Semanal")
                }
            },
            text = {
                when (val state = planAnalysisState) {
                    is RoutineAnalysisState.Loading -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Primary, strokeWidth = 2.dp)
                            Text("Gemini está analizando tu plan semanal...", fontSize = 14.sp, color = Color.Gray)
                        }
                    }
                    is RoutineAnalysisState.Result -> {
                        Text(
                            text = state.text,
                            fontSize = 13.sp,
                            lineHeight = 20.sp,
                            modifier = Modifier.verticalScroll(rememberScrollState())
                        )
                    }
                    is RoutineAnalysisState.Error -> {
                        Text(state.message, color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
                    }
                    else -> {}
                }
            },
            confirmButton = {
                if (planAnalysisState !is RoutineAnalysisState.Loading) {
                    TextButton(onClick = { viewModel.dismissPlanAnalysis() }) {
                        Text("Cerrar")
                    }
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ImportRoutineDialog(
    importState: ImportState,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var pastedText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Importar Rutina") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "Pega aquí el mensaje de rutina que alguien te compartió:",
                    fontSize = 13.sp,
                    color = Color.Gray
                )
                OutlinedTextField(
                    value = pastedText,
                    onValueChange = { pastedText = it },
                    placeholder = { Text("Pega el texto aquí…", fontSize = 13.sp) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Primary,
                        focusedLabelColor = Primary
                    ),
                    maxLines = 8
                )
                if (importState is ImportState.Error) {
                    Text(
                        text = importState.message,
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 12.sp
                    )
                }
                if (importState is ImportState.Success) {
                    Text(
                        text = "¡Rutina importada con éxito!",
                        color = Primary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(pastedText) },
                enabled = pastedText.isNotBlank() && importState !is ImportState.Success,
                colors = ButtonDefaults.buttonColors(containerColor = Primary)
            ) {
                Text("Importar", color = Color.Black)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

private fun planLabel(plan: String): String = plan.ifEmpty { "General" }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlanFilterRow(
    plans: List<String>,
    selectedPlan: String?,
    onSelect: (String?) -> Unit
) {
    val chipColors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = PrimaryDim,
        selectedLabelColor = Primary
    )
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item(key = "chip_all") {
            FilterChip(
                selected = selectedPlan == null,
                onClick = { onSelect(null) },
                label = { Text("Todas", fontSize = 13.sp, fontWeight = FontWeight.SemiBold) },
                colors = chipColors
            )
        }
        items(plans, key = { "chip_$it" }) { plan ->
            FilterChip(
                selected = selectedPlan == plan,
                onClick = { onSelect(plan) },
                label = {
                    Text(planLabel(plan), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                },
                colors = chipColors
            )
        }
    }
}

@Composable
private fun PlanSectionHeader(
    plan: String,
    count: Int,
    collapsed: Boolean,
    onToggle: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .padding(vertical = 6.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.Default.Folder,
            contentDescription = null,
            tint = Primary.copy(alpha = 0.8f),
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = planLabel(plan).uppercase(),
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = Primary,
            letterSpacing = 1.sp
        )
        Text(
            text = "($count)",
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = Color(0xFF888888)
        )
        Spacer(Modifier.weight(1f))
        Icon(
            imageVector = if (collapsed) Icons.Default.ExpandMore else Icons.Default.ExpandLess,
            contentDescription = if (collapsed) "Expandir" else "Colapsar",
            tint = Color(0xFF888888),
            modifier = Modifier.size(20.dp)
        )
    }
}

private fun dayOfWeekLabel(day: Int): String = when (day) {
    1 -> "Lunes"
    2 -> "Martes"
    3 -> "Miércoles"
    4 -> "Jueves"
    5 -> "Viernes"
    6 -> "Sábado"
    7 -> "Domingo"
    else -> ""
}

@Composable
fun RoutineItem(
    routine: Routine,
    onClick: () -> Unit,
    onEdit: (Routine) -> Unit,
    onDelete: (Routine) -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }
    val dayLabel = routine.daysOfWeek.firstOrNull()?.let { dayOfWeekLabel(it) } ?: ""

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        padding = 12.dp,
        containerColor = Color(0xFF16162A),
        borderColor = Primary.copy(alpha = 0.22f),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Chip de día de la semana
                if (dayLabel.isNotEmpty()) {
                    Surface(
                        color = PrimaryDim,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = dayLabel.uppercase(),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = Primary,
                            letterSpacing = 1.sp,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }

                // Nombre de la rutina
                Text(
                    text = routine.name,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 2,
                    lineHeight = 20.sp
                )

                // Descripción
                if (routine.description.isNotEmpty()) {
                    Text(
                        text = routine.description,
                        fontSize = 12.sp,
                        color = Color(0xFFAAAAAA),
                        maxLines = 1
                    )
                }

                // Chips de grupos musculares
                if (routine.muscleGroups.isNotEmpty()) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(top = 2.dp)
                    ) {
                        items(routine.muscleGroups) { group ->
                            Surface(
                                color = Color.White.copy(alpha = 0.07f),
                                shape = RoundedCornerShape(5.dp)
                            ) {
                                Text(
                                    text = group,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = Color(0xFFCCCCCC),
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }
            }

            Box {
                IconButton(
                    onClick = { showMenu = true },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "Opciones",
                        tint = Color(0xFF666666),
                        modifier = Modifier.size(18.dp)
                    )
                }
                DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Editar") },
                        leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                        onClick = {
                            showMenu = false
                            onEdit(routine)
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Eliminar", color = Color.Red) },
                        leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = Color.Red) },
                        onClick = {
                            showMenu = false
                            onDelete(routine)
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlanInputField(
    plan: String,
    existingPlans: List<String>,
    onPlanChange: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = plan,
            onValueChange = onPlanChange,
            label = { Text("Plan (opcional)") },
            placeholder = { Text("Casa, Gym…") },
            supportingText = { Text("Agrupa rutinas relacionadas", fontSize = 11.sp) },
            modifier = Modifier.fillMaxWidth(),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Primary,
                focusedLabelColor = Primary
            )
        )
        if (existingPlans.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(existingPlans, key = { it }) { suggestion ->
                    FilterChip(
                        selected = plan.trim() == suggestion,
                        onClick = { onPlanChange(suggestion) },
                        label = { Text(suggestion, fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PrimaryDim,
                            selectedLabelColor = Primary
                        )
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddRoutineDialog(
    existingPlans: List<String>,
    defaultPlan: String,
    onDismiss: () -> Unit,
    onConfirm: (String, String, List<String>, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var muscleGroupsText by remember { mutableStateOf("") }
    var plan by remember { mutableStateOf(defaultPlan) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nueva Rutina") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nombre") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Primary,
                        focusedLabelColor = Primary
                    )
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Descripción (opcional)") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Primary,
                        focusedLabelColor = Primary
                    )
                )
                PlanInputField(
                    plan = plan,
                    existingPlans = existingPlans,
                    onPlanChange = { plan = it }
                )
                OutlinedTextField(
                    value = muscleGroupsText,
                    onValueChange = { muscleGroupsText = it },
                    label = { Text("Grupos musculares (opcional)") },
                    placeholder = { Text("Pecho, Tríceps, Hombros") },
                    supportingText = { Text("Separados por coma", fontSize = 11.sp) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Primary,
                        focusedLabelColor = Primary
                    )
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        val groups = muscleGroupsText
                            .split(",")
                            .map { it.trim() }
                            .filter { it.isNotEmpty() }
                        onConfirm(name, description, groups, plan.trim())
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Primary)
            ) {
                Text("Crear", color = Color.Black)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditRoutineDialog(
    routine: Routine,
    existingPlans: List<String>,
    onDismiss: () -> Unit,
    onConfirm: (Routine) -> Unit
) {
    var name by remember { mutableStateOf(routine.name) }
    var description by remember { mutableStateOf(routine.description) }
    var muscleGroupsText by remember { mutableStateOf(routine.muscleGroups.joinToString(", ")) }
    var plan by remember { mutableStateOf(routine.plan) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Editar Rutina") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nombre") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Primary,
                        focusedLabelColor = Primary
                    )
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Descripción") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Primary,
                        focusedLabelColor = Primary
                    )
                )
                PlanInputField(
                    plan = plan,
                    existingPlans = existingPlans,
                    onPlanChange = { plan = it }
                )
                OutlinedTextField(
                    value = muscleGroupsText,
                    onValueChange = { muscleGroupsText = it },
                    label = { Text("Grupos musculares") },
                    placeholder = { Text("Pecho, Tríceps, Hombros") },
                    supportingText = { Text("Separados por coma", fontSize = 11.sp) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Primary,
                        focusedLabelColor = Primary
                    )
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        val groups = muscleGroupsText
                            .split(",")
                            .map { it.trim() }
                            .filter { it.isNotEmpty() }
                        onConfirm(routine.copy(name = name, description = description, muscleGroups = groups, plan = plan.trim()))
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Primary)
            ) {
                Text("Guardar", color = Color.Black)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}
