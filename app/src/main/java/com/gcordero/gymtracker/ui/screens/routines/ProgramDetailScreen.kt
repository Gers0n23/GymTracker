package com.gcordero.gymtracker.ui.screens.routines

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.style.TextOverflow
import com.gcordero.gymtracker.ui.theme.PrimaryVariant
import com.gcordero.gymtracker.ui.theme.Surface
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
import com.gcordero.gymtracker.domain.model.estimateProgramDayMinutes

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
        bottomBar = {
            if (template != null) {
                val palette = goalPalette(template.goalEnum)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Background, Background)))
                        .navigationBarsPadding()
                        .padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(Brush.horizontalGradient(listOf(Primary, PrimaryVariant)))
                            .clickable(enabled = !isApplying) { showConfirm = true },
                        contentAlignment = Alignment.Center
                    ) {
                        if (isApplying) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                        } else {
                            Text(
                                "Usar este programa · ${template.days.size} rutinas",
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        },
        containerColor = Background,
        contentWindowInsets = WindowInsets(0)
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
                else -> ProgramDetailContent(template, onBack)
            }
            // Velo bajo la barra de estado: el hero va a sangre y al hacer scroll el texto se cruzaba con la hora.
            Box(
                Modifier
                    .fillMaxWidth()
                    .windowInsetsTopHeight(WindowInsets.statusBars)
                    .background(Background.copy(alpha = 0.92f))
            )
        }
    }

    if (showConfirm && template != null) {
        AlertDialog(
            onDismissRequest = { showConfirm = false },
            title = { Text("Usar “${template.name}”", color = TextPrimary, fontWeight = FontWeight.Bold) },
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
private fun ProgramDetailContent(template: ProgramTemplate, onBack: () -> Unit) {
    val palette = goalPalette(template.goalEnum)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        // ── Hero: retrato del programa a sangre, con el título encima ──
        ProgramArt(
            template = template,
            modifier = Modifier.fillMaxWidth().height(330.dp),
            figureHeight = 190.dp
        ) {
            // Fundido hacia el fondo para que el título se lea y el hero no "corte" la pantalla.
            Box(
                Modifier
                    .matchParentSize()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent, Background)))
            )
            Box(
                Modifier
                    .statusBarsPadding()
                    .padding(12.dp)
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.35f))
                    .border(1.dp, GlassBorder, CircleShape)
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = TextPrimary, modifier = Modifier.size(20.dp))
            }
            Column(
                Modifier
                    .align(Alignment.BottomStart)
                    .padding(horizontal = 20.dp)
                    .fillMaxWidth(0.62f)
            ) {
                Text(
                    "${ProgramLabels.goal(template.goalEnum).uppercase()} · ${ProgramLabels.level(template.levelEnum).uppercase()}",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp,
                    color = palette.accent
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    template.name,
                    fontFamily = SpaceGrotesk,
                    fontWeight = FontWeight.Bold,
                    fontSize = 28.sp,
                    lineHeight = 32.sp,
                    color = TextPrimary
                )
            }
        }

        Column(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (template.subtitle.isNotEmpty()) {
                Text(template.subtitle, fontSize = 15.sp, color = TextSecondary, lineHeight = 21.sp, modifier = Modifier.padding(horizontal = 4.dp))
            }

            // ── Cifras clave ──
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                KeyTile("${template.daysPerWeek}", "días / semana", Modifier.weight(1f))
                KeyTile(
                    if (template.durationWeeks > 0) "${template.durationWeeks}" else "∞",
                    if (template.durationWeeks > 0) "semanas" else "sin término",
                    Modifier.weight(1f)
                )
                KeyTile(programSessionLabel(template).removePrefix("~").removeSuffix(" min"), "min / sesión", Modifier.weight(1f))
            }

            // ── Semana tipo ──
            SectionCard {
                Text("Tu semana", fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = TextPrimary)
                Spacer(Modifier.height(4.dp))
                Text(
                    "${ProgramLabels.equipmentProfile(template.equipmentProfileEnum)} · descanso entre días de entrenamiento",
                    fontSize = 12.sp,
                    color = TextMuted
                )
                Spacer(Modifier.height(14.dp))
                WeekStrip(template.daysPerWeek, palette.accent, Modifier.fillMaxWidth())
            }

            // ── Para quién ──
            if (template.forWhom.isNotEmpty() || template.notForWhom.isNotEmpty()) {
                SectionCard {
                    if (template.forWhom.isNotEmpty()) {
                        FitRow(positive = true, title = "Es para ti si…", body = template.forWhom)
                    }
                    if (template.forWhom.isNotEmpty() && template.notForWhom.isNotEmpty()) {
                        HorizontalDivider(color = GlassBorder, modifier = Modifier.padding(vertical = 14.dp))
                    }
                    if (template.notForWhom.isNotEmpty()) {
                        FitRow(positive = false, title = "No es para ti si…", body = template.notForWhom)
                    }
                }
            }

            // ── Volumen por músculo ──
            SectionCard {
                Text("Volumen semanal", fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = TextPrimary)
                Spacer(Modifier.height(14.dp))
                WeeklyVolumeChart(template, palette.accent)
            }

            // ── Días ──
            Text(
                "Los ${template.days.size} días",
                fontFamily = SpaceGrotesk,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = TextPrimary,
                modifier = Modifier.padding(top = 4.dp, start = 4.dp)
            )
            template.days.sortedBy { it.dayIndex }.forEachIndexed { i, day ->
                ProgramDayCard(day, palette.accent, initiallyExpanded = i == 0)
            }

            if (template.authorNote.isNotEmpty()) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min)
                        .padding(horizontal = 4.dp, vertical = 4.dp)
                ) {
                    Box(
                        Modifier
                            .width(3.dp)
                            .fillMaxHeight()
                            .background(palette.accent.copy(alpha = 0.6f), RoundedCornerShape(2.dp))
                    )
                    Column(
                        Modifier
                            .weight(1f)
                            .background(palette.accent.copy(alpha = 0.06f), RoundedCornerShape(topEnd = 12.dp, bottomEnd = 12.dp))
                            .padding(14.dp)
                    ) {
                        Text("Nota del entrenador", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = palette.accent)
                        Spacer(Modifier.height(4.dp))
                        Text(template.authorNote, fontSize = 14.sp, color = TextPrimary, lineHeight = 20.sp)
                    }
                }
            }

            Text(
                "Estos programas son de carácter general y educativo. No sustituyen una evaluación médica ni kinesiológica.",
                fontSize = 11.sp,
                color = TextMuted,
                lineHeight = 16.sp,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            Spacer(Modifier.height(100.dp))
        }
    }
}

