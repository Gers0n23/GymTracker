package com.gcordero.gymtracker.ui.screens.routines

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gcordero.gymtracker.domain.model.Routine
import com.gcordero.gymtracker.ui.components.GlassCard
import com.gcordero.gymtracker.ui.theme.Background
import com.gcordero.gymtracker.ui.theme.GlassBorder
import com.gcordero.gymtracker.ui.theme.Primary
import com.gcordero.gymtracker.ui.theme.PrimaryDim
import com.gcordero.gymtracker.ui.theme.PrimaryLight
import com.gcordero.gymtracker.ui.theme.RedAccent
import com.gcordero.gymtracker.ui.theme.Secondary
import com.gcordero.gymtracker.ui.theme.SpaceGrotesk
import com.gcordero.gymtracker.ui.theme.Surface
import com.gcordero.gymtracker.ui.theme.SurfaceElevated
import com.gcordero.gymtracker.ui.theme.SurfaceModal
import com.gcordero.gymtracker.ui.theme.TextMuted
import com.gcordero.gymtracker.ui.theme.TextPrimary
import com.gcordero.gymtracker.ui.theme.TextSecondary
import java.time.DayOfWeek
import java.time.LocalDate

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
    val exerciseCounts by viewModel.exerciseCounts.collectAsState()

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

    val categoryCount = allPlans.count { it.isNotEmpty() }

    Scaffold(
        bottomBar = bottomBar,
        containerColor = Background
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            RoutinesHeader(
                routineCount = sortedRoutines.size,
                categoryCount = categoryCount,
                hasRoutines = sortedRoutines.isNotEmpty(),
                canRunPlanAction = canRunPlanAction,
                onAnalyze = { viewModel.analyzeWeeklyPlan(effectivePlan) },
                onExport = { viewModel.prepareExportAll(effectivePlan) },
                onImport = { showImportDialog = true },
                onAdd = { showAddDialog = true }
            )
            Box(modifier = Modifier.fillMaxSize()) {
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
                    Text("No tienes rutinas aún", color = TextSecondary)
                    Text("¡Crea tu primera rutina para empezar!", color = TextMuted, fontSize = 14.sp)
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
                                            exerciseCount = exerciseCounts[routine.id],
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
                                    exerciseCount = exerciseCounts[routine.id],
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
            title = { Text("¿Eliminar Rutina?", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = { Text("¿Estás seguro de que quieres eliminar '${routineToDelete?.name}'? Esta acción no se puede deshacer.", color = TextSecondary) },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteRoutine(routineToDelete!!.id)
                        routineToDelete = null
                    }
                ) {
                    Text("Eliminar", color = RedAccent, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { routineToDelete = null }) {
                    Text("Cancelar", color = PrimaryLight)
                }
            },
            containerColor = SurfaceModal
        )
    }

    // Diálogo de revisión del plan semanal
    if (planAnalysisState !is RoutineAnalysisState.Idle) {
        AlertDialog(
            onDismissRequest = { if (planAnalysisState !is RoutineAnalysisState.Loading) viewModel.dismissPlanAnalysis() },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = Primary, modifier = Modifier.size(20.dp))
                    Text("Revisión de tu plan semanal", color = TextPrimary, fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold, fontSize = 16.sp)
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
                            Text("Revisando tu plan semanal…", fontSize = 14.sp, color = TextSecondary)
                        }
                    }
                    is RoutineAnalysisState.Result -> {
                        Text(
                            text = state.text,
                            fontSize = 13.sp,
                            lineHeight = 20.sp,
                            color = TextSecondary,
                            modifier = Modifier.verticalScroll(rememberScrollState())
                        )
                    }
                    is RoutineAnalysisState.Error -> {
                        Text(state.message, color = RedAccent, fontSize = 13.sp)
                    }
                    else -> {}
                }
            },
            confirmButton = {
                if (planAnalysisState !is RoutineAnalysisState.Loading) {
                    TextButton(onClick = { viewModel.dismissPlanAnalysis() }) {
                        Text("Cerrar", color = PrimaryLight)
                    }
                }
            },
            containerColor = SurfaceModal
        )
    }
}

