package com.gcordero.gymtracker.ui.screens.onboarding

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BakeryDining
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Eco
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.LocalDrink
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.PauseCircleOutline
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material.icons.outlined.SportsGymnastics
import androidx.compose.material.icons.outlined.Straighten
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gcordero.gymtracker.domain.model.ProgramTemplate
import com.gcordero.gymtracker.ui.screens.metrics.MacroSource
import com.gcordero.gymtracker.ui.screens.metrics.ScanState
import com.gcordero.gymtracker.ui.screens.metrics.ScannedMacros
import com.gcordero.gymtracker.ui.screens.nutrition.NutritionViewModel
import com.gcordero.gymtracker.ui.theme.AmberAccent
import com.gcordero.gymtracker.ui.theme.Background
import com.gcordero.gymtracker.ui.theme.Error as ErrorColor
import com.gcordero.gymtracker.ui.theme.GreenAccent
import com.gcordero.gymtracker.ui.theme.Primary
import com.gcordero.gymtracker.ui.theme.PrimaryLight
import com.gcordero.gymtracker.ui.theme.Secondary
import com.gcordero.gymtracker.ui.theme.SpaceGrotesk
import com.gcordero.gymtracker.ui.theme.Surface as CardSurface
import com.gcordero.gymtracker.ui.theme.TextMuted
import com.gcordero.gymtracker.ui.theme.TextPrimary
import com.gcordero.gymtracker.ui.theme.TextSecondary

private const val TOTAL_STEPS = 8

/** Color que domina el fondo animado en cada paso: da sensación de avance sin cambiar de layout. */
private val STEP_ACCENTS = listOf(
    Primary,        // 0 · meta
    GreenAccent,    // 1 · el porqué
    Secondary,      // 2 · etapa de cambio
    Primary,        // 3 · punto de partida
    AmberAccent,    // 4 · lesiones
    PrimaryLight,   // 5 · biometría
    Primary,        // 6 · plan
    Secondary       // 7 · demo de nutrición
)

/** Íconos de Material (mismo set que el resto de la app) en lugar de los emojis anteriores:
 * los emojis se renderizan con la fuente del fabricante y rompían la consistencia visual. */
private val GOAL_ICONS = listOf(
    Icons.Outlined.FitnessCenter,
    Icons.Outlined.LocalFireDepartment,
    Icons.Outlined.Bolt,
    Icons.Outlined.FavoriteBorder,
    Icons.Outlined.EditNote
)

private val CHANGE_STAGE_ICONS = mapOf(
    ChangeStage.NEVER_TRAINED to Icons.Outlined.Spa,
    ChangeStage.STOPPED to Icons.Outlined.PauseCircleOutline,
    ChangeStage.RESTARTING to Icons.Outlined.RestartAlt,
    ChangeStage.CURRENT to Icons.Outlined.TrendingUp
)

