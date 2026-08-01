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
import com.gcordero.gymtracker.domain.model.MuscleGroups
import com.gcordero.gymtracker.domain.model.Routine
import com.gcordero.gymtracker.ui.components.AiQuotaLimitContent
import com.gcordero.gymtracker.ui.components.GlassCard
import com.gcordero.gymtracker.ui.components.QuotaLimitActions
import com.gcordero.gymtracker.ui.theme.AmberAccent
import com.gcordero.gymtracker.ui.theme.Background
import com.gcordero.gymtracker.ui.theme.GlassBorder
import com.gcordero.gymtracker.ui.theme.GreenAccent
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
    onMuscleGroupClick: (String) -> Unit = {},
    onWizardClick: () -> Unit = {},
    onProgramCatalogClick: () -> Unit = {},
    onProgramClick: (String) -> Unit = {},
    onOpenPaywall: () -> Unit = {},
    viewModel: RoutinesViewModel = viewModel(),
    bottomBar: @Composable () -> Unit = {}
) {
    val context = LocalContext.current

    // Roadmap §16.4 paso 2 / rediseno-rutinas.md §4 mecanismo 1: "Mis rutinas" es SIEMPRE el
    // sub-tab por defecto, incluso vacío. `remember` (no `rememberSaveable`) a propósito: el
    // estado no debe persistir entre sesiones — cada vez que se re-entra a esta pantalla desde
    // cero, vuelve a "Mis rutinas". Explorar se busca, no se recibe.
    var isExploreTab by remember { mutableStateOf(false) }
    val routines by viewModel.routines.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val activePlan by viewModel.activePlan.collectAsState()
    val deleteProgramState by viewModel.deleteProgramState.collectAsState()
    val importState by viewModel.importState.collectAsState()
    val programAnalysisState by viewModel.programAnalysisState.collectAsState()
    val applyFeedback by viewModel.applyFeedback.collectAsState()
    val exportAllText by viewModel.exportAllText.collectAsState()
    val exerciseCounts by viewModel.exerciseCounts.collectAsState()

    var showAddDialog by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }
    var routineToEdit by remember { mutableStateOf<Routine?>(null) }
    var routineToDelete by remember { mutableStateOf<Routine?>(null) }
    var planToDelete by remember { mutableStateOf<String?>(null) }
    // Programa (plan) sobre el que se abrió el diálogo de "Mejorar programa"; null = todas las
    // rutinas (caso de un solo programa, sin agrupación visible).
    var showImproveDialog by remember { mutableStateOf(false) }
    var improveTargetPlan by remember { mutableStateOf<String?>(null) }

    // Filtro de plan: null = "Todas"; "" = grupo "General" (sin plan)
    var selectedPlan by remember { mutableStateOf<String?>(null) }
    // Planes expandidos en la vista agrupada — todos arrancan colapsados; el usuario
    // los abre a propósito para ver las rutinas de día que contienen.
    var expandedPlans by remember { mutableStateOf(setOf<String>()) }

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

    // Exportar: sobre el plan activo cuando hay varios; sobre todo si solo hay uno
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
        containerColor = Background,
        floatingActionButton = {
            RoutinesFab(onClick = { showAddDialog = true })
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            RoutinesHeader(
                routineCount = sortedRoutines.size,
                categoryCount = categoryCount,
                hasRoutines = sortedRoutines.isNotEmpty(),
                canRunPlanAction = canRunPlanAction,
                showImproveAction = !hasMultiplePlans,
                onImprove = {
                    improveTargetPlan = null
                    showImproveDialog = true
                },
                onExport = { viewModel.prepareExportAll(effectivePlan) },
                onImport = { showImportDialog = true }
            )
            RoutinesSegmentedControl(
                isExploreTab = isExploreTab,
                onSelect = { isExploreTab = it }
            )
            if (isExploreTab) {
                ExploreTabContent(
                    onMuscleGroupClick = onMuscleGroupClick,
                    onWizardClick = onWizardClick,
                    onProgramCatalogClick = onProgramCatalogClick,
                    onProgramClick = onProgramClick
                )
            } else {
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
                                val collapsed = plan !in expandedPlans
                                item(key = "header_$plan") {
                                    PlanSectionHeader(
                                        plan = plan,
                                        count = routinesInPlan.size,
                                        collapsed = collapsed,
                                        isActive = activePlan == plan,
                                        onToggle = {
                                            expandedPlans =
                                                if (collapsed) expandedPlans + plan
                                                else expandedPlans - plan
                                        },
                                        onImprove = {
                                            improveTargetPlan = plan
                                            showImproveDialog = true
                                        },
                                        onMarkActive = { viewModel.setActivePlan(plan) },
                                        onDelete = { planToDelete = plan }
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
    }

    if (showAddDialog) {
        AddRoutineDialog(
            existingPlans = allPlans.filter { it.isNotEmpty() },
            defaultPlan = selectedPlan ?: "",
            onDismiss = { showAddDialog = false },
            onConfirm = { name, desc, groups, plan, days ->
                viewModel.addRoutine(name, desc, groups, plan, days)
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

    if (planToDelete != null) {
        val plan = planToDelete!!
        val routineCount = sortedRoutines.count { it.plan == plan }
        AlertDialog(
            onDismissRequest = { planToDelete = null },
            title = { Text("¿Eliminar programa?", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Se eliminará '${planLabel(plan)}' y ${if (routineCount == 1) "su única rutina" else "sus $routineCount rutinas"}, con todos sus ejercicios. Esta acción no se puede deshacer.",
                    color = TextSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteProgram(plan)
                        planToDelete = null
                    }
                ) {
                    Text("Eliminar", color = RedAccent, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { planToDelete = null }) {
                    Text("Cancelar", color = PrimaryLight)
                }
            },
            containerColor = SurfaceModal
        )
    }

    if (showImproveDialog) {
        ProgramImprovementInputDialog(
            onDismiss = { showImproveDialog = false },
            onConfirm = { objective, equipment, note ->
                showImproveDialog = false
                viewModel.improveProgram(improveTargetPlan, objective, equipment, note)
            }
        )
    }

    // Diálogo de resultado: evaluación + diff por rutina del programa completo
    when (val state = programAnalysisState) {
        is ProgramAnalysisState.Loading -> {
            AlertDialog(
                onDismissRequest = {},
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Primary, strokeWidth = 2.dp)
                        Text("Mejorando tu programa…", color = TextPrimary)
                    }
                },
                text = { Text("Tarda unos segundos.", color = TextSecondary, fontSize = 13.sp) },
                confirmButton = {},
                containerColor = SurfaceModal
            )
        }
        is ProgramAnalysisState.Result -> {
            AlertDialog(
                onDismissRequest = { viewModel.dismissProgramAnalysis() },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = Primary, modifier = Modifier.size(20.dp))
                        Text("Programa mejorado", fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold, color = TextPrimary)
                    }
                },
                text = {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(text = state.text, fontSize = 13.sp, lineHeight = 20.sp, color = TextSecondary)
                        if (state.hasChanges) {
                            HorizontalDivider(color = GlassBorder)
                            state.proposals.filter { it.hasChanges }.forEach { proposal ->
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(proposal.routineName, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                                    if (proposal.nameChanged) {
                                        Text("• Nombre: \"${proposal.proposedName}\"", fontSize = 12.5.sp, color = AmberAccent)
                                    }
                                    if (proposal.descriptionChanged) {
                                        Text("• Descripción actualizada", fontSize = 12.5.sp, color = AmberAccent)
                                    }
                                    proposal.added.forEach {
                                        val videoTag = if (it.mediaUrl.isNotEmpty()) " 🎥" else ""
                                        Text("+ ${it.name} (${it.targetSets}×)$videoTag", fontSize = 12.5.sp, color = GreenAccent)
                                    }
                                    proposal.removed.forEach {
                                        Text("− ${it.name}", fontSize = 12.5.sp, color = RedAccent)
                                    }
                                    proposal.modified.forEach {
                                        Text("~ ${it.old.name}: ${it.summary}", fontSize = 12.5.sp, color = AmberAccent)
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    if (state.hasChanges) {
                        Button(
                            onClick = { viewModel.applyProgramImprovement() },
                            colors = ButtonDefaults.buttonColors(containerColor = GreenAccent)
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Aplicar cambios", color = Color.White)
                        }
                    } else {
                        Button(
                            onClick = { viewModel.dismissProgramAnalysis() },
                            colors = ButtonDefaults.buttonColors(containerColor = Primary)
                        ) {
                            Text("Cerrar", color = Color.White)
                        }
                    }
                },
                dismissButton = {
                    if (state.hasChanges) {
                        TextButton(onClick = { viewModel.dismissProgramAnalysis() }) {
                            Text("Ahora no", color = PrimaryLight)
                        }
                    }
                },
                containerColor = SurfaceModal
            )
        }
        is ProgramAnalysisState.Error -> {
            val quotaInfo = state.quotaInfo
            if (quotaInfo != null) {
                // Momento "llegaste al límite de IA de este mes" — ver AiQuotaBlock.kt.
                AlertDialog(
                    onDismissRequest = { viewModel.dismissProgramAnalysis() },
                    shape = RoundedCornerShape(24.dp),
                    text = {
                        AiQuotaLimitContent(
                            used = quotaInfo.used,
                            limit = quotaInfo.limit,
                            resetDateLabel = quotaInfo.resetDateLabel
                        )
                    },
                    confirmButton = {
                        QuotaLimitActions(
                            primaryLabel = "Ser Pro",
                            onPrimary = { viewModel.dismissProgramAnalysis(); onOpenPaywall() },
                            secondaryLabel = "Ahora no",
                            onSecondary = { viewModel.dismissProgramAnalysis() }
                        )
                    },
                    containerColor = SurfaceModal
                )
            } else {
                AlertDialog(
                    onDismissRequest = { viewModel.dismissProgramAnalysis() },
                    title = { Text("No se pudo mejorar el programa", color = TextPrimary, fontWeight = FontWeight.Bold) },
                    text = { Text(state.message, fontSize = 13.sp, color = TextSecondary) },
                    confirmButton = {
                        TextButton(onClick = { viewModel.dismissProgramAnalysis() }) { Text("OK", color = PrimaryLight) }
                    },
                    containerColor = SurfaceModal
                )
            }
        }
        else -> {}
    }

    // Estado del borrado en cascada de un programa completo (rutinas + ejercicios)
    when (val delState = deleteProgramState) {
        is DeleteProgramState.Loading -> {
            AlertDialog(
                onDismissRequest = {},
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), color = RedAccent, strokeWidth = 2.dp)
                        Text("Eliminando programa…", color = TextPrimary)
                    }
                },
                text = { Text("Borrando sus rutinas y ejercicios. Puede tardar unos segundos.", color = TextSecondary, fontSize = 13.sp) },
                confirmButton = {},
                containerColor = SurfaceModal
            )
        }
        is DeleteProgramState.Success -> {
            AlertDialog(
                onDismissRequest = { viewModel.dismissDeleteProgramState() },
                title = { Text("Programa eliminado", color = TextPrimary, fontWeight = FontWeight.Bold) },
                text = { Text("Se eliminaron todas sus rutinas y ejercicios.", fontSize = 13.sp, color = TextSecondary) },
                confirmButton = {
                    TextButton(onClick = { viewModel.dismissDeleteProgramState() }) { Text("OK", color = PrimaryLight) }
                },
                containerColor = SurfaceModal
            )
        }
        is DeleteProgramState.Error -> {
            AlertDialog(
                onDismissRequest = { viewModel.dismissDeleteProgramState() },
                title = { Text("No se pudo eliminar", color = TextPrimary, fontWeight = FontWeight.Bold) },
                text = { Text(delState.message, fontSize = 13.sp, color = TextSecondary) },
                confirmButton = {
                    TextButton(onClick = { viewModel.dismissDeleteProgramState() }) { Text("OK", color = PrimaryLight) }
                },
                containerColor = SurfaceModal
            )
        }
        DeleteProgramState.Idle -> {}
    }

    // Feedback tras aplicar (o deshacer) una mejora de programa
    when (val feedback = applyFeedback) {
        is ApplyFeedback.Applied -> {
            AlertDialog(
                onDismissRequest = { viewModel.dismissApplyFeedback() },
                title = { Text("Cambios aplicados", color = TextPrimary, fontWeight = FontWeight.Bold) },
                text = { Text("Tu programa se actualizó con la propuesta de mejora.", fontSize = 13.sp, color = TextSecondary) },
                confirmButton = {
                    TextButton(onClick = { viewModel.dismissApplyFeedback() }) { Text("OK", color = PrimaryLight) }
                },
                dismissButton = {
                    TextButton(onClick = {
                        viewModel.undoProgramApply()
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
                text = { Text("Tu programa volvió a como estaba antes.", fontSize = 13.sp, color = TextSecondary) },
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
 * Roadmap §16.4 paso 2 (rediseno-rutinas.md §3): "un sub-tab dice que explorar es una
 * herramienta dentro de tus rutinas, no que tus rutinas son una de las cosas que hay" —
 * por eso vive dentro de la pantalla de Rutinas y no como un 6º tab del bottom bar.
 */
@Composable
private fun RoutinesSegmentedControl(
    isExploreTab: Boolean,
    onSelect: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = 10.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0x0DFFFFFF))
            .padding(3.dp)
    ) {
        SegmentedTab(
            label = "Mis rutinas",
            selected = !isExploreTab,
            modifier = Modifier.weight(1f),
            onClick = { onSelect(false) }
        )
        SegmentedTab(
            label = "Explorar",
            selected = isExploreTab,
            modifier = Modifier.weight(1f),
            onClick = { onSelect(true) }
        )
    }
}

@Composable
private fun SegmentedTab(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) Primary else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) Color.White else TextSecondary
        )
    }
}

