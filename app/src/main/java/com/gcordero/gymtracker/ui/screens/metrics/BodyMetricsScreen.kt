package com.gcordero.gymtracker.ui.screens.metrics

import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Accessibility
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Balance
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.DirectionsWalk
import androidx.compose.material.icons.outlined.Grain
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.MonitorWeight
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.SetMeal
import androidx.compose.material.icons.outlined.Straighten
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.outlined.Watch
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.health.connect.client.PermissionController
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gcordero.gymtracker.R
import com.gcordero.gymtracker.data.health.HEALTH_CONNECT_PERMISSIONS
import com.gcordero.gymtracker.data.health.HealthConnectAvailability
import com.gcordero.gymtracker.data.health.TodayHealthData
import com.gcordero.gymtracker.data.util.RestAlarmPreferences
import com.gcordero.gymtracker.domain.model.BodyMetric
import com.gcordero.gymtracker.ui.components.AiQuotaLimitContent
import com.gcordero.gymtracker.ui.components.GlassCard
import com.gcordero.gymtracker.ui.components.GradientHeroCard
import com.gcordero.gymtracker.ui.components.QuotaLimitActions
import com.gcordero.gymtracker.ui.components.aiQuotaBorder
import com.gcordero.gymtracker.ui.components.SectionHeader
import com.gcordero.gymtracker.ui.theme.AmberAccent
import com.gcordero.gymtracker.ui.theme.Background
import com.gcordero.gymtracker.ui.theme.GlassBorder
import com.gcordero.gymtracker.ui.theme.GreenAccent
import com.gcordero.gymtracker.ui.theme.Primary
import com.gcordero.gymtracker.ui.theme.PrimaryDim
import com.gcordero.gymtracker.ui.theme.PrimaryLight
import com.gcordero.gymtracker.ui.theme.PrimaryVariant
import com.gcordero.gymtracker.ui.theme.Danger
import com.gcordero.gymtracker.ui.theme.TrendFlat
import com.gcordero.gymtracker.ui.theme.deltaColor
import com.gcordero.gymtracker.ui.theme.Secondary
import com.gcordero.gymtracker.ui.theme.GymType
import com.gcordero.gymtracker.ui.theme.SpaceGrotesk
import com.gcordero.gymtracker.ui.theme.Surface
import com.gcordero.gymtracker.ui.theme.SurfaceElevated
import com.gcordero.gymtracker.ui.theme.SurfaceModal
import com.gcordero.gymtracker.ui.theme.TextMuted
import com.gcordero.gymtracker.ui.theme.TextPrimary
import com.gcordero.gymtracker.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.abs

// ── Helpers ───────────────────────────────────────────────────────────────────

private fun imcCategory(imc: Double): Pair<String, Color> = when {
    imc < 18.5 -> "Bajo peso"  to Secondary
    imc < 25.0 -> "Normal"     to GreenAccent
    imc < 30.0 -> "Sobrepeso"  to AmberAccent
    else       -> "Obesidad"   to Danger
}

private val dateFmt = SimpleDateFormat("d MMM", Locale("es"))
private fun fmtDate(metric: BodyMetric) =
    runCatching { dateFmt.format(metric.timestamp.toDate()) }.getOrElse { "—" }

// ── Tabs ──────────────────────────────────────────────────────────────────────

private enum class MetricsTab(val label: String) {
    RESUMEN("Resumen"), MEDIDAS("Medidas"), PESO("Peso"), CONFIG("Config.")
}

// ── Screen ────────────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BodyMetricsScreen(
    viewModel: BodyMetricsViewModel = viewModel(),
    insightVm: ProgressInsightViewModel = viewModel(),
    bottomBar: @Composable () -> Unit = {},
    onOpenCorrelation: () -> Unit = {},
    onOpenPaywall: () -> Unit = {},
    onOpenOnboarding: () -> Unit = {}
) {
    val isPro        by viewModel.isPro.collectAsState()
    val proExpiresAtLabel by viewModel.proExpiresAtLabel.collectAsState()
    val aiQuotaRemaining by viewModel.aiQuotaRemaining.collectAsState()
    val metrics      by viewModel.metrics.collectAsState()
    val isLoading    by viewModel.isLoading.collectAsState()
    val heightCm     by viewModel.heightCm.collectAsState()
    val age          by viewModel.age.collectAsState()
    val isMale       by viewModel.isMale.collectAsState()
    val isProfileSet by viewModel.isProfileSet.collectAsState()
    val goal         by viewModel.goal.collectAsState()
    val activityLevel by viewModel.activityLevel.collectAsState()
    val manualMacros by viewModel.manualMacros.collectAsState()
    val macroAnalysisState by viewModel.macroAnalysisState.collectAsState()
    val compositionProgress by viewModel.compositionProgress.collectAsState()
    val devToolsMessage by viewModel.devToolsMessage.collectAsState()
    val isDevToolsRunning by viewModel.isDevToolsRunning.collectAsState()
    val promoCodes by viewModel.promoCodes.collectAsState()

    val insightState   by insightVm.insightState.collectAsState()
    val selectedWindow by insightVm.selectedWindow.collectAsState()

    val healthState by viewModel.healthState.collectAsState()
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = PermissionController.createRequestPermissionResultContract()
    ) { viewModel.onPermissionResult() }

    // Reload Health Connect whenever the screen comes back into focus
    // (e.g., user went to HC settings and manually granted permissions)
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.loadHealthData()
                viewModel.loadProStatus()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var selectedTab       by remember { mutableStateOf(MetricsTab.RESUMEN) }
    var showAnalysis       by remember { mutableStateOf(false) }
    var showAddDialog     by remember { mutableStateOf(false) }
    var showProfileDialog by remember { mutableStateOf(false) }
    var metricToEdit      by remember { mutableStateOf<BodyMetric?>(null) }
    var metricToDelete    by remember { mutableStateOf<BodyMetric?>(null) }
    var showMacroEditDialog     by remember { mutableStateOf(false) }
    var showMacroInfoDialog     by remember { mutableStateOf(false) }
    var showMacroAnalysisSheet  by remember { mutableStateOf(false) }

    val latestMetric   = metrics.firstOrNull()
    val previousMetric = metrics.getOrNull(1)

    val bodyAnalysis = remember(latestMetric, heightCm, isMale) {
        latestMetric?.let { BodyMetricsViewModel.calculateBodyAnalysis(it, heightCm, isMale) }
    }
    val hasBodyAnalysis = bodyAnalysis != null && (
        bodyAnalysis.navyFatPct != null || bodyAnalysis.rcc != null ||
        bodyAnalysis.rce != null || bodyAnalysis.ffmi != null ||
        bodyAnalysis.chestToWaist != null || bodyAnalysis.bodyShape != null
    )

    // Katch-McArdle + proteína por masa magra cuando hay % de grasa medido; nivel de actividad
    // inferido de la frecuencia real de entrenamiento en vez de un factor fijo para todos.
    val calculatedMacros = remember(latestMetric?.weightKg, heightCm, age, isMale, goal, bodyAnalysis?.leanMassKg, activityLevel) {
        BodyMetricsViewModel.calculateMacros(
            latestMetric?.weightKg ?: 75.0,
            heightCm, age, isMale, goal,
            bodyAnalysis?.leanMassKg,
            activityLevel.multiplier
        )
    }
    // Si el usuario editó sus macros a mano (ej. plan de un nutricionista), esas son las que rigen.
    val effectiveMacros = manualMacros ?: calculatedMacros

    LaunchedEffect(isProfileSet) {
        if (!isProfileSet) showProfileDialog = true
    }

    if (showAnalysis) {
        AnalysisScreen(
            bodyAnalysis    = bodyAnalysis,
            hasBodyAnalysis = hasBodyAnalysis,
            isMale          = isMale,
            insightState    = insightState,
            selectedWindow  = selectedWindow,
            onWindowSelect  = { insightVm.selectWindow(it) },
            onAnalyze       = { insightVm.analyze() },
            onBack          = { showAnalysis = false },
            onOpenCorrelation = onOpenCorrelation,
            onOpenPaywall   = onOpenPaywall,
            proExpiresAtLabel = proExpiresAtLabel
        )
    } else {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            "Composición Corporal",
                            fontFamily = SpaceGrotesk,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                    },
                    actions = {
                        if (selectedTab == MetricsTab.MEDIDAS) {
                            FilledTonalButton(
                                onClick = { showAddDialog = true },
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = PrimaryDim,
                                    contentColor = Primary
                                ),
                                modifier = Modifier.padding(end = 12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Nueva", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
                )
            },
            bottomBar = bottomBar,
            containerColor = Background
        ) { padding ->
            if (isLoading) {
                Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Primary)
                }
            } else {
                Column(modifier = Modifier.fillMaxSize().padding(padding)) {
                    Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 8.dp, bottom = 4.dp)) {
                        MetricsTabRow(selected = selectedTab, onSelect = { selectedTab = it })
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        when (selectedTab) {
                            MetricsTab.RESUMEN -> ResumenTabContent(
                                latestMetric         = latestMetric,
                                previousMetric       = previousMetric,
                                isProfileSet         = isProfileSet,
                                onProfileClick       = { showProfileDialog = true },
                                onAddClick           = { showAddDialog = true },
                                compositionProgress  = compositionProgress,
                                goal                 = goal,
                                macros               = effectiveMacros,
                                onGoalLinkClick      = { selectedTab = MetricsTab.CONFIG }
                            )
                            MetricsTab.MEDIDAS -> MedidasTabContent(
                                latestMetric   = latestMetric,
                                previousMetric = previousMetric,
                                onAnalysisClick = { showAnalysis = true },
                                onAddClick     = { showAddDialog = true }
                            )
                            MetricsTab.PESO -> PesoTabContent(
                                onAddClick = { showAddDialog = true },
                                metrics  = metrics,
                                onEdit   = { metricToEdit = it },
                                onDelete = { metricToDelete = it }
                            )
                            MetricsTab.CONFIG -> ConfigTabContent(
                                isPro       = isPro,
                                proExpiresAtLabel = proExpiresAtLabel,
                                aiQuotaRemaining  = aiQuotaRemaining,
                                onOpenPaywall = onOpenPaywall,
                                heightCm    = heightCm,
                                age         = age,
                                isMale      = isMale,
                                goal        = goal,
                                calculatedMacros = calculatedMacros,
                                manualMacros     = manualMacros,
                                onProfileClick = { showProfileDialog = true },
                                onGoalSelect   = { viewModel.setGoal(it) },
                                onEditMacros   = { showMacroEditDialog = true },
                                onClearManualMacros = { viewModel.clearManualMacros() },
                                onShowMacroInfo = { showMacroInfoDialog = true },
                                onAnalyzeConsistency = {
                                    showMacroAnalysisSheet = true
                                    viewModel.analyzeMacroConsistency(
                                        effectiveMacros = effectiveMacros,
                                        calculatedMacros = calculatedMacros,
                                        isManualOverride = manualMacros != null,
                                        goal = goal
                                    )
                                },
                                healthState    = healthState,
                                onRequestHealthPermission = {
                                    permissionLauncher.launch(HEALTH_CONNECT_PERMISSIONS)
                                },
                                isDevUser = viewModel.isDevUser,
                                isDevToolsRunning = isDevToolsRunning,
                                devToolsMessage = devToolsMessage,
                                onSeedCatalogAndPrograms = { viewModel.seedCatalogAndPrograms() },
                                onPopulateDemoRoutines = { viewModel.populateDemoRoutines() },
                                onOpenOnboarding = onOpenOnboarding,
                                onDismissDevToolsMessage = { viewModel.dismissDevToolsMessage() },
                                promoCodes = promoCodes,
                                onLoadPromoCodes = { viewModel.loadPromoCodes() },
                                onCreatePromoCode = { code, days, max -> viewModel.createPromoCode(code, days, max) },
                                onTogglePromoCode = { code, active -> viewModel.togglePromoCodeActive(code, active) }
                            )
                        }
                    }
                }
            }
        }
    }

    // ── Standard dialogs (shared across tabs) ─────────────────────────────────
    if (showProfileDialog) {
        ProfileSetupDialog(
            currentHeightCm = heightCm,
            currentAge      = age,
            currentIsMale   = isMale,
            onDismiss = { showProfileDialog = false },
            onConfirm = { h, a, m ->
                viewModel.updateProfile(h, a, m)
                showProfileDialog = false
            }
        )
    }
    if (showAddDialog) {
        MetricFormDialog(
            title     = "Nueva medición",
            initial   = null,
            onDismiss = { showAddDialog = false },
            onConfirm = { f ->
                viewModel.addMetric(
                    f.weight, f.fat, f.muscle,
                    f.neck, f.chest, f.waist, f.hip, f.bicep, f.forearm, f.thigh, f.calf
                )
                showAddDialog = false
            }
        )
    }

    if (metricToEdit != null) {
        MetricFormDialog(
            title     = "Editar medición",
            subtitle  = "Medición del ${fmtDate(metricToEdit!!)}",
            initial   = metricToEdit,
            onDismiss = { metricToEdit = null },
            onConfirm = { f ->
                viewModel.updateMetric(
                    metricToEdit!!, f.weight, f.fat, f.muscle,
                    f.neck, f.chest, f.waist, f.hip, f.bicep, f.forearm, f.thigh, f.calf
                )
                metricToEdit = null
            }
        )
    }

    if (metricToDelete != null) {
        AlertDialog(
            onDismissRequest = { metricToDelete = null },
            containerColor = SurfaceModal,
            title = { Text("¿Eliminar medición?", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text  = {
                Text(
                    "Se eliminará la medición del ${fmtDate(metricToDelete!!)}. Esta acción no se puede deshacer.",
                    fontSize = 13.sp,
                    color = TextSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteMetric(metricToDelete!!.id)
                        metricToDelete = null
                    }
                ) { Text("Eliminar", color = Danger) }
            },
            dismissButton = {
                TextButton(onClick = { metricToDelete = null }) { Text("Cancelar", color = TextSecondary) }
            }
        )
    }

    if (showMacroEditDialog) {
        MacroEditDialog(
            current = effectiveMacros,
            onDismiss = { showMacroEditDialog = false },
            onSave = { edited ->
                viewModel.setManualMacros(edited)
                showMacroEditDialog = false
            }
        )
    }

    if (showMacroInfoDialog) {
        MacroInfoDialog(
            goal = goal,
            activityLevel = activityLevel,
            usesLeanMass = bodyAnalysis?.leanMassKg != null,
            isManual = manualMacros != null,
            isSafetyFloorApplied = calculatedMacros.isSafetyFloorApplied,
            isCarbsFloorApplied = calculatedMacros.isCarbsFloorApplied,
            onDismiss = { showMacroInfoDialog = false }
        )
    }

    if (showMacroAnalysisSheet) {
        MacroAnalysisSheet(
            state = macroAnalysisState,
            onOpenPaywall = onOpenPaywall,
            onDismiss = {
                showMacroAnalysisSheet = false
                viewModel.dismissMacroAnalysis()
            }
        )
    }
}