@Composable
fun OnboardingScreen(
    onFinished: () -> Unit,
    viewModel: OnboardingViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    var step by rememberSaveable { mutableIntStateOf(0) }
    val accent = STEP_ACCENTS[step.coerceIn(0, STEP_ACCENTS.lastIndex)]

    LaunchedEffect(uiState.isDone) {
        if (uiState.isDone) onFinished()
    }

    // Atrás vuelve al paso anterior en vez de abandonar el onboarding a medias.
    BackHandler(enabled = step > 0) { step-- }

    val isLastStep = step == TOTAL_STEPS - 1
    val canContinue = when (step) {
        2 -> uiState.changeStage != null
        3 -> uiState.equipmentIndex != null && uiState.experienceMonths != null && uiState.daysPerWeek != null
        else -> !uiState.isLoading
    }

    Box(modifier = Modifier.fillMaxSize().background(Background)) {
        OnboardingBackdrop(accent)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .imePadding()
        ) {
            OnboardingTopBar(step = step, onBack = { step-- })

            Box(modifier = Modifier.weight(1f)) {
                AnimatedContent(
                    targetState = step,
                    transitionSpec = {
                        val forward = targetState > initialState
                        val enter = slideInHorizontally(tween(320)) { width -> if (forward) width / 5 else -width / 5 } +
                            fadeIn(tween(260))
                        val exit = slideOutHorizontally(tween(240)) { width -> if (forward) -width / 6 else width / 6 } +
                            fadeOut(tween(160))
                        enter togetherWith exit
                    },
                    label = "onboardingStep"
                ) { currentStep ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 22.dp)
                            .padding(top = 4.dp, bottom = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        when (currentStep) {
                            0 -> StepGoal(
                                goalIndex = uiState.goalIndex,
                                onSelect = viewModel::setGoalIndex
                            )
                            1 -> StepWhy(
                                why = uiState.why,
                                onWhy = viewModel::setWhy
                            )
                            2 -> StepChangeStage(
                                selected = uiState.changeStage,
                                onSelect = viewModel::setChangeStage
                            )
                            3 -> StepExperience(
                                equipmentIndex = uiState.equipmentIndex,
                                experienceMonths = uiState.experienceMonths,
                                daysPerWeek = uiState.daysPerWeek,
                                onEquipment = viewModel::setEquipmentChoice,
                                onExperience = viewModel::setExperienceMonths,
                                onDays = viewModel::setDaysPerWeek
                            )
                            4 -> StepInjuries(
                                injuries = uiState.injuries,
                                onToggle = viewModel::toggleInjury
                            )
                            5 -> StepBiometrics(
                                isMale = uiState.isMale,
                                age = uiState.age,
                                heightCm = uiState.heightCm,
                                dietaryRestrictions = uiState.dietaryRestrictions,
                                safetyExclusion = uiState.safetyExclusion,
                                onSetMale = viewModel::setIsMale,
                                onSetAge = viewModel::setAge,
                                onSetHeight = viewModel::setHeightCm,
                                onToggleDiet = viewModel::toggleDietaryRestriction,
                                onSetSafety = viewModel::setSafetyExclusion
                            )
                            6 -> StepPlan(
                                viewModel = viewModel,
                                uiState = uiState
                            )
                            else -> StepNutritionDemo(error = uiState.error)
                        }
                    }
                }

                // Desvanecido sobre el contenido scrolleable: deja claro que hay más abajo
                // y separa el scroll del CTA fijo.
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(22.dp)
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Background)))
                )
            }

            OnboardingBottomBar(
                label = if (isLastStep) "¡Empezar!" else "Continuar",
                enabled = canContinue,
                isLoading = uiState.isLoading,
                secondaryLabel = if (step == 1 && uiState.why.isBlank()) "Prefiero no responder" else null,
                onSecondary = { step = 2 },
                onClick = { if (isLastStep) viewModel.finish() else step++ }
            )
        }

        if (uiState.isLoading) {
            BuildingPlanOverlay()
        }
    }
}

// ── Cabecera ──────────────────────────────────────────────────────────────────

@Composable
private fun OnboardingTopBar(step: Int, onBack: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (step > 0) {
                IconButton(onClick = onBack, modifier = Modifier.size(38.dp)) {
                    Icon(
                        Icons.Default.ArrowBack,
                        contentDescription = "Volver al paso anterior",
                        tint = TextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            } else {
                Spacer(Modifier.size(38.dp))
            }
            Spacer(Modifier.weight(1f))
            Text(
                "${step + 1} / $TOTAL_STEPS",
                fontFamily = SpaceGrotesk,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = TextSecondary,
                letterSpacing = 0.5.sp
            )
            Spacer(Modifier.weight(1f))
            Spacer(Modifier.size(38.dp))
        }
        SegmentedProgress(current = step, total = TOTAL_STEPS)
    }
}

// ── Barra de acción fija ──────────────────────────────────────────────────────
// Ancla el CTA sobre la barra de navegación del sistema (`navigationBarsPadding`) y sube con
// el teclado (`imePadding` en la raíz). Antes el botón "Continuar" vivía dentro del scroll y,
// con `enableEdgeToEdge()` activo en MainActivity, quedaba debajo de los botones de Android.
@Composable
private fun OnboardingBottomBar(
    label: String,
    enabled: Boolean,
    isLoading: Boolean,
    secondaryLabel: String?,
    onSecondary: () -> Unit,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Background)
            .navigationBarsPadding()
            .padding(horizontal = 22.dp)
            .padding(top = 6.dp, bottom = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Button(
            onClick = onClick,
            enabled = enabled && !isLoading,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .clip(RoundedCornerShape(15.dp))
                .background(
                    if (enabled && !isLoading) {
                        Brush.horizontalGradient(listOf(Primary, PrimaryLight))
                    } else {
                        SolidColor(Color(0xFF1C1C1C))
                    }
                ),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color.Transparent,
                disabledContainerColor = Color.Transparent,
                contentColor = Color.White,
                disabledContentColor = TextMuted
            ),
            elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
            shape = RoundedCornerShape(15.dp)
        ) {
            if (isLoading) {
                CircularProgressIndicator(Modifier.size(22.dp), color = Color.White, strokeWidth = 2.dp)
            } else {
                Text(label, fontWeight = FontWeight.Bold, fontSize = 15.sp, letterSpacing = 0.2.sp)
            }
        }
        if (secondaryLabel != null) {
            TextButton(onClick = onSecondary) {
                Text(secondaryLabel, color = TextSecondary, fontSize = 13.sp)
            }
        }
    }
}

