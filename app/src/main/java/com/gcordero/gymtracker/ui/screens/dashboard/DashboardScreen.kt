package com.gcordero.gymtracker.ui.screens.dashboard

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gcordero.gymtracker.ui.components.AppBottomBar
import com.gcordero.gymtracker.ui.components.AppTab
import com.gcordero.gymtracker.ui.navigation.Screen
import com.gcordero.gymtracker.ui.theme.AmberAccent
import com.gcordero.gymtracker.ui.theme.Background
import com.gcordero.gymtracker.ui.theme.GlassBorder
import com.gcordero.gymtracker.ui.theme.GreenAccent
import com.gcordero.gymtracker.ui.theme.Primary
import com.gcordero.gymtracker.ui.theme.PrimaryDim
import com.gcordero.gymtracker.ui.theme.PrimaryLight
import com.gcordero.gymtracker.ui.theme.RedAccent
import com.gcordero.gymtracker.ui.theme.Surface
import com.gcordero.gymtracker.ui.theme.SurfaceElevated
import com.gcordero.gymtracker.ui.theme.TextMuted
import com.gcordero.gymtracker.ui.theme.TextPrimary
import com.gcordero.gymtracker.ui.theme.TextSecondary

// ── Local design tokens ───────────────────────────────────────────────────────
// Alias sobre los tokens del theme (theme/Color.kt) para no duplicar valores hex
// y evitar que ambas paletas diverjan con el tiempo.
private val Bg           = Background
private val CardSurface  = Surface
private val CardSurface2 = SurfaceElevated
private val Indigo       = Primary
private val IndigoLight  = PrimaryLight
private val IndigoDim    = PrimaryDim
private val Green        = GreenAccent
private val Amber        = AmberAccent
private val Red          = RedAccent
private val Txt1         = TextPrimary
private val Txt2         = TextSecondary
private val Txt3         = TextMuted
private val Border       = GlassBorder

// ── Screen ────────────────────────────────────────────────────────────────────
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    navController: androidx.navigation.NavHostController,
    viewModel: DashboardViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val auth = com.google.firebase.auth.FirebaseAuth.getInstance()

    var selectedMuscle    by remember { mutableStateOf<MuscleGroup?>(null) }
    var showSignOutDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text("GymTracker", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = IndigoLight)
                },
                actions = {
                    IconButton(onClick = { showSignOutDialog = true }) {
                        Icon(Icons.Default.ExitToApp, contentDescription = "Cerrar sesión", tint = Txt2)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xEB0D0D0D))
            )
        },
        bottomBar = { AppBottomBar(navController = navController, current = AppTab.HOME) },
        containerColor = Bg
    ) { padding ->
        if (uiState.isLoading) {
            Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = Indigo)
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    GreetingRow(
                        userName = uiState.userName,
                        greeting = uiState.greeting,
                        streak   = uiState.streak
                    )
                }
                item { HeroWorkoutCard(navController, uiState.todayWorkout) }
                if (uiState.smartTips.isNotEmpty()) {
                    item { SmartTipsSection(uiState.smartTips) }
                }
                item {
                    MuscleRecoveryCard(
                        muscleGroups      = uiState.muscleGroups,
                        onMuscleSelected  = { selectedMuscle = it }
                    )
                }
                item {
                    MuscleProgressSection(regions = uiState.regionProgress)
                }
                item {
                    WeeklyProgressCard(
                        barHeights      = uiState.weeklyBarHeights,
                        totalKg         = uiState.weeklyTotalKg,
                        changePercent   = uiState.weeklyChangePercent,
                        todayIdx        = uiState.todayIdx
                    )
                }
                item {
                    StatsRow(
                        sessionsMonth = uiState.sessionsThisMonth,
                        prs           = uiState.prsThisWeek,
                        activeDays    = uiState.activeDaysThisWeek,
                        activeDaysOf  = uiState.activeDaysTarget
                    )
                }
            }
        }
    }

    if (selectedMuscle != null) {
        MuscleDetailBottomSheet(muscle = selectedMuscle!!, onDismiss = { selectedMuscle = null })
    }

    if (showSignOutDialog) {
        AlertDialog(
            onDismissRequest = { showSignOutDialog = false },
            title = { Text("Cerrar sesión", color = Color(0xFFF0F0F0), fontWeight = FontWeight.Bold) },
            text  = { Text("¿Estás seguro de que quieres cerrar sesión?", color = Color(0xFF888888)) },
            confirmButton = {
                TextButton(onClick = {
                    showSignOutDialog = false
                    auth.signOut()
                }) {
                    Text("Cerrar sesión", color = Red, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutDialog = false }) {
                    Text("Cancelar", color = IndigoLight)
                }
            },
            containerColor = CardSurface
        )
    }
}

