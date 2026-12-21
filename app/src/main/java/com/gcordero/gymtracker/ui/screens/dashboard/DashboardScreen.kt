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
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.FormatListBulleted
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gcordero.gymtracker.ui.components.AppBottomBar
import com.gcordero.gymtracker.ui.components.AppTab
import com.gcordero.gymtracker.domain.util.WeeklyStreak
import com.gcordero.gymtracker.ui.components.SectionHeader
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
import com.gcordero.gymtracker.ui.theme.GymType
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

// ── Screen ────────────────────────────────────────────────────────────────────
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    navController: androidx.navigation.NavHostController,
    viewModel: DashboardViewModel = viewModel(factory = DashboardViewModel.Factory)
) {
    val uiState by viewModel.uiState.collectAsState()

    // La barra inferior vuelve a Inicio con restoreState, así que el ViewModel
    // sobrevive y los datos quedarían congelados en los de la primera carga.
    // Se refrescan al volver a primer plano (p. ej. tras guardar una sesión).
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.refresh()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var selectedMuscle by remember { mutableStateOf<MuscleGroup?>(null) }
    var openInfo by remember { mutableStateOf<InfoTopic?>(null) }

    // Sin barra con el logo: "GymTracker" en degradado ocupaba ~90 dp arriba de todo sin decir
    // nada que el usuario no sepa. El saludo es el encabezado.
    Scaffold(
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
                contentPadding = PaddingValues(top = 12.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    GreetingRow(
                        userName = uiState.userName,
                        greeting = uiState.greeting,
                        streak   = uiState.streak,
                        onStreakInfo = { openInfo = InfoTopic.STREAK }
                    )
                }
                item {
                    HeroCard(
                        state     = uiState.heroState,
                        workout   = uiState.todayWorkout,
                        week      = uiState.weekSummary,
                        recovery  = uiState.recoveryChange,
                        onStart   = { routineId ->
                            navController.navigate(Screen.ActiveSession.createRoute(routineId))
                        },
                        onDefer   = { routineId -> viewModel.deferTodayWorkout(routineId) },
                        onBrowse  = { navController.navigate(Screen.Routines.route) }
                    )
                }
                // Una sola alerta por día, la de mayor prioridad.
                uiState.dailyAlert?.let { alert ->
                    item { DailyAlertCard(alert) }
                }
                item {
                    MuscleRecoveryCard(
                        muscleGroups      = uiState.muscleGroups,
                        recoveryChange    = uiState.recoveryChange,
                        onMuscleSelected  = { selectedMuscle = it },
                        onInfo            = { openInfo = InfoTopic.RECOVERY }
                    )
                }
                if (uiState.heroState != HeroState.ONBOARDING) {
                    item {
                        WeekSummaryCard(
                            week    = uiState.weekSummary,
                            streak  = uiState.streak,
                            onInfo  = { openInfo = InfoTopic.STREAK }
                        )
                    }
                }
                uiState.smartTip?.let { tip ->
                    item { SmartTipSection(tip) }
                }
                item {
                    WeeklyProgressCard(
                        barHeights      = uiState.weeklyBarHeights,
                        dayLabels       = uiState.weeklyDayLabels,
                        totalKg         = uiState.weeklyTotalKg,
                        changePercent   = uiState.weeklyChangePercent,
                        onInfo          = { openInfo = InfoTopic.VOLUME }
                    )
                }
                // Material de análisis, no de contacto diario: por eso queda bajo
                // el pliegue, después de lo que sí cambia todos los días.
                item {
                    MuscleProgressSection(regions = uiState.regionProgress)
                }
                if (uiState.showCorrelationBanner) {
                    item {
                        CorrelationBanner(
                            onClick = { navController.navigate(Screen.CorrelationDashboard.route) }
                        )
                    }
                }
            }
        }
    }

    if (selectedMuscle != null) {
        MuscleDetailBottomSheet(muscle = selectedMuscle!!, onDismiss = { selectedMuscle = null })
    }
    openInfo?.let { topic ->
        InfoBottomSheet(topic = topic, onDismiss = { openInfo = null })
    }
}

// ── Greeting ──────────────────────────────────────────────────────────────────
/**
 * La racha se queda deliberadamente pequeña, al lado del nombre. Si el número
 * más grande de la pantalla fuera la racha, el usuario optimizaría la racha en
 * vez de entrenar.
 */