// ── Pantalla 1: Meta ───────────────────────────────────────────────────────────

@Composable
private fun StepGoal(goalIndex: Int, onSelect: (Int) -> Unit) {
    BarbellArt(accent = STEP_ACCENTS[0])
    StepHeader("¿Qué buscas lograr?", "Personalizamos tu plan según tu objetivo")
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        GOAL_OPTIONS.forEachIndexed { i, option ->
            OptionRow(
                label = option.label,
                subtitle = option.subtitle,
                icon = GOAL_ICONS.getOrElse(i) { Icons.Outlined.FitnessCenter },
                accent = STEP_ACCENTS[0],
                selected = goalIndex == i,
                onClick = { onSelect(i) }
            )
        }
    }
}

// ── Pantalla 2: El "por qué" ───────────────────────────────────────────────────

private val WHY_SUGGESTIONS = listOf(
    "Tener más energía en el día",
    "Verme mejor",
    "Cuidar mi salud a largo plazo",
    "Volver a sentirme fuerte"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StepWhy(why: String, onWhy: (String) -> Unit) {
    PulseBadge(icon = Icons.Outlined.Psychology, accent = STEP_ACCENTS[1])
    StepHeader(
        "¿Por qué te importa esto ahora?",
        "Nadie más ve esta respuesta. Nos ayuda a acompañarte mejor en el camino."
    )
    OutlinedTextField(
        value = why,
        onValueChange = onWhy,
        placeholder = { Text("Ej: quiero sentirme con más energía en el día a día", color = TextMuted) },
        modifier = Modifier.fillMaxWidth().heightIn(min = 104.dp),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        shape = RoundedCornerShape(14.dp),
        colors = onboardingFieldColors()
    )
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        WHY_SUGGESTIONS.forEach { suggestion ->
            WhySuggestionChip(text = suggestion, onClick = { onWhy(suggestion) })
        }
    }
}

@Composable
private fun WhySuggestionChip(text: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(100.dp))
            .background(Color(0x0FFFFFFF))
            .border(1.dp, Color(0x14FFFFFF), RoundedCornerShape(100.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 9.dp)
    ) {
        Text(text, fontSize = 12.5.sp, color = TextSecondary)
    }
}

// ── Pantalla 3: Disposición al cambio ──────────────────────────────────────────

@Composable
private fun StepChangeStage(selected: ChangeStage?, onSelect: (ChangeStage) -> Unit) {
    PulseBadge(icon = Icons.Outlined.Insights, accent = STEP_ACCENTS[2])
    StepHeader(
        "¿Dónde estás hoy con tu entrenamiento?",
        "No hay respuesta incorrecta — esto solo nos ayuda a hablarte de la forma correcta."
    )
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ChangeStage.entries.forEach { stage ->
            OptionRow(
                label = stage.label,
                icon = CHANGE_STAGE_ICONS[stage] ?: Icons.Outlined.TrendingUp,
                accent = STEP_ACCENTS[2],
                selected = selected == stage,
                onClick = { onSelect(stage) }
            )
        }
    }
}

// ── Pantalla 4: Experiencia + equipamiento + días ──────────────────────────────

private val EQUIPMENT_ICONS = listOf(
    Icons.Outlined.FitnessCenter,
    Icons.Outlined.SportsGymnastics,
    Icons.Outlined.Home,
    Icons.Outlined.SelfImprovement
)