@Composable
private fun KeyTile(value: String, label: String, modifier: Modifier = Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Surface)
            .border(1.dp, GlassBorder, RoundedCornerShape(16.dp))
            .padding(vertical = 14.dp, horizontal = 12.dp)
    ) {
        Text(value, fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold, fontSize = 24.sp, color = TextPrimary, maxLines = 1)
        Text(label, fontSize = 12.sp, color = TextMuted, maxLines = 1)
    }
}

@Composable
private fun SectionCard(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Surface)
            .border(1.dp, GlassBorder, RoundedCornerShape(20.dp))
            .padding(18.dp),
        content = content
    )
}

@Composable
private fun FitRow(positive: Boolean, title: String, body: String) {
    val color = if (positive) GreenAccent else AmberAccent
    Row {
        Box(
            Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(color.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(if (positive) Icons.Default.Check else Icons.Default.Close, null, tint = color, modifier = Modifier.size(15.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = color)
            Spacer(Modifier.height(3.dp))
            Text(body, fontSize = 14.sp, color = TextSecondary, lineHeight = 20.sp)
        }
    }
}

/**
 * Día del programa, plegable: el primero abierto para mostrar el formato, el resto cerrado con
 * su resumen (músculos, ejercicios, minutos). Así los 3–6 días caben en una mirada.
 */
@Composable
private fun ProgramDayCard(day: ProgramDay, accent: Color, initiallyExpanded: Boolean) {
    var expanded by remember { mutableStateOf(initiallyExpanded) }
    val parts = day.name.split(" · ", limit = 2)
    val title = parts.last()
    val exercises = day.exercises.sortedBy { it.order }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Surface)
            .border(1.dp, if (expanded) accent.copy(alpha = 0.25f) else GlassBorder, RoundedCornerShape(20.dp))
            .clickable { expanded = !expanded }
            .animateContentSize()
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Text("${day.dayIndex}", fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = accent)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    listOfNotNull(day.focus.takeIf { it.isNotEmpty() }, "${exercises.size} ejercicios", "~${estimateProgramDayMinutes(day)} min")
                        .joinToString(" · "),
                    fontSize = 12.sp,
                    color = TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                Icons.Default.KeyboardArrowDown,
                contentDescription = if (expanded) "Contraer" else "Expandir",
                tint = TextMuted,
                modifier = Modifier.rotate(if (expanded) 180f else 0f)
            )
        }
        if (expanded) {
            Spacer(Modifier.height(14.dp))
            exercises.forEachIndexed { i, exercise ->
                ProgramExerciseRow(i + 1, exercise, accent)
                if (i != exercises.lastIndex) Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun ProgramExerciseRow(index: Int, exercise: ProgramExercise, accent: Color) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.03f))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("%02d".format(index), fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = TextMuted, modifier = Modifier.width(26.dp))
        Column(Modifier.weight(1f)) {
            Text(exercise.nameSnapshot, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = TextPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (exercise.muscleGroupSnapshot.isNotEmpty()) {
                Text(
                    exercise.muscleGroupSnapshot + " · descanso " + formatRest(exercise.restSeconds),
                    fontSize = 11.sp,
                    color = TextMuted
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Text(
            "${exercise.targetSets} × ${exercise.repMin}–${exercise.repMax}",
            fontFamily = SpaceGrotesk,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = accent,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(accent.copy(alpha = 0.12f))
                .padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

private fun formatRest(seconds: Int): String =
    if (seconds >= 60 && seconds % 60 == 0) "${seconds / 60} min"
    else if (seconds >= 60) "${seconds / 60}:${"%02d".format(seconds % 60)}"
    else "$seconds s"

/**
 * Duración por sesión calculada desde los ejercicios de cada día con el mismo modelo que las
 * rutinas propias. Antes era `estimatedSessionMinutes`, tipeado a mano al sembrar, y prometía
 * 40 min para días que en la práctica toman casi una hora.
 */
private fun programSessionLabel(template: ProgramTemplate): String {
    val perDay = template.days.map { estimateProgramDayMinutes(it) }
    if (perDay.isEmpty()) return "~${template.estimatedSessionMinutes} min"
    val min = perDay.min()
    val max = perDay.max()
    return if (max - min < 5) "~$max min" else "$min–$max min"
}