@Composable
private fun GreetingRow(
    userName: String,
    greeting: String,
    streak: WeeklyStreak,
    onStreakInfo: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(top = 18.dp, bottom = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Column(modifier = Modifier.weight(1f)) {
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
        StreakBadge(streak, onStreakInfo)
    }
}

@Composable
private fun StreakBadge(streak: WeeklyStreak, onClick: () -> Unit) {
    // Con 0 semanas no se muestra un "0": un cero es un reproche, no un dato.
    val hasStreak = streak.weeks > 0
    val label = when {
        hasStreak && streak.weeks == 1 -> "semana"
        hasStreak                      -> "semanas"
        else                           -> "en curso"
    }
    val value = if (hasStreak) "${streak.weeks}" else "S1"
    val tint = if (hasStreak) Amber else Txt2
    val borderColor = when {
        // Borde punteado no existe en Compose sin dibujarlo: el comodín se
        // distingue con un borde más tenue y se explica en el sheet.
        streak.usedWildcard -> Color(0x33FBBF24)
        hasStreak           -> Color(0x59FBBF24)
        else                -> Border
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .padding(top = 4.dp)
            .height(32.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(
                if (hasStreak)
                    Brush.linearGradient(listOf(Color(0xFF3A2A10), Color(0xFF1E1E1E)))
                else
                    Brush.linearGradient(listOf(CardSurface, CardSurface))
            )
            .border(1.dp, borderColor, RoundedCornerShape(11.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp)
    ) {
        Icon(
            Icons.Outlined.LocalFireDepartment,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(14.dp)
        )
        Text(
            value,
            style = GymType.numeric,
            fontWeight = FontWeight.Bold,
            color = tint
        )
        Text(
            label,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (hasStreak) Color(0xFFC99A3D) else Txt3
        )
        // Punto verde: semana perfecta (meta completa, sin usar el día de gracia).
        if (streak.isPerfectWeek) {
            Box(Modifier.size(6.dp).clip(CircleShape).background(Green))
        }
    }
}

// ── Hero ──────────────────────────────────────────────────────────────────────
/**
 * Cuatro estados reales. Antes eran dos ("hay rutina" / "no hay rutina"), así que
 * a las 22:00 de un día no entrenado la tarjeta decía lo mismo que a las 8:00, y
 * el día de descanso era una pantalla muerta.
 *
 * Regla dura: la tarjeta **siempre** tiene contenido, incluso en descanso e
 * incluso sin historial. Cero estados vacíos arriba.
 */
@Composable
private fun HeroCard(
    state: HeroState,
    workout: TodayWorkout?,
    week: WeekSummary,
    recovery: String?,
    onStart: (String) -> Unit,
    onDefer: (String) -> Unit,
    onBrowse: () -> Unit
) {
    when {
        state == HeroState.ONBOARDING -> OnboardingHero(workout, onStart, onBrowse)
        state == HeroState.DONE       -> DoneHero(week)
        state == HeroState.REST || workout == null -> RestHero(recovery, week)
        else -> TrainHero(
            workout = workout,
            isLate  = state == HeroState.TRAIN_LATE,
            onStart = onStart,
            onDefer = onDefer
        )
    }
}

/** Contenedor plano compartido por los estados que no llevan el gradiente del CTA. */
@Composable
private fun FlatHero(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(CardSurface)
            .border(1.dp, Border, RoundedCornerShape(20.dp))
            .padding(18.dp),
        content = content
    )
}

/**
 * Día 1. Explica el vacío en vez de rellenarlo con gráficos en cero: ser honesto
 * sobre cuándo llega el valor vale más que fingirlo, y es la misma promesa que se
 * cumple al no inventar recomendaciones sin historial.
 */
@Composable
private fun OnboardingHero(workout: TodayWorkout?, onStart: (String) -> Unit, onBrowse: () -> Unit) {
    FlatHero {
        Text(
            if (workout != null) "Tu primer entrenamiento" else "Empieza por tu rutina",
            fontFamily = SpaceGrotesk, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Txt1
        )
        Spacer(Modifier.height(6.dp))
        Text(
            if (workout != null)
                "Empezamos por ${workout.routineName} · ${workout.exercises.size + workout.extraCount} ejercicios · ~${workout.estimatedMinutes} min"
            else
                "Crea o elige una rutina y arrancamos.",
            fontSize = 13.sp, color = Txt2, lineHeight = 18.sp
        )
        Spacer(Modifier.height(14.dp))
        PrimaryCta(if (workout != null) "Iniciar entrenamiento" else "Ver rutinas") {
            if (workout != null) onStart(workout.routineId) else onBrowse()
        }
        Spacer(Modifier.height(16.dp))
        HorizontalDivider(color = Border)
        Spacer(Modifier.height(14.dp))
        Text(
            "LO QUE VAS A VER ACÁ",
            fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Txt2, letterSpacing = 0.9.sp
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "Después de tu primera sesión: qué músculos tienes recuperados y cuáles no.\n" +
                "Después de dos semanas: si estás progresando en cada ejercicio o estancado.",
            fontSize = 12.sp, color = Txt2, lineHeight = 17.sp
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "No inventamos datos. Cada cosa aparece cuando tienes con qué llenarla.",
            fontSize = 11.sp, color = Txt3, lineHeight = 16.sp
        )
    }
}

/**
 * Día de descanso. Acá se gana la apertura diaria: el estado del cuerpo ahora,
 * dónde estás en la semana y qué falta. Nunca "entrena igual".
 */
@Composable
private fun RestHero(recovery: String?, week: WeekSummary) {
    FlatHero {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Outlined.Bedtime, contentDescription = null, tint = IndigoLight, modifier = Modifier.size(22.dp))
            Text(
                "Día de descanso",
                fontFamily = SpaceGrotesk, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Txt1
            )
        }
        Spacer(Modifier.height(8.dp))
        // El resultado del descanso, no su ausencia.
        recovery?.let {
            Text(it, fontSize = 13.sp, color = Txt1, lineHeight = 18.sp)
            Spacer(Modifier.height(4.dp))
        }
        Text(weekStandingText(week), fontSize = 12.sp, color = Txt2, lineHeight = 18.sp)
        Spacer(Modifier.height(6.dp))
        Text(
            "Descansar es parte del plan: mañana entrenas con más carga disponible.",
            fontSize = 12.sp, color = Txt3, lineHeight = 17.sp
        )
    }
}