// ── Segmented tab row (Resumen | Medidas | Peso | Config.) ────────────────────

@Composable
private fun MetricsTabRow(selected: MetricsTab, onSelect: (MetricsTab) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.05f))
            .padding(3.dp)
    ) {
        MetricsTab.entries.forEach { tab ->
            val isSelected = tab == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (isSelected) PrimaryDim else Color.Transparent)
                    .clickable { onSelect(tab) }
                    .padding(vertical = 9.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    tab.label,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isSelected) Primary else TextSecondary
                )
            }
        }
    }
}

// ── Region folder header (shared: MEDIDAS regions + CONFIG sections) ─────────
// Delega en SectionHeader para no tener dos tratamientos visuales de "línea de
// sección" compitiendo en la misma pantalla (antes esta usaba una línea recta
// de un solo color mientras SectionHeader usa el motivo rotado con degradado).

@Composable
private fun RegionFolderHeader(name: String) {
    SectionHeader(name)
}

// ── RESUMEN tab ────────────────────────────────────────────────────────────────

@Composable
private fun ResumenTabContent(
    latestMetric: BodyMetric?,
    previousMetric: BodyMetric?,
    isProfileSet: Boolean,
    onProfileClick: () -> Unit,
    onAddClick: () -> Unit,
    compositionProgress: CompositionProgress?,
    goal: String,
    macros: MacroRecommendation,
    onGoalLinkClick: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            if (latestMetric != null) {
                HeroMetricCard(latest = latestMetric, previous = previousMetric, goal = goal)
            } else {
                EmptyStateCard(onAddClick = onAddClick)
            }
        }

        if (!isProfileSet) {
            item { ProfileMissingBanner(onClick = onProfileClick) }
        }

        if (latestMetric != null) {
            item { CompositionStatRow(latest = latestMetric) }
        }

        if (compositionProgress != null) {
            item { CompositionProgressCard(progress = compositionProgress) }
        }

        if (latestMetric != null) {
            item { GoalMacroLinkRow(goal = goal, macros = macros, onClick = onGoalLinkClick) }
        }

        item { Spacer(Modifier.height(8.dp)) }
    }
}

// ── Hero metric card ──────────────────────────────────────────────────────────

@Composable
private fun HeroMetricCard(latest: BodyMetric, previous: BodyMetric?, goal: String) {
    val delta   = if (previous != null) latest.weightKg - previous.weightKg else null
    val deltaUp = (delta ?: 0.0) > 0
    // Subir de peso solo es un retroceso si el objetivo es perder grasa. Con "ganar músculo"
    // esta tarjeta pintaba de rojo justo el resultado que el usuario venía buscando.
    // En mantenimiento no hay dirección buena: cualquier deriva se muestra neutra.
    val weightGoesUp = goal == "muscle"

    GradientHeroCard(
        modifier     = Modifier.fillMaxWidth(),
        cornerRadius = 20.dp,
        padding      = 20.dp
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "ÚLTIMA MEDICIÓN · ${fmtDate(latest)}".uppercase(),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = TextSecondary,
                letterSpacing = 1.sp
            )
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = "%.1f".format(latest.weightKg),
                        style = GymType.metricValue.copy(fontSize = 44.sp, lineHeight = 48.sp),
                        color = TextPrimary
                    )
                    Text(
                        text = " kg",
                        fontSize = 16.sp,
                        color = TextSecondary,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                }
                if (delta != null) {
                    val deltaColor = if (goal == "maintain") TrendFlat
                                     else deltaColor(delta, higherIsBetter = weightGoesUp, neutralThreshold = 0.2)
                    Surface(
                        color = deltaColor.copy(alpha = 0.15f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.padding(bottom = 5.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                if (deltaUp) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                contentDescription = null,
                                tint = deltaColor,
                                modifier = Modifier.size(14.dp)
                            )
                            Text("%.1f kg".format(abs(delta)), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = deltaColor)
                        }
                    }
                }
            }
        }
    }
}

// ── Composition stat row (IMC / Músculo / Grasa) ──────────────────────────────

@Composable
private fun CompositionStatRow(latest: BodyMetric) {
    val imcValue = latest.imc ?: 0.0
    val (imcLabel, imcColor) =
        if (imcValue > 0) imcCategory(imcValue) else ("Sin datos" to TextMuted)
    val musclePct = latest.musclePercentage
    val fatPct    = latest.fatPercentage

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        StatMiniCard(
            modifier = Modifier.weight(1f),
            icon = Icons.Outlined.MonitorWeight,
            value = if (imcValue > 0) "%.1f".format(imcValue) else "—",
            label = imcLabel,
            color = imcColor
        )
        StatMiniCard(
            modifier = Modifier.weight(1f),
            icon = Icons.Filled.FitnessCenter,
            value = if (musclePct != null) "%.1f kg".format(latest.weightKg * musclePct / 100) else "—",
            label = "Músculo",
            color = if (musclePct != null) Primary else TextMuted
        )
        StatMiniCard(
            modifier = Modifier.weight(1f),
            icon = Icons.Outlined.WaterDrop,
            value = if (fatPct != null) "%.1f kg".format(latest.weightKg * fatPct / 100) else "—",
            label = "Grasa",
            color = if (fatPct != null) AmberAccent else TextMuted
        )
    }
}

@Composable
private fun StatMiniCard(modifier: Modifier = Modifier, icon: androidx.compose.ui.graphics.vector.ImageVector, value: String, label: String, color: Color) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = color.copy(alpha = 0.08f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, color.copy(alpha = 0.15f))
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(vertical = 14.dp, horizontal = 4.dp)
        ) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
            Text(value, fontFamily = SpaceGrotesk, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
            Text(label, fontSize = 11.sp, color = color.copy(alpha = 0.9f), fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        }
    }
}

// ── Composition progress card (30 días · músculo vs. grasa) ───────────────────

@Composable
private fun CompositionProgressCard(progress: CompositionProgress) {
    GlassCard(
        modifier       = Modifier.fillMaxWidth(),
        padding        = 16.dp,
        cornerRadius   = 18.dp,
        containerColor = SurfaceElevated,
        borderColor    = GlassBorder
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Progreso de composición",
                    fontFamily = SpaceGrotesk,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                Text("30 días", fontSize = 11.sp, color = TextSecondary)
            }
            Text("Más útil que el peso solo", fontSize = 11.sp, color = TextMuted)

            CompositionDualLineChart(points = progress.points)

            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                CompositionLegendDot(color = Primary, label = "Músculo", deltaKg = progress.muscleDeltaKg)
                CompositionLegendDot(color = Secondary, label = "Grasa", deltaKg = progress.fatDeltaKg)
            }

            if (progress.verdict == CompositionVerdict.RECOMPOSITION) {
                RecompositionBanner()
            }
        }
    }
}

@Composable
private fun CompositionLegendDot(color: Color, label: String, deltaKg: Double) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(color))
        Text(label, fontSize = 11.sp, color = TextSecondary)
        val sign = if (deltaKg >= 0) "+" else ""
        Text("$sign${"%.1f".format(deltaKg)} kg", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = color)
    }
}

@Composable
private fun RecompositionBanner() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(GreenAccent.copy(alpha = 0.08f))
            .border(1.dp, GreenAccent.copy(alpha = 0.2f), RoundedCornerShape(10.dp))
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier.size(28.dp).clip(RoundedCornerShape(8.dp)).background(GreenAccent.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.Check, contentDescription = null, tint = GreenAccent, modifier = Modifier.size(14.dp))
        }
        Column {
            Text("Recomposición corporal", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = GreenAccent)
            Text(
                "Estás ganando músculo y perdiendo grasa a la vez — el peso puede subir, pero es una señal buena.",
                fontSize = 11.sp,
                color = TextSecondary,
                lineHeight = 14.sp
            )
        }
    }
}