@Composable
private fun StepExperience(
    equipmentIndex: Int?,
    experienceMonths: Int?,
    daysPerWeek: Int?,
    onEquipment: (Int) -> Unit,
    onExperience: (Int) -> Unit,
    onDays: (Int) -> Unit
) {
    CompactBadge(icon = Icons.Outlined.FitnessCenter, accent = STEP_ACCENTS[3])
    StepHeader("Tu punto de partida", "Así te recomendamos algo que de verdad puedas cumplir.")

    SectionLabel("¿Dónde vas a entrenar?")
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        EQUIPMENT_OPTIONS.forEachIndexed { index, option ->
            OptionRow(
                label = option.label,
                icon = EQUIPMENT_ICONS.getOrElse(index) { Icons.Outlined.FitnessCenter },
                accent = STEP_ACCENTS[3],
                selected = equipmentIndex == index,
                onClick = { onEquipment(index) }
            )
        }
    }

    SectionLabel("¿Cuánto llevas entrenando con pesas?")
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        EXPERIENCE_OPTIONS.forEachIndexed { index, option ->
            OptionRow(
                label = option.label,
                icon = null,
                accent = STEP_ACCENTS[3],
                selected = experienceMonths == option.months,
                onClick = { onExperience(option.months) },
                leading = { LevelBars(level = index, selected = experienceMonths == option.months) }
            )
        }
    }

    SectionLabel("¿Cuántos días a la semana puedes entrenar de verdad?")
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(2, 3, 4, 5, 6).forEach { d ->
            ChipOption(
                modifier = Modifier.weight(1f),
                label = d.toString(),
                selected = daysPerWeek == d,
                accent = STEP_ACCENTS[3],
                onClick = { onDays(d) }
            )
        }
    }
}

// ── Pantalla 5: Lesiones/limitaciones ──────────────────────────────────────────

private val INJURY_OPTIONS = listOf(
    Triple("rodilla", "Rodilla", Icons.Outlined.SelfImprovement),
    Triple("hombro", "Hombro", Icons.Outlined.SportsGymnastics),
    Triple("lumbar", "Lumbar (espalda baja)", Icons.Outlined.Person)
)

@Composable
private fun StepInjuries(injuries: Set<String>, onToggle: (String) -> Unit) {
    PulseBadge(icon = Icons.Outlined.HealthAndSafety, accent = STEP_ACCENTS[4])
    StepHeader(
        "¿Alguna molestia que debamos tener en cuenta?",
        "No bloquea ningún ejercicio — solo te avisamos si un plan recomendado incluye alguno que podría no convenirte. Puedes marcar varias, o ninguna."
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        INJURY_OPTIONS.forEach { (tag, label, icon) ->
            OptionRow(
                label = label,
                icon = icon,
                accent = STEP_ACCENTS[4],
                selected = tag in injuries,
                onClick = { onToggle(tag) },
                multiSelect = true
            )
        }
    }
}

// ── Pantalla 6: Biometría + dieta + exclusión de seguridad ────────────────────

private val DIET_OPTIONS = listOf(
    Triple("vegetariano", "Vegetariano", Icons.Outlined.Eco),
    Triple("vegano", "Vegano", Icons.Outlined.Spa),
    Triple("sin_gluten", "Sin gluten", Icons.Outlined.BakeryDining),
    Triple("sin_lactosa", "Sin lactosa", Icons.Outlined.LocalDrink)
)