// Título grande + fila de acciones, replicando .rt-title/.rt-sub + .icon-group/.btn-new
// del mockup — vive en el contenido scrolleable (no en un TopAppBar comprimido) para
// tener el mismo espacio de respiro que en la exploración.
@Composable
private fun RoutinesHeader(
    routineCount: Int,
    categoryCount: Int,
    hasRoutines: Boolean,
    canRunPlanAction: Boolean,
    onAnalyze: () -> Unit,
    onExport: () -> Unit,
    onImport: () -> Unit,
    onAdd: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(top = 18.dp, bottom = 6.dp)
    ) {
        Text(
            "Mis Rutinas",
            fontFamily = SpaceGrotesk,
            fontSize = 23.sp,
            fontWeight = FontWeight.Bold,
            color = TextPrimary
        )
        if (hasRoutines) {
            val plansLabel = if (categoryCount > 0) " · $categoryCount categoría${if (categoryCount != 1) "s" else ""}" else ""
            Text(
                "$routineCount rutina${if (routineCount != 1) "s" else ""}$plansLabel",
                fontSize = 12.sp,
                color = TextSecondary,
                modifier = Modifier.padding(top = 3.dp)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (hasRoutines) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0x0DFFFFFF))
                        .padding(3.dp)
                ) {
                    HeaderIconTile(
                        icon = Icons.Outlined.AutoAwesome,
                        contentDescription = "Revisar plan semanal",
                        tint = PrimaryLight.copy(alpha = if (canRunPlanAction) 0.9f else 0.3f),
                        onClick = onAnalyze,
                        enabled = canRunPlanAction
                    )
                    HeaderIconTile(
                        icon = Icons.Outlined.Upload,
                        contentDescription = "Exportar plan semanal",
                        tint = TextSecondary.copy(alpha = if (canRunPlanAction) 1f else 0.4f),
                        onClick = onExport,
                        enabled = canRunPlanAction
                    )
                    HeaderIconTile(
                        icon = Icons.Outlined.Download,
                        contentDescription = "Importar rutina",
                        tint = TextSecondary,
                        onClick = onImport
                    )
                }
                Spacer(Modifier.width(9.dp))
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(Brush.verticalGradient(listOf(Color(0xFF7276F3), Color(0xFF5457E0))))
                    .clickable(onClick = onAdd)
                    .padding(horizontal = 15.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = "Añadir rutina", tint = Color.White, modifier = Modifier.size(15.dp))
                Text("Nueva", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
            }
        }
    }
}