@Composable
private fun CompositionDualLineChart(points: List<CompositionPoint>) {
    if (points.size < 2) return

    val muscleVals = points.map { it.muscleKg.toFloat() }
    val fatVals    = points.map { it.fatKg.toFloat() }
    val allVals    = muscleVals + fatVals
    val minV       = allVals.minOrNull() ?: 0f
    val maxV       = allVals.maxOrNull() ?: 1f
    val range      = (maxV - minV).coerceAtLeast(0.5f)

    Canvas(modifier = Modifier.fillMaxWidth().height(56.dp)) {
        val w    = size.width
        val h    = size.height
        val padV = h * 0.14f
        val n    = points.size

        fun toOffsets(vals: List<Float>) = vals.mapIndexed { i, v ->
            Offset(
                x = i * w / (n - 1).toFloat(),
                y = h - padV - ((v - minV) / range * (h - 2 * padV))
            )
        }

        fun drawSeries(pts: List<Offset>, color: Color) {
            val path = Path().apply {
                moveTo(pts.first().x, pts.first().y)
                pts.drop(1).forEach { lineTo(it.x, it.y) }
            }
            drawPath(
                path = path,
                color = color,
                style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            drawCircle(color = color, radius = 3.5.dp.toPx(), center = pts.last())
        }

        drawSeries(toOffsets(muscleVals), Primary)
        drawSeries(toOffsets(fatVals), Secondary)
    }
}

// ── Goal / macro link row (Resumen → Config) ──────────────────────────────────

@Composable
private fun GoalMacroLinkRow(goal: String, macros: MacroRecommendation, onClick: () -> Unit) {
    val goalLabel = when (goal) {
        "muscle" -> "Ganar músculo"
        "cut"    -> "Perder grasa"
        else     -> "Mantenimiento"
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(SurfaceElevated)
            .border(1.dp, GlassBorder, RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier.size(30.dp).clip(RoundedCornerShape(9.dp)).background(PrimaryDim),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Outlined.TrackChanges, contentDescription = null, tint = Primary, modifier = Modifier.size(15.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text("Objetivo: $goalLabel", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
            Text(
                "${macros.proteinG}p · ${macros.carbsG}c · ${macros.fatG}g · ${macros.calories} kcal",
                fontSize = 11.sp, color = TextSecondary
            )
        }
        Icon(Icons.Default.KeyboardArrowRight, contentDescription = null, tint = TextMuted, modifier = Modifier.size(18.dp))
    }
}

// ── Empty state ───────────────────────────────────────────────────────────────

@Composable
private fun EmptyStateCard(onAddClick: () -> Unit) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        padding = 28.dp,
        cornerRadius = 18.dp,
        containerColor = SurfaceElevated,
        borderColor = Primary.copy(alpha = 0.2f)
    ) {
        // fillMaxWidth: sin él la columna se ceñía a su contenido y la tarjeta la dejaba
        // pegada al borde izquierdo (imagen, título y botón corridos del centro).
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // "Anatomía Luminosa": el cuerpo apagado, en reposo — el mismo lenguaje que "sin
            // dato" en el mapa de recuperación del Dashboard, aquí de orientación en vez de
            // estado. Nada encendido a propósito: todavía no hay ninguna medición que mostrar.
            Image(
                painter = painterResource(R.drawable.vacio_metricas),
                contentDescription = null,
                modifier = Modifier
                    .size(112.dp)
                    .clip(RoundedCornerShape(16.dp)),
                contentScale = ContentScale.Crop
            )
            Text("Sin mediciones aún", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Text(
                "Registra tu primera medición para ver tu\nevolución y recomendaciones personalizadas",
                color = TextSecondary,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                lineHeight = 17.sp
            )
            Spacer(Modifier.height(4.dp))
            FilledTonalButton(
                onClick = onAddClick,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = PrimaryDim,
                    contentColor = Primary
                )
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(6.dp))
                Text("Primera medición", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

// ── Profile missing banner ────────────────────────────────────────────────────

@Composable
private fun ProfileMissingBanner(onClick: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().clickable { onClick() },
        color = AmberAccent.copy(alpha = 0.07f),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, AmberAccent.copy(alpha = 0.3f))
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(Icons.Default.Info, contentDescription = null, tint = AmberAccent, modifier = Modifier.size(18.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Configura tu perfil", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = AmberAccent)
                Text("Agrega estatura, edad y sexo para macros exactos", fontSize = 11.sp, color = TextSecondary)
            }
            Icon(Icons.Default.KeyboardArrowRight, contentDescription = null, tint = TextMuted)
        }
    }
}

// ── MEDIDAS tab ────────────────────────────────────────────────────────────────

@Composable
private fun MedidasTabContent(
    latestMetric: BodyMetric?,
    previousMetric: BodyMetric?,
    onAnalysisClick: () -> Unit,
    onAddClick: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        when {
            latestMetric == null -> item { EmptyStateCard(onAddClick = onAddClick) }
            !latestMetric.hasAnyMeasurement() -> item {
                Text(
                    "Aún no registraste medidas con cinta. Edita tu última medición o crea una nueva para agregarlas.",
                    fontSize = 12.sp,
                    color = TextSecondary,
                    lineHeight = 17.sp
                )
            }
            else -> item { MeasurementRegionGroups(latest = latestMetric, previous = previousMetric) }
        }

        item { AnalysisLinkRow(onClick = onAnalysisClick) }
        item { Spacer(Modifier.height(8.dp)) }
    }
}

@Composable
private fun AnalysisLinkRow(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(SurfaceElevated)
            .border(1.dp, GlassBorder, RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier.size(30.dp).clip(RoundedCornerShape(9.dp)).background(PrimaryDim),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Outlined.Straighten, contentDescription = null, tint = Primary, modifier = Modifier.size(15.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text("Análisis de medidas", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
            Text("Ratios, FFMI y proporciones, con una lectura de tus últimas semanas", fontSize = 11.sp, color = TextSecondary)
        }
        Icon(Icons.Default.KeyboardArrowRight, contentDescription = null, tint = TextMuted, modifier = Modifier.size(18.dp))
    }
}

// ── Measurements grouped by region ─────────────────────────────────────────────

private fun BodyMetric.hasAnyMeasurement() =
    neckCm != null || chestCm != null || waistCm != null || hipCm != null ||
    bicepCm != null || forearmCm != null || thighCm != null || calfCm != null

private data class MeasureRegion(val name: String, val items: List<Triple<String, Double?, Double?>>)

@Composable
private fun MeasurementRegionGroups(latest: BodyMetric, previous: BodyMetric?) {
    val regions = remember(latest, previous) {
        listOf(
            MeasureRegion(
                "TORSO", listOf(
                    Triple("Cuello", latest.neckCm, previous?.neckCm),
                    Triple("Pecho", latest.chestCm, previous?.chestCm),
                    Triple("Cintura", latest.waistCm, previous?.waistCm),
                    Triple("Cadera", latest.hipCm, previous?.hipCm)
                )
            ),
            MeasureRegion(
                "BRAZOS", listOf(
                    Triple("Bíceps", latest.bicepCm, previous?.bicepCm),
                    Triple("Antebrazo", latest.forearmCm, previous?.forearmCm)
                )
            ),
            MeasureRegion(
                "PIERNAS", listOf(
                    Triple("Muslo", latest.thighCm, previous?.thighCm),
                    Triple("Pantorrilla", latest.calfCm, previous?.calfCm)
                )
            )
        ).map { region -> region.copy(items = region.items.filter { it.second != null }) }
            .filter { it.items.isNotEmpty() }
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        regions.forEach { region ->
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                RegionFolderHeader(region.name)
                region.items.chunked(2).forEach { pair ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        pair.forEach { (label, value, prev) ->
                            MeasurementChip(modifier = Modifier.weight(1f), label = label, valueCm = value!!, prevCm = prev)
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun MeasurementChip(
    modifier: Modifier,
    label: String,
    valueCm: Double,
    prevCm: Double?
) {
    val delta   = if (prevCm != null) valueCm - prevCm else null
    // En cintura acercarse al objetivo es bajar; en el resto de las circunferencias
    // (pecho, brazo, muslo) es subir. Por debajo de 0,5 cm es ruido de cinta métrica.
    val dColor  = if (delta == null) TrendFlat
                  else deltaColor(delta, higherIsBetter = label != "Cintura", neutralThreshold = 0.5)

    Surface(
        modifier = modifier,
        color    = Color.White.copy(alpha = 0.04f),
        shape    = RoundedCornerShape(10.dp),
        border   = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f))
    ) {
        Column(
            modifier              = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement   = Arrangement.spacedBy(2.dp)
        ) {
            Text(label, fontSize = 11.sp, color = TextSecondary, fontWeight = FontWeight.Medium)
            Row(
                verticalAlignment     = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("%.1f cm".format(valueCm), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                if (delta != null && abs(delta) >= 0.1) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (delta > 0) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                            contentDescription = null,
                            tint     = dColor,
                            modifier = Modifier.size(12.dp)
                        )
                        Text("%.1f".format(abs(delta)), fontSize = 11.sp, color = dColor, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

// ── PESO tab ───────────────────────────────────────────────────────────────────

@Composable
private fun PesoTabContent(
    onAddClick: () -> Unit,
    metrics: List<BodyMetric>,
    onEdit: (BodyMetric) -> Unit,
    onDelete: (BodyMetric) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        when {
            metrics.size >= 2 -> item { WeightChartCard(metrics = metrics) }
            // Antes: una línea de texto sobre una pantalla negra.
            metrics.isEmpty()  -> item { EmptyStateCard(onAddClick = onAddClick) }
            else -> item {
                Text("Registra al menos 2 mediciones para ver la evolución.", fontSize = 12.sp, color = TextSecondary)
            }
        }

        if (metrics.isNotEmpty()) {
            item { SectionHeader("HISTORIAL") }
            items(metrics) { metric ->
                val idx  = metrics.indexOf(metric)
                val prev = metrics.getOrNull(idx + 1)
                MetricHistoryItem(
                    metric         = metric,
                    previousMetric = prev,
                    onEdit         = onEdit,
                    onDelete       = onDelete
                )
            }
        }

        item { Spacer(Modifier.height(8.dp)) }
    }
}

// ── Weight chart ──────────────────────────────────────────────────────────────

@Composable
private fun WeightChartCard(metrics: List<BodyMetric>) {
    val chartPoints = metrics.take(8).reversed()
    val weights     = chartPoints.map { it.weightKg }
    val minW        = weights.minOrNull() ?: 0.0
    val maxW        = weights.maxOrNull() ?: 100.0

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        padding = 16.dp,
        cornerRadius = 18.dp,
        containerColor = SurfaceElevated,
        borderColor = Primary.copy(alpha = 0.18f)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Mín  ${"%.1f".format(minW)} kg", fontSize = 11.sp, color = GreenAccent)
                Text("Máx  ${"%.1f".format(maxW)} kg", fontSize = 11.sp, color = AmberAccent)
            }
            WeightLineChart(chartPoints = chartPoints)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                val n = chartPoints.size
                chartPoints.forEachIndexed { i, metric ->
                    val showLabel = i == 0 || i == n - 1 || (n > 4 && i == n / 2)
                    if (showLabel) {
                        Text(fmtDate(metric), fontSize = 11.sp, color = TextMuted)
                    }
                }
            }
        }
    }
}

@Composable
private fun WeightLineChart(chartPoints: List<BodyMetric>) {
    if (chartPoints.size < 2) return

    val weights = chartPoints.map { it.weightKg.toFloat() }
    val minW    = weights.minOrNull() ?: 0f
    val maxW    = weights.maxOrNull() ?: 1f
    val range   = (maxW - minW).coerceAtLeast(0.5f)

    Canvas(modifier = Modifier.fillMaxWidth().height(100.dp)) {
        val w    = size.width
        val h    = size.height
        val padV = h * 0.12f
        val n    = weights.size

        val points = weights.mapIndexed { i, weight ->
            Offset(
                x = i * w / (n - 1).toFloat(),
                y = h - padV - ((weight - minW) / range * (h - 2 * padV))
            )
        }

        val fillPath = Path().apply {
            moveTo(points.first().x, h)
            points.forEach { lineTo(it.x, it.y) }
            lineTo(points.last().x, h)
            close()
        }
        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(Primary.copy(alpha = 0.25f), Color.Transparent),
                startY = 0f, endY = h
            )
        )

        val linePath = Path().apply {
            moveTo(points.first().x, points.first().y)
            points.drop(1).forEach { lineTo(it.x, it.y) }
        }
        drawPath(
            path = linePath,
            color = Primary,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        points.forEach { pt ->
            drawCircle(color = Primary, radius = 3.5.dp.toPx(), center = pt)
            drawCircle(color = SurfaceElevated, radius = 1.8.dp.toPx(), center = pt)
        }
    }
}

// ── History item ──────────────────────────────────────────────────────────────

@Composable
private fun MetricHistoryItem(
    metric: BodyMetric,
    previousMetric: BodyMetric?,
    onEdit: (BodyMetric) -> Unit,
    onDelete: (BodyMetric) -> Unit
) {
    val delta    = if (previousMetric != null) metric.weightKg - previousMetric.weightKg else null
    var showMenu by remember { mutableStateOf(false) }

    // Compact badge list of recorded measurements
    val measureBadges = buildList {
        metric.waistCm?.let   { add("Cin. ${"%.0f".format(it)} cm") }
        metric.bicepCm?.let   { add("Bíc. ${"%.0f".format(it)} cm") }
        metric.thighCm?.let   { add("Mus. ${"%.0f".format(it)} cm") }
        metric.chestCm?.let   { add("Pec. ${"%.0f".format(it)} cm") }
    }

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        padding = 12.dp,
        cornerRadius = 14.dp,
        containerColor = Surface,
        borderColor = GlassBorder
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(color = PrimaryDim, shape = RoundedCornerShape(7.dp)) {
                        Text(
                            text = fmtDate(metric),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Primary,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                        )
                    }
                    Text("%.1f kg".format(metric.weightKg), fontFamily = SpaceGrotesk, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                    if (metric.fatPercentage != null) {
                        Text("%.0f%% grasa".format(metric.fatPercentage), fontSize = 11.sp, color = TextSecondary)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (delta != null) {
                        val positive = delta > 0
                        // El historial es un registro, no un veredicto: la flecha ya dice la
                        // dirección. Pintar de verde o rojo cada pesaje pasado obligaba a juzgar
                        // sin saber qué objetivo tenía el usuario ese día.
                        val dColor   = TrendFlat
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                if (positive) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                contentDescription = null,
                                tint = dColor,
                                modifier = Modifier.size(14.dp)
                            )
                            Text("%.1f".format(abs(delta)), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = dColor)
                        }
                    }
                    Box {
                        IconButton(
                            onClick = { showMenu = true },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                Icons.Default.MoreVert,
                                contentDescription = "Opciones",
                                tint = TextMuted,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        DropdownMenu(
                            expanded = showMenu,
                            onDismissRequest = { showMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Editar") },
                                leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                                onClick = { showMenu = false; onEdit(metric) }
                            )
                            DropdownMenuItem(
                                text = { Text("Eliminar", color = Danger) },
                                leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = Danger) },
                                onClick = { showMenu = false; onDelete(metric) }
                            )
                        }
                    }
                }
            }
            // Measurement badges row
            if (measureBadges.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    measureBadges.forEach { badge ->
                        Surface(
                            color  = Primary.copy(alpha = 0.07f),
                            shape  = RoundedCornerShape(5.dp),
                            border = BorderStroke(0.5.dp, Primary.copy(alpha = 0.2f))
                        ) {
                            Text(
                                badge,
                                fontSize = 11.sp,
                                color    = Primary.copy(alpha = 0.8f),
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

// ── CONFIG tab ─────────────────────────────────────────────────────────────────

@Composable
private fun ConfigTabContent(
    isPro: Boolean,
    proExpiresAtLabel: String?,
    aiQuotaRemaining: Int?,
    onOpenPaywall: () -> Unit,
    heightCm: Int,
    age: Int,
    isMale: Boolean,
    goal: String,
    calculatedMacros: MacroRecommendation,
    manualMacros: MacroRecommendation?,
    onProfileClick: () -> Unit,
    onGoalSelect: (String) -> Unit,
    onEditMacros: () -> Unit,
    onClearManualMacros: () -> Unit,
    onShowMacroInfo: () -> Unit,
    onAnalyzeConsistency: () -> Unit,
    healthState: HealthUiState,
    onRequestHealthPermission: () -> Unit,
    isDevUser: Boolean,
    isDevToolsRunning: Boolean,
    devToolsMessage: String?,
    onSeedCatalogAndPrograms: () -> Unit,
    onPopulateDemoRoutines: () -> Unit,
    onOpenOnboarding: () -> Unit,
    onDismissDevToolsMessage: () -> Unit,
    promoCodes: List<com.gcordero.gymtracker.domain.model.PromoCodeInfo> = emptyList(),
    onLoadPromoCodes: () -> Unit = {},
    onCreatePromoCode: (String, Long, Long) -> Unit = { _, _, _ -> },
    onTogglePromoCode: (String, Boolean) -> Unit = { _, _ -> }
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Roadmap §3: lo primero que se ve en Config — el usuario preguntó por esta tarjeta acá,
        // no enterrada dentro de "Análisis" (Medidas → Análisis de medidas).
        item {
            AccountPlanCard(
                isPro = isPro,
                expiresAtLabel = proExpiresAtLabel,
                aiQuotaRemaining = aiQuotaRemaining,
                onClick = onOpenPaywall
            )
        }
        item { Spacer(Modifier.height(2.dp)) }

        item { RegionFolderHeader("PERFIL") }
        item {
            SettingsRow(
                label = "Estatura",
                value = if (heightCm > 0) "$heightCm cm" else "No configurado",
                onClick = onProfileClick
            )
        }
        item {
            SettingsRow(
                label = "Edad",
                value = if (age > 0) "$age años" else "No configurado",
                onClick = onProfileClick
            )
        }
        item {
            SettingsRow(
                label = "Sexo",
                value = if (isMale) "Masculino" else "Femenino",
                onClick = onProfileClick
            )
        }

        item { Spacer(Modifier.height(6.dp)) }
        item { RegionFolderHeader("OBJETIVO Y MACROS") }
        item {
            GoalAndMacrosSection(
                goal = goal,
                onGoalSelect = onGoalSelect,
                calculatedMacros = calculatedMacros,
                manualMacros = manualMacros,
                onEditMacros = onEditMacros,
                onClearManualMacros = onClearManualMacros,
                onInfoClick = onShowMacroInfo,
                onAnalyzeClick = onAnalyzeConsistency
            )
        }

        if (healthState !is HealthUiState.NotSupported) {
            item { Spacer(Modifier.height(6.dp)) }
            item { RegionFolderHeader("INTEGRACIONES") }
            item {
                DailyActivityCard(state = healthState, onRequestPermission = onRequestHealthPermission)
            }
        }

        item { Spacer(Modifier.height(6.dp)) }
        item { RegionFolderHeader("ENTRENAMIENTO") }
        item { AlarmToneRow() }

        if (isDevUser) {
            item { Spacer(Modifier.height(6.dp)) }
            item { RegionFolderHeader("HERRAMIENTAS DE DESARROLLO") }
            item {
                DevToolsSection(
                    isRunning = isDevToolsRunning,
                    message = devToolsMessage,
                    onSeedCatalogAndPrograms = onSeedCatalogAndPrograms,
                    onPopulateDemoRoutines = onPopulateDemoRoutines,
                    onOpenOnboarding = onOpenOnboarding,
                    onDismissMessage = onDismissDevToolsMessage,
                    promoCodes = promoCodes,
                    onLoadPromoCodes = onLoadPromoCodes,
                    onCreatePromoCode = onCreatePromoCode,
                    onTogglePromoCode = onTogglePromoCode
                )
            }
        }

        item { Spacer(Modifier.height(6.dp)) }
        item { RegionFolderHeader("CUENTA") }
        item { SignOutRow() }

        item { Spacer(Modifier.height(8.dp)) }
    }
}

// ── Tarjeta de plan (roadmap §3, Fase D) ────────────────────────────────────────
// Antes el único punto de acceso al paywall vivía enterrado dentro de Medidas → "Análisis de
// medidas" (ProEntryCard, más abajo) — el usuario la buscó donde cualquier app pone el estado
// de suscripción (Perfil → Config) y no estaba ahí. Esta es esa tarjeta: siempre lo primero que
// se ve en Config, con tratamiento visual muy distinto entre Free (neutra) y Pro (dorada, con
// brillo animado) para que la categoría actual se entienda de un vistazo.

@Composable
private fun AccountPlanCard(
    isPro: Boolean,
    expiresAtLabel: String?,
    aiQuotaRemaining: Int?,
    onClick: () -> Unit
) {
    if (isPro) ProPlanCard(expiresAtLabel = expiresAtLabel, onClick = onClick)
    else FreePlanCard(aiQuotaRemaining = aiQuotaRemaining, onClick = onClick)
}

@Composable
private fun ProPlanCard(expiresAtLabel: String?, onClick: () -> Unit) {
    // Brillo diagonal en loop, tipo "shine" de una tarjeta premium (Spotify Premium, Duolingo
    // Super, YouTube Premium usan variantes del mismo recurso) — comunica "esto es especial",
    // no un estado de carga.
    val shimmer = rememberInfiniteTransition(label = "proShimmer")
    val shimmerProgress by shimmer.animateFloat(
        initialValue = -0.4f,
        targetValue = 1.4f,
        animationSpec = infiniteRepeatable(
            animation = tween(2600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "proShimmerProgress"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Brush.linearGradient(listOf(PrimaryVariant, Primary, AmberAccent)))
            .drawWithContent {
                drawContent()
                val bandWidth = size.width * 0.28f
                val x = size.width * shimmerProgress
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.28f), Color.Transparent),
                        start = Offset(x - bandWidth, 0f),
                        end = Offset(x + bandWidth, size.height)
                    )
                )
            }
            .clickable(onClick = onClick)
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                modifier = Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(Color.White.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.WorkspacePremium, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("TU PLAN", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White.copy(alpha = 0.75f))
                    Box(
                        modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(Color.White.copy(alpha = 0.22f))
                            .padding(horizontal = 6.dp, vertical = 1.dp)
                    ) {
                        Text("PRO", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
                Text(
                    if (expiresAtLabel != null) "Análisis IA sin límite · vence el $expiresAtLabel"
                    else "Análisis IA sin límite mensual",
                    fontSize = 12.sp, color = Color.White, fontWeight = FontWeight.Bold
                )
            }
            Icon(Icons.Default.KeyboardArrowRight, contentDescription = null, tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun FreePlanCard(aiQuotaRemaining: Int?, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(SurfaceElevated)
            .border(1.dp, GlassBorder, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(PrimaryDim),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Outlined.WorkspacePremium, contentDescription = null, tint = Primary, modifier = Modifier.size(22.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("TU PLAN", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = TextMuted)
                Box(
                    modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(TextMuted.copy(alpha = 0.15f))
                        .padding(horizontal = 6.dp, vertical = 1.dp)
                ) {
                    Text("FREE", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = TextSecondary)
                }
            }
            Text(
                if (aiQuotaRemaining != null)
                    "Te queda${if (aiQuotaRemaining == 1) "" else "n"} $aiQuotaRemaining de ${com.gcordero.gymtracker.data.repository.AiUsageRepository.MONTHLY_FREE_LIMIT} análisis IA este mes"
                else "5 análisis IA gratis cada mes",
                fontSize = 12.sp, color = TextPrimary, fontWeight = FontWeight.Bold
            )
            Text("Mejora a Pro para análisis sin límite", fontSize = 11.sp, color = TextSecondary)
        }
        Icon(Icons.Default.KeyboardArrowRight, contentDescription = null, tint = TextMuted, modifier = Modifier.size(20.dp))
    }
}

// ── Herramientas de desarrollo (solo cuenta de Gerson) ─────────────────────────

@Composable
private fun DevToolsSection(
    isRunning: Boolean,
    message: String?,
    onSeedCatalogAndPrograms: () -> Unit,
    onPopulateDemoRoutines: () -> Unit,
    onOpenOnboarding: () -> Unit,
    onDismissMessage: () -> Unit,
    promoCodes: List<com.gcordero.gymtracker.domain.model.PromoCodeInfo> = emptyList(),
    onLoadPromoCodes: () -> Unit = {},
    onCreatePromoCode: (String, Long, Long) -> Unit = { _, _, _ -> },
    onTogglePromoCode: (String, Boolean) -> Unit = { _, _ -> }
) {
    var showDemoConfirm by remember { mutableStateOf(false) }
    var showCreatePromoDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { onLoadPromoCodes() }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        DevToolButton(
            label = "Poblar catálogo y programas curados",
            description = "Crea exercise_catalog/ y program_templates/ en Firestore si están vacíos.",
            enabled = !isRunning,
            onClick = onSeedCatalogAndPrograms
        )
        DevToolButton(
            label = "Cargar rutinas demo (PDF)",
            description = "Reemplaza tus rutinas actuales por las 5 del PDF. No se puede deshacer.",
            enabled = !isRunning,
            isDestructive = true,
            onClick = { showDemoConfirm = true }
        )
        DevToolButton(
            label = "Ver el onboarding otra vez",
            description = "Abre el flujo de bienvenida sobre la pantalla actual, sin borrar tu perfil. " +
                "Sal con Atrás para revisarlo sin consecuencias — si lo terminas, se crean las rutinas " +
                "del plan que elijas (usa \"Empezar desde cero\" para no duplicar).",
            enabled = !isRunning,
            onClick = onOpenOnboarding
        )
        DevToolButton(
            label = "Generar código de promo",
            description = "Crea un código de acceso Pro para repartir a testers (maqueta de pago sin Play Console).",
            enabled = !isRunning,
            onClick = { showCreatePromoDialog = true }
        )
        if (promoCodes.isNotEmpty()) {
            PromoCodesList(codes = promoCodes, onToggleActive = onTogglePromoCode)
        }
        if (isRunning) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = Primary)
                Text("Ejecutando…", fontSize = 12.sp, color = TextSecondary)
            }
        }
    }

    if (showDemoConfirm) {
        AlertDialog(
            onDismissRequest = { showDemoConfirm = false },
            containerColor = SurfaceModal,
            title = { Text("¿Cargar rutinas demo?", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Esto borra tus rutinas y ejercicios actuales y los reemplaza por las 5 rutinas del PDF. Esta acción no se puede deshacer.",
                    fontSize = 13.sp,
                    color = TextSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = { showDemoConfirm = false; onPopulateDemoRoutines() }) {
                    Text("Cargar", color = Danger, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDemoConfirm = false }) { Text("Cancelar", color = TextSecondary) }
            }
        )
    }

    if (showCreatePromoDialog) {
        CreatePromoCodeDialog(
            onCreate = { code, days, max ->
                showCreatePromoDialog = false
                onCreatePromoCode(code, days, max)
            },
            onDismiss = { showCreatePromoDialog = false }
        )
    }

    if (message != null) {
        AlertDialog(
            onDismissRequest = onDismissMessage,
            containerColor = SurfaceModal,
            title = { Text("Herramientas de desarrollo", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                androidx.compose.foundation.text.selection.SelectionContainer {
                    Text(message, fontSize = 13.sp, color = TextSecondary)
                }
            },
            confirmButton = {
                TextButton(onClick = onDismissMessage) { Text("Ok", color = Primary, fontWeight = FontWeight.SemiBold) }
            }
        )
    }
}

@Composable
private fun PromoCodesList(
    codes: List<com.gcordero.gymtracker.domain.model.PromoCodeInfo>,
    onToggleActive: (String, Boolean) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(SurfaceElevated)
            .border(1.dp, GlassBorder, RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("CÓDIGOS DE PROMO", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = TextMuted)
        codes.forEach { info ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(info.code, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                    Text(
                        "${info.usageLabel} · ${info.durationDays}d" + if (!info.active) " · inactivo" else "",
                        fontSize = 11.sp,
                        color = if (info.active) TextSecondary else TextMuted
                    )
                }
                androidx.compose.material3.Switch(
                    checked = info.active,
                    onCheckedChange = { onToggleActive(info.code, it) }
                )
            }
        }
    }
}

@Composable
private fun CreatePromoCodeDialog(
    onCreate: (code: String, durationDays: Long, maxRedemptions: Long) -> Unit,
    onDismiss: () -> Unit
) {
    var code by remember { mutableStateOf(randomPromoCode()) }
    var durationDaysText by remember { mutableStateOf("30") }
    var maxRedemptionsText by remember { mutableStateOf("1") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceModal,
        title = { Text("Generar código de promo", color = TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                androidx.compose.material3.OutlinedTextField(
                    value = code,
                    onValueChange = { code = it.uppercase() },
                    label = { Text("Código") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                androidx.compose.material3.OutlinedTextField(
                    value = durationDaysText,
                    onValueChange = { durationDaysText = it.filter(Char::isDigit) },
                    label = { Text("Duración del acceso (días)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                androidx.compose.material3.OutlinedTextField(
                    value = maxRedemptionsText,
                    onValueChange = { maxRedemptionsText = it.filter(Char::isDigit) },
                    label = { Text("Máximo de usos (0 = ilimitado)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onCreate(code, durationDaysText.toLongOrNull() ?: 30L, maxRedemptionsText.toLongOrNull() ?: 0L)
            }) { Text("Crear", color = Primary, fontWeight = FontWeight.SemiBold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar", color = TextSecondary) }
        }
    )
}

private fun randomPromoCode(): String {
    val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789" // sin 0/O/1/I, se prestan a confusión al leerlos en voz alta
    return "BETA" + (1..4).map { chars.random() }.joinToString("")
}

@Composable
private fun DevToolButton(
    label: String,
    description: String,
    enabled: Boolean,
    isDestructive: Boolean = false,
    onClick: () -> Unit
) {
    val accent = if (isDestructive) Danger else Primary
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(SurfaceElevated)
            .border(1.dp, accent.copy(alpha = 0.18f), RoundedCornerShape(14.dp))
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = accent)
        Text(description, fontSize = 11.sp, color = TextMuted, lineHeight = 15.sp)
    }
}

// ── Cuenta / cerrar sesión ─────────────────────────────────────────────────────

@Composable
private fun SignOutRow() {
    var showDialog by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(SurfaceElevated)
            .border(1.dp, Danger.copy(alpha = 0.18f), RoundedCornerShape(14.dp))
            .clickable { showDialog = true }
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(Icons.Default.Logout, contentDescription = null, tint = Danger, modifier = Modifier.size(18.dp))
        Text("Cerrar sesión", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Danger, modifier = Modifier.weight(1f))
    }

    if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            containerColor = SurfaceModal,
            title = { Text("Cerrar sesión", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text  = { Text("¿Estás seguro de que quieres cerrar sesión?", color = TextSecondary) },
            confirmButton = {
                TextButton(onClick = {
                    showDialog = false
                    com.google.firebase.auth.FirebaseAuth.getInstance().signOut()
                }) {
                    Text("Cerrar sesión", color = Danger, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDialog = false }) { Text("Cancelar", color = TextSecondary) }
            }
        )
    }
}

// ── Tono de la alarma de descanso ──────────────────────────────────────────────

@Composable
private fun AlarmToneRow() {
    val context = LocalContext.current
    var toneName by remember { mutableStateOf(RestAlarmPreferences.getToneName(context)) }

    val pickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val uri = if (Build.VERSION.SDK_INT >= 33) {
            result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
        }
        RestAlarmPreferences.setToneUri(context, uri)
        toneName = RestAlarmPreferences.getToneName(context)
    }

    SettingsRow(
        label = "Tono de alarma de descanso",
        value = toneName,
        onClick = {
            val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
                putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Tono de alarma de descanso")
                putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, RestAlarmPreferences.getToneUri(context))
                putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
            }
            pickerLauncher.launch(intent)
        }
    )
}

@Composable
private fun SettingsRow(label: String, value: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(SurfaceElevated)
            .border(1.dp, GlassBorder, RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, fontSize = 11.sp, color = TextSecondary)
            Text(value, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
        }
        Icon(Icons.Default.KeyboardArrowRight, contentDescription = null, tint = TextMuted, modifier = Modifier.size(16.dp))
    }
}

// ── Goal selector ─────────────────────────────────────────────────────────────

@Composable
private fun GoalSelector(selected: String, onSelect: (String) -> Unit) {
    val goals = listOf(
        Triple("muscle",   Icons.Filled.FitnessCenter, "Ganar\nmúsculo"),
        Triple("maintain", Icons.Outlined.Balance,       "Mantener\npeso"),
        Triple("cut",      Icons.Outlined.LocalFireDepartment, "Perder\ngrasa")
    )
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        goals.forEach { (id, icon, label) ->
            val isSelected = selected == id
            Surface(
                modifier = Modifier.weight(1f).clickable { onSelect(id) },
                color  = if (isSelected) PrimaryDim else Color.White.copy(alpha = 0.04f),
                shape  = RoundedCornerShape(10.dp),
                border = BorderStroke(
                    width = if (isSelected) 1.5.dp else 1.dp,
                    color = if (isSelected) Primary else Color.White.copy(alpha = 0.1f)
                )
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp)
                ) {
                    Icon(
                        icon,
                        contentDescription = null,
                        tint = if (isSelected) Primary else TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = label,
                        fontSize = 11.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        color = if (isSelected) Primary else TextSecondary,
                        textAlign = TextAlign.Center,
                        lineHeight = 13.sp
                    )
                }
            }
        }
    }
}

