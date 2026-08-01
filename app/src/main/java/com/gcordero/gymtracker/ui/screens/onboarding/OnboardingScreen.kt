package com.gcordero.gymtracker.ui.screens.onboarding

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import com.gcordero.gymtracker.domain.model.EquipmentProfile
import com.gcordero.gymtracker.domain.model.ProgramTemplate
import com.gcordero.gymtracker.ui.screens.metrics.MacroSource
import com.gcordero.gymtracker.ui.screens.metrics.ScanState
import com.gcordero.gymtracker.ui.screens.metrics.ScannedMacros
import com.gcordero.gymtracker.ui.screens.nutrition.NutritionViewModel
import com.gcordero.gymtracker.ui.theme.Background
import com.gcordero.gymtracker.ui.theme.Error as ErrorColor
import com.gcordero.gymtracker.ui.theme.GreenAccent
import com.gcordero.gymtracker.ui.theme.AmberAccent
import com.gcordero.gymtracker.ui.theme.Primary
import com.gcordero.gymtracker.ui.theme.PrimaryDim
import com.gcordero.gymtracker.ui.theme.PrimaryLight
import com.gcordero.gymtracker.ui.theme.Surface as CardSurface
import com.gcordero.gymtracker.ui.theme.TextMuted
import com.gcordero.gymtracker.ui.theme.TextPrimary
import com.gcordero.gymtracker.ui.theme.TextSecondary

private const val TOTAL_STEPS = 8

@Composable
fun OnboardingScreen(
    onFinished: () -> Unit,
    viewModel: OnboardingViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    var step by remember { mutableIntStateOf(0) }

    LaunchedEffect(uiState.isDone) {
        if (uiState.isDone) onFinished()
    }

    Box(modifier = Modifier.fillMaxSize().background(Background)) {
        Column(modifier = Modifier.fillMaxSize()) {
            // ── Header con progreso ─────────────────────────────────────────
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (step > 0) {
                        IconButton(onClick = { step-- }, modifier = Modifier.size(36.dp)) {
                            Text("←", color = TextSecondary, fontSize = 18.sp)
                        }
                    } else {
                        Spacer(Modifier.size(36.dp))
                    }
                    Spacer(Modifier.weight(1f))
                    Text(
                        "Paso ${step + 1} de $TOTAL_STEPS",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextMuted
                    )
                    Spacer(Modifier.weight(1f))
                    Spacer(Modifier.size(36.dp))
                }
                LinearProgressIndicator(
                    progress = { (step + 1) / TOTAL_STEPS.toFloat() },
                    modifier = Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)),
                    color = Primary,
                    trackColor = Color(0xFF333333)
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                when (step) {
                    0 -> StepGoal(
                        goalIndex = uiState.goalIndex,
                        onSelect  = viewModel::setGoalIndex,
                        onNext    = { step = 1 }
                    )
                    1 -> StepWhy(
                        why    = uiState.why,
                        onWhy  = viewModel::setWhy,
                        onNext = { step = 2 }
                    )
                    2 -> StepChangeStage(
                        selected = uiState.changeStage,
                        onSelect = { viewModel.setChangeStage(it); step = 3 }
                    )
                    3 -> StepExperience(
                        equipmentProfile  = uiState.equipmentProfile,
                        experienceMonths  = uiState.experienceMonths,
                        daysPerWeek       = uiState.daysPerWeek,
                        onEquipment       = viewModel::setEquipmentProfile,
                        onExperience      = viewModel::setExperienceMonths,
                        onDays            = viewModel::setDaysPerWeek,
                        onNext            = { step = 4 }
                    )
                    4 -> StepInjuries(
                        injuries   = uiState.injuries,
                        onToggle   = viewModel::toggleInjury,
                        onNext     = { step = 5 }
                    )
                    5 -> StepBiometrics(
                        isMale               = uiState.isMale,
                        age                  = uiState.age,
                        heightCm             = uiState.heightCm,
                        dietaryRestrictions  = uiState.dietaryRestrictions,
                        safetyExclusion      = uiState.safetyExclusion,
                        onSetMale            = viewModel::setIsMale,
                        onSetAge             = viewModel::setAge,
                        onSetHeight          = viewModel::setHeightCm,
                        onToggleDiet         = viewModel::toggleDietaryRestriction,
                        onSetSafety          = viewModel::setSafetyExclusion,
                        onNext               = { step = 6 }
                    )
                    6 -> StepPlan(
                        viewModel      = viewModel,
                        uiState        = uiState,
                        onNext         = { step = 7 }
                    )
                    else -> StepNutritionDemo(
                        isLoading = uiState.isLoading,
                        error     = uiState.error,
                        onFinish  = viewModel::finish
                    )
                }
            }
        }

        if (uiState.isLoading) {
            Box(
                modifier = Modifier.fillMaxSize().background(Color(0xCC0D0D0D)).zIndex(10f),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    CircularProgressIndicator(color = Primary, strokeWidth = 3.dp, modifier = Modifier.size(48.dp))
                    Text("Creando tu plan...", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = TextPrimary)
                    Text("Esto puede tardar unos segundos", fontSize = 12.sp, color = TextSecondary)
                }
            }
        }
    }
}