@Composable
private fun StepBiometrics(
    isMale: Boolean,
    age: String,
    heightCm: String,
    dietaryRestrictions: Set<String>,
    safetyExclusion: Boolean,
    onSetMale: (Boolean) -> Unit,
    onSetAge: (String) -> Unit,
    onSetHeight: (String) -> Unit,
    onToggleDiet: (String) -> Unit,
    onSetSafety: (Boolean) -> Unit
) {
    CompactBadge(icon = Icons.Outlined.Straighten, accent = STEP_ACCENTS[5])
    StepHeader("Unos datos más sobre ti", "Con esto calculamos tus objetivos de calorías y macros.")

    SectionLabel("Sexo biológico")
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        listOf(true to "Hombre", false to "Mujer").forEach { (isMaleOpt, label) ->
            ChipOption(
                modifier = Modifier.weight(1f),
                label = label,
                selected = isMale == isMaleOpt,
                accent = STEP_ACCENTS[5],
                onClick = { onSetMale(isMaleOpt) }
            )
        }
    }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OnboardingField(modifier = Modifier.weight(1f), value = age, onValueChange = onSetAge, label = "Edad", placeholder = "25", suffix = "años")
        OnboardingField(modifier = Modifier.weight(1f), value = heightCm, onValueChange = onSetHeight, label = "Altura", placeholder = "175", suffix = "cm")
    }

    SectionLabel("¿Alguna restricción alimentaria? (opcional)")
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        DIET_OPTIONS.forEach { (tag, label, icon) ->
            OptionRow(
                label = label,
                icon = icon,
                accent = STEP_ACCENTS[5],
                selected = tag in dietaryRestrictions,
                onClick = { onToggleDiet(tag) },
                multiSelect = true
            )
        }
    }

    Spacer(Modifier.height(2.dp))
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(CardSurface)
            .border(1.dp, Color(0x12FFFFFF), RoundedCornerShape(14.dp))
            .clickable { onSetSafety(!safetyExclusion) }
            .padding(14.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Checkbox(
            checked = safetyExclusion,
            onCheckedChange = onSetSafety,
            colors = CheckboxDefaults.colors(checkedColor = Primary, uncheckedColor = TextMuted)
        )
        Text(
            "Estoy embarazada o en lactancia, tengo una condición médica relevante para mi entrenamiento o alimentación, o un historial de trastorno de la conducta alimentaria.",
            fontSize = 12.5.sp,
            color = TextSecondary,
            lineHeight = 17.sp,
            modifier = Modifier.padding(top = 2.dp)
        )
    }
    Text(
        "Esto no te impide usar la app — solo ajustamos con más cuidado algunas funciones de análisis.",
        fontSize = 11.sp,
        color = TextMuted,
        lineHeight = 15.sp
    )
}

// ── Pantalla 7: Selección de plan ──────────────────────────────────────────────

@Composable
private fun StepPlan(viewModel: OnboardingViewModel, uiState: OnboardingUiState) {
    LaunchedEffect(uiState.templatesReady, uiState.daysPerWeek, uiState.equipmentProfile, uiState.experienceMonths, uiState.goalIndex) {
        if (uiState.templatesReady) viewModel.refreshRecommendations()
    }
    LaunchedEffect(Unit) {
        if (GOAL_OPTIONS[uiState.goalIndex].trackingOnly) viewModel.setSelectedPlan(OnboardingPlan.NONE)
    }

    CompactBadge(icon = Icons.Outlined.CalendarMonth, accent = STEP_ACCENTS[6])
    StepHeader("Elige tu plan de entrenamiento", "Puedes cambiarlo o personalizarlo después")

    if (!uiState.templatesReady) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CircularProgressIndicator(color = Primary, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
            Text("Buscando el mejor plan para ti...", fontSize = 13.sp, color = TextSecondary)
        }
    } else if (uiState.recommendedTemplates.isNotEmpty()) {
        SectionLabel("Basado en lo que nos contaste")
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            uiState.recommendedTemplates.forEach { template ->
                RecommendedTemplateCard(
                    template = template,
                    selected = uiState.selectedTemplateId == template.id,
                    warnings = viewModel.injuryWarnings(template),
                    onClick = { viewModel.setSelectedTemplate(template.id) }
                )
            }
        }
    }

    SectionLabel("O elige una opción clásica")
    val plans = listOf(
        OnboardingPlan.DAYS_5 to PlanInfo(
            "5 días / semana",
            "Rutina completa por grupos musculares: Espalda+Bíceps, Piernas (x2), Cardio+Core, Pecho+Hombros+Tríceps.",
            Icons.Outlined.CalendarMonth
        ),
        OnboardingPlan.PPL to PlanInfo(
            "Push / Pull / Legs",
            "3 días: Push, Pull, Piernas. Ideal para equilibrio entre volumen y descanso.",
            Icons.Outlined.Repeat
        ),
        OnboardingPlan.FULL_BODY to PlanInfo(
            "Full Body — 3 días",
            "Una rutina para 3 días. Trabaja todo el cuerpo cada sesión. Perfecto para principiantes.",
            Icons.Outlined.Bolt
        ),
        OnboardingPlan.NONE to PlanInfo(
            "Empezar desde cero",
            "No creo ninguna rutina ahora. La configuraré manualmente.",
            Icons.Outlined.EditNote
        )
    )
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        plans.forEach { (plan, info) ->
            PlanCard(
                icon = info.icon,
                title = info.title,
                desc = info.desc,
                selected = uiState.selectedTemplateId == null && uiState.selectedPlan == plan,
                onClick = { viewModel.setSelectedPlan(plan) }
            )
        }
    }

    if (uiState.error != null) {
        Text(uiState.error, color = ErrorColor, fontSize = 13.sp, textAlign = TextAlign.Center)
    }
}

