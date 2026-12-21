package com.gcordero.gymtracker.ui.screens.session

import android.content.Context
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gcordero.gymtracker.domain.model.SetRecord
import com.gcordero.gymtracker.domain.model.WorkoutSession
import com.gcordero.gymtracker.domain.util.formatWeight
import com.gcordero.gymtracker.ui.components.AnimatedCounter
import com.gcordero.gymtracker.ui.components.ConfettiBurst
import com.gcordero.gymtracker.ui.components.GlassCard
import com.gcordero.gymtracker.ui.theme.AmberAccent
import com.gcordero.gymtracker.ui.theme.Background
import com.gcordero.gymtracker.ui.theme.GlassBorder
import com.gcordero.gymtracker.ui.theme.Primary
import com.gcordero.gymtracker.ui.theme.PrimaryLight
import com.gcordero.gymtracker.ui.theme.PrimaryVariant
import com.gcordero.gymtracker.ui.theme.Secondary
import com.gcordero.gymtracker.ui.theme.SpaceGrotesk
import com.gcordero.gymtracker.ui.theme.Success
import com.gcordero.gymtracker.ui.theme.Surface
import com.gcordero.gymtracker.ui.theme.SurfaceElevated
import com.gcordero.gymtracker.ui.theme.TextMuted
import com.gcordero.gymtracker.ui.theme.TextPrimary
import com.gcordero.gymtracker.ui.theme.TextSecondary
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * Cierre de la sesión: una sola pantalla. Antes eran dos pasos (Resumen → "Ver detalles y
 * guardar" → Detalle → "Guardar y finalizar") con una "nota de rendimiento" que felicitaba
 * igual con una serie que con veinte, y cifras en cero a tamaño héroe. Es el último frame del
 * entrenamiento y decide si el usuario vuelve: aquí se celebra con datos reales.
 */
@Composable
fun SessionSummaryScreen(
    session: WorkoutSession,
    onFinish: () -> Unit,
    viewModel: SessionSummaryViewModel = viewModel()
) {
    val sets by viewModel.sets.collectAsState()
    val isSaving by viewModel.isSaving.collectAsState()
    val streak by viewModel.streak.collectAsState()

    var rpe by remember { mutableFloatStateOf(8f) }
    var sleepQuality by remember { mutableIntStateOf(3) }
    var energyLevel by remember { mutableIntStateOf(3) }
    var isSaved by remember { mutableStateOf(false) }
    var showShareSheet by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val auth = FirebaseAuth.getInstance()
    val userId = auth.currentUser?.uid ?: "default"

    // Calcular la proteína del día anterior guardada en SharedPreferences
    val calendar = java.util.Calendar.getInstance()
    calendar.add(java.util.Calendar.DAY_OF_YEAR, -1)
    val yesterdayKey = SimpleDateFormat("yyyyMMdd", Locale.getDefault()).format(calendar.time)

    val prefs = context.getSharedPreferences("body_prefs_$userId", Context.MODE_PRIVATE)
    val previousDayProtein = prefs.getInt("protein_$yesterdayKey", 0)

    LaunchedEffect(session.id) {
        viewModel.loadSets(session.id)
        viewModel.loadStreak(session)
    }

    val prs = remember(sets) { sets.filter { it.isPersonalBest } }
    val effectiveSets = remember(sets) { sets.count { it.hasRealWork && !it.isWarmup } }
    val exerciseCount = remember(sets) { sets.filter { it.hasRealWork }.map { it.exerciseName }.distinct().size }
    val durationMinutes = remember(session) {
        session.endTime?.let {
            ((it.toDate().time - session.startTime.toDate().time) / 60000L).toInt()
        } ?: 0
    }
    // Nunca se destaca un cero: una sesión corta mostraba "0 MIN" y "~4 kcal" a tamaño héroe.
    // Bajo 5 minutos la tercera cifra pasa a ser cuántos ejercicios hiciste.
    val showDuration = durationMinutes >= 5
    val showCalories = session.caloriesBurned >= 20

    val haptic = LocalHapticFeedback.current
    LaunchedEffect(Unit) { haptic.performHapticFeedback(HapticFeedbackType.LongPress) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Background)
    ) {
        // Resplandor detrás del encabezado: el cierre es una escena, no un formulario.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(380.dp)
                .background(
                    Brush.radialGradient(
                        listOf(Primary.copy(alpha = 0.24f), Color.Transparent),
                        center = Offset(540f, 160f),
                        radius = 900f
                    )
                )
        )
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 32.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            item { CompletionHeader(session.routineName.ifEmpty { "Entrenamiento" }) }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SummaryStatTile(effectiveSets, if (effectiveSets == 1) "serie" else "series", Modifier.weight(1f), delay = 200)
                    SummaryStatTile(
                        session.totalWeightLifted.toInt(), "kg levantados", Modifier.weight(1.3f), delay = 350,
                        format = { String.format(Locale("es", "CL"), "%,d", it) }
                    )
                    if (showDuration) {
                        SummaryStatTile(durationMinutes, "minutos", Modifier.weight(1f), delay = 500)
                    } else {
                        SummaryStatTile(
                            exerciseCount, if (exerciseCount == 1) "ejercicio" else "ejercicios",
                            Modifier.weight(1f), delay = 500
                        )
                    }
                }
            }

            if (streak > 0 || showCalories) {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (streak > 0) {
                            SummaryChip(
                                Icons.Outlined.LocalFireDepartment, AmberAccent,
                                "$streak ${if (streak == 1) "semana seguida" else "semanas seguidas"}"
                            )
                        }
                        // "~" a propósito: el MET de pesas es una aproximación gruesa (roadmap §9).
                        if (showCalories) {
                            SummaryChip(Icons.Outlined.Bolt, Secondary, "~${session.caloriesBurned} kcal")
                        }
                    }
                }
            }

            if (prs.isNotEmpty()) {
                item { PersonalRecordsCard(prs) }
            }

            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
                        Text(
                            "¿Cómo te sentiste?",
                            fontFamily = SpaceGrotesk,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = TextPrimary
                        )
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Esfuerzo (RPE)", fontSize = 13.sp, color = TextSecondary)
                                Text(
                                    "${rpe.toInt()} · ${rpeLabel(rpe.toInt())}",
                                    fontFamily = SpaceGrotesk,
                                    color = PrimaryLight,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                            }
                            Slider(
                                value = rpe,
                                onValueChange = { rpe = it },
                                valueRange = 1f..10f,
                                steps = 8,
                                colors = SliderDefaults.colors(
                                    thumbColor = Color.White,
                                    activeTrackColor = Primary,
                                    inactiveTrackColor = Color.White.copy(alpha = 0.08f),
                                    activeTickColor = Color.Transparent,
                                    inactiveTickColor = Color.Transparent
                                )
                            )
                        }
                        RatingRow("Sueño anoche", sleepQuality, Icons.Outlined.Bedtime, Secondary) { sleepQuality = it }
                        RatingRow("Energía", energyLevel, Icons.Outlined.Bolt, AmberAccent) { energyLevel = it }
                    }
                }
            }

            val grouped = sets.filter { it.hasRealWork }.groupBy { it.exerciseName }
            if (grouped.isNotEmpty()) {
                item {
                    Text(
                        "Ejercicios",
                        fontFamily = SpaceGrotesk,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = TextPrimary,
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                    )
                }
                items(grouped.entries.toList(), key = { it.key }) { entry ->
                    ExerciseSummaryRow(entry.key, entry.value)
                }
            }

            item {
                Spacer(Modifier.height(4.dp))
                if (!isSaved) {
                    Button(
                        onClick = {
                            viewModel.saveFinal(session, rpe.toInt(), sleepQuality, energyLevel, previousDayProtein) {
                                isSaved = true
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(58.dp),
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Primary),
                        enabled = !isSaving
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp), color = Color.White, strokeWidth = 2.dp)
                        } else {
                            Text(
                                "Guardar entrenamiento",
                                fontFamily = SpaceGrotesk,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = Color.White
                            )
                        }
                    }
                } else {
                    // Mismo peso visual en ambos botones — no penalizar la opción de no
                    // compartir (roadmap §12, mismo principio que el paywall §2).
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = Success, modifier = Modifier.size(16.dp))
                            Text("Guardado en tu historial", fontSize = 13.sp, color = TextSecondary)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OutlinedButton(
                                onClick = { showShareSheet = true },
                                modifier = Modifier.weight(1f).height(56.dp),
                                shape = RoundedCornerShape(18.dp),
                                border = BorderStroke(1.dp, Primary)
                            ) {
                                Text("Compartir", fontWeight = FontWeight.Bold, color = PrimaryLight)
                            }
                            Button(
                                onClick = onFinish,
                                modifier = Modifier.weight(1f).height(56.dp),
                                shape = RoundedCornerShape(18.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Primary)
                            ) {
                                Text("Listo", fontWeight = FontWeight.Bold, color = Color.White)
                            }
                        }
                    }
                }
            }
        }

        ConfettiBurst(modifier = Modifier.fillMaxSize(), key = session.id)
    }

    if (showShareSheet) {
        ShareSessionSheet(
            session = session,
            sets = sets,
            streak = streak,
            onDismiss = { showShareSheet = false }
        )
    }
}