@Composable
private fun DoneHero(week: WeekSummary) {
    FlatHero {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = Green, modifier = Modifier.size(22.dp))
            Text(
                "Listo por hoy",
                fontFamily = SpaceGrotesk, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Txt1
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(weekStandingText(week), fontSize = 13.sp, color = Txt2, lineHeight = 18.sp)
    }
}

/** "Vas 3 de 4 esta semana — con una más queda cumplida." */
private fun weekStandingText(week: WeekSummary): String {
    if (week.goal <= 0) return "Programa tus días de entrenamiento para seguir tu semana."
    val falta = (week.required - week.done).coerceAtLeast(0)
    return when {
        week.isMet && week.done >= week.goal ->
            if (week.goal == 1) "Semana perfecta: cumpliste tu sesión." else "Semana perfecta: cumpliste tus ${week.goal} sesiones."
        week.isMet -> "Semana cumplida: ${week.done} de ${week.goal} sesiones."
        falta == 1 && week.daysLeft >= 1 ->
            "Vas ${week.done} de ${week.goal} esta semana — con una más queda cumplida."
        week.daysLeft >= falta ->
            "Vas ${week.done} de ${week.goal} esta semana — quedan ${week.daysLeft} días."
        else ->
            "Vas ${week.done} de ${week.goal} esta semana. Lo que sumes cuenta igual."
    }
}