private data class PlanInfo(val title: String, val desc: String, val icon: ImageVector)

@Composable
private fun RecommendedTemplateCard(template: ProgramTemplate, selected: Boolean, warnings: List<String>, onClick: () -> Unit) {
    val borderColor by animateColorAsState(
        if (selected) Primary else Color(0x12FFFFFF),
        tween(220),
        label = "templateBorder"
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.linearGradient(
                    if (selected) listOf(Color(0xFF221F45), Color(0xFF16152E))
                    else listOf(CardSurface, CardSurface)
                )
            )
            .border(1.dp, borderColor, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(15.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(100.dp))
                    .background(Primary.copy(alpha = 0.18f))
                    .padding(horizontal = 9.dp, vertical = 4.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = PrimaryLight, modifier = Modifier.size(11.dp))
                    Text("RECOMENDADO", color = PrimaryLight, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp)
                }
            }
            Spacer(Modifier.weight(1f))
            SelectionIndicator(selected = selected, accent = Primary, multiSelect = false)
        }
        Text(template.name, fontFamily = SpaceGrotesk, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
        Text(template.subtitle, fontSize = 12.sp, color = TextSecondary, lineHeight = 16.sp)
        Text("${template.daysPerWeek} días/semana", fontSize = 11.sp, color = TextMuted)
        if (template.whyThis.isNotEmpty()) {
            Text("Por qué este: ${template.whyThis}", fontSize = 11.5.sp, color = GreenAccent, lineHeight = 15.sp)
        }
        if (warnings.isNotEmpty()) {
            Text(
                "Ojo: incluye ${warnings.joinToString(", ")} — puedes sustituirlo después si te molesta.",
                fontSize = 11.5.sp,
                color = AmberAccent,
                lineHeight = 15.sp
            )
        }
    }
}

// ── Pantalla 8: Demo IA de nutrición ────────────────────────────────────────────

private val DEMO_EXAMPLE = ScannedMacros(
    description = "Completo italiano + papas fritas",
    calories = 640,
    proteinG = 22.0,
    carbsG = 58.0,
    fatG = 35.0,
    fiberG = 4.0,
    confidence = "media",
    source = MacroSource.AI_ESTIMATE
)

@Composable
private fun StepNutritionDemo(error: String?) {
    val context = LocalContext.current
    val nutritionViewModel: NutritionViewModel = viewModel()
    val scanState by nutritionViewModel.scanState.collectAsState()
    var demoExample by remember { mutableStateOf<ScannedMacros?>(null) }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicturePreview()
    // chargeQuota = false: la demo del onboarding no debe gastar uno de los análisis gratis del
    // mes antes de que el usuario haya empezado a usar la app de verdad (roadmap §3/§4).
    ) { bitmap -> bitmap?.let { demoExample = null; nutritionViewModel.scanFood(it, chargeQuota = false) } }

    val cameraPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> if (granted) cameraLauncher.launch(null) }

    MacroRingsArt()
    StepHeader(
        "Así entendemos tu comida",
        "Escanea un plato o mira un ejemplo. El resultado siempre es una estimación que puedes editar — nunca un dato final."
    )

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedButton(
            onClick = { nutritionViewModel.dismissScan(); demoExample = DEMO_EXAMPLE },
            modifier = Modifier.weight(1f).height(48.dp),
            shape = RoundedCornerShape(13.dp),
            contentPadding = PaddingValues(horizontal = 10.dp),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = PrimaryLight),
            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0x33FFFFFF))
        ) {
            Icon(Icons.Outlined.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(7.dp))
            Text("Ver ejemplo", fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1)
        }

        Button(
            onClick = {
                demoExample = null
                val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                if (granted) cameraLauncher.launch(null) else cameraPermLauncher.launch(Manifest.permission.CAMERA)
            },
            modifier = Modifier.weight(1f).height(48.dp),
            contentPadding = PaddingValues(horizontal = 10.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Secondary.copy(alpha = 0.16f), contentColor = Secondary),
            shape = RoundedCornerShape(13.dp)
        ) {
            Icon(Icons.Outlined.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(7.dp))
            Text("Tomar foto", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }

    val effectiveResult = demoExample ?: (scanState as? ScanState.Success)?.result
    when {
        demoExample == null && scanState is ScanState.Loading -> Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CircularProgressIndicator(color = Primary, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
            Text("Analizando con IA...", fontSize = 13.sp, color = TextSecondary)
        }
        demoExample == null && scanState is ScanState.Error -> Text(
            (scanState as ScanState.Error).message, color = ErrorColor, fontSize = 13.sp
        )
        effectiveResult != null -> DemoResultCard(effectiveResult)
    }

    if (error != null) {
        Text(error, color = ErrorColor, fontSize = 13.sp, textAlign = TextAlign.Center)
    }
}