// ── Greeting ──────────────────────────────────────────────────────────────────
@Composable
private fun GreetingRow(userName: String, greeting: String, streak: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(top = 18.dp, bottom = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Column {
            Text(greeting, fontSize = 13.sp, color = Txt2)
            Text(
                userName,
                fontSize = 26.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Txt1,
                letterSpacing = (-0.5).sp
            )
        }
        if (streak > 0) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0x14FBBF24))
                    .border(1.dp, Color(0x30FBBF24), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text("🔥", fontSize = 16.sp)
                Text("$streak", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = Amber)
                Text("días", fontSize = 9.sp, color = Txt2, letterSpacing = 0.5.sp)
            }
        }
    }
}

// ── Hero workout card ─────────────────────────────────────────────────────────
@Composable
private fun HeroWorkoutCard(
    navController: androidx.navigation.NavHostController,
    workout: TodayWorkout?
) {
    if (workout == null) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(CardSurface)
                .border(1.dp, Border, RoundedCornerShape(20.dp))
                .padding(18.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("🛌", fontSize = 32.sp)
                Text("Día de descanso", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Txt1)
                Text("Hoy toca recuperar — lo estás haciendo bien", fontSize = 12.sp, color = Txt2)
            }
        }
        return
    }

    val chipList = workout.exercises + if (workout.extraCount > 0) listOf("+${workout.extraCount} más") else emptyList()
    val totalExercises = workout.exercises.size + workout.extraCount

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF0D0D28), Color(0xFF141030), Color(0xFF1A1040))))
            .border(1.dp, Color(0x48818CF8), RoundedCornerShape(20.dp))
            .padding(18.dp)
    ) {
        Box(
            modifier = Modifier
                .size(130.dp)
                .align(Alignment.TopEnd)
                .offset(x = 40.dp, y = (-40).dp)
                .background(Brush.radialGradient(listOf(Color(0x386366F1), Color.Transparent)), CircleShape)
        )
        Column {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(IndigoDim)
                    .border(1.dp, Color(0x336366F1), RoundedCornerShape(20.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(workout.dayTag, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = IndigoLight, letterSpacing = 1.4.sp)
            }
            Spacer(Modifier.height(10.dp))
            Text(workout.routineName, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Txt1, letterSpacing = (-0.4).sp)
            Spacer(Modifier.height(5.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("$totalExercises ejercicios", fontSize = 12.sp, color = Txt2)
                Text("·", fontSize = 12.sp, color = Txt2)
                Text("~${workout.estimatedMinutes} min", fontSize = 12.sp, color = Txt2)
            }
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                chipList.forEach { chip ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color(0x10FFFFFF))
                            .border(1.dp, Border, RoundedCornerShape(20.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(chip, fontSize = 11.sp, color = Txt2)
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = { navController.navigate(Screen.ActiveSession.createRoute(workout.routineId)) },
                modifier = Modifier.fillMaxWidth().height(46.dp),
                shape = RoundedCornerShape(13.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Indigo)
            ) {
                Text("▶  Iniciar Entrenamiento", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            }
        }
    }
}

// ── Smart tips ────────────────────────────────────────────────────────────────
@Composable
private fun SmartTipsSection(tips: List<SmartTip>) {
    Column(modifier = Modifier.padding(horizontal = 16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("RECOMENDACIONES PARA HOY", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Txt2, letterSpacing = 0.8.sp)
            Text("Basadas en tu historial",  fontSize = 10.sp, color = Txt3)
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            tips.forEach { SmartTipCard(it) }
        }
    }
}

@Composable
private fun SmartTipCard(tip: SmartTip) {
    val (symbol, iconBg, iconFg) = when (tip.type) {
        TipType.WEIGHT -> Triple("↑", Color(0x1F34D399), Green)
        TipType.REPS   -> Triple("+", IndigoDim,         IndigoLight)
        TipType.SETS   -> Triple("≡", Color(0x1FFBBF24), Amber)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(CardSurface)
            .border(1.dp, Border, RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(11.dp)
    ) {
        Box(
            modifier = Modifier.size(30.dp).clip(RoundedCornerShape(9.dp)).background(iconBg),
            contentAlignment = Alignment.Center
        ) {
            Text(symbol, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = iconFg)
        }
        Column {
            Text(tip.exercise, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Txt1)
            Spacer(Modifier.height(2.dp))
            Text(tip.message, fontSize = 11.sp, color = Txt2, lineHeight = 16.sp)
        }
    }
}

// ── Muscle recovery card ──────────────────────────────────────────────────────
@Composable
private fun MuscleRecoveryCard(
    muscleGroups: Map<String, MuscleGroup>,
    onMuscleSelected: (MuscleGroup) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(CardSurface)
            .border(1.dp, Border, RoundedCornerShape(20.dp))
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("RECUPERACIÓN MUSCULAR", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Txt2, letterSpacing = 0.8.sp)
            Text("Toca un grupo", fontSize = 10.sp, color = Txt3)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            listOf("Hoy" to Indigo, "Listo" to Green, "Cargando" to Amber, "Fatigado" to Red).forEach { (label, color) ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(Modifier.size(7.dp).clip(CircleShape).background(color))
                    Text(label, fontSize = 10.sp, color = Txt2)
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.Top
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Frontal",   fontSize = 9.sp, color = Txt3, letterSpacing = 0.8.sp)
                Spacer(Modifier.height(6.dp))
                FrontBodyFigure(
                    heightDp         = 216.dp,
                    muscleGroups     = muscleGroups,
                    onMuscleSelected = onMuscleSelected
                )
            }
            Spacer(Modifier.width(20.dp))
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Posterior", fontSize = 9.sp, color = Txt3, letterSpacing = 0.8.sp)
                Spacer(Modifier.height(6.dp))
                BackBodyFigure(
                    heightDp         = 216.dp,
                    muscleGroups     = muscleGroups,
                    onMuscleSelected = onMuscleSelected
                )
            }
        }
    }
}

// ── Weekly progress ───────────────────────────────────────────────────────────
@Composable
private fun WeeklyProgressCard(
    barHeights: List<Float>,
    totalKg: Double,
    changePercent: Double?,
    todayIdx: Int
) {
    val days = listOf("L", "M", "X", "J", "V", "S", "D")

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(CardSurface)
            .border(1.dp, Border, RoundedCornerShape(20.dp))
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Text("ÚLTIMOS 7 DÍAS", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Txt2, letterSpacing = 0.8.sp)
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                val totalFormatted = if (totalKg >= 1000) "${"%.1f".format(totalKg / 1000)} t"
                                     else "${totalKg.toInt()} kg"
                Text(totalFormatted, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Txt1)
                if (changePercent != null) {
                    val sign  = if (changePercent >= 0) "+" else ""
                    val color = if (changePercent >= 0) Green else Red
                    Text("$sign${"%.0f".format(changePercent)}%", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = color)
                }
            }
        }
        Canvas(modifier = Modifier.fillMaxWidth().height(72.dp)) {
            val gap  = 5.dp.toPx()
            val barW = (size.width - gap * 6) / 7f
            barHeights.forEachIndexed { i, frac ->
                val x     = i * (barW + gap)
                val color = when {
                    i == todayIdx -> Indigo.copy(alpha = 0.38f)
                    frac > 0.1f  -> Indigo.copy(alpha = 0.55f)
                    else         -> CardSurface2
                }
                val barH = if (i == todayIdx && frac == 0f) 4.dp.toPx() else (size.height * frac)
                val y    = size.height - barH
                drawRoundRect(color, topLeft = Offset(x, y), size = Size(barW, barH), cornerRadius = CornerRadius(4.dp.toPx()))
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
            days.forEachIndexed { i, d ->
                Text(
                    d,
                    fontSize = 10.sp,
                    fontWeight = if (i == todayIdx) FontWeight.Bold else FontWeight.Normal,
                    color = if (i == todayIdx) Indigo else Txt3
                )
            }
        }
    }
}

