package com.gcordero.gymtracker.ui.screens.dashboard

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.FormatListBulleted
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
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
import com.gcordero.gymtracker.ui.theme.Secondary
import com.gcordero.gymtracker.ui.theme.SpaceGrotesk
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
private val Cyan         = Secondary
private val Green        = GreenAccent
private val Amber        = AmberAccent
private val Red          = RedAccent
private val Txt1         = TextPrimary
private val Txt2         = TextSecondary
private val Txt3         = TextMuted
private val Border       = GlassBorder

// ── Section header con motivo de marca ────────────────────────────────────────
// Dash degradado indigo→cian repetido antes de cada título de sección, tal como
// en la exploración de diseño (tag 10: "motivo de marca repetido en headers").
@Composable
private fun SectionHeader(title: String, subtitle: String? = null) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(width = 16.dp, height = 2.dp)
                .rotate(-12f)
                .clip(RoundedCornerShape(1.dp))
                .background(Brush.horizontalGradient(listOf(Indigo, Cyan)))
        )
        Spacer(Modifier.width(8.dp))
        Text(
            title,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = Txt2,
            letterSpacing = 0.8.sp
        )
        if (subtitle != null) {
            Spacer(Modifier.weight(1f))
            Text(subtitle, fontSize = 10.sp, color = Txt3)
        }
    }
}

// Textura diagonal sutil, como el repeating-linear-gradient del hero en la
// exploración. Puramente decorativa, se dibuja encima del contenido de fondo.
private fun Modifier.diagonalTexture(
    color: Color = Color.White.copy(alpha = 0.035f),
    spacingDp: Float = 22f
) = this.drawWithContent {
    drawContent()
    val spacing = spacingDp.dp.toPx()
    val strokeW = 1.6.dp.toPx()
    val span = size.width + size.height
    var offset = -size.height
    while (offset < span) {
        drawLine(
            color = color,
            start = Offset(offset, 0f),
            end = Offset(offset + size.height, size.height),
            strokeWidth = strokeW
        )
        offset += spacing
    }
}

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
                fontFamily = SpaceGrotesk,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = Txt1,
                letterSpacing = (-0.3).sp
            )
        }
        if (streak > 0) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .padding(top = 4.dp)
                    .height(32.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF3A2A10), Color(0xFF1E1E1E))))
                    .border(1.dp, Color(0x59FBBF24), RoundedCornerShape(11.dp))
                    .padding(horizontal = 12.dp)
            ) {
                Icon(Icons.Outlined.LocalFireDepartment, contentDescription = null, tint = Amber, modifier = Modifier.size(14.dp))
                Text("$streak", fontFamily = SpaceGrotesk, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Amber, lineHeight = 14.sp)
                Text(if (streak == 1) "día" else "días", fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFC99A3D))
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
                Icon(Icons.Outlined.Bedtime, contentDescription = null, tint = IndigoLight, modifier = Modifier.size(32.dp))
                Text("Día de descanso", fontFamily = SpaceGrotesk, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Txt1)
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
            .background(Brush.linearGradient(listOf(Color(0xFF1C1A3A), Color(0xFF141230), Color(0xFF100F22))))
            .diagonalTexture()
            .border(1.dp, Color(0x1FFFFFFF), RoundedCornerShape(20.dp))
            .padding(18.dp)
    ) {
        // Glow cian arriba-derecha
        Box(
            modifier = Modifier
                .size(150.dp)
                .align(Alignment.TopEnd)
                .offset(x = 50.dp, y = (-55).dp)
                .background(Brush.radialGradient(listOf(Color(0x4D22D3EE), Color.Transparent)), CircleShape)
        )
        // Glow indigo abajo-izquierda
        Box(
            modifier = Modifier
                .size(160.dp)
                .align(Alignment.BottomStart)
                .offset(x = (-55).dp, y = 60.dp)
                .background(Brush.radialGradient(listOf(Color(0x596366F1), Color.Transparent)), CircleShape)
        )
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(IndigoDim)
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Icon(Icons.Outlined.Schedule, contentDescription = null, tint = IndigoLight, modifier = Modifier.size(11.dp))
                Spacer(Modifier.width(6.dp))
                Text(workout.dayTag, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = IndigoLight, letterSpacing = 1.4.sp)
            }
            Spacer(Modifier.height(12.dp))
            Text(
                workout.routineName,
                fontFamily = SpaceGrotesk,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                lineHeight = 24.sp
            )
            Spacer(Modifier.height(5.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("$totalExercises ejercicios", fontSize = 12.sp, color = Color(0xFFA6A6C4))
                Text("·", fontSize = 12.sp, color = Color(0xFFA6A6C4))
                Text("~${workout.estimatedMinutes} min", fontSize = 12.sp, color = Color(0xFFA6A6C4))
            }
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                chipList.forEach { chip ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0x0FFFFFFF))
                            .border(1.dp, Color(0x14FFFFFF), RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 7.dp)
                    ) {
                        Text(chip, fontSize = 11.5.sp, color = Color(0xFFD4D4E8))
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Brush.verticalGradient(listOf(Color(0xFF7276F3), Color(0xFF5457E0))))
                    .clickable { navController.navigate(Screen.ActiveSession.createRoute(workout.routineId)) },
                contentAlignment = Alignment.Center
            ) {
                // Highlight superior sutil, imita el bevel del CTA en la exploración
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .align(Alignment.TopCenter)
                        .background(Color(0x40FFFFFF))
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Text("Iniciar Entrenamiento", fontWeight = FontWeight.Bold, fontSize = 14.5.sp, color = Color.White)
                }
            }
        }
    }
}

// ── Smart tips ────────────────────────────────────────────────────────────────
@Composable
private fun SmartTipsSection(tips: List<SmartTip>) {
    Column(modifier = Modifier.padding(horizontal = 16.dp)) {
        SectionHeader("RECOMENDACIONES PARA HOY", "Según tu historial")
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            tips.forEach { SmartTipCard(it) }
        }
    }
}

@Composable
private fun SmartTipCard(tip: SmartTip) {
    val (icon, iconBg, iconFg) = when (tip.type) {
        TipType.WEIGHT -> Triple(Icons.Outlined.TrendingUp,        Color(0x1F34D399), Green)
        TipType.REPS   -> Triple(Icons.Outlined.Add,               IndigoDim,         IndigoLight)
        TipType.SETS   -> Triple(Icons.Outlined.FormatListBulleted, Color(0x1FFBBF24), Amber)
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
            Icon(icon, contentDescription = null, tint = iconFg, modifier = Modifier.size(15.dp))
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
        SectionHeader("RECUPERACIÓN MUSCULAR", "Toca un grupo")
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
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(width = 16.dp, height = 2.dp)
                        .rotate(-12f)
                        .clip(RoundedCornerShape(1.dp))
                        .background(Brush.horizontalGradient(listOf(Indigo, Cyan)))
                )
                Spacer(Modifier.width(8.dp))
                Text("ÚLTIMOS 7 DÍAS", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Txt2, letterSpacing = 0.8.sp)
            }
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                val totalFormatted = if (totalKg >= 1000) "${"%.1f".format(totalKg / 1000)} t"
                                     else "${totalKg.toInt()} kg"
                Text(totalFormatted, fontFamily = SpaceGrotesk, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Txt1)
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
                Text(value, fontFamily = SpaceGrotesk, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = color)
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
                Text(muscle.name, fontFamily = SpaceGrotesk, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Txt1)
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