@Composable
private fun DemoResultCard(result: ScannedMacros) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF17182C), Color(0xFF131320))))
            .border(1.dp, Color(0x1FFFFFFF), RoundedCornerShape(16.dp))
            .padding(15.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(result.description, fontFamily = SpaceGrotesk, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MacroPill(Modifier.weight(1f), "${result.calories}", "kcal", TextPrimary)
            MacroPill(Modifier.weight(1f), "${result.proteinG.toInt()}g", "prot", PrimaryLight)
            MacroPill(Modifier.weight(1f), "${result.carbsG.toInt()}g", "carb", Secondary)
            MacroPill(Modifier.weight(1f), "${result.fatG.toInt()}g", "grasa", AmberAccent)
        }
        Text(
            "Confianza ${result.confidence} — estimación editable, ajústala si algo no cuadra.",
            fontSize = 11.sp,
            color = AmberAccent,
            lineHeight = 15.sp
        )
    }
}

@Composable
private fun MacroPill(modifier: Modifier, value: String, label: String, accent: Color) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(11.dp))
            .background(Color(0x0DFFFFFF))
            .padding(vertical = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, fontFamily = SpaceGrotesk, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = accent, maxLines = 1)
        Text(label, fontSize = 10.sp, color = TextMuted, maxLines = 1)
    }
}

// ── Overlay de creación del plan ───────────────────────────────────────────────

@Composable
private fun BuildingPlanOverlay() {
    Box(
        modifier = Modifier.fillMaxSize().background(Color(0xE60D0D0D)).zIndex(10f),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            PulseBadge(icon = Icons.Outlined.AutoAwesome, accent = Primary, size = 96.dp)
            Text(
                "Creando tu plan...",
                fontFamily = SpaceGrotesk,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
            Text("Esto puede tardar unos segundos", fontSize = 13.sp, color = TextSecondary)
        }
    }
}

// ── Componentes reutilizables ───────────────────────────────────────────────────

@Composable
private fun StepHeader(title: String, subtitle: String) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Text(
            title,
            fontFamily = SpaceGrotesk,
            fontSize = 23.sp,
            lineHeight = 29.sp,
            fontWeight = FontWeight.Bold,
            color = TextPrimary,
            textAlign = TextAlign.Center,
            letterSpacing = (-0.3).sp
        )
        Text(subtitle, fontSize = 13.sp, color = TextSecondary, textAlign = TextAlign.Center, lineHeight = 18.sp)
    }
}

// Versión chica de la insignia para los pasos densos (equipamiento, biometría, plan), donde
// una ilustración de 104dp dejaría el primer control fuera de pantalla en teléfonos cortos.
@Composable
private fun CompactBadge(icon: ImageVector, accent: Color) {
    PulseBadge(icon = icon, accent = accent, size = 56.dp)
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        color = TextMuted,
        letterSpacing = 0.4.sp,
        modifier = Modifier.fillMaxWidth()
    )
}

/** Fila de opción del onboarding: ícono tintado, texto y marca de selección animada.
 * `multiSelect = true` usa una marca cuadrada (varias respuestas posibles) en vez de circular. */