// ── Pantalla 1: Meta ───────────────────────────────────────────────────────────

@Composable
private fun StepGoal(goalIndex: Int, onSelect: (Int) -> Unit, onNext: () -> Unit) {
    StepHeader("¿Qué buscas lograr?", "Personalizamos tu plan según tu objetivo")
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        GOAL_OPTIONS.forEachIndexed { i, option ->
            SelectableRow(
                label    = option.label,
                emoji    = option.emoji,
                selected = goalIndex == i,
                onClick  = { onSelect(i) }
            )
        }
    }
    Spacer(Modifier.height(4.dp))
    ContinueButton(onClick = onNext)
}

// ── Pantalla 2: El "por qué" ───────────────────────────────────────────────────

@Composable
private fun StepWhy(why: String, onWhy: (String) -> Unit, onNext: () -> Unit) {
    StepHeader("¿Por qué te importa esto ahora?", "Nadie más ve esta respuesta. Nos ayuda a acompañarte mejor en el camino.")
    OutlinedTextField(
        value = why,
        onValueChange = onWhy,
        placeholder = { Text("Ej: quiero sentirme con más energía en el día a día", color = TextMuted) },
        modifier = Modifier.fillMaxWidth().heightIn(min = 100.dp),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        colors = onboardingFieldColors()
    )
    Spacer(Modifier.height(4.dp))
    ContinueButton(onClick = onNext)
    TextButton(onClick = onNext) {
        Text("Prefiero no responder", color = TextSecondary, fontSize = 13.sp)
    }
}

// ── Pantalla 3: Disposición al cambio ──────────────────────────────────────────

@Composable
private fun StepChangeStage(selected: ChangeStage?, onSelect: (ChangeStage) -> Unit) {
    StepHeader("¿Dónde estás hoy con tu entrenamiento?", "No hay respuesta incorrecta — esto solo nos ayuda a hablarte de la forma correcta.")
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ChangeStage.entries.forEach { stage ->
            SelectableRow(
                label    = stage.label,
                emoji    = stage.emoji,
                selected = selected == stage,
                onClick  = { onSelect(stage) }
            )
        }
    }
}

// ── Pantalla 4: Experiencia + equipamiento + días ──────────────────────────────

private val EQUIPMENT_OPTIONS = listOf(
    "Gimnasio completo" to EquipmentProfile.FULL_GYM,
    "Gimnasio básico — mancuernas, barra, poleas" to EquipmentProfile.FULL_GYM,
    "Casa con mancuernas" to EquipmentProfile.HOME_DUMBBELL,
    "Solo mi peso corporal" to EquipmentProfile.HOME_DUMBBELL
)

private val EXPERIENCE_OPTIONS = listOf(
    "Estoy empezando" to 0,
    "Algunos meses" to 4,
    "Más de un año" to 15,
    "Varios años, sé lo que hago" to 36
)

