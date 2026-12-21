package com.gcordero.gymtracker.ui.screens.routines

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material.icons.outlined.SportsGymnastics
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gcordero.gymtracker.domain.model.EquipmentProfile
import com.gcordero.gymtracker.domain.model.ProgramMatcher
import com.gcordero.gymtracker.domain.model.ProgramTemplate
import com.gcordero.gymtracker.domain.model.TrainingGoal
import com.gcordero.gymtracker.domain.model.WizardAnswers
import com.gcordero.gymtracker.ui.components.ScrollFadeEdge
import com.gcordero.gymtracker.ui.components.WizardBackdrop
import com.gcordero.gymtracker.ui.components.WizardOptionRow
import com.gcordero.gymtracker.ui.components.WizardScaffold
import com.gcordero.gymtracker.ui.components.WizardStepBadge
import com.gcordero.gymtracker.ui.components.WizardStepHeader
import com.gcordero.gymtracker.ui.theme.Background
import com.gcordero.gymtracker.ui.theme.GlassBorder
import com.gcordero.gymtracker.ui.theme.GymDimens
import com.gcordero.gymtracker.ui.theme.GymShapes
import com.gcordero.gymtracker.ui.theme.MuscleReady
import com.gcordero.gymtracker.ui.theme.Primary
import com.gcordero.gymtracker.ui.theme.PrimaryLight
import com.gcordero.gymtracker.ui.theme.Secondary
import com.gcordero.gymtracker.ui.theme.Spacing
import com.gcordero.gymtracker.ui.theme.Surface
import com.gcordero.gymtracker.ui.theme.TextMuted
import com.gcordero.gymtracker.ui.theme.TextPrimary
import com.gcordero.gymtracker.ui.theme.TextSecondary

private const val WIZARD_STEPS = 4

/** Un color por pregunta, igual que en el onboarding: el fondo cambia de temperatura al avanzar. */
private val STEP_ACCENTS = listOf(Primary, Secondary, PrimaryLight, MuscleReady)

/**
 * Wizard "Arma mi plan" (roadmap §16.4 paso 4, rediseno-rutinas.md §5): 4 preguntas, matching
 * determinista vía [ProgramMatcher] — nunca llama a Gemini, no consume la cuota de IA del
 * roadmap §3. Devuelve exactamente 2 recomendaciones, nunca 1 ni 3+ (evita tanto la sensación
 * de resultado impuesto como la parálisis de elegir entre demasiadas).
 *
 * Usa el mismo chrome y los mismos controles que el onboarding (`WizardScaffold`,
 * `WizardOptionRow`). Antes tenía su propio `Scaffold` con `topBar`, que con
 * `enableEdgeToEdge()` activo no aplica insets a un `Column` plano: el botón de cerrar
 * quedaba bajo la barra de estado, fuera del alcance del dedo. Tampoco había forma de
 * volver a la pregunta anterior una vez respondida.
 *
 * Nota de alcance: en el diseño original este wizard reemplaza la pantalla 7 del onboarding de
 * 8 pantallas (Fase B). Cuando esa fase exista, el mecanismo descrito en rediseno-rutinas.md §5
 * ("si ya tiene esos campos, salta directo al resultado") se puede aplicar sin tocar
 * `ProgramMatcher`.
 */