@Composable
private fun OptionRow(
    label: String,
    icon: ImageVector?,
    accent: Color,
    selected: Boolean,
    onClick: () -> Unit,
    subtitle: String? = null,
    multiSelect: Boolean = false,
    leading: (@Composable () -> Unit)? = null
) {
    val background by animateColorAsState(
        if (selected) accent.copy(alpha = 0.12f) else CardSurface,
        tween(220),
        label = "rowBg"
    )
    val border by animateColorAsState(
        if (selected) accent.copy(alpha = 0.75f) else Color(0x12FFFFFF),
        tween(220),
        label = "rowBorder"
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(background)
            .border(1.dp, border, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        when {
            leading != null -> leading()
            icon != null -> OptionIconTile(icon = icon, accent = accent, selected = selected)
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(label, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary, lineHeight = 19.sp)
            if (subtitle != null) {
                Text(subtitle, fontSize = 11.5.sp, color = TextSecondary, lineHeight = 15.sp)
            }
        }
        SelectionIndicator(selected = selected, accent = accent, multiSelect = multiSelect)
    }
}

@Composable
private fun SelectionIndicator(selected: Boolean, accent: Color, multiSelect: Boolean) {
    val shape = if (multiSelect) RoundedCornerShape(7.dp) else CircleShape
    val fill by animateColorAsState(
        if (selected) accent else Color.Transparent,
        tween(200),
        label = "indicatorFill"
    )
    val border by animateColorAsState(
        if (selected) accent else Color(0x33FFFFFF),
        tween(200),
        label = "indicatorBorder"
    )
    Box(
        modifier = Modifier
            .size(22.dp)
            .clip(shape)
            .background(fill)
            .border(1.5.dp, border, shape),
        contentAlignment = Alignment.Center
    ) {
        if (selected) {
            Icon(Icons.Default.Check, contentDescription = null, tint = Color(0xFF0D0D0D), modifier = Modifier.size(14.dp))
        }
    }
}

@Composable
private fun ChipOption(modifier: Modifier, label: String, selected: Boolean, accent: Color, onClick: () -> Unit) {
    val background by animateColorAsState(
        if (selected) accent.copy(alpha = 0.16f) else CardSurface,
        tween(200),
        label = "chipBg"
    )
    val border by animateColorAsState(
        if (selected) accent.copy(alpha = 0.8f) else Color(0x12FFFFFF),
        tween(200),
        label = "chipBorder"
    )
    val textColor by animateColorAsState(
        if (selected) accent else TextPrimary,
        tween(200),
        label = "chipText"
    )
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(13.dp))
            .background(background)
            .border(1.dp, border, RoundedCornerShape(13.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 13.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            fontFamily = SpaceGrotesk,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = textColor,
            maxLines = 1
        )
    }
}

@Composable
private fun PlanCard(icon: ImageVector, title: String, desc: String, selected: Boolean, onClick: () -> Unit) {
    val background by animateColorAsState(
        if (selected) Primary.copy(alpha = 0.12f) else CardSurface,
        tween(220),
        label = "planBg"
    )
    val border by animateColorAsState(
        if (selected) Primary.copy(alpha = 0.75f) else Color(0x12FFFFFF),
        tween(220),
        label = "planBorder"
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(background)
            .border(1.dp, border, RoundedCornerShape(16.dp))
            .clickable { onClick() }
            .padding(15.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        OptionIconTile(icon = icon, accent = Primary, selected = selected)
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontFamily = SpaceGrotesk, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
            Spacer(Modifier.height(4.dp))
            Text(desc, fontSize = 11.5.sp, color = TextSecondary, lineHeight = 16.sp)
        }
        SelectionIndicator(selected = selected, accent = Primary, multiSelect = false)
    }
}

@Composable
private fun OnboardingField(
    modifier: Modifier,
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    suffix: String
) {
    OutlinedTextField(
        value = value,
        onValueChange = { if (it.length <= 3 && it.all { c -> c.isDigit() }) onValueChange(it) },
        label = { Text(label) },
        placeholder = { Text(placeholder, color = TextMuted) },
        suffix = { Text(suffix, color = TextMuted, fontSize = 12.sp) },
        singleLine = true,
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        colors = onboardingFieldColors()
    )
}

@Composable
private fun onboardingFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor      = Primary,
    unfocusedBorderColor    = Color(0x1FFFFFFF),
    focusedTextColor        = TextPrimary,
    unfocusedTextColor      = TextPrimary,
    cursorColor             = Primary,
    focusedContainerColor   = CardSurface,
    unfocusedContainerColor = CardSurface,
    focusedLabelColor       = PrimaryLight,
    unfocusedLabelColor     = TextMuted
)