@Composable
private fun StepExperience(
    equipmentProfile: EquipmentProfile?,
    experienceMonths: Int?,
    daysPerWeek: Int?,
    onEquipment: (EquipmentProfile) -> Unit,
    onExperience: (Int) -> Unit,
    onDays: (Int) -> Unit,
    onNext: () -> Unit
) {
    StepHeader("Tu punto de partida", "Así te recomendamos algo que de verdad puedas cumplir.")

    SectionLabel("¿Dónde vas a entrenar?")
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        EQUIPMENT_OPTIONS.forEach { (label, value) ->
            SelectableRow(label = label, emoji = null, selected = equipmentProfile == value, onClick = { onEquipment(value) })
        }
    }

    SectionLabel("¿Cuánto llevas entrenando con pesas?")
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        EXPERIENCE_OPTIONS.forEach { (label, value) ->
            SelectableRow(label = label, emoji = null, selected = experienceMonths == value, onClick = { onExperience(value) })
        }
    }

    SectionLabel("¿Cuántos días a la semana puedes entrenar de verdad?")
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(2, 3, 4, 5, 6).forEach { d ->
            ChipOption(
                modifier = Modifier.weight(1f),
                label    = d.toString(),
                selected = daysPerWeek == d,
                onClick  = { onDays(d) }
            )
        }
    }

    Spacer(Modifier.height(4.dp))
    ContinueButton(
        onClick = onNext,
        enabled = equipmentProfile != null && experienceMonths != null && daysPerWeek != null
    )
}

// ── Pantalla 5: Lesiones/limitaciones ──────────────────────────────────────────

private val INJURY_OPTIONS = listOf("rodilla" to "Rodilla", "hombro" to "Hombro", "lumbar" to "Lumbar (espalda baja)")

@Composable
private fun StepInjuries(injuries: Set<String>, onToggle: (String) -> Unit, onNext: () -> Unit) {
    StepHeader(
        "¿Alguna molestia o lesión que debamos tener en cuenta?",
        "No bloquea ningún ejercicio — solo te avisamos si un plan recomendado incluye alguno que podría no convenirte. Puedes marcar varias, o ninguna."
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        INJURY_OPTIONS.forEach { (tag, label) ->
            SelectableRow(label = label, emoji = null, selected = tag in injuries, onClick = { onToggle(tag) }, isCheckbox = true)
        }
    }
    Spacer(Modifier.height(4.dp))
    ContinueButton(onClick = onNext)
}

// ── Pantalla 6: Biometría + dieta + exclusión de seguridad ────────────────────

private val DIET_OPTIONS = listOf("vegetariano" to "Vegetariano", "vegano" to "Vegano", "sin_gluten" to "Sin gluten", "sin_lactosa" to "Sin lactosa")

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
    onSetSafety: (Boolean) -> Unit,
    onNext: () -> Unit
) {
    StepHeader("Unos datos más sobre ti", "Con esto calculamos tus objetivos de calorías y macros.")

    SectionLabel("Sexo biológico")
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        listOf(true to "Hombre", false to "Mujer").forEach { (isMaleOpt, label) ->
            ChipOption(modifier = Modifier.weight(1f), label = label, selected = isMale == isMaleOpt, onClick = { onSetMale(isMaleOpt) })
        }
    }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OnboardingField(modifier = Modifier.weight(1f), value = age, onValueChange = onSetAge, label = "Edad", placeholder = "25", suffix = "años")
        OnboardingField(modifier = Modifier.weight(1f), value = heightCm, onValueChange = onSetHeight, label = "Altura", placeholder = "175", suffix = "cm")
    }

    SectionLabel("¿Alguna restricción alimentaria? (opcional)")
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        DIET_OPTIONS.forEach { (tag, label) ->
            SelectableRow(label = label, emoji = null, selected = tag in dietaryRestrictions, onClick = { onToggleDiet(tag) }, isCheckbox = true)
        }
    }

    Spacer(Modifier.height(4.dp))
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(CardSurface)
            .border(1.dp, Color(0x12FFFFFF), RoundedCornerShape(12.dp))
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

    Spacer(Modifier.height(4.dp))
    ContinueButton(onClick = onNext)
}