// ── Macros row ────────────────────────────────────────────────────────────────
// Un solo contenedor plano con separadores finos en vez de 4 tarjetas con borde
// de color — son datos de solo lectura, no botones, y no deben leerse como tal.

@Composable
private fun MacrosRow(macros: MacroRecommendation) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = SurfaceElevated,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, GlassBorder)
    ) {
        Row(modifier = Modifier.padding(vertical = 12.dp)) {
            MacroStat(Modifier.weight(1f), Icons.Outlined.SetMeal,           "${macros.proteinG}g", "Proteína", PrimaryLight)
            MacroDivider()
            MacroStat(Modifier.weight(1f), Icons.Outlined.Grain,             "${macros.carbsG}g",   "Carbos",   AmberAccent)
            MacroDivider()
            MacroStat(Modifier.weight(1f), Icons.Outlined.WaterDrop,         "${macros.fatG}g",     "Grasas",   GreenAccent)
            MacroDivider()
            MacroStat(Modifier.weight(1f), Icons.Outlined.LocalFireDepartment, "${macros.calories}", "kcal/día", Primary)
        }
    }
}

@Composable
private fun MacroDivider() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .fillMaxHeight()
            .background(GlassBorder)
    )
}

@Composable
private fun MacroStat(modifier: Modifier, icon: androidx.compose.ui.graphics.vector.ImageVector, value: String, label: String, color: Color) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
        Text(value, fontFamily = SpaceGrotesk, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = TextPrimary, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        Text(label, fontSize = 11.sp, color = TextSecondary, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
}

// ── Objetivo + Macros (sección fusionada: van unidas, un objetivo define las macros) ──

@Composable
private fun GoalAndMacrosSection(
    goal: String,
    onGoalSelect: (String) -> Unit,
    calculatedMacros: MacroRecommendation,
    manualMacros: MacroRecommendation?,
    onEditMacros: () -> Unit,
    onClearManualMacros: () -> Unit,
    onInfoClick: () -> Unit,
    onAnalyzeClick: () -> Unit
) {
    val isManual = manualMacros != null
    val effectiveMacros = manualMacros ?: calculatedMacros

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        GoalSelector(selected = goal, onSelect = onGoalSelect)

        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                if (isManual) "MACROS PERSONALIZADAS" else "MACROS RECOMENDADAS",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = TextMuted,
                letterSpacing = 1.sp,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onInfoClick, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Outlined.Info, contentDescription = "Cómo se calculan las macros", tint = TextSecondary, modifier = Modifier.size(16.dp))
            }
            IconButton(onClick = onEditMacros, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Filled.Edit, contentDescription = "Editar macros", tint = TextSecondary, modifier = Modifier.size(15.dp))
            }
        }

        MacrosRow(macros = effectiveMacros)

        if (isManual) {
            Row(
                modifier = Modifier.fillMaxWidth().clickable { onClearManualMacros() },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Filled.Warning, contentDescription = null, tint = AmberAccent, modifier = Modifier.size(13.dp))
                Text(
                    "Editado manualmente · Restablecer al cálculo automático",
                    fontSize = 11.sp,
                    color = AmberAccent,
                    fontWeight = FontWeight.SemiBold
                )
            }
        } else {
            if (calculatedMacros.isSafetyFloorApplied) {
                MacroInlineNote("Se aplicó un piso de seguridad calórica mínimo para tu perfil — el déficit teórico resultaba demasiado agresivo.")
            }
            if (calculatedMacros.isCarbsFloorApplied) {
                MacroInlineNote("Los carbohidratos se ajustaron a un mínimo funcional; proteína y grasa ya ocupaban casi todo el objetivo calórico.")
            }
        }

        OutlinedButton(
            onClick = onAnalyzeClick,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = Primary),
            border = BorderStroke(1.dp, Primary.copy(alpha = 0.4f)),
            shape = RoundedCornerShape(10.dp)
        ) {
            Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(6.dp))
            Text("¿Qué tan parejos fueron mis datos?", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun MacroInlineNote(text: String) {
    Text(text, fontSize = 11.sp, color = TextMuted, lineHeight = 13.sp, modifier = Modifier.padding(horizontal = 2.dp))
}

// ── Editar macros manualmente ──────────────────────────────────────────────────

@Composable
private fun MacroEditDialog(
    current: MacroRecommendation,
    onDismiss: () -> Unit,
    onSave: (MacroRecommendation) -> Unit
) {
    var calories by remember { mutableStateOf(current.calories.toString()) }
    var protein  by remember { mutableStateOf(current.proteinG.toString()) }
    var carbs    by remember { mutableStateOf(current.carbsG.toString()) }
    var fat      by remember { mutableStateOf(current.fatG.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceModal,
        title = { Text("Editar macros manualmente", color = TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(AmberAccent.copy(alpha = 0.12f))
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.Warning, contentDescription = null, tint = AmberAccent, modifier = Modifier.size(16.dp))
                    Text(
                        "Solo cambia esto si tienes una recomendación real de un profesional (nutricionista o médico) más ajustada que la calculada por la app. Un valor mal ajustado puede ser menos seguro que el cálculo automático.",
                        fontSize = 11.sp,
                        color = TextSecondary,
                        lineHeight = 15.sp
                    )
                }
                OutlinedTextField(
                    value = calories,
                    onValueChange = { calories = it },
                    label = { Text("Calorías (kcal)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    colors = dialogFieldColors()
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = protein,
                        onValueChange = { protein = it },
                        label = { Text("Proteína (g)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        colors = dialogFieldColors()
                    )
                    OutlinedTextField(
                        value = carbs,
                        onValueChange = { carbs = it },
                        label = { Text("Carbos (g)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        colors = dialogFieldColors()
                    )
                }
                OutlinedTextField(
                    value = fat,
                    onValueChange = { fat = it },
                    label = { Text("Grasas (g)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    colors = dialogFieldColors()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cal = calories.toIntOrNull()
                    val p = protein.toIntOrNull()
                    val c = carbs.toIntOrNull()
                    val f = fat.toIntOrNull()
                    if (cal != null && cal > 0 && p != null && c != null && f != null) {
                        onSave(MacroRecommendation(proteinG = p, carbsG = c, fatG = f, calories = cal))
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Primary)
            ) { Text("Guardar", color = Color.White, fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar", color = TextSecondary) }
        }
    )
}

// ── "¿Cómo se calculan tus macros?" ────────────────────────────────────────────

@Composable
private fun MacroInfoDialog(
    goal: String,
    activityLevel: ActivityLevel,
    usesLeanMass: Boolean,
    isManual: Boolean,
    isSafetyFloorApplied: Boolean,
    isCarbsFloorApplied: Boolean,
    onDismiss: () -> Unit
) {
    val goalLabel = when (goal) {
        "muscle" -> "ganar músculo"
        "cut"    -> "perder grasa"
        else     -> "mantenimiento"
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceModal,
        title = { Text("¿Cómo se calculan tus macros?", color = TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (isManual) {
                    Text(
                        "Ahora mismo estás usando macros que editaste tú manualmente. Esto es lo que la app habría calculado automáticamente en tu caso:",
                        fontSize = 12.sp,
                        color = TextSecondary,
                        lineHeight = 16.sp
                    )
                }
                MacroInfoBullet(
                    "Metabolismo basal (BMR)",
                    if (usesLeanMass)
                        "Fórmula Katch-McArdle, usando tu masa magra estimada (más precisa que fórmulas genéricas en personas que entrenan fuerza)."
                    else
                        "Fórmula Mifflin-St Jeor (peso, estatura, edad, sexo). Se usará Katch-McArdle automáticamente en cuanto registres cuello, cintura (y cadera) para estimar tu % de grasa."
                )
                MacroInfoBullet(
                    "Nivel de actividad",
                    "${activityLevel.label}, inferido de tu frecuencia real de entrenamiento en las últimas 4 semanas — no un valor fijo para todos."
                )
                MacroInfoBullet(
                    "Objetivo: $goalLabel",
                    when (goal) {
                        "cut" -> "Déficit calculado como ~0.6% de tu peso corporal por semana (no un número fijo de calorías), para minimizar la pérdida de masa magra."
                        "muscle" -> "Superávit calculado como ~0.35% de tu peso corporal por semana, para minimizar la ganancia de grasa."
                        else -> "Calorías de mantenimiento, sin déficit ni superávit."
                    }
                )
                MacroInfoBullet(
                    "Proteína",
                    if (usesLeanMass) "Calculada sobre tu masa magra estimada, no tu peso total — más precisa si tienes un % de grasa alto."
                    else "Calculada sobre tu peso corporal total."
                )
                MacroInfoBullet("Grasas", "Mínimo de 0.8 g por kg de peso corporal (salud hormonal), usando 25% de las calorías totales como referencia central.")
                MacroInfoBullet("Carbohidratos", "El resto de las calorías, con un piso mínimo de 100 g/día para sostener rendimiento y recuperación.")
                if (isSafetyFloorApplied) {
                    MacroInfoBullet(
                        "Piso de seguridad activado",
                        "Tu objetivo teórico era muy bajo, así que se ajustó a un mínimo seguro (1200 kcal en mujeres / 1500 kcal en hombres, nunca por debajo del 80% de tu BMR)."
                    )
                }
                if (isCarbsFloorApplied) {
                    MacroInfoBullet(
                        "Piso de carbohidratos activado",
                        "Proteína y grasa ya ocupaban casi todo tu objetivo calórico, así que los carbohidratos se ajustaron a un mínimo funcional."
                    )
                }
                Text(
                    "Esto es una estimación inicial, no una indicación médica. Ajústala según cómo evolucione tu peso real en 2-3 semanas, y consulta a un/a nutricionista si tienes una condición médica, estás embarazada, en lactancia, o eres menor de edad.",
                    fontSize = 11.sp,
                    color = TextMuted,
                    lineHeight = 14.sp
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Entendido", color = Primary, fontWeight = FontWeight.SemiBold) }
        }
    )
}

@Composable
private fun MacroInfoBullet(title: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
        Text(body, fontSize = 12.sp, color = TextSecondary, lineHeight = 15.sp)
    }
}

// ── Análisis de consistencia de macros (bottom sheet) ─────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MacroAnalysisSheet(
    state: MacroAnalysisState,
    onOpenPaywall: () -> Unit,
    onDismiss: () -> Unit
) {
    // Momento "llegaste al límite de IA de este mes" (ver AiQuotaBlock.kt) — cuando aplica,
    // el título de "Análisis de consistencia" se reemplaza: anunciar un análisis para luego
    // decir que no va a haber ninguno es la incoherencia que más se notaba en la versión anterior.
    val quotaInfo = (state as? MacroAnalysisState.Error)?.quotaInfo

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = SurfaceModal
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                if (quotaInfo != null) "Cuota de análisis IA" else "Análisis de consistencia",
                fontSize = 16.sp, fontWeight = FontWeight.Bold, color = TextPrimary
            )
            when (state) {
                is MacroAnalysisState.Loading, MacroAnalysisState.Idle -> {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(color = Primary, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Text(
                            "Revisando tu historial de entrenamiento, peso y registro nutricional…",
                            fontSize = 13.sp,
                            color = TextSecondary
                        )
                    }
                }
                is MacroAnalysisState.Error -> {
                    if (quotaInfo != null) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(SurfaceElevated)
                                .aiQuotaBorder(18.dp)
                                .padding(16.dp)
                        ) {
                            AiQuotaLimitContent(
                                used = quotaInfo.used,
                                limit = quotaInfo.limit,
                                resetDateLabel = quotaInfo.resetDateLabel
                            )
                        }
                    } else {
                        Text(state.message, fontSize = 13.sp, color = Danger)
                    }
                }
                is MacroAnalysisState.Success -> {
                    val (bgColor, dotColor, label) = when (state.result.severity) {
                        "rojo"     -> Triple(Danger.copy(alpha = 0.12f), Danger, "Vale la pena revisarlo pronto")
                        "naranja"  -> Triple(AmberAccent.copy(alpha = 0.14f), AmberAccent, "Algo que vale la pena mirar")
                        "amarillo" -> Triple(AmberAccent.copy(alpha = 0.10f), AmberAccent, "Pequeño detalle a considerar")
                        else       -> Triple(GreenAccent.copy(alpha = 0.12f), GreenAccent, "Todo coherente")
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(bgColor)
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(dotColor))
                        Text(label, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = dotColor)
                    }
                    Text(state.result.message, fontSize = 13.sp, color = TextPrimary, lineHeight = 19.sp)
                    if (state.result.lowConfidence) {
                        Text(
                            "Con pocos días de registro, esta evaluación tiene menos certeza de la habitual.",
                            fontSize = 11.sp,
                            color = TextMuted
                        )
                    }
                }
            }
            if (quotaInfo != null) {
                QuotaLimitActions(
                    primaryLabel = "Ser Pro",
                    onPrimary = { onDismiss(); onOpenPaywall() },
                    secondaryLabel = "Cerrar",
                    onSecondary = onDismiss
                )
            } else {
                TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) {
                    Text("Cerrar", color = TextSecondary)
                }
            }
        }
    }
}

// ── Análisis full screen (opened from Medidas tab) ─────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AnalysisScreen(
    bodyAnalysis: BodyAnalysis?,
    hasBodyAnalysis: Boolean,
    isMale: Boolean,
    insightState: InsightState,
    selectedWindow: AnalysisWindow,
    onWindowSelect: (AnalysisWindow) -> Unit,
    onAnalyze: () -> Unit,
    onBack: () -> Unit,
    onOpenCorrelation: () -> Unit = {},
    onOpenPaywall: () -> Unit = {},
    proExpiresAtLabel: String? = null
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Análisis de medidas",
                        fontFamily = SpaceGrotesk,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Volver", tint = Primary)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
        },
        containerColor = Background
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (hasBodyAnalysis && bodyAnalysis != null) {
                item { BodyAnalysisSection(analysis = bodyAnalysis, isMale = isMale) }
            } else {
                item {
                    Text(
                        "Registra medidas con cinta (cuello, cintura, etc.) en una medición para desbloquear el análisis corporal.",
                        fontSize = 12.sp,
                        color = TextSecondary,
                        lineHeight = 17.sp
                    )
                }
            }

            item { SectionHeader("LECTURA DE TUS DATOS") }
            item {
                AiAnalysisSection(
                    insightState   = insightState,
                    selectedWindow = selectedWindow,
                    onWindowSelect = onWindowSelect,
                    onAnalyze      = onAnalyze,
                    onOpenPaywall  = onOpenPaywall
                )
            }
            item { CorrelationEntryCard(onClick = onOpenCorrelation) }
            item { Spacer(Modifier.height(8.dp)) }
            item { ProEntryCard(onClick = onOpenPaywall, expiresAtLabel = proExpiresAtLabel) }

            item { Spacer(Modifier.height(8.dp)) }
        }
    }
}