private fun rpeLabel(rpe: Int): String = when {
    rpe >= 10 -> "Al límite"
    rpe >= 9 -> "Muy duro"
    rpe >= 7 -> "Duro"
    rpe >= 5 -> "Moderado"
    rpe >= 3 -> "Fácil"
    else -> "Muy fácil"
}

/** Convierte segundos a formato legible: "1h 30m" o "2m 30s" */
private fun formatDuration(seconds: Int): String {
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    val s = seconds % 60
    return when {
        h > 0  -> "${h}h ${m}m"
        m > 0  -> "${m}m ${s}s"
        else   -> "${s}s"
    }
}

/** Insignia que entra con resorte + título. Es lo primero que se ve al terminar. */
@Composable
private fun CompletionHeader(routineName: String) {
    val scale = remember { Animatable(0.4f) }
    val alpha = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        launch { alpha.animateTo(1f, tween(350)) }
        scale.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 220f))
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .size(84.dp)
                .graphicsLayer { scaleX = scale.value; scaleY = scale.value; this.alpha = alpha.value }
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(PrimaryLight, Primary, PrimaryVariant)))
                .border(3.dp, Color.White.copy(alpha = 0.18f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Filled.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(44.dp))
        }
        Spacer(Modifier.height(18.dp))
        Text(
            "¡Sesión completada!",
            fontFamily = SpaceGrotesk,
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
            color = TextPrimary,
            modifier = Modifier.graphicsLayer { this.alpha = alpha.value }
        )
        Spacer(Modifier.height(4.dp))
        Text(
            routineName,
            fontSize = 14.sp,
            color = TextSecondary,
            textAlign = TextAlign.Center,
            maxLines = 2,
            modifier = Modifier.graphicsLayer { this.alpha = alpha.value }
        )
    }
}