// ── Stats row ─────────────────────────────────────────────────────────────────
@Composable
private fun StatsRow(
    sessionsMonth: Int,
    prs: Int,
    activeDays: Int,
    activeDaysOf: Int
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        listOf(
            Triple("$sessionsMonth",         "Sesiones\n/ mes",   Txt1),
            Triple("$prs",                   "PRs esta\nsemana",  Amber),
            Triple("$activeDays/$activeDaysOf", "Días\nactivos",  Green)
        ).forEach { (value, label, color) ->
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(CardSurface)
                    .border(1.dp, Border, RoundedCornerShape(14.dp))
                    .padding(vertical = 12.dp, horizontal = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(value, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = color)
                Spacer(Modifier.height(3.dp))
                Text(label, fontSize = 9.sp, color = Txt2, letterSpacing = 0.5.sp, textAlign = TextAlign.Center, lineHeight = 13.sp)
            }
        }
    }
}

// ── Muscle detail bottom sheet ────────────────────────────────────────────────
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MuscleDetailBottomSheet(muscle: MuscleGroup, onDismiss: () -> Unit) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color(0xFF1A1A1A),
        dragHandle = {
            Box(Modifier.padding(top = 12.dp, bottom = 4.dp).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Box(Modifier.size(width = 36.dp, height = 4.dp).clip(RoundedCornerShape(2.dp)).background(Txt3))
            }
        }
    ) {
        Column(modifier = Modifier.padding(horizontal = 20.dp).padding(bottom = 40.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(muscle.name, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Txt1)
                val (badge, bg, fg) = when (muscle.status) {
                    MuscleStatus.TODAY      -> Triple("Hoy",      IndigoDim,           IndigoLight)
                    MuscleStatus.READY      -> Triple("Listo",    Color(0x1F34D399),   Green)
                    MuscleStatus.RECOVERING -> Triple("Cargando", Color(0x1FFBBF24),   Amber)
                    MuscleStatus.FATIGUED   -> Triple("Fatigado", Color(0x1FF87171),   Red)
                }
                Box(Modifier.clip(RoundedCornerShape(20.dp)).background(bg).padding(horizontal = 10.dp, vertical = 4.dp)) {
                    Text(badge, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = fg)
                }
            }
            Text(muscle.restInfo, fontSize = 12.sp, color = Txt2)
            Spacer(Modifier.height(20.dp))
            Text("VOLUMEN · ÚLTIMAS 4 SEMANAS", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = Txt2, letterSpacing = 0.9.sp)
            Spacer(Modifier.height(12.dp))
            MiniVolumeChart(muscle.volumes)
        }
    }
}

@Composable
private fun MiniVolumeChart(volumes: List<Int>) {
    val max    = volumes.maxOrNull()?.takeIf { it > 0 }?.toFloat() ?: 1f
    val labels = listOf("S-3", "S-2", "S-1", "Esta sem.")
    Row(
        modifier = Modifier.fillMaxWidth().height(80.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        volumes.forEachIndexed { i, vol ->
            val isCurrent = i == volumes.lastIndex
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom
            ) {
                Canvas(modifier = Modifier.fillMaxWidth().weight(1f)) {
                    val frac = vol / max
                    val barH = size.height * frac
                    drawRoundRect(
                        color = if (isCurrent) Indigo else Indigo.copy(alpha = 0.3f),
                        topLeft = Offset(0f, size.height - barH),
                        size = Size(size.width, barH),
                        cornerRadius = CornerRadius(4.dp.toPx())
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(labels[i], fontSize = 9.sp, color = Txt3, textAlign = TextAlign.Center)
            }
        }
    }
}