// ── Pantalla 7: Selección de plan ──────────────────────────────────────────────

@Composable
private fun StepPlan(viewModel: OnboardingViewModel, uiState: OnboardingUiState, onNext: () -> Unit) {
    LaunchedEffect(uiState.templatesReady, uiState.daysPerWeek, uiState.equipmentProfile, uiState.experienceMonths, uiState.goalIndex) {
        if (uiState.templatesReady) viewModel.refreshRecommendations()
    }
    LaunchedEffect(Unit) {
        if (GOAL_OPTIONS[uiState.goalIndex].trackingOnly) viewModel.setSelectedPlan(OnboardingPlan.NONE)
    }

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
                    onClick  = { viewModel.setSelectedTemplate(template.id) }
                )
            }
        }
    }

    SectionLabel("O elige una opción clásica")
    val plans = listOf(
        OnboardingPlan.DAYS_5    to Triple("5 días / semana", "Rutina completa por grupos musculares: Espalda+Bíceps, Piernas (x2), Cardio+Core, Pecho+Hombros+Tríceps.", "🗓️"),
        OnboardingPlan.PPL       to Triple("Push / Pull / Legs", "3 días: Push, Pull, Piernas. Ideal para equilibrio entre volumen y descanso.", "🔄"),
        OnboardingPlan.FULL_BODY to Triple("Full Body — 3 días", "Una rutina para 3 días. Trabaja todo el cuerpo cada sesión. Perfecto para principiantes.", "⚡"),
        OnboardingPlan.NONE      to Triple("Empezar desde cero", "No creo ninguna rutina ahora. La configuraré manualmente.", "✏️")
    )
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        plans.forEach { (plan, triple) ->
            val (title, desc, emoji) = triple
            PlanCard(
                emoji    = emoji,
                title    = title,
                desc     = desc,
                selected = uiState.selectedTemplateId == null && uiState.selectedPlan == plan,
                onClick  = { viewModel.setSelectedPlan(plan) }
            )
        }
    }

    if (uiState.error != null) {
        Text(uiState.error, color = ErrorColor, fontSize = 13.sp, textAlign = TextAlign.Center)
    }

    Spacer(Modifier.height(4.dp))
    ContinueButton(onClick = onNext)
}