/**
 * Explorar (rediseno-rutinas.md §3): bloque 1 "Encuentra tu programa" (tarjeta CTA al wizard +
 * carrusel de programas + "Ver todos") y bloque 2 "Ejercicios" (grilla de 13 grupos musculares
 * → `exercise_library`). Roadmap §16.4 paso 3-4 (Fase L bloque 3).
 */
@Composable
private fun ExploreTabContent(
    onMuscleGroupClick: (String) -> Unit,
    onWizardClick: () -> Unit,
    onProgramCatalogClick: () -> Unit,
    onProgramClick: (String) -> Unit,
    programViewModel: ProgramTemplateViewModel = viewModel()
) {
    val templates by programViewModel.templates.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "Encuentra tu programa",
                    fontFamily = SpaceGrotesk,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = TextPrimary
                )
                Text(
                    "Responde 4 preguntas y te sugerimos dos, o mira el catálogo completo.",
                    fontSize = 12.sp,
                    color = TextMuted,
                    lineHeight = 16.sp
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Brush.horizontalGradient(listOf(Primary, PrimaryDim)))
                    .clickable(onClick = onWizardClick)
                    .padding(18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Arma mi plan", fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color.White)
                    Text("4 preguntas y listo", fontSize = 12.sp, color = Color.White.copy(alpha = 0.85f))
                }
                Icon(Icons.Filled.ArrowForward, contentDescription = null, tint = Color.White)
            }
            if (templates.isNotEmpty()) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(vertical = 2.dp)
                ) {
                    items(templates, key = { it.id }) { template ->
                        Box(modifier = Modifier.width(220.dp)) {
                            ProgramCard(template = template, onClick = { onProgramClick(template.id) })
                        }
                    }
                }
            }
            Text(
                "Ver todos los programas",
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = Primary,
                modifier = Modifier.clickable(onClick = onProgramCatalogClick)
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                "Ejercicios",
                fontFamily = SpaceGrotesk,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = TextPrimary
            )
            MuscleGroups.LABELS.chunked(2).forEach { rowGroups ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rowGroups.forEach { muscle ->
                        MuscleGroupCard(
                            muscle = muscle,
                            modifier = Modifier.weight(1f),
                            onClick = { onMuscleGroupClick(muscle) }
                        )
                    }
                    if (rowGroups.size == 1) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun MuscleGroupCard(
    muscle: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    GlassCard(
        modifier = modifier.height(60.dp),
        padding = 14.dp,
        cornerRadius = 14.dp,
        onClick = onClick
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) {
            Text(muscle, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
        }
    }
}

// Título grande + menú de overflow (⋮), replicando .rt-title/.rt-sub + el rediseño
// "1 acción primaria (FAB) + 1 control de overflow" — vive en el contenido scrolleable
// (no en un TopAppBar comprimido) para tener el mismo espacio de respiro que en la exploración.
@Composable
private fun RoutinesHeader(
    routineCount: Int,
    categoryCount: Int,
    hasRoutines: Boolean,
    canRunPlanAction: Boolean,
    showImproveAction: Boolean,
    onImprove: () -> Unit,
    onExport: () -> Unit,
    onImport: () -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(top = 18.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Column {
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
        }
        if (hasRoutines) {
            Box {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color(0x0DFFFFFF))
                        .clickable { showMenu = true },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.MoreVert,
                        contentDescription = "Más opciones",
                        tint = TextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false },
                    containerColor = SurfaceModal
                ) {
                    if (showImproveAction) {
                        DropdownMenuItem(
                            text = { Text("Mejorar programa", color = PrimaryLight) },
                            leadingIcon = { Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = PrimaryLight) },
                            onClick = {
                                showMenu = false
                                onImprove()
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Exportar plan semanal", color = if (canRunPlanAction) TextPrimary else TextMuted) },
                        leadingIcon = {
                            Icon(
                                Icons.Outlined.Upload,
                                contentDescription = null,
                                tint = if (canRunPlanAction) TextSecondary else TextMuted
                            )
                        },
                        enabled = canRunPlanAction,
                        onClick = {
                            showMenu = false
                            onExport()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Importar rutina", color = TextPrimary) },
                        leadingIcon = { Icon(Icons.Outlined.Download, contentDescription = null, tint = TextSecondary) },
                        onClick = {
                            showMenu = false
                            onImport()
                        }
                    )
                }
            }
        }
    }
}