@Composable
private fun TrainHero(
    workout: TodayWorkout,
    isLate: Boolean,
    onStart: (String) -> Unit,
    onDefer: (String) -> Unit
) {
    val chipList = workout.exercises + if (workout.extraCount > 0) listOf("+${workout.extraCount} más") else emptyList()
    val totalExercises = workout.exercises.size + workout.extraCount

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF1C1A3A), Color(0xFF141230), Color(0xFF100F22))))
            .border(1.dp, Color(0x1FFFFFFF), RoundedCornerShape(20.dp))
            .padding(18.dp)
    ) {
        // Glow cian arriba-derecha
        Box(
            modifier = Modifier
                .size(150.dp)
                .align(Alignment.TopEnd)
                .offset(x = 50.dp, y = (-55).dp)
                .background(Brush.radialGradient(listOf(Color(0x2622D3EE), Color.Transparent)), CircleShape)
        )
        // Glow indigo abajo-izquierda
        Box(
            modifier = Modifier
                .size(160.dp)
                .align(Alignment.BottomStart)
                .offset(x = (-55).dp, y = 60.dp)
                .background(Brush.radialGradient(listOf(Color(0x2E6366F1), Color.Transparent)), CircleShape)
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
                Text(workout.dayTag, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = IndigoLight, letterSpacing = 1.4.sp)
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
            // La primera serie concreta: "7 ejercicios" es un índice, "45 kg × 10-12"
            // es un punto de partida. Solo aparece si hay historial que lo sostenga.
            workout.firstSetHint?.let { hint ->
                Spacer(Modifier.height(8.dp))
                Text(hint, fontSize = 12.sp, color = Cyan, lineHeight = 17.sp)
            }
            if (isLate) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "Todavía estás a tiempo, y si hoy no se dio, tampoco pasa nada.",
                    fontSize = 12.sp, color = Color(0xFFA6A6C4), lineHeight = 17.sp
                )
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
                        Text(chip, fontSize = 12.sp, color = Color(0xFFD4D4E8))
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            PrimaryCta("Iniciar entrenamiento") { onStart(workout.routineId) }
            // Después de las 20:00 aparece la salida, con el mismo peso visual que
            // el CTA: no hacerlo nunca se castiga visualmente. Y "moverlo a mañana"
            // es una acción real — aplaza el día — no un descarte.
            if (isLate) {
                Spacer(Modifier.height(9.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(16.dp))
                        .clickable { onDefer(workout.routineId) },
                    contentAlignment = Alignment.Center
                ) {
                    Text("Moverlo a mañana", fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = Color(0xFFD4D4E8))
                }
            }
        }
    }
}

@Composable
private fun PrimaryCta(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF7276F3), Color(0xFF5457E0))))
            .clickable(onClick = onClick),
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
            Text(label, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color.White)
        }
    }
}