// ── Entrada al dashboard de correlación (roadmap §5, Fase F) ──────────────────

@Composable
private fun CorrelationEntryCard(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(SurfaceElevated)
            .border(1.dp, GlassBorder, RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier.size(30.dp).clip(RoundedCornerShape(9.dp)).background(PrimaryDim),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Outlined.Insights, contentDescription = null, tint = Primary, modifier = Modifier.size(15.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text("Ver panorama cruzado", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
            Text(
                "Tu volumen, tus calorías y tus medidas en tendencias paralelas",
                fontSize = 11.sp, color = TextSecondary
            )
        }
        Icon(Icons.Default.KeyboardArrowRight, contentDescription = null, tint = TextMuted, modifier = Modifier.size(18.dp))
    }
}

// ── Entrada al paywall (roadmap §2, Fase C) ────────────────────────────────────
// Sin gating real todavía: es un punto de prueba manual del flujo de compra, no el
// disparador de negocio (ese es agotar la cuota de IA, Fase D, que aún no existe).

@Composable
private fun ProEntryCard(onClick: () -> Unit, expiresAtLabel: String? = null) {
    val isActive = expiresAtLabel != null
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(SurfaceElevated)
            .border(1.dp, GlassBorder, RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier.size(30.dp).clip(RoundedCornerShape(9.dp)).background(PrimaryDim),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Outlined.WorkspacePremium, contentDescription = null, tint = Primary, modifier = Modifier.size(15.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                if (isActive) "GymTracker Pro activo" else "GymTracker Pro",
                fontSize = 13.sp, fontWeight = FontWeight.Bold, color = TextPrimary
            )
            Text(
                if (isActive) "Tu acceso beta vence el $expiresAtLabel"
                else "Análisis de IA sin límite mensual y tu historial completo",
                fontSize = 11.sp, color = TextSecondary
            )
        }
        Icon(Icons.Default.KeyboardArrowRight, contentDescription = null, tint = TextMuted, modifier = Modifier.size(18.dp))
    }
}