// Acción primaria única (crear rutina), siempre accesible mientras se scrollea —
// reemplaza el botón "+ Nueva" fijo del header.
@Composable
private fun RoutinesFab(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(56.dp)
            .clip(RoundedCornerShape(50))
            .background(Brush.verticalGradient(listOf(Color(0xFF7276F3), Color(0xFF5457E0))))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(Icons.Default.Add, contentDescription = "Nueva rutina", tint = Color.White, modifier = Modifier.size(24.dp))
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

private val ProgramObjectives = listOf(
    "Hipertrofia (ganar músculo)",
    "Fuerza",
    "Pérdida de grasa",
    "Resistencia",
    "Mantenimiento general"
)

private val ProgramEquipmentOptions = listOf(
    "Gym completo",
    "Mancuernas en casa",
    "Peso corporal (sin equipo)",
    "Bandas de resistencia"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProgramImprovementInputDialog(
    onDismiss: () -> Unit,
    onConfirm: (objective: String, equipment: String, note: String) -> Unit
) {
    var objective by remember { mutableStateOf(ProgramObjectives.first()) }
    var equipment by remember { mutableStateOf(ProgramEquipmentOptions.first()) }
    var note by remember { mutableStateOf("") }

    val chipColors = FilterChipDefaults.filterChipColors(
        containerColor = Surface,
        labelColor = TextSecondary,
        selectedContainerColor = PrimaryDim,
        selectedLabelColor = PrimaryLight
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = Primary, modifier = Modifier.size(20.dp))
                Text("Mejorar programa", fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold, color = TextPrimary)
            }
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Text(
                    "Ajustamos el contenido de tus rutinas actuales según esto — no cambia cuántas rutinas tienes ni sus días.",
                    fontSize = 12.sp,
                    color = TextMuted
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Objetivo", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = TextSecondary)
                    FlowRowChips(
                        options = ProgramObjectives,
                        selected = objective,
                        onSelect = { objective = it },
                        chipColors = chipColors
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Equipamiento disponible", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = TextSecondary)
                    FlowRowChips(
                        options = ProgramEquipmentOptions,
                        selected = equipment,
                        onSelect = { equipment = it },
                        chipColors = chipColors
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("¿Algo más a tener en cuenta? (opcional)", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = TextSecondary)
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        placeholder = { Text("Ej: molestia en el hombro derecho, prefiero mancuernas a barra") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Primary,
                            focusedLabelColor = Primary,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        )
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(objective, equipment, note) },
                colors = ButtonDefaults.buttonColors(containerColor = Primary)
            ) {
                Text("Mejorar", color = Color.White)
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
private fun FlowRowChips(
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
    chipColors: androidx.compose.material3.SelectableChipColors
) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        items(options, key = { it }) { option ->
            FilterChip(
                selected = selected == option,
                onClick = { onSelect(option) },
                label = { Text(option, fontSize = 12.sp) },
                colors = chipColors,
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = selected == option,
                    borderColor = GlassBorder,
                    selectedBorderColor = Color.Transparent
                )
            )
        }
    }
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
    isActive: Boolean,
    onToggle: () -> Unit,
    onImprove: () -> Unit,
    onMarkActive: () -> Unit,
    onDelete: () -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }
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
            if (isActive) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(GreenAccent.copy(alpha = 0.15f))
                        .padding(horizontal = 7.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Star,
                        contentDescription = null,
                        tint = GreenAccent,
                        modifier = Modifier.size(11.dp)
                    )
                    Text(
                        text = "ACTIVO",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = GreenAccent,
                        letterSpacing = 0.6.sp
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            Box {
                IconButton(
                    onClick = { showMenu = true },
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "Opciones de categoría",
                        tint = TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false },
                    containerColor = SurfaceModal
                ) {
                    if (!isActive) {
                        DropdownMenuItem(
                            text = { Text("Marcar como activa", color = TextPrimary) },
                            leadingIcon = { Icon(Icons.Outlined.StarBorder, contentDescription = null, tint = TextSecondary) },
                            onClick = {
                                showMenu = false
                                onMarkActive()
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Mejorar con IA", color = PrimaryLight) },
                        leadingIcon = { Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = PrimaryLight) },
                        onClick = {
                            showMenu = false
                            onImprove()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Eliminar programa", color = RedAccent) },
                        leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = RedAccent) },
                        onClick = {
                            showMenu = false
                            onDelete()
                        }
                    )
                }
            }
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

/**
 * Roadmap §16.4 paso 0: `addRoutine` nunca escribía `daysOfWeek` y ningún diálogo tenía
 * selector de días — toda rutina creada a mano quedaba fuera del Dashboard (sin badge "HOY"
 * y al fondo de la lista, que ordena por `daysOfWeek.firstOrNull() ?: 99`).
 */
@Composable
private fun DaysOfWeekSelector(
    selectedDays: Set<Int>,
    onToggleDay: (Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Días de la semana (opcional)", color = TextSecondary, fontSize = 13.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            (1..7).forEach { day ->
                val selected = day in selectedDays
                FilterChip(
                    selected = selected,
                    onClick = { onToggleDay(day) },
                    label = { Text(dayOfWeekLabel(day).take(1), fontSize = 12.sp) },
                    modifier = Modifier.weight(1f),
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddRoutineDialog(
    existingPlans: List<String>,
    defaultPlan: String,
    onDismiss: () -> Unit,
    onConfirm: (String, String, List<String>, String, List<Int>) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var muscleGroupsText by remember { mutableStateOf("") }
    var plan by remember { mutableStateOf(defaultPlan) }
    var selectedDays by remember { mutableStateOf(emptySet<Int>()) }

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
                DaysOfWeekSelector(
                    selectedDays = selectedDays,
                    onToggleDay = { day ->
                        selectedDays = if (day in selectedDays) selectedDays - day else selectedDays + day
                    }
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
                        onConfirm(name, description, groups, plan.trim(), selectedDays.sorted())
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
    var selectedDays by remember { mutableStateOf(routine.daysOfWeek.toSet()) }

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
                DaysOfWeekSelector(
                    selectedDays = selectedDays,
                    onToggleDay = { day ->
                        selectedDays = if (day in selectedDays) selectedDays - day else selectedDays + day
                    }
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
                        onConfirm(routine.copy(name = name, description = description, muscleGroups = groups, plan = plan.trim(), daysOfWeek = selectedDays.sorted()))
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