@Composable
private fun HeaderIconTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    tint: Color,
    onClick: () -> Unit,
    enabled: Boolean = true
) {
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(RoundedCornerShape(9.dp))
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(14.dp))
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
        title = { Text("Importar Rutina", color = TextPrimary, fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "Pega aquí el mensaje de rutina que alguien te compartió:",
                    fontSize = 13.sp,
                    color = TextSecondary
                )
                OutlinedTextField(
                    value = pastedText,
                    onValueChange = { pastedText = it },
                    placeholder = { Text("Pega el texto aquí…", fontSize = 13.sp, color = TextMuted) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Primary,
                        focusedLabelColor = Primary,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        unfocusedBorderColor = GlassBorder
                    ),
                    maxLines = 8
                )
                if (importState is ImportState.Error) {
                    Text(
                        text = importState.message,
                        color = RedAccent,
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
                Text("Importar", color = Color.White)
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

private fun planLabel(plan: String): String = plan.ifEmpty { "General" }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlanFilterRow(
    plans: List<String>,
    selectedPlan: String?,
    onSelect: (String?) -> Unit
) {
    val chipColors = FilterChipDefaults.filterChipColors(
        containerColor = Surface,
        labelColor = TextSecondary,
        selectedContainerColor = PrimaryDim,
        selectedLabelColor = PrimaryLight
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
                colors = chipColors,
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = selectedPlan == null,
                    borderColor = GlassBorder,
                    selectedBorderColor = Color.Transparent
                )
            )
        }
        items(plans, key = { "chip_$it" }) { plan ->
            FilterChip(
                selected = selectedPlan == plan,
                onClick = { onSelect(plan) },
                label = {
                    Text(planLabel(plan), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                },
                colors = chipColors,
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = selectedPlan == plan,
                    borderColor = GlassBorder,
                    selectedBorderColor = Color.Transparent
                )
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
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggle)
                .padding(vertical = 8.dp, horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(PrimaryDim),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Folder,
                    contentDescription = null,
                    tint = PrimaryLight,
                    modifier = Modifier.size(12.dp)
                )
            }
            Text(
                text = planLabel(plan).uppercase(),
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = PrimaryLight,
                letterSpacing = 1.sp
            )
            Text(
                text = "($count)",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                color = TextSecondary
            )
            Spacer(Modifier.weight(1f))
            Icon(
                imageVector = if (collapsed) Icons.Default.ExpandMore else Icons.Default.ExpandLess,
                contentDescription = if (collapsed) "Expandir" else "Colapsar",
                tint = TextSecondary,
                modifier = Modifier.size(20.dp)
            )
        }
        HorizontalDivider(color = GlassBorder, thickness = 1.dp)
        Spacer(Modifier.height(4.dp))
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
    exerciseCount: Int?,
    onClick: () -> Unit,
    onEdit: (Routine) -> Unit,
    onDelete: (Routine) -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }
    val dayLabel = routine.daysOfWeek.firstOrNull()?.let { dayOfWeekLabel(it) } ?: ""
    val isToday = remember(routine.daysOfWeek) {
        val todayIso = LocalDate.now().dayOfWeek.let { if (it == DayOfWeek.SUNDAY) 7 else it.value }
        routine.daysOfWeek.contains(todayIso)
    }

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        padding = 16.dp,
        cornerRadius = 18.dp,
        containerColor = if (isToday) SurfaceElevated else Surface,
        borderColor = if (isToday) Primary.copy(alpha = 0.35f) else GlassBorder,
        onClick = onClick
    ) {
        Column {
            // Fila superior: día · hoy + menú
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (dayLabel.isNotEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = dayLabel.uppercase(),
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = PrimaryLight,
                            letterSpacing = 1.2.sp
                        )
                        if (isToday) {
                            Text(
                                text = " · HOY",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Secondary,
                                letterSpacing = 1.2.sp
                            )
                        }
                    }
                } else {
                    Spacer(Modifier.width(1.dp))
                }
                Box {
                    IconButton(
                        onClick = { showMenu = true },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "Opciones",
                            tint = TextMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false },
                        containerColor = SurfaceModal
                    ) {
                        DropdownMenuItem(
                            text = { Text("Editar", color = TextPrimary) },
                            leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null, tint = TextSecondary) },
                            onClick = {
                                showMenu = false
                                onEdit(routine)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Eliminar", color = RedAccent) },
                            leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = RedAccent) },
                            onClick = {
                                showMenu = false
                                onDelete(routine)
                            }
                        )
                    }
                }
            }

            Spacer(Modifier.height(7.dp))

            // Nombre de la rutina
            Text(
                text = routine.name,
                fontFamily = SpaceGrotesk,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary,
                maxLines = 2,
                lineHeight = 20.sp
            )

            // Subtítulo: una sola línea con los grupos musculares (o descripción si no hay grupos)
            val subtitle = if (routine.muscleGroups.isNotEmpty()) {
                routine.muscleGroups.joinToString(" · ")
            } else {
                routine.description
            }
            if (subtitle.isNotEmpty()) {
                Spacer(Modifier.height(3.dp))
                Text(
                    text = subtitle,
                    fontSize = 12.sp,
                    color = TextSecondary,
                    maxLines = 1
                )
            }

            // Línea de stats con ícono, como .rstats/.rstat del mockup
            if (exerciseCount != null && exerciseCount > 0) {
                Spacer(Modifier.height(11.dp))
                val estimatedMin = (exerciseCount * 7).coerceAtLeast(30)
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    RoutineStat(
                        icon = Icons.Outlined.FitnessCenter,
                        text = "$exerciseCount ejercicio${if (exerciseCount != 1) "s" else ""}",
                        tint = PrimaryLight
                    )
                    RoutineStat(
                        icon = Icons.Outlined.Schedule,
                        text = "~$estimatedMin min",
                        tint = Secondary
                    )
                }
            }
        }
    }
}

@Composable
private fun RoutineStat(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, tint: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(13.dp))
        Text(text, fontSize = 11.5.sp, color = TextSecondary, fontWeight = FontWeight.Medium)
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
                            containerColor = Surface,
                            labelColor = TextSecondary,
                            selectedContainerColor = PrimaryDim,
                            selectedLabelColor = PrimaryLight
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
        title = { Text("Nueva Rutina", color = TextPrimary, fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold) },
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
                Text("Crear", color = Color.White)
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
        title = { Text("Editar Rutina", color = TextPrimary, fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold) },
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
