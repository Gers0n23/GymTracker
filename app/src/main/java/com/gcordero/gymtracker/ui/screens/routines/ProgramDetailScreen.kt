package com.gcordero.gymtracker.ui.screens.routines

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gcordero.gymtracker.domain.model.ProgramDay
import com.gcordero.gymtracker.domain.model.ProgramExercise
import com.gcordero.gymtracker.domain.model.ProgramTemplate
import com.gcordero.gymtracker.ui.theme.AmberAccent
import com.gcordero.gymtracker.ui.theme.Background
import com.gcordero.gymtracker.ui.theme.Glass
import com.gcordero.gymtracker.ui.theme.GlassBorder
import com.gcordero.gymtracker.ui.theme.GreenAccent
import com.gcordero.gymtracker.ui.theme.Primary
import com.gcordero.gymtracker.ui.theme.PrimaryLight
import com.gcordero.gymtracker.ui.theme.SpaceGrotesk
import com.gcordero.gymtracker.ui.theme.SurfaceModal
import com.gcordero.gymtracker.ui.theme.TextMuted
import com.gcordero.gymtracker.ui.theme.TextPrimary
import com.gcordero.gymtracker.ui.theme.TextSecondary

/**
 * Ficha completa de un programa (roadmap §16.4 paso 3): "la lista completa de días con sus
 * ejercicios visible antes de comprometerse" (rediseno-rutinas.md §3) — nunca un resumen que
 * obligue a confiar a ciegas. "Usar este programa" COPIA cada día como rutina propia, nunca
 * referencia la plantilla (mecanismo 2 de rediseno-rutinas.md §4).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProgramDetailScreen(
    programId: String,
    onBack: () -> Unit,
    onProgramApplied: () -> Unit,
    viewModel: ProgramTemplateViewModel = viewModel()
) {
    val templates by viewModel.templates.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val isApplying by viewModel.isApplyingProgram.collectAsState()
    val useResult by viewModel.useProgramResult.collectAsState()

    val template = remember(templates, programId) { templates.firstOrNull { it.id == programId } }
    var showConfirm by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(template?.name ?: "", fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold, color = TextPrimary, fontSize = 17.sp, maxLines = 1)
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Volver", tint = TextSecondary)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
        },
        bottomBar = {
            if (template != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Background)
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Button(
                        onClick = { showConfirm = true },
                        enabled = !isApplying,
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Primary),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        if (isApplying) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                        } else {
                            Text("Usar este programa", fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }
                }
            }
        },
        containerColor = Background
    ) { padding ->
        Box(modifier = Modifier.padding(padding).fillMaxSize()) {
            when {
                isLoading && template == null -> CircularProgressIndicator(modifier = Modifier.align(Alignment.Center), color = Primary)
                template == null -> {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("No pudimos encontrar este programa", color = TextSecondary)
                    }
                }
                else -> ProgramDetailContent(template)
            }
        }
    }

    if (showConfirm && template != null) {
        AlertDialog(
            onDismissRequest = { showConfirm = false },
            title = { Text("Usar \"${template.name}\"", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Se agregarán ${template.days.size} rutina${if (template.days.size != 1) "s" else ""} a Mis rutinas.\n\nPuedes cambiar ejercicios, series y días cuando quieras — son tuyas.",
                    fontSize = 13.sp,
                    color = TextSecondary,
                    lineHeight = 19.sp
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showConfirm = false
                    viewModel.useProgram(template)
                }) { Text("Agregar", color = PrimaryLight, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showConfirm = false }) { Text("Ahora no", color = TextSecondary) }
            },
            containerColor = SurfaceModal
        )
    }

    when (val result = useResult) {
        is UseProgramResult.Success -> {
            AlertDialog(
                onDismissRequest = { viewModel.dismissUseProgramResult(); onProgramApplied() },
                title = { Text("Listo", color = TextPrimary, fontWeight = FontWeight.Bold) },
                text = {
                    Text(
                        "Se agregaron ${result.routineCount} rutina${if (result.routineCount != 1) "s" else ""} a Mis rutinas.",
                        fontSize = 13.sp,
                        color = TextSecondary
                    )
                },
                confirmButton = {
                    TextButton(onClick = { viewModel.dismissUseProgramResult(); onProgramApplied() }) {
                        Text("Ir a Mis rutinas", color = PrimaryLight, fontWeight = FontWeight.Bold)
                    }
                },
                containerColor = SurfaceModal
            )
        }
        is UseProgramResult.Error -> {
            AlertDialog(
                onDismissRequest = { viewModel.dismissUseProgramResult() },
                title = { Text("No se pudo agregar", color = TextPrimary, fontWeight = FontWeight.Bold) },
                text = { Text(result.message, fontSize = 13.sp, color = TextSecondary) },
                confirmButton = {
                    TextButton(onClick = { viewModel.dismissUseProgramResult() }) { Text("OK", color = PrimaryLight) }
                },
                containerColor = SurfaceModal
            )
        }
        null -> {}
    }
}

@Composable
private fun ProgramDetailContent(template: ProgramTemplate) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Text(template.subtitle, fontSize = 14.sp, color = TextSecondary, lineHeight = 20.sp)

        Text(
            "${template.daysPerWeek} días · ${ProgramLabels.duration(template.durationWeeks)} · ${ProgramLabels.equipmentProfile(template.equipmentProfileEnum)} · ~${template.estimatedSessionMinutes} min",
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = Primary
        )

        if (template.forWhom.isNotEmpty()) {
            InfoBlock(title = "Para quién es", body = template.forWhom, color = GreenAccent)
        }
        if (template.notForWhom.isNotEmpty()) {
            InfoBlock(title = "Para quién NO es", body = template.notForWhom, color = AmberAccent)
        }

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Los días", fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = TextPrimary)
            template.days.sortedBy { it.dayIndex }.forEach { day ->
                ProgramDayCard(day)
            }
        }

        if (template.authorNote.isNotEmpty()) {
            InfoBlock(title = "Nota", body = template.authorNote, color = TextMuted)
        }

        Text(
            "Estos programas son de carácter general y educativo. No sustituyen una evaluación médica ni kinesiológica.",
            fontSize = 11.sp,
            color = TextMuted,
            lineHeight = 16.sp
        )

        Spacer(Modifier.height(60.dp))
    }
}

@Composable
private fun InfoBlock(title: String, body: String, color: Color) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(color.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
            .border(1.dp, color.copy(alpha = 0.3f), RoundedCornerShape(14.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(title, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = color)
        Text(body, fontSize = 13.sp, color = TextSecondary, lineHeight = 19.sp)
    }
}

@Composable
private fun ProgramDayCard(day: ProgramDay) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Glass, RoundedCornerShape(14.dp))
            .border(1.dp, GlassBorder, RoundedCornerShape(14.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column {
            Text(day.name, fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TextPrimary)
            if (day.focus.isNotEmpty()) {
                Text(day.focus, fontSize = 12.sp, color = TextMuted)
            }
        }
        day.exercises.sortedBy { it.order }.forEach { exercise ->
            ProgramExerciseRow(exercise)
        }
    }
}

@Composable
private fun ProgramExerciseRow(exercise: ProgramExercise) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            exercise.nameSnapshot,
            fontSize = 13.sp,
            color = TextPrimary,
            modifier = Modifier.weight(1f),
            maxLines = 1
        )
        Text(
            "${exercise.targetSets} × ${exercise.repMin}-${exercise.repMax}",
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = TextSecondary,
            textAlign = TextAlign.End
        )
    }
}