@Composable
fun ProgramWizardScreen(
    onClose: () -> Unit,
    onProgramClick: (String) -> Unit,
    onViewCatalog: () -> Unit,
    onBuildFromScratch: () -> Unit,
    viewModel: ProgramTemplateViewModel = viewModel()
) {
    val templates by viewModel.templates.collectAsState()

    var step by rememberSaveable { mutableIntStateOf(0) }
    var days by rememberSaveable { mutableStateOf<Int?>(null) }
    var equipment by rememberSaveable { mutableStateOf<EquipmentProfile?>(null) }
    var experienceMonths by rememberSaveable { mutableStateOf<Int?>(null) }
    var goal by rememberSaveable { mutableStateOf<TrainingGoal?>(null) }

    val results = remember(templates, days, equipment, experienceMonths, goal, step) {
        if (step < WIZARD_STEPS) return@remember emptyList()
        val d = days ?: return@remember emptyList()
        val eq = equipment ?: return@remember emptyList()
        val exp = experienceMonths ?: return@remember emptyList()
        val g = goal ?: return@remember emptyList()
        ProgramMatcher.recommend(templates, WizardAnswers(d, eq, exp, g))
    }

    if (step >= WIZARD_STEPS) {
        WizardResults(
            results = results,
            onBack = { step = WIZARD_STEPS - 1 },
            onProgramClick = onProgramClick,
            onViewCatalog = onViewCatalog,
            onBuildFromScratch = onBuildFromScratch
        )
        return
    }

    // Cada pregunta avanza sola al elegir, así que no hay CTA: un toque por pregunta.
    // El botón "Continuar" sobraría y sumaría un toque a un flujo de 4 pasos.
    WizardScaffold(
        step = step,
        totalSteps = WIZARD_STEPS,
        accent = STEP_ACCENTS[step.coerceIn(0, STEP_ACCENTS.lastIndex)],
        ctaLabel = "",
        ctaEnabled = false,
        onCta = {},
        onBack = { step-- },
        onClose = onClose,
        showCta = false
    ) { currentStep ->
        when (currentStep) {
            0 -> WizardQuestion(
                icon = Icons.Outlined.CalendarMonth,
                accent = STEP_ACCENTS[0],
                title = "¿Cuántos días a la semana puedes entrenar de verdad?",
                subtitle = "Sé realista. Un plan de 3 días que cumples vale más que uno de 6 que abandonas.",
                selected = days,
                options = listOf(
                    Triple("2 días", Icons.Outlined.SelfImprovement, 2),
                    Triple("3 días", Icons.Outlined.FitnessCenter, 3),
                    Triple("4 días", Icons.Outlined.FitnessCenter, 4),
                    Triple("5 días", Icons.Outlined.Bolt, 5),
                    Triple("6 días", Icons.Outlined.LocalFireDepartment, 6)
                ),
                onSelected = { days = it; step = 1 }
            )
            1 -> WizardQuestion(
                icon = Icons.Outlined.Home,
                accent = STEP_ACCENTS[1],
                title = "¿Dónde vas a entrenar?",
                subtitle = "Solo recomendamos programas que puedas hacer con lo que tienes a mano.",
                selected = equipment,
                options = listOf(
                    Triple("Gimnasio completo", Icons.Outlined.FitnessCenter, EquipmentProfile.FULL_GYM),
                    Triple("Gimnasio básico", Icons.Outlined.FitnessCenter, EquipmentProfile.FULL_GYM),
                    Triple("Casa con mancuernas", Icons.Outlined.Home, EquipmentProfile.HOME_DUMBBELL),
                    Triple("Solo mi peso corporal", Icons.Outlined.SportsGymnastics, EquipmentProfile.HOME_DUMBBELL)
                ),
                subtitles = listOf(null, "Mancuernas, barra y poleas", null, null),
                onSelected = { equipment = it; step = 2 }
            )
            2 -> WizardQuestion(
                icon = Icons.Outlined.TrendingUp,
                accent = STEP_ACCENTS[2],
                title = "¿Cuánto llevas entrenando con pesas?",
                subtitle = "No hay respuesta mejor. Solo cambia por dónde te conviene partir.",
                selected = experienceMonths,
                options = listOf(
                    Triple("Estoy empezando", Icons.Outlined.SelfImprovement, 0),
                    Triple("Algunos meses", Icons.Outlined.TrendingUp, 4),
                    Triple("Más de un año", Icons.Outlined.FitnessCenter, 15),
                    Triple("Varios años, sé lo que hago", Icons.Outlined.Bolt, 36)
                ),
                onSelected = { experienceMonths = it; step = 3 }
            )
            else -> WizardQuestion(
                icon = Icons.Outlined.LocalFireDepartment,
                accent = STEP_ACCENTS[3],
                title = "¿Qué quieres lograr en los próximos 3 meses?",
                subtitle = null,
                selected = goal,
                options = listOf(
                    Triple("Ganar músculo", Icons.Outlined.FitnessCenter, TrainingGoal.HYPERTROPHY),
                    Triple("Bajar grasa manteniendo músculo", Icons.Outlined.LocalFireDepartment, TrainingGoal.FAT_LOSS),
                    Triple("Ser más fuerte", Icons.Outlined.Bolt, TrainingGoal.STRENGTH),
                    Triple("Estar sano y activo", Icons.Outlined.FavoriteBorder, TrainingGoal.GENERAL_HEALTH)
                ),
                onSelected = { goal = it; step = 4 }
            )
        }
    }
}

// ── Una pregunta ──────────────────────────────────────────────────────────────