// ── Body Analysis Section ─────────────────────────────────────────────────────

@Composable
private fun BodyAnalysisSection(analysis: BodyAnalysis, isMale: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {

        // ── Row 1: Grasa US Navy + RCC ────────────────────────────────────
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            analysis.navyFatPct?.let { fat ->
                val (label, color) = fatCategory(fat, isMale)
                AnalysisCard(
                    modifier    = Modifier.weight(1f),
                    title       = "% Grasa (US Navy)",
                    value       = "%.1f%%".format(fat),
                    subtitle    = label,
                    accentColor = color,
                    tooltip     = "Calculado con cuello, cintura${if (!isMale) ", cadera" else ""} y estatura"
                )
            }
            analysis.rcc?.let { rcc ->
                val ideal  = if (isMale) 0.90 else 0.80
                val (label, color) = when {
                    rcc < ideal            -> "Ideal" to GreenAccent
                    rcc < ideal + 0.09     -> "Moderado" to AmberAccent
                    else                   -> "Alto riesgo" to Danger
                }
                AnalysisCard(
                    modifier    = Modifier.weight(1f),
                    title       = "Cintura / Cadera",
                    value       = "%.2f".format(rcc),
                    subtitle    = label,
                    accentColor = color,
                    tooltip     = "< ${if (isMale) "0.90" else "0.80"} ideal"
                )
            }
        }

        // ── Row 2: RCE + FFMI ────────────────────────────────────────────
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            analysis.rce?.let { rce ->
                val (label, color) = when {
                    rce < 0.43  -> "Muy delgado" to Secondary
                    rce < 0.50  -> "Saludable"   to GreenAccent
                    rce < 0.60  -> "Sobrepeso"   to AmberAccent
                    else        -> "Obesidad"     to Danger
                }
                AnalysisCard(
                    modifier    = Modifier.weight(1f),
                    title       = "Cintura / Estatura",
                    value       = "%.2f".format(rce),
                    subtitle    = label,
                    accentColor = color,
                    tooltip     = "< 0.50 saludable para todas las edades"
                )
            }
            analysis.ffmi?.let { ffmi ->
                val (label, color) = when {
                    ffmi < 18.0 -> "Bajo"     to Secondary
                    ffmi < 20.0 -> "Promedio" to TextSecondary
                    ffmi < 22.0 -> "Bueno"    to GreenAccent
                    ffmi < 25.0 -> "Atlético" to Primary
                    else        -> "Elite"    to AmberAccent
                }
                AnalysisCard(
                    modifier    = Modifier.weight(1f),
                    title       = "FFMI",
                    value       = "%.1f".format(ffmi),
                    subtitle    = label,
                    accentColor = color,
                    tooltip     = "Fat-Free Mass Index · > 25 límite natural"
                )
            }
        }

        // ── Lean mass ─────────────────────────────────────────────────────
        analysis.leanMassKg?.let { lean ->
            GlassCard(
                modifier       = Modifier.fillMaxWidth(),
                cornerRadius   = 16.dp,
                containerColor = SurfaceElevated,
                borderColor    = Primary.copy(alpha = 0.15f)
            ) {
                Row(
                    modifier              = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment     = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Masa magra estimada", fontSize = 11.sp, color = TextSecondary)
                        Text("%.1f kg".format(lean), fontFamily = SpaceGrotesk, fontSize = 22.sp,
                            fontWeight = FontWeight.ExtraBold, color = Primary)
                    }
                    Icon(Icons.Filled.FitnessCenter, contentDescription = null, tint = Primary, modifier = Modifier.size(26.dp))
                }
            }
        }

        // ── Proporciones estéticas ────────────────────────────────────────
        val hasProportions = analysis.chestToWaist != null ||
            analysis.bicepToNeck != null || analysis.thighToCalf != null
        if (hasProportions) {
            AestheticProportionsCard(analysis)
        }

        // ── Silueta ───────────────────────────────────────────────────────
        analysis.bodyShape?.let { shape ->
            BodyShapeCard(shape, isMale)
        }
    }
}

