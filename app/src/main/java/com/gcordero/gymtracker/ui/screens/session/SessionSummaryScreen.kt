package com.gcordero.gymtracker.ui.screens.session

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gcordero.gymtracker.domain.model.SetRecord
import com.gcordero.gymtracker.domain.model.WorkoutSession
import com.gcordero.gymtracker.ui.components.GlassCard
import com.gcordero.gymtracker.ui.components.GradientHeroCard
import android.content.Context
import androidx.compose.ui.platform.LocalContext
import com.google.firebase.auth.FirebaseAuth
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.gcordero.gymtracker.ui.theme.AmberAccent
import com.gcordero.gymtracker.ui.theme.GlassBorder
import com.gcordero.gymtracker.ui.theme.Primary
import com.gcordero.gymtracker.ui.theme.PrimaryLight
import com.gcordero.gymtracker.ui.theme.RedAccent
import com.gcordero.gymtracker.ui.theme.Secondary
import com.gcordero.gymtracker.ui.theme.SpaceGrotesk
import com.gcordero.gymtracker.ui.theme.Surface
import com.gcordero.gymtracker.ui.theme.TextMuted
import com.gcordero.gymtracker.ui.theme.TextPrimary
import com.gcordero.gymtracker.ui.theme.TextSecondary

@OptIn(ExperimentalMaterial3Api::class)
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
    var showResults by remember { mutableStateOf(false) }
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

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        if (showResults) "Detalle de Sesión" else "Resumen de Sesión",
                        fontFamily = SpaceGrotesk,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                },
                navigationIcon = {
                    if (showResults) {
                        IconButton(onClick = { showResults = false }) {
                            Icon(Icons.Default.ArrowBack, contentDescription = null, tint = PrimaryLight)
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (!showResults) {
                item {
                    // El hero llevaba un icono, "¡Buen Trabajo!" y CERO datos: el premio estaba en
                    // una card gris más abajo, y los PR y la racha no se mostraban en ninguna parte
                    // (la racha se cargaba en el ViewModel solo para la tarjeta compartible). Es el
                    // último frame de la sesión y determina si el usuario vuelve.
                    val prs = remember(sets) { sets.filter { it.isPersonalBest } }
                    val effectiveSets = remember(sets) { sets.count { it.hasRealWork && !it.isWarmup } }
                    val durationMinutes = remember(session) {
                        session.endTime?.let {
                            ((it.toDate().time - session.startTime.toDate().time) / 60000L).toInt()
                        } ?: 0
                    }

                    GradientHeroCard(modifier = Modifier.fillMaxWidth()) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = session.routineName.ifEmpty { "Entrenamiento" }.uppercase(),
                                fontFamily = SpaceGrotesk,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                letterSpacing = 1.sp,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(16.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                HeroStat("$durationMinutes", "MIN")
                                HeroStat("$effectiveSets", "SERIES")
                                HeroStat("${session.totalWeightLifted.toInt()}", "KG")
                            }

                            if (prs.isNotEmpty()) {
                                Spacer(Modifier.height(16.dp))
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(AmberAccent.copy(alpha = 0.15f))
                                        .border(1.dp, AmberAccent.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            Icons.Outlined.EmojiEvents,
                                            contentDescription = null,
                                            tint = AmberAccent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            "${prs.size} récord${if (prs.size == 1) "" else "s"} personal${if (prs.size == 1) "" else "es"}",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = AmberAccent
                                        )
                                    }
                                    prs.take(3).forEach { pr ->
                                        Text(
                                            "${pr.exerciseName} · ${pr.weight.toInt()} kg × ${pr.reps}",
                                            fontSize = 12.sp,
                                            color = TextPrimary
                                        )
                                    }
                                }
                            }

                            if (streak > 0) {
                                Spacer(Modifier.height(12.dp))
                                Text(
                                    "🔥 $streak ${if (streak == 1) "semana" else "semanas"} seguidas",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary
                                )
                            }
                        }
                    }
                }

                // Volumen y duración ya están en el hero; aquí solo queda el gasto estimado.
                if (session.caloriesBurned > 0) {
                    item {
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            containerColor = Surface
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // "~" a propósito: el MET de 5.0 para pesas es una aproximación
                                // gruesa y presentarla como medición es el riesgo de credibilidad
                                // que el roadmap §9 veta.
                                Text("GASTO ESTIMADO", fontSize = 11.sp, color = TextSecondary)
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    "~${session.caloriesBurned} kcal",
                                    fontFamily = SpaceGrotesk,
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = AmberAccent
                                )
                            }
                        }
                    }
                }

                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
                            Text("Estado de la Sesión", fontWeight = FontWeight.Bold, color = TextPrimary)

                            // RPE
                            Column {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Esfuerzo Percibido (RPE)", fontSize = 13.sp, color = TextSecondary)
                                    Text("${rpe.toInt()}", fontFamily = SpaceGrotesk, color = Primary, fontWeight = FontWeight.Bold)
                                }
                                Slider(
                                    value = rpe,
                                    onValueChange = { rpe = it },
                                    valueRange = 1f..10f,
                                    steps = 9,
                                    colors = SliderDefaults.colors(thumbColor = Primary, activeTrackColor = Primary)
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Muy fácil", fontSize = 9.sp, color = TextMuted)
                                    Text("Al límite", fontSize = 9.sp, color = TextMuted)
                                }
                            }

                            // Sleep Quality
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Calidad de Sueño", fontSize = 13.sp, color = TextSecondary)
                                    Text("$sleepQuality / 5", fontFamily = SpaceGrotesk, color = Secondary, fontWeight = FontWeight.Bold)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    (1..5).forEach { i ->
                                        RatingPill(
                                            icon = Icons.Outlined.Bedtime,
                                            isFilled = sleepQuality >= i,
                                            color = Secondary,
                                            onClick = { sleepQuality = i }
                                        )
                                    }
                                }
                            }

                            // Energy Level
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Nivel de Energía", fontSize = 13.sp, color = TextSecondary)
                                    Text("$energyLevel / 5", fontFamily = SpaceGrotesk, color = AmberAccent, fontWeight = FontWeight.Bold)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    (1..5).forEach { i ->
                                        RatingPill(
                                            icon = Icons.Outlined.Bolt,
                                            isFilled = energyLevel >= i,
                                            color = AmberAccent,
                                            onClick = { energyLevel = i }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    Button(
                        onClick = { showResults = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(60.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Primary)
                    ) {
                        Text("VER DETALLES Y GUARDAR", fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
            } else {
                // Final Results Screen
                item {
                    PerformanceCard(rpe.toInt())
                }

                item {
                    Text(
                        "Detalle de Ejercicios",
                        fontFamily = SpaceGrotesk,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = TextPrimary,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                val grouped = sets.groupBy { it.exerciseName }
                items(grouped.entries.toList()) { entry ->
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column {
                            Text(entry.key, fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold, color = Primary)
                            entry.value.forEach { set ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            if (set.isWarmup) "Calentamiento" else "Serie ${set.setNumber}",
                                            fontSize = 12.sp,
                                            color = TextSecondary
                                        )
                                        // `isPersonalBest` se calculaba correctamente al guardar
                                        // pero no se marcaba en ninguna parte de esta pantalla.
                                        if (set.isPersonalBest) {
                                            Icon(
                                                Icons.Outlined.EmojiEvents,
                                                contentDescription = "Récord personal",
                                                tint = AmberAccent,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                    when {
                                        // CARDIO: velocidad + inclinación + distancia
                                        set.speedKmh != null -> {
                                            val distText = set.distanceKm?.let {
                                                " · %.2f km".format(it)
                                            } ?: ""
                                            val inclineText = if ((set.inclinePercent ?: 0.0) > 0)
                                                " / ${set.inclinePercent?.toInt()}%"
                                            else ""
                                            Text(
                                                "${set.speedKmh} km/h$inclineText$distText",
                                                fontFamily = SpaceGrotesk,
                                                fontWeight = FontWeight.Bold,
                                                color = TextPrimary
                                            )
                                            set.durationSeconds?.let { dur ->
                                                Text(
                                                    formatDuration(dur),
                                                    fontSize = 12.sp,
                                                    color = Secondary
                                                )
                                            }
                                        }
                                        // TIMED: solo duración
                                        set.durationSeconds != null -> {
                                            Text(
                                                formatDuration(set.durationSeconds),
                                                fontFamily = SpaceGrotesk,
                                                fontWeight = FontWeight.Bold,
                                                color = TextPrimary
                                            )
                                        }
                                        // STRENGTH: peso × reps
                                        else -> {
                                            Text(
                                                "${set.weight.toInt()} kg × ${set.reps}",
                                                fontFamily = SpaceGrotesk,
                                                fontWeight = FontWeight.Bold,
                                                color = TextPrimary
                                            )
                                            if (set.rir != null) {
                                                Text("RIR ${set.rir}", fontSize = 12.sp, color = AmberAccent)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (!isSaved) {
                    item {
                        Button(
                            onClick = {
                                viewModel.saveFinal(session, rpe.toInt(), sleepQuality, energyLevel, previousDayProtein) {
                                    isSaved = true
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(60.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Primary),
                            enabled = !isSaving
                        ) {
                            if (isSaving) {
                                CircularProgressIndicator(modifier = Modifier.size(24.dp), color = Color.White)
                            } else {
                                Text("GUARDAR Y FINALIZAR", fontWeight = FontWeight.Bold, color = Color.White)
                            }
                        }
                    }
                } else {
                    // Mismo peso visual en ambos botones — no penalizar la opción de no
                    // compartir (roadmap §12, mismo principio que el paywall §2).
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OutlinedButton(
                                onClick = { showShareSheet = true },
                                modifier = Modifier.weight(1f).height(56.dp),
                                shape = RoundedCornerShape(16.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, Primary)
                            ) {
                                Text("Compartir", fontWeight = FontWeight.Bold, color = Primary)
                            }
                            Button(
                                onClick = onFinish,
                                modifier = Modifier.weight(1f).height(56.dp),
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Primary)
                            ) {
                                Text("Listo", fontWeight = FontWeight.Bold, color = Color.White)
                            }
                        }
                    }
                }
            }
        }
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

/** Número grande + etiqueta, para los tres datos del hero de cierre. */
@Composable
private fun HeroStat(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            value,
            fontFamily = SpaceGrotesk,
            fontSize = 26.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color.White
        )
        Text(label, fontSize = 10.sp, color = TextSecondary, letterSpacing = 1.sp)
    }
}

@Composable
fun PerformanceCard(rpe: Int) {
    val (note, color) = when {
        rpe >= 9 -> "¡Sesión Intensa! Has dado el máximo hoy. 🔥" to RedAccent
        rpe >= 7 -> "¡Gran rendimiento! Un entrenamiento muy sólido. 💪" to Primary
        rpe >= 4 -> "Buen trabajo. Mantuviste la constancia. 👍" to Secondary
        else -> "Sesión de recuperación. Lo importante es no faltar. 🧘" to TextSecondary
    }

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = color.copy(alpha = 0.1f),
        borderColor = color.copy(alpha = 0.5f)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("NOTA DE RENDIMIENTO", fontSize = 11.sp, color = color, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text(
                text = note,
                fontFamily = SpaceGrotesk,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                color = TextPrimary,
                textAlign = TextAlign.Center
            )
        }
    }
}

/**
 * Pill icono+color para calificaciones de 1-5 (sueño, energía), reemplazando
 * los selectores basados en emoji por el mismo lenguaje icon+color que usa
 * MuscleRecoveryCard en el Dashboard.
 */
@Composable
private fun RatingPill(
    icon: ImageVector,
    isFilled: Boolean,
    color: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (isFilled) color.copy(alpha = 0.18f) else Color.Transparent)
            .border(1.dp, if (isFilled) color else GlassBorder, RoundedCornerShape(10.dp))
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