@Composable
private fun <T> ColumnScope.WizardQuestion(
    icon: ImageVector,
    accent: Color,
    title: String,
    subtitle: String?,
    selected: T?,
    options: List<Triple<String, ImageVector, T>>,
    onSelected: (T) -> Unit,
    subtitles: List<String?> = emptyList()
) {
    WizardStepBadge(icon = icon, accent = accent, size = 72.dp)
    WizardStepHeader(title = title, subtitle = subtitle)
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(GymDimens.listGap)
    ) {
        options.forEachIndexed { index, (label, optionIcon, value) ->
            WizardOptionRow(
                label = label,
                subtitle = subtitles.getOrNull(index),
                icon = optionIcon,
                accent = accent,
                selected = selected == value,
                onClick = { onSelected(value) }
            )
        }
    }
}

// ── Resultado ─────────────────────────────────────────────────────────────────

@Composable
private fun WizardResults(
    results: List<ProgramTemplate>,
    onBack: () -> Unit,
    onProgramClick: (String) -> Unit,
    onViewCatalog: () -> Unit,
    onBuildFromScratch: () -> Unit
) {
    BackHandler { onBack() }

    Box(modifier = Modifier.fillMaxSize().background(Background)) {
        WizardBackdrop(MuscleReady)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Spacing.sm, vertical = Spacing.xs),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Default.Close, contentDescription = "Volver a las preguntas", tint = TextSecondary)
                }
            }

            Box(modifier = Modifier.weight(1f)) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = GymDimens.screenPadding)
                        .padding(bottom = Spacing.xxl),
                    verticalArrangement = Arrangement.spacedBy(Spacing.md)
                ) {
                    if (results.isEmpty()) {
                        Text(
                            "Todavía no tenemos un programa curado para lo que nos contaste",
                            style = MaterialTheme.typography.headlineMedium,
                            color = TextPrimary
                        )
                        Text(
                            "No queremos recomendarte algo que no vas a poder cumplir. Arma tu rutina " +
                                "eligiendo ejercicios de la biblioteca, filtrados por el equipamiento que sí tienes.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    } else {
                        Text(
                            "Esto te recomendamos",
                            style = MaterialTheme.typography.headlineLarge,
                            color = TextPrimary
                        )
                        results.forEach { template ->
                            WizardResultCard(template, onClick = { onProgramClick(template.id) })
                        }
                    }

                    Spacer(Modifier.height(Spacing.sm))
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(Spacing.md)
                    ) {
                        Text(
                            "Ver todos los programas",
                            style = MaterialTheme.typography.titleSmall,
                            color = Primary,
                            modifier = Modifier.clickable(onClick = onViewCatalog)
                        )
                        Text(
                            "Prefiero armar la mía desde cero",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextSecondary,
                            modifier = Modifier.clickable(onClick = onBuildFromScratch)
                        )
                    }
                }

                ScrollFadeEdge(modifier = Modifier.align(Alignment.BottomCenter))
            }

            Spacer(Modifier.navigationBarsPadding().height(Spacing.sm))
        }
    }
}

@Composable
private fun WizardResultCard(template: ProgramTemplate, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(GymShapes.card)
            .background(Surface)
            .border(GymDimens.hairline, GlassBorder, GymShapes.card)
            .padding(GymDimens.cardPadding),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm)
    ) {
        Text(template.name, style = MaterialTheme.typography.titleLarge, color = TextPrimary)
        Text(template.subtitle, style = MaterialTheme.typography.bodySmall, color = TextMuted)
        Text(
            "${template.daysPerWeek} días · ${ProgramLabels.duration(template.durationWeeks)} · " +
                ProgramLabels.equipmentProfile(template.equipmentProfileEnum),
            style = MaterialTheme.typography.labelMedium,
            color = TextSecondary
        )
        if (template.whyThis.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MuscleReady.copy(alpha = 0.1f), GymShapes.cardInner)
                    .padding(Spacing.sm + Spacing.xxs)
            ) {
                Text("Por qué este", style = MaterialTheme.typography.labelSmall, color = MuscleReady)
                Text(template.whyThis, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
        }
        Button(
            onClick = onClick,
            modifier = Modifier.fillMaxWidth().height(44.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Primary),
            shape = GymShapes.field
        ) {
            Text("Ver el plan completo", style = MaterialTheme.typography.labelLarge, color = Color.White)
        }
    }
}