// ── Alerta del día ────────────────────────────────────────────────────────────
@Composable
private fun DailyAlertCard(alert: DailyAlert) {
    val accent = when (alert.kind) {
        AlertKind.DELOAD, AlertKind.PERFORMANCE_DROP -> Amber
        AlertKind.LAGGING_MUSCLE                     -> IndigoLight
        AlertKind.UNDER_STIMULUS                     -> Green
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(CardSurface)
            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(11.dp)
    ) {
        Box(
            modifier = Modifier.size(30.dp).clip(RoundedCornerShape(9.dp))
                .background(accent.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Outlined.Insights, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
        }
        Column {
            Text(alert.title, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Txt1)
            Spacer(Modifier.height(3.dp))
            Text(alert.body, fontSize = 12.sp, color = Txt2, lineHeight = 17.sp)
        }
    }
}

// ── Tu semana ─────────────────────────────────────────────────────────────────
/**
 * Reemplaza a la antigua fila de stats. Adherencia, dosis y resultado — lo que un
 * entrenador mira antes de sentarse con un cliente. Los PRs ya no viven acá: se
 * celebran en la sesión, donde ocurren, y como contador permanente garantizaban
 * mostrar 0 al usuario más comprometido (la frecuencia de PR baja con los años).
 */
@Composable
private fun WeekSummaryCard(week: WeekSummary, streak: WeeklyStreak, onInfo: () -> Unit) {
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
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "TU SEMANA",
                fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Txt2, letterSpacing = 0.8.sp
            )
            InfoDot(onInfo)
        }
        Spacer(Modifier.height(10.dp))

        Text(
            if (week.goal > 0) "${week.done} de ${week.goal} ${if (week.goal == 1) "sesión" else "sesiones"}" else "Sin meta programada",
            fontFamily = SpaceGrotesk, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Txt1
        )
        Spacer(Modifier.height(2.dp))
        Text(
            if (week.goal > 0) {
                if (week.isMet) "Semana cumplida"
                else "Quedan ${week.daysLeft} ${if (week.daysLeft == 1) "día" else "días"}"
            } else "Programa tus días en tus rutinas",
            fontSize = 12.sp, color = Txt2
        )

        Spacer(Modifier.height(10.dp))
        // Barra de progreso de la semana
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(CardSurface2)
        ) {
            val frac = if (week.goal > 0) (week.done.toFloat() / week.goal).coerceIn(0f, 1f) else 0f
            if (frac > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(frac)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(4.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(if (week.isMet) Green else Indigo, if (week.isMet) Green else Cyan)
                            )
                        )
                )
            }
        }

        if (week.perfectWeeks > 0) {
            Spacer(Modifier.height(8.dp))
            Text(
                "${week.perfectWeeks} ${if (week.perfectWeeks == 1) "semana perfecta" else "semanas perfectas"} · mejor racha ${streak.bestWeeks}",
                fontSize = 11.sp, color = Txt3
            )
        }

        Spacer(Modifier.height(14.dp))
        HorizontalDivider(color = Border)
        Spacer(Modifier.height(12.dp))

        // Cumplimiento del plan — la única variable que predice resultado a 12 semanas
        week.adherencePercent?.let { pct ->
            val tone = when (week.adherenceTone) {
                MetricTone.GOOD -> Green
                MetricTone.WARN -> Amber
                MetricTone.BAD  -> Red
                MetricTone.NEUTRAL -> Txt2
            }
            MetricRow(
                label = "Cumplimiento · últimos 28 días",
                value = "$pct%",
                valueColor = tone,
                note = week.adherenceNote
            )
            Spacer(Modifier.height(10.dp))
        }

        // Dosis: series por grupo, no kilos
        week.lagging?.let { lag ->
            val leadText = week.leading
                ?.takeIf { it.name != lag.name }
                ?.let { " El que más lleva: ${it.name}, ${formatSeriesValue(it.series)}." }
                .orEmpty()
            // "Bíceps 0.5" en ámbar no se entendía (¿0,5 qué?) y la nota mezclaba otro grupo
            // con la referencia en la misma frase. Ahora la cifra dice su unidad y su meta.
            MetricRow(
                label = "Grupo con menos series · 7 días",
                value = "${lag.name} · ${formatSeriesValue(lag.series)} de 10",
                valueColor = if (lag.series < 6) Amber else Txt1,
                note = "Para crecer, cada grupo necesita 10 a 20 series por semana " +
                    "(las indirectas cuentan media).$leadText"
            )
            Spacer(Modifier.height(10.dp))
        }

        // Resultado: tendencia de fuerza
        if (week.strengthTracked > 0) {
            val change = week.strengthChangePercent
            MetricRow(
                label = "Fuerza · últimas 4 semanas",
                value = if (change != null) "${if (change >= 0) "+" else ""}${"%.1f".format(change)}%" else "—",
                valueColor = when {
                    change == null -> Txt2
                    change > 1.0   -> Green
                    change < -1.0  -> Red
                    else           -> Txt1
                },
                note = "${week.strengthImproving} de ${week.strengthTracked} ejercicios subiendo"
            )
        }
    }
}

private fun formatSeriesValue(s: Double): String =
    if (s % 1.0 == 0.0) "${s.toInt()}" else "%.1f".format(java.util.Locale("es", "CL"), s)

@Composable
private fun MetricRow(label: String, value: String, valueColor: Color, note: String) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // La ventana temporal va en el propio label: la mayoría de las dudas
            // "¿qué significa esto?" son en realidad "¿de qué período es esto?".
            Text(label, fontSize = 12.sp, color = Txt2, modifier = Modifier.weight(1f))
            Text(value, fontFamily = SpaceGrotesk, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = valueColor)
        }
        Spacer(Modifier.height(2.dp))
        Text(note, fontSize = 11.sp, color = Txt3, lineHeight = 15.sp)
    }
}

@Composable
private fun InfoDot(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(22.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            Icons.Outlined.Info,
            contentDescription = "Cómo se calcula",
            tint = Txt3,
            modifier = Modifier.size(15.dp)
        )
    }
}