@Composable
private fun AnalysisCard(
    modifier: Modifier,
    title: String,
    value: String,
    subtitle: String,
    accentColor: Color,
    tooltip: String
) {
    GlassCard(
        modifier       = modifier,
        padding        = 14.dp,
        cornerRadius   = 16.dp,
        containerColor = Surface,
        borderColor    = accentColor.copy(alpha = 0.25f)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, fontSize = 11.sp, color = TextSecondary, fontWeight = FontWeight.Medium)
            Text(value, fontFamily = SpaceGrotesk, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = TextPrimary)
            Surface(
                color = accentColor.copy(alpha = 0.12f),
                shape = RoundedCornerShape(5.dp)
            ) {
                Text(
                    subtitle, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                    color = accentColor,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
            Text(tooltip, fontSize = 11.sp, color = TextMuted, lineHeight = 13.sp)
        }
    }
}

@Composable
private fun AestheticProportionsCard(analysis: BodyAnalysis) {
    GlassCard(
        modifier       = Modifier.fillMaxWidth(),
        padding        = 16.dp,
        cornerRadius   = 18.dp,
        containerColor = SurfaceElevated,
        borderColor    = AmberAccent.copy(alpha = 0.2f)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = AmberAccent, modifier = Modifier.size(15.dp))
                Text("Proporciones estéticas", fontSize = 13.sp,
                    fontWeight = FontWeight.Bold, color = TextPrimary)
            }

            analysis.chestToWaist?.let { ratio ->
                // Ideal ≥ 1.45, golden ratio 1.618
                ProportionBar(
                    label   = "Pecho / Cintura",
                    ratio   = ratio,
                    min     = 1.0,
                    ideal   = 1.618,
                    display = "%.2f".format(ratio),
                    hint    = when {
                        ratio >= 1.55 -> "Excelente — forma V pronunciada"
                        ratio >= 1.45 -> "Bueno — buena forma V"
                        ratio >= 1.30 -> "Moderado"
                        else          -> "Mejorable — reducir cintura o ganar pecho"
                    }
                )
            }

            analysis.bicepToNeck?.let { ratio ->
                // Ideal: bíceps ≈ cuello (ratio ~1.0–1.10)
                ProportionBar(
                    label   = "Bíceps / Cuello",
                    ratio   = ratio,
                    min     = 0.7,
                    ideal   = 1.05,
                    display = "%.2f".format(ratio),
                    hint    = when {
                        ratio >= 1.05 -> "Excelente — brazos bien desarrollados"
                        ratio >= 0.95 -> "Bueno"
                        ratio >= 0.85 -> "En desarrollo"
                        else          -> "Brazos pequeños vs cuello — trabajar brazos"
                    }
                )
            }

            analysis.thighToCalf?.let { ratio ->
                // Ideal ~1.75
                ProportionBar(
                    label   = "Muslo / Pantorrilla",
                    ratio   = ratio,
                    min     = 1.2,
                    ideal   = 1.75,
                    display = "%.2f".format(ratio),
                    hint    = when {
                        ratio in 1.65..1.85 -> "Excelente — proporción ideal de piernas"
                        ratio >= 1.50        -> "Bueno"
                        ratio < 1.50         -> "Mejorable — trabajar cuádriceps/isquios"
                        else                 -> "Mejorable — trabajar pantorrillas"
                    }
                )
            }
        }
    }
}

@Composable
private fun ProportionBar(
    label: String,
    ratio: Double,
    min: Double,
    ideal: Double,
    display: String,
    hint: String
) {
    val progress = ((ratio - min) / (ideal * 1.2 - min)).coerceIn(0.0, 1.0).toFloat()
    val color = when {
        ratio >= ideal * 0.95 -> GreenAccent
        ratio >= ideal * 0.80 -> AmberAccent
        else                  -> TextMuted
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier              = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment     = Alignment.Bottom
        ) {
            Text(label, fontSize = 11.sp, color = TextSecondary)
            Text(display, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = color)
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(Color.White.copy(alpha = 0.07f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress)
                    .fillMaxHeight()
                    .background(
                        Brush.horizontalGradient(listOf(color.copy(alpha = 0.5f), color)),
                        RoundedCornerShape(3.dp)
                    )
            )
        }
        Text(hint, fontSize = 11.sp, color = TextMuted, lineHeight = 14.sp)
    }
}

@Composable
private fun BodyShapeCard(shape: BodyShape, isMale: Boolean) {
    val description = when (shape) {
        BodyShape.V_SHAPE   -> if (isMale)
            "Hombros y pecho anchos con cintura estrecha. El físico más asociado con la estética masculina atlética."
            else "Hombros anchos con caderas más estrechas."
        BodyShape.HOURGLASS -> "Proporciones equilibradas entre pecho y cadera con cintura bien definida. Considerada la silueta femenina más estética."
        BodyShape.PEAR      -> "Caderas más anchas que los hombros. Acumulas más masa en la parte inferior del cuerpo."
        BodyShape.APPLE     -> "Mayor acumulación en la zona abdominal. Reducir cintura es prioritario para la salud cardiovascular."
        BodyShape.RECTANGLE -> "Proporciones similares entre hombros, cintura y caderas. Potencial para definir una V definida con entrenamiento."
    }

    GlassCard(
        modifier       = Modifier.fillMaxWidth(),
        padding        = 16.dp,
        cornerRadius   = 16.dp,
        containerColor = Surface,
        borderColor    = Primary.copy(alpha = 0.15f)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment     = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(PrimaryDim),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.Accessibility, contentDescription = null, tint = Primary, modifier = Modifier.size(22.dp))
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Silueta actual", fontSize = 11.sp, color = TextSecondary)
                Text(shape.labelEs, fontSize = 16.sp,
                    fontWeight = FontWeight.Bold, color = TextPrimary)
                Text(description, fontSize = 11.sp,
                    color = TextSecondary, lineHeight = 16.sp)
            }
        }
    }
}

private fun fatCategory(fat: Double, isMale: Boolean): Pair<String, Color> = if (isMale) {
    when {
        fat < 6  -> "Esencial"   to Secondary
        fat < 14 -> "Atlético"   to GreenAccent
        fat < 18 -> "Fitness"    to Primary
        fat < 25 -> "Promedio"   to AmberAccent
        else     -> "Alto"       to Danger
    }
} else {
    when {
        fat < 14 -> "Esencial"   to Secondary
        fat < 21 -> "Atlético"   to GreenAccent
        fat < 25 -> "Fitness"    to Primary
        fat < 32 -> "Promedio"   to AmberAccent
        else     -> "Alto"       to Danger
    }
}

// ── AI Analysis Section ───────────────────────────────────────────────────────

@Composable
private fun AiAnalysisSection(
    insightState: InsightState,
    selectedWindow: AnalysisWindow,
    onWindowSelect: (AnalysisWindow) -> Unit,
    onAnalyze: () -> Unit,
    onOpenPaywall: () -> Unit = {}
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {

        // Time window chip selector
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AnalysisWindow.entries.forEach { window ->
                val isSelected = window == selectedWindow
                FilterChip(
                    selected = isSelected,
                    onClick  = { onWindowSelect(window) },
                    label    = { Text(window.labelEs, fontSize = 12.sp) },
                    colors   = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = PrimaryDim,
                        selectedLabelColor     = Primary
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled             = true,
                        selected            = isSelected,
                        selectedBorderColor = Primary,
                        borderColor         = Color.White.copy(alpha = 0.12f)
                    )
                )
            }
        }

        // Analyze button
        Button(
            onClick  = onAnalyze,
            enabled  = insightState !is InsightState.Loading,
            modifier = Modifier.fillMaxWidth(),
            colors   = ButtonDefaults.buttonColors(containerColor = Primary),
            shape    = RoundedCornerShape(12.dp)
        ) {
            Icon(
                Icons.Outlined.AutoAwesome,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = Color.White
            )
            Spacer(Modifier.width(8.dp))
            Text(
                "Ver mi lectura del periodo",
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }

        // State-driven result
        when (insightState) {
            is InsightState.Idle          -> { /* nothing */ }
            is InsightState.Loading       -> InsightLoadingCard()
            is InsightState.Error         -> InsightErrorCard(insightState.message, insightState.quotaInfo, onOpenPaywall)
            is InsightState.NotEnoughData -> InsightNotEnoughDataCard(insightState.message)
            is InsightState.Success       -> InsightResultCards(insightState.insight)
        }
    }
}

@Composable
private fun InsightLoadingCard() {
    GlassCard(
        modifier       = Modifier.fillMaxWidth(),
        cornerRadius   = 16.dp,
        containerColor = SurfaceElevated,
        borderColor    = Primary.copy(alpha = 0.2f)
    ) {
        Row(
            verticalAlignment     = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CircularProgressIndicator(
                modifier    = Modifier.size(20.dp),
                color       = Primary,
                strokeWidth = 2.dp
            )
            Text(
                "Analizando tu progreso...",
                color    = TextSecondary,
                fontSize = 13.sp
            )
        }
    }
}

// Falta de datos no es un fallo: se muestra en tono neutro/positivo, nunca en rojo.
@Composable
private fun InsightNotEnoughDataCard(message: String) {
    GlassCard(
        modifier       = Modifier.fillMaxWidth(),
        cornerRadius   = 16.dp,
        containerColor = SurfaceElevated,
        borderColor    = Primary.copy(alpha = 0.25f)
    ) {
        Row(
            verticalAlignment     = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                Icons.Outlined.AutoAwesome,
                contentDescription = null,
                tint     = Primary,
                modifier = Modifier.size(18.dp)
            )
            Text(message, color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
        }
    }
}

@Composable
private fun InsightErrorCard(
    message: String,
    quotaInfo: com.gcordero.gymtracker.data.repository.AiQuotaInfo? = null,
    onOpenPaywall: () -> Unit = {}
) {
    if (quotaInfo != null) {
        // Variante "ambiente": esta tarjeta no interrumpió nada (el usuario pidió el análisis y
        // se queda en la lista), así que el CTA es tonal y no lleva botón de descartar — no hay
        // nada que descartar, se ignora con el scroll. Ver AiQuotaBlock.kt.
        GlassCard(
            modifier       = Modifier.fillMaxWidth(),
            cornerRadius   = 16.dp,
            containerColor = SurfaceElevated,
            borderColor    = AmberAccent.copy(alpha = 0.28f)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                AiQuotaLimitContent(
                    used = quotaInfo.used,
                    limit = quotaInfo.limit,
                    resetDateLabel = quotaInfo.resetDateLabel,
                    dense = true
                )
                Button(
                    onClick = onOpenPaywall,
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 44.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryDim, contentColor = PrimaryLight)
                ) {
                    Text("Ser Pro", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    Icon(Icons.Default.KeyboardArrowRight, contentDescription = null, modifier = Modifier.size(18.dp))
                }
            }
        }
        return
    }

    GlassCard(
        modifier       = Modifier.fillMaxWidth(),
        cornerRadius   = 16.dp,
        containerColor = Color(0xFF1A1010),
        borderColor    = Danger.copy(alpha = 0.3f)
    ) {
        Row(
            verticalAlignment     = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                Icons.Default.Info,
                contentDescription = null,
                tint     = Danger,
                modifier = Modifier.size(18.dp)
            )
            Text(message, color = Danger, fontSize = 13.sp, lineHeight = 18.sp)
        }
    }
}

// ── Daily Activity Card (Health Connect) ──────────────────────────────────────