@Composable
private fun RecommendedTemplateCard(template: ProgramTemplate, selected: Boolean, warnings: List<String>, onClick: () -> Unit) {
    val bg     = if (selected) PrimaryDim else CardSurface
    val border = if (selected) Primary else Color(0x12FFFFFF)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(template.name, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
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
private fun StepNutritionDemo(
    isLoading: Boolean,
    error: String?,
    onFinish: () -> Unit
) {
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

    StepHeader(
        "Así entendemos tu comida",
        "Escanea un plato o mira un ejemplo. El resultado siempre es una estimación que puedes editar — nunca un dato final."
    )

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedButton(
            onClick = { nutritionViewModel.dismissScan(); demoExample = DEMO_EXAMPLE },
            modifier = Modifier.weight(1f).height(46.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = PrimaryLight),
            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0x44FFFFFF))
        ) { Text("Ver un ejemplo", fontSize = 13.sp, fontWeight = FontWeight.Medium) }

        Button(
            onClick = {
                demoExample = null
                val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                if (granted) cameraLauncher.launch(null) else cameraPermLauncher.launch(Manifest.permission.CAMERA)
            },
            modifier = Modifier.weight(1f).height(46.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Primary),
            shape = RoundedCornerShape(12.dp)
        ) { Text("Tomar una foto", fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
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

    Spacer(Modifier.height(4.dp))
    Button(
        onClick  = onFinish,
        modifier = Modifier.fillMaxWidth().height(52.dp),
        enabled  = !isLoading,
        colors   = ButtonDefaults.buttonColors(containerColor = Primary),
        shape    = RoundedCornerShape(13.dp)
    ) {
        if (isLoading) CircularProgressIndicator(Modifier.size(22.dp), color = Color.White, strokeWidth = 2.dp)
        else Text("¡Empezar!", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
    }
}

@Composable
private fun DemoResultCard(result: ScannedMacros) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(CardSurface)
            .border(1.dp, Color(0x12FFFFFF), RoundedCornerShape(14.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(result.description, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
        Text(
            "${result.calories} kcal · ${result.proteinG.toInt()}g prot · ${result.carbsG.toInt()}g carb · ${result.fatG.toInt()}g grasa",
            fontSize = 12.5.sp,
            color = TextSecondary
        )
        Text(
            "Confianza ${result.confidence} — estimación editable, ajústala si algo no cuadra.",
            fontSize = 11.sp,
            color = AmberAccent,
            lineHeight = 15.sp
        )
    }
}

// ── Componentes reutilizables ───────────────────────────────────────────────────

@Composable
private fun StepHeader(title: String, subtitle: String) {
    Text(title, fontSize = 21.sp, fontWeight = FontWeight.Bold, color = TextPrimary, textAlign = TextAlign.Center)
    Text(subtitle, fontSize = 13.sp, color = TextSecondary, textAlign = TextAlign.Center, lineHeight = 18.sp)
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

@Composable
private fun ContinueButton(onClick: () -> Unit, enabled: Boolean = true) {
    Button(
        onClick  = onClick,
        modifier = Modifier.fillMaxWidth().height(52.dp),
        enabled  = enabled,
        colors   = ButtonDefaults.buttonColors(containerColor = Primary),
        shape    = RoundedCornerShape(13.dp)
    ) {
        Text("Continuar", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
    }
}

@Composable
private fun SelectableRow(
    label: String,
    emoji: String?,
    selected: Boolean,
    onClick: () -> Unit,
    isCheckbox: Boolean = false
) {
    val bg     = if (selected) PrimaryDim else CardSurface
    val border = if (selected) Primary else Color(0x12FFFFFF)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (isCheckbox) {
            Checkbox(
                checked = selected,
                onCheckedChange = { onClick() },
                colors = CheckboxDefaults.colors(checkedColor = Primary, uncheckedColor = TextMuted)
            )
        } else if (emoji != null) {
            Text(emoji, fontSize = 18.sp)
        }
        Text(label, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = TextPrimary, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun ChipOption(modifier: Modifier, label: String, selected: Boolean, onClick: () -> Unit) {
    val bg     = if (selected) PrimaryDim else CardSurface
    val border = if (selected) Primary else Color(0x12FFFFFF)
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = TextPrimary)
    }
}

@Composable
private fun PlanCard(emoji: String, title: String, desc: String, selected: Boolean, onClick: () -> Unit) {
    val bg     = if (selected) PrimaryDim else CardSurface
    val border = if (selected) Primary else Color(0x12FFFFFF)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(14.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(emoji, fontSize = 22.sp, modifier = Modifier.padding(top = 2.dp))
        Column {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
            Spacer(Modifier.height(3.dp))
            Text(desc, fontSize = 11.sp, color = TextSecondary, lineHeight = 16.sp)
        }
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
        value         = value,
        onValueChange = { if (it.length <= 3 && it.all { c -> c.isDigit() }) onValueChange(it) },
        label         = { Text(label) },
        placeholder   = { Text(placeholder, color = TextMuted) },
        suffix        = { Text(suffix, color = TextMuted, fontSize = 12.sp) },
        singleLine    = true,
        modifier      = modifier,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        colors = onboardingFieldColors()
    )
}

@Composable
private fun onboardingFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor      = Primary,
    unfocusedBorderColor    = Color(0x33FFFFFF),
    focusedTextColor        = TextPrimary,
    unfocusedTextColor      = TextPrimary,
    cursorColor             = Primary,
    focusedContainerColor   = CardSurface,
    unfocusedContainerColor = CardSurface,
    focusedLabelColor       = PrimaryLight,
    unfocusedLabelColor     = TextMuted
)
