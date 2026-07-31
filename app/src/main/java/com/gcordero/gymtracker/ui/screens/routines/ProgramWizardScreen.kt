package com.gcordero.gymtracker.ui.screens.routines

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gcordero.gymtracker.domain.model.EquipmentProfile
import com.gcordero.gymtracker.domain.model.ProgramMatcher
import com.gcordero.gymtracker.domain.model.ProgramTemplate
import com.gcordero.gymtracker.domain.model.TrainingGoal
import com.gcordero.gymtracker.domain.model.WizardAnswers
import com.gcordero.gymtracker.ui.theme.Background
import com.gcordero.gymtracker.ui.theme.Glass
import com.gcordero.gymtracker.ui.theme.GlassBorder
import com.gcordero.gymtracker.ui.theme.GreenAccent
import com.gcordero.gymtracker.ui.theme.Primary
import com.gcordero.gymtracker.ui.theme.SpaceGrotesk
import com.gcordero.gymtracker.ui.theme.TextMuted
import com.gcordero.gymtracker.ui.theme.TextPrimary
import com.gcordero.gymtracker.ui.theme.TextSecondary

/**
 * Wizard "Arma mi plan" (roadmap §16.4 paso 4, rediseno-rutinas.md §5): 4 preguntas, matching
 * determinista vía [ProgramMatcher] — nunca llama a Gemini, no consume la cuota de IA del
 * roadmap §3. Devuelve exactamente 2 recomendaciones, nunca 1 ni 3+ (evita tanto la sensación
 * de resultado impuesto como la parálisis de elegir entre demasiadas).
 *
 * Nota de alcance: en el diseño original este wizard reemplaza la pantalla 7 del onboarding de
 * 8 pantallas (Fase B). Esa extensión de onboarding todavía no existe — hoy `OnboardingScreen`
 * solo tiene el flujo de 2 pasos original — así que esta pantalla se construyó standalone,
 * alcanzable desde "Explorar" en Rutinas, preguntando las 4 cosas siempre desde cero. Cuando
 * Fase B exista, el mismo mecanismo descrito en rediseno-rutinas.md §5 ("si ya tiene esos
 * campos, salta directo al resultado") se puede aplicar sin tocar `ProgramMatcher`.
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
        if (step < 4) return@remember emptyList()
        val d = days ?: return@remember emptyList()
        val eq = equipment ?: return@remember emptyList()
        val exp = experienceMonths ?: return@remember emptyList()
        val g = goal ?: return@remember emptyList()
        ProgramMatcher.recommend(templates, WizardAnswers(d, eq, exp, g))
    }

    Scaffold(
        topBar = {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onClose) {
                        Icon(Icons.Default.Close, contentDescription = "Cerrar", tint = TextSecondary)
                    }
                    Spacer(Modifier.weight(1f))
                    if (step < 4) {
                        Text("${step + 1} de 4", fontSize = 13.sp, color = TextMuted, fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.weight(1f))
                    Spacer(Modifier.width(48.dp))
                }
                if (step < 4) {
                    LinearProgressIndicator(
                        progress = { (step + 1) / 4f },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(3.dp),
                        color = Primary,
                        trackColor = GlassBorder
                    )
                }
            }
        },
        containerColor = Background
    ) { padding ->
        Box(modifier = Modifier.padding(padding).fillMaxSize()) {
            when (step) {
                0 -> WizardQuestion(
                    title = "¿Cuántos días a la semana puedes entrenar de verdad?",
                    subtitle = "Sé realista. Un plan de 3 días que cumples vale más que uno de 6 que abandonas.",
                    options = listOf(2, 3, 4, 5, 6).map { it.toString() to it },
                    onSelected = { days = it; step = 1 }
                )
                1 -> WizardQuestion(
                    title = "¿Dónde vas a entrenar?",
                    subtitle = null,
                    options = listOf(
                        "Gimnasio completo" to EquipmentProfile.FULL_GYM,
                        "Gimnasio básico — mancuernas, barra, poleas" to EquipmentProfile.FULL_GYM,
                        "Casa con mancuernas" to EquipmentProfile.HOME_DUMBBELL,
                        "Solo mi peso corporal" to EquipmentProfile.HOME_DUMBBELL
                    ),
                    onSelected = { equipment = it; step = 2 }
                )
                2 -> WizardQuestion(
                    title = "¿Cuánto llevas entrenando con pesas?",
                    subtitle = "No hay respuesta mejor. Solo cambia por dónde te conviene partir.",
                    options = listOf(
                        "Estoy empezando" to 0,
                        "Algunos meses" to 4,
                        "Más de un año" to 15,
                        "Varios años, sé lo que hago" to 36
                    ),
                    onSelected = { experienceMonths = it; step = 3 }
                )
                3 -> WizardQuestion(
                    title = "¿Qué quieres lograr en los próximos 3 meses?",
                    subtitle = null,
                    options = listOf(
                        "Ganar músculo" to TrainingGoal.HYPERTROPHY,
                        "Bajar grasa manteniendo músculo" to TrainingGoal.FAT_LOSS,
                        "Ser más fuerte" to TrainingGoal.STRENGTH,
                        "Estar sano y activo" to TrainingGoal.GENERAL_HEALTH
                    ),
                    onSelected = { goal = it; step = 4 }
                )
                else -> WizardResults(
                    results = results,
                    onProgramClick = onProgramClick,
                    onViewCatalog = onViewCatalog,
                    onBuildFromScratch = onBuildFromScratch
                )
            }
        }
    }
}

@Composable
private fun <T> WizardQuestion(
    title: String,
    subtitle: String?,
    options: List<Pair<String, T>>,
    onSelected: (T) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.Top
    ) {
        Text(title, fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold, fontSize = 22.sp, color = TextPrimary, lineHeight = 28.sp)
        if (subtitle != null) {
            Spacer(Modifier.height(8.dp))
            Text(subtitle, fontSize = 13.5.sp, color = TextSecondary, lineHeight = 19.sp)
        }
        Spacer(Modifier.height(28.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            options.forEach { (label, value) ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Glass)
                        .border(1.dp, GlassBorder, RoundedCornerShape(14.dp))
                        .clickable { onSelected(value) }
                        .padding(horizontal = 18.dp, vertical = 16.dp)
                ) {
                    Text(label, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                }
            }
        }
    }
}

@Composable
private fun WizardResults(
    results: List<ProgramTemplate>,
    onProgramClick: (String) -> Unit,
    onViewCatalog: () -> Unit,
    onBuildFromScratch: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.Top
    ) {
        if (results.isEmpty()) {
            Text(
                "Todavía no tenemos un programa curado para lo que nos contaste",
                fontFamily = SpaceGrotesk,
                fontWeight = FontWeight.Bold,
                fontSize = 19.sp,
                color = TextPrimary,
                lineHeight = 25.sp
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "No queremos recomendarte algo que no vas a poder cumplir. Arma tu rutina eligiendo ejercicios de la biblioteca, filtrados por el equipamiento que sí tienes.",
                fontSize = 13.5.sp,
                color = TextSecondary,
                lineHeight = 20.sp
            )
        } else {
            Text("Esto te recomendamos", fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold, fontSize = 22.sp, color = TextPrimary)
            Spacer(Modifier.height(16.dp))
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                results.forEach { template ->
                    WizardResultCard(template, onClick = { onProgramClick(template.id) })
                }
            }
        }

        Spacer(Modifier.weight(1f))
        Spacer(Modifier.height(16.dp))
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                "Ver todos los programas",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = Primary,
                modifier = Modifier.clickable(onClick = onViewCatalog)
            )
            Text(
                "Prefiero armar la mía desde cero",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextSecondary,
                modifier = Modifier.clickable(onClick = onBuildFromScratch)
            )
        }
    }
}

@Composable
private fun WizardResultCard(template: ProgramTemplate, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Glass)
            .border(1.dp, GlassBorder, RoundedCornerShape(16.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(template.name, fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = TextPrimary)
        Text(template.subtitle, fontSize = 12.5.sp, color = TextMuted, lineHeight = 17.sp)
        Text(
            "${template.daysPerWeek} días · ${ProgramLabels.duration(template.durationWeeks)} · ${ProgramLabels.equipmentProfile(template.equipmentProfileEnum)}",
            fontSize = 12.sp,
            color = TextSecondary
        )
        if (template.whyThis.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(GreenAccent.copy(alpha = 0.1f), RoundedCornerShape(10.dp))
                    .padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Column {
                    Text("Por qué este", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = GreenAccent)
                    Text(template.whyThis, fontSize = 12.5.sp, color = TextSecondary, lineHeight = 17.sp)
                }
            }
        }
        Button(
            onClick = onClick,
            modifier = Modifier.fillMaxWidth().height(44.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Primary),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text("Ver el plan completo", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 13.sp)
        }
    }
}