@Composable
private fun DailyActivityCard(
    state: HealthUiState,
    onRequestPermission: () -> Unit
) {
    val context = LocalContext.current

    GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 16.dp, containerColor = SurfaceElevated) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Watch, contentDescription = null, tint = Primary, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    "Health Connect",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    color = Primary
                )
            }
            Spacer(Modifier.height(12.dp))

            when (state) {
                is HealthUiState.Loading -> {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            color = Primary,
                            strokeWidth = 2.dp
                        )
                    }
                }

                is HealthUiState.NeedsPermission -> {
                    Text(
                        "Permite el acceso para ver pasos, calorías quemadas, distancia y sueño.",
                        fontSize = 13.sp,
                        color = TextSecondary
                    )
                    Spacer(Modifier.height(10.dp))
                    FilledTonalButton(
                        onClick = onRequestPermission,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = PrimaryDim,
                            contentColor = Primary
                        )
                    ) {
                        Icon(Icons.Default.FitnessCenter, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Solicitar permisos", fontSize = 13.sp)
                    }
                    Spacer(Modifier.height(6.dp))
                    // Fallback: open HC settings directly (works even in dev builds)
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    android.content.Intent(
                                        androidx.health.connect.client.HealthConnectClient
                                            .ACTION_HEALTH_CONNECT_SETTINGS
                                    )
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        border = BorderStroke(1.dp, Primary.copy(alpha = 0.4f))
                    ) {
                        Icon(Icons.Default.OpenInNew, contentDescription = null,
                            modifier = Modifier.size(14.dp), tint = Primary)
                        Spacer(Modifier.width(6.dp))
                        Text("Abrir ajustes de Health Connect", fontSize = 12.sp, color = Primary)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Si el botón de arriba no abre ninguna pantalla, usa este segundo botón para ir directamente a los ajustes de Health Connect y conceder los permisos manualmente.",
                        fontSize = 11.sp,
                        color = TextMuted
                    )
                }

                is HealthUiState.NotInstalled -> {
                    Text(
                        "La app Health Connect no está instalada. Es necesaria para leer pasos, calorías y sueño.",
                        fontSize = 13.sp,
                        color = TextSecondary
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Instala Health Connect desde Google Play Store y vuelve a abrir esta pantalla.",
                        fontSize = 12.sp,
                        color = AmberAccent
                    )
                }

                is HealthUiState.Ready -> {
                    val data = state.data
                    if (!data.hasAnyData) {
                        Text(
                            "Sin datos disponibles. Asegúrate de que una app compatible (Samsung Health, Fitbit, Garmin, etc.) esté conectada a Health Connect y tenga datos registrados.",
                            fontSize = 13.sp,
                            color = TextSecondary
                        )
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ActivityMetricChip(Modifier.weight(1f), Icons.Outlined.DirectionsWalk, "Pasos",
                                data.stepsToday?.let { "%,d".format(it) } ?: "—")
                            ActivityMetricChip(Modifier.weight(1f), Icons.Outlined.LocalFireDepartment, "Kcal activas",
                                data.activeKcalToday?.let { "%.0f".format(it) } ?: "—")
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ActivityMetricChip(Modifier.weight(1f), Icons.Outlined.Straighten, "Distancia",
                                data.distanceKmToday?.let { "${"%.1f".format(it)} km" } ?: "—")
                            ActivityMetricChip(Modifier.weight(1f), Icons.Outlined.Bedtime, "Sueño anoche",
                                data.sleepLastNightMinutes?.let {
                                    val h = it / 60; val m = it % 60
                                    if (m == 0) "${h}h" else "${h}h ${m}min"
                                } ?: "—")
                        }
                    }
                }

                else -> { /* NotSupported — hidden at call site */ }
            }
        }
    }
}

@Composable
private fun ActivityMetricChip(modifier: Modifier, icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, value: String) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = Surface.copy(alpha = 0.5f)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = null, tint = Primary, modifier = Modifier.size(18.dp))
            Spacer(Modifier.height(4.dp))
            Text(value, fontSize = 16.sp, fontWeight = FontWeight.Bold,
                color = TextPrimary)
            Text(label, fontSize = 11.sp, color = TextSecondary)
        }
    }
}

@Composable
private fun InsightResultCards(insight: com.gcordero.gymtracker.domain.model.ProgressInsight) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // General summary banner
        GlassCard(
            modifier       = Modifier.fillMaxWidth(),
            cornerRadius   = 16.dp,
            containerColor = SurfaceElevated,
            borderColor    = Primary.copy(alpha = 0.25f)
        ) {
            Row(
                verticalAlignment     = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = Primary, modifier = Modifier.size(16.dp))
                Text(
                    insight.resumenGeneral,
                    color      = TextSecondary,
                    fontSize   = 13.sp,
                    lineHeight = 19.sp
                )
            }
        }

        // One card per category
        insight.categorias.forEach { category ->
            InsightCategoryCard(category)
        }
    }
}

@Composable
private fun InsightCategoryCard(category: com.gcordero.gymtracker.domain.model.InsightCategory) {
    val (icon, accentColor) = when (category.titulo) {
        "Cuerpo"        -> Icons.Outlined.MonitorWeight to Primary
        "Alimentación"  -> Icons.Outlined.Restaurant to GreenAccent
        "Entrenamiento" -> Icons.Filled.FitnessCenter to AmberAccent
        else            -> Icons.Outlined.BarChart to TextSecondary
    }

    GlassCard(
        modifier       = Modifier.fillMaxWidth(),
        padding        = 16.dp,
        cornerRadius   = 16.dp,
        containerColor = Surface,
        borderColor    = accentColor.copy(alpha = 0.2f)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Title row with colored left accent bar
            Row(
                verticalAlignment     = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(20.dp)
                        .background(accentColor, RoundedCornerShape(2.dp))
                )
                Icon(icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(16.dp))
                Text(
                    category.titulo,
                    fontWeight = FontWeight.Bold,
                    fontSize   = 14.sp,
                    color      = TextPrimary
                )
            }

            // Summary paragraph
            Text(
                category.resumen,
                color      = TextSecondary,
                fontSize   = 12.sp,
                lineHeight = 18.sp
            )

            // Action bullets
            if (category.acciones.isNotEmpty()) {
                HorizontalDivider(
                    color     = accentColor.copy(alpha = 0.15f),
                    thickness = 0.5.dp
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    category.acciones.forEach { action ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment     = Alignment.Top
                        ) {
                            Text(
                                "→",
                                color      = accentColor,
                                fontSize   = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier   = Modifier.padding(top = 1.dp)
                            )
                            Text(
                                action.texto,
                                color      = TextSecondary,
                                fontSize   = 11.sp,
                                lineHeight = 16.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

// ── Dialogs ───────────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProfileSetupDialog(
    currentHeightCm: Int,
    currentAge: Int,
    currentIsMale: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (Int, Int, Boolean) -> Unit
) {
    var heightText by remember { mutableStateOf(if (currentHeightCm > 0) "$currentHeightCm" else "") }
    var ageText    by remember { mutableStateOf(if (currentAge > 0)      "$currentAge"      else "") }
    var isMale     by remember { mutableStateOf(currentIsMale) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceModal,
        title = { Text("Tu perfil", color = TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(
                    "Necesitamos estos datos para calcular tu BMR y recomendaciones de macros.",
                    fontSize = 12.sp,
                    color = TextSecondary,
                    lineHeight = 16.sp
                )
                OutlinedTextField(
                    value = heightText,
                    onValueChange = { heightText = it },
                    label = { Text("Estatura (cm)") },
                    placeholder = { Text("Ej: 175") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                    colors = dialogFieldColors()
                )
                OutlinedTextField(
                    value = ageText,
                    onValueChange = { ageText = it },
                    label = { Text("Edad") },
                    placeholder = { Text("Ej: 28") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                    colors = dialogFieldColors()
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(true to "♂  Hombre", false to "♀  Mujer").forEach { (male, label) ->
                        val sel = isMale == male
                        Surface(
                            modifier = Modifier.weight(1f).clickable { isMale = male },
                            color  = if (sel) PrimaryDim else Color.White.copy(alpha = 0.05f),
                            shape  = RoundedCornerShape(10.dp),
                            border = BorderStroke(if (sel) 1.5.dp else 1.dp, if (sel) Primary else Color.White.copy(alpha = 0.1f))
                        ) {
                            Text(
                                text = label,
                                textAlign = TextAlign.Center,
                                fontSize = 13.sp,
                                fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal,
                                color = if (sel) Primary else TextSecondary,
                                modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val h = heightText.toIntOrNull()
                    val a = ageText.toIntOrNull()
                    if (h != null && h in 100..250 && a != null && a in 10..120) {
                        onConfirm(h, a, isMale)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Primary)
            ) { Text("Guardar", color = Color.White, fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Omitir", color = TextSecondary) }
        }
    )
}

// ── Metric form dialog (shared by Add and Edit) ───────────────────────────────

private data class MetricFormInput(
    val weight: Double,
    val fat: Double?,
    val muscle: Double?,
    val neck: Double?,
    val chest: Double?,
    val waist: Double?,
    val hip: Double?,
    val bicep: Double?,
    val forearm: Double?,
    val thigh: Double?,
    val calf: Double?
)

@Composable
private fun MetricFormDialog(
    title: String,
    subtitle: String? = null,
    initial: BodyMetric? = null,
    onDismiss: () -> Unit,
    onConfirm: (MetricFormInput) -> Unit
) {
    val scrollState = rememberScrollState()

    var weight  by remember { mutableStateOf(initial?.weightKg?.let { "%.1f".format(it) } ?: "") }
    var fat     by remember { mutableStateOf(initial?.fatPercentage?.let { "%.1f".format(it) } ?: "") }
    var muscle  by remember { mutableStateOf(initial?.musclePercentage?.let { "%.1f".format(it) } ?: "") }
    var neck    by remember { mutableStateOf(initial?.neckCm?.let { "%.1f".format(it) } ?: "") }
    var chest   by remember { mutableStateOf(initial?.chestCm?.let { "%.1f".format(it) } ?: "") }
    var waist   by remember { mutableStateOf(initial?.waistCm?.let { "%.1f".format(it) } ?: "") }
    var hip     by remember { mutableStateOf(initial?.hipCm?.let { "%.1f".format(it) } ?: "") }
    var bicep   by remember { mutableStateOf(initial?.bicepCm?.let { "%.1f".format(it) } ?: "") }
    var forearm by remember { mutableStateOf(initial?.forearmCm?.let { "%.1f".format(it) } ?: "") }
    var thigh   by remember { mutableStateOf(initial?.thighCm?.let { "%.1f".format(it) } ?: "") }
    var calf    by remember { mutableStateOf(initial?.calfCm?.let { "%.1f".format(it) } ?: "") }

    fun fmt(s: String) = s.toDoubleOrNull()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceModal,
        title = { Text(title, color = TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(scrollState),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (subtitle != null) {
                    Text(subtitle, fontSize = 12.sp, color = TextSecondary)
                }

                // ── Composición corporal ──────────────────────────────────
                FormSectionLabel("COMPOSICIÓN CORPORAL")
                MetricField(weight, { weight = it }, "Peso (kg) *", "Ej: 78.5")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricField(fat,    { fat    = it }, "% Grasa",   "Ej: 18",
                        modifier = Modifier.weight(1f))
                    MetricField(muscle, { muscle = it }, "% Músculo", "Ej: 42",
                        modifier = Modifier.weight(1f))
                }

                // ── Medidas con cinta (cm) ────────────────────────────────
                FormSectionLabel("MEDIDAS CON CINTA (cm)")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricField(neck,  { neck  = it }, "Cuello",  "Ej: 38", modifier = Modifier.weight(1f))
                    MetricField(chest, { chest = it }, "Pecho",   "Ej: 98", modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricField(waist, { waist = it }, "Cintura", "Ej: 80", modifier = Modifier.weight(1f))
                    MetricField(hip,   { hip   = it }, "Cadera",  "Ej: 95", modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricField(bicep,   { bicep   = it }, "Bíceps",     "Ej: 35", modifier = Modifier.weight(1f))
                    MetricField(forearm, { forearm = it }, "Antebrazo",  "Ej: 28", modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricField(thigh, { thigh = it }, "Muslo",       "Ej: 55", modifier = Modifier.weight(1f))
                    MetricField(calf,  { calf  = it }, "Pantorrilla", "Ej: 38", modifier = Modifier.weight(1f))
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val w = fmt(weight)
                    if (w != null && w > 0) {
                        onConfirm(MetricFormInput(
                            weight  = w,
                            fat     = fmt(fat),
                            muscle  = fmt(muscle),
                            neck    = fmt(neck),
                            chest   = fmt(chest),
                            waist   = fmt(waist),
                            hip     = fmt(hip),
                            bicep   = fmt(bicep),
                            forearm = fmt(forearm),
                            thigh   = fmt(thigh),
                            calf    = fmt(calf)
                        ))
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Primary)
            ) { Text("Guardar", color = Color.White, fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar", color = TextSecondary) }
        }
    )
}

@Composable
private fun FormSectionLabel(text: String) {
    Text(
        text = text,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        color = TextMuted,
        letterSpacing = 1.5.sp,
        modifier = Modifier.padding(top = 4.dp)
    )
}

@Composable
private fun MetricField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    modifier: Modifier = Modifier.fillMaxWidth()
) {
    OutlinedTextField(
        value          = value,
        onValueChange  = onValueChange,
        label          = { Text(label, fontSize = 11.sp) },
        placeholder    = { Text(placeholder, fontSize = 11.sp) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier       = modifier,
        singleLine     = true,
        colors = dialogFieldColors()
    )
}

@Composable
private fun dialogFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Primary,
    focusedLabelColor  = Primary,
    unfocusedBorderColor = TextMuted,
    unfocusedTextColor = TextPrimary,
    focusedTextColor = TextPrimary
)