@Composable
private fun SummaryStatTile(
    value: Int,
    label: String,
    modifier: Modifier = Modifier,
    delay: Int = 0,
    format: (Int) -> String = { it.toString() }
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(Surface)
            .border(1.dp, GlassBorder, RoundedCornerShape(18.dp))
            .padding(vertical = 16.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AnimatedCounter(
            value = value,
            format = format,
            fontFamily = SpaceGrotesk,
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
            color = TextPrimary,
            delayMillis = delay,
            durationMillis = 1100
        )
        Text(label, fontSize = 12.sp, color = TextSecondary, maxLines = 1)
    }
}

@Composable
private fun SummaryChip(icon: ImageVector, tint: Color, text: String) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(tint.copy(alpha = 0.12f))
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(15.dp))
        Text(text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
    }
}

@Composable
private fun PersonalRecordsCard(prs: List<SetRecord>) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Brush.linearGradient(listOf(AmberAccent.copy(alpha = 0.16f), AmberAccent.copy(alpha = 0.04f))))
            .border(1.dp, AmberAccent.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Outlined.EmojiEvents, contentDescription = null, tint = AmberAccent, modifier = Modifier.size(20.dp))
            Text(
                if (prs.size == 1) "Nuevo récord personal" else "${prs.size} récords personales",
                fontFamily = SpaceGrotesk,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = AmberAccent
            )
        }
        prs.take(4).forEach { pr ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    pr.exerciseName,
                    fontSize = 13.sp,
                    color = TextPrimary,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "${formatWeight(pr.weight)} kg × ${pr.reps}",
                    fontFamily = SpaceGrotesk,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
            }
        }
    }
}

@Composable
private fun RatingRow(label: String, value: Int, icon: ImageVector, color: Color, onChange: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(label, fontSize = 13.sp, color = TextSecondary)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            (1..5).forEach { i ->
                RatingPill(
                    icon = icon,
                    isFilled = value >= i,
                    color = color,
                    onClick = { onChange(i) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

/** Una fila por ejercicio: nombre y sus series en pastillas, sin una tarjeta por serie. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExerciseSummaryRow(name: String, sets: List<SetRecord>) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Surface)
            .border(1.dp, GlassBorder, RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                name,
                fontFamily = SpaceGrotesk,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = TextPrimary,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (sets.any { it.isPersonalBest }) {
                Icon(Icons.Outlined.EmojiEvents, contentDescription = "Récord personal", tint = AmberAccent, modifier = Modifier.size(15.dp))
            }
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            sets.forEach { set ->
                val text = when {
                    set.speedKmh != null -> buildString {
                        set.durationSeconds?.let { append(formatDuration(it)) }
                        set.distanceKm?.let { append(" · %.2f km".format(it)) }
                    }.ifBlank { "${set.speedKmh} km/h" }
                    set.durationSeconds != null -> formatDuration(set.durationSeconds)
                    else -> "${formatWeight(set.weight)} kg × ${set.reps}"
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (set.isPersonalBest) AmberAccent.copy(alpha = 0.14f) else SurfaceElevated)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        if (set.isWarmup) "Cal. $text" else text,
                        fontFamily = SpaceGrotesk,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (set.isPersonalBest) AmberAccent else TextPrimary
                    )
                }
            }
        }
    }
}

/**
 * Pill icono+color para calificaciones de 1-5 (sueño, energía), con el mismo lenguaje
 * icono+color que MuscleRecoveryCard en el Dashboard.
 */
@Composable
private fun RatingPill(
    icon: ImageVector,
    isFilled: Boolean,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (isFilled) color.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.03f))
            .border(1.dp, if (isFilled) color.copy(alpha = 0.7f) else GlassBorder, RoundedCornerShape(12.dp))
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = if (isFilled) color else TextMuted,
            modifier = Modifier.size(18.dp)
        )
    }
}