// ── Recomendación del día ─────────────────────────────────────────────────────
@Composable
private fun SmartTipSection(tip: SmartTip) {
    Column(modifier = Modifier.padding(horizontal = 16.dp)) {
        SectionHeader("RECOMENDACIÓN PARA HOY", "Según tu historial")
        SmartTipCard(tip)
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
    recoveryChange: String?,
    onMuscleSelected: (MuscleGroup) -> Unit,
    onInfo: () -> Unit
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
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Box(modifier = Modifier.weight(1f)) {
                SectionHeader("RECUPERACIÓN MUSCULAR", "Toca un grupo")
            }
            InfoDot(onInfo)
        }
        // Qué cambió desde ayer. Es el único dato de la pantalla que se mueve solo,
        // sin que el usuario haga nada — por eso vale abrir la app en descanso.
        recoveryChange?.let {
            Text(it, fontSize = 12.sp, color = Green, lineHeight = 17.sp)
            Spacer(Modifier.height(10.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            listOf("Hoy" to Indigo, "Listo" to Green, "Cargando" to Amber, "Fatigado" to Red).forEach { (label, color) ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(Modifier.size(7.dp).clip(CircleShape).background(color))
                    Text(label, fontSize = 11.sp, color = Txt2)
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
                Text("Frontal",   fontSize = 11.sp, color = Txt3, letterSpacing = 0.8.sp)
                Spacer(Modifier.height(6.dp))
                FrontBodyFigure(
                    heightDp         = 216.dp,
                    muscleGroups     = muscleGroups,
                    onMuscleSelected = onMuscleSelected
                )
            }
            Spacer(Modifier.width(20.dp))
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Posterior", fontSize = 11.sp, color = Txt3, letterSpacing = 0.8.sp)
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
    dayLabels: List<String>,
    totalKg: Double,
    changePercent: Double?,
    onInfo: () -> Unit
) {
    // Ventana rodante: la última barra es siempre hoy, así que nunca hay un lunes
    // con la tarjeta vacía.
    val todayIdx = 6
    val days = dayLabels.takeIf { it.size == 7 } ?: listOf("L", "M", "X", "J", "V", "S", "D")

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
                Text("VOLUMEN · ÚLTIMOS 7 DÍAS", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Txt2, letterSpacing = 0.8.sp)
                InfoDot(onInfo)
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
        if (changePercent != null) {
            Text("vs. los 7 días previos", fontSize = 11.sp, color = Txt3, modifier = Modifier.padding(bottom = 10.dp))
        }
        // Las barras crecen escalonadas al aparecer. Los días sin entrenamiento llevan una
        // barra fantasma de 4 dp en vez de nada: antes se veían seis huecos y un bloque apagado.
        val grow = remember { androidx.compose.animation.core.Animatable(0f) }
        LaunchedEffect(barHeights) {
            grow.snapTo(0f)
            grow.animateTo(1f, androidx.compose.animation.core.tween(1100, easing = androidx.compose.animation.core.FastOutSlowInEasing))
        }
        Canvas(modifier = Modifier.fillMaxWidth().height(84.dp)) {
            val gap  = 8.dp.toPx()
            val barW = (size.width - gap * 6) / 7f
            val ghostH = 4.dp.toPx()
            val radius = CornerRadius(6.dp.toPx())
            barHeights.forEachIndexed { i, frac ->
                val x = i * (barW + gap)
                // Cada barra arranca 60 ms después de la anterior.
                val local = ((grow.value * 1100f - i * 60f) / 700f).coerceIn(0f, 1f)
                drawRoundRect(CardSurface2, topLeft = Offset(x, size.height - ghostH), size = Size(barW, ghostH), cornerRadius = radius)
                if (frac > 0f) {
                    val barH = (size.height * frac).coerceAtLeast(ghostH) * local
                    val y = size.height - barH
                    val brush = if (i == todayIdx) Brush.verticalGradient(listOf(Cyan, Indigo), startY = y, endY = size.height)
                                else Brush.verticalGradient(listOf(IndigoLight.copy(alpha = 0.75f), Indigo.copy(alpha = 0.45f)), startY = y, endY = size.height)
                    drawRoundRect(brush, topLeft = Offset(x, y), size = Size(barW, barH), cornerRadius = radius)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
            days.forEachIndexed { i, d ->
                Text(
                    d,
                    fontSize = 11.sp,
                    fontWeight = if (i == todayIdx) FontWeight.Bold else FontWeight.Normal,
                    color = if (i == todayIdx) Indigo else Txt3
                )
            }
        }
    }
}

// ── Info sheets ───────────────────────────────────────────────────────────────
/**
 * Un ícono de info es la confesión de que un bloque tiene una regla que el
 * usuario no puede deducir mirándolo. Por eso solo hay tres, y no uno por
 * tarjeta "por consistencia".
 *
 * Van en bottom sheet y no en tooltip porque el contenido son 3-5 líneas más un
 * criterio numérico, que en un tooltip queda ilegible. La tercera parte, "qué no
 * es", es la que convierte una explicación en confianza: decir el límite del
 * modelo antes de que el usuario lo descubra solo.
 */
enum class InfoTopic { RECOVERY, STREAK, VOLUME }

private data class InfoContent(
    val title: String,
    val measures: String,
    val howItWorks: String,
    val whatItIsNot: String
)

private fun infoContentOf(topic: InfoTopic): InfoContent = when (topic) {
    InfoTopic.RECOVERY -> InfoContent(
        title = "Recuperación muscular",
        measures = "Cuánto tiempo pasó desde la última vez que trabajaste ese músculo.",
        howItWorks = "48 horas para volver a estar listo tras trabajo directo, 24 horas " +
            "tras trabajo indirecto (por ejemplo, tríceps en un press de pecho).",
        whatItIsNot = "No es una medición de tu cuerpo. Es una estimación basada en tu " +
            "registro y en tiempos de referencia generales — tu recuperación real depende " +
            "de sueño, alimentación y estrés."
    )
    InfoTopic.STREAK -> InfoContent(
        title = "Tu semana y tu racha",
        measures = "Semanas seguidas en que cumpliste los días que programaste entrenar.",
        howItWorks = "La racha se cuenta por semanas, no por días: un día de descanso es " +
            "parte del plan y nunca la rompe. Desde 3 días programados basta con cumplir " +
            "uno menos. Y una semana fallida al mes usa tu comodín: congela la racha en vez " +
            "de romperla. Si registras un entrenamiento con fecha pasada, la racha se recalcula sola.",
        whatItIsNot = "No es una nota ni un castigo. Si se rompe, tu mejor racha queda " +
            "guardada y empiezas una nueva — una semana difícil no borra las buenas."
    )
    InfoTopic.VOLUME -> InfoContent(
        title = "Volumen levantado",
        measures = "Los kilos totales que moviste en los últimos 7 días, contando desde hoy " +
            "hacia atrás (no desde el lunes).",
        howItWorks = "Suma peso × repeticiones de cada serie efectiva. No cuentan las series " +
            "de calentamiento, las que quedaron en cero, ni el cardio.",
        whatItIsNot = "No es una medida de progreso. El tonelaje sube si haces más " +
            "repeticiones con menos peso, y un día de piernas siempre le gana a uno de brazos " +
            "sin que eso signifique nada. Para saber si estás progresando, mira la tendencia " +
            "de fuerza en «Tu semana»."
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InfoBottomSheet(topic: InfoTopic, onDismiss: () -> Unit) {
    val content = infoContentOf(topic)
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
            Text(content.title, fontFamily = SpaceGrotesk, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Txt1)
            Spacer(Modifier.height(18.dp))
            InfoBlock("Qué mide", content.measures, Txt1)
            Spacer(Modifier.height(14.dp))
            InfoBlock("Cómo lo calculamos", content.howItWorks, Txt1)
            Spacer(Modifier.height(14.dp))
            InfoBlock("Qué no es", content.whatItIsNot, Txt2)
        }
    }
}

@Composable
private fun InfoBlock(heading: String, body: String, bodyColor: Color) {
    Column {
        Text(heading, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = IndigoLight, letterSpacing = 0.6.sp)
        Spacer(Modifier.height(5.dp))
        Text(body, fontSize = 13.sp, color = bodyColor, lineHeight = 19.sp)
    }
}

// ── Banner del dashboard de correlación (roadmap §5, Fase F) ──────────────────
// Deliberadamente discreto (tarjeta plana, no gradiente/hero) — nunca se comunica
// como "Pro" todavía porque no hay billing construido (ver plan de Fase F).
@Composable
private fun CorrelationBanner(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(CardSurface)
            .border(1.dp, Border, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(IndigoDim),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Outlined.TrendingUp, contentDescription = null, tint = IndigoLight, modifier = Modifier.size(17.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text("Panorama de progreso", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Txt1)
            Text(
                "Cruza tu volumen, tus calorías y tus medidas en un solo lugar",
                fontSize = 11.sp, color = Txt2
            )
        }
        Text("›", fontSize = 19.sp, color = Txt3)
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
                Text(muscle.name, fontFamily = SpaceGrotesk, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Txt1)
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
            Text("VOLUMEN · ÚLTIMAS 4 SEMANAS", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Txt2, letterSpacing = 0.9.sp)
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
                Text(labels[i], fontSize = 11.sp, color = Txt3, textAlign = TextAlign.Center)
            }
        }
    }
}

