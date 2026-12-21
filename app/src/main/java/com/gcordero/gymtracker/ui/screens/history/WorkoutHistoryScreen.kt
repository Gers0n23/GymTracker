package com.gcordero.gymtracker.ui.screens.history

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.Adjust
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Schedule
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gcordero.gymtracker.R
import com.gcordero.gymtracker.domain.model.WorkoutSession
import com.gcordero.gymtracker.ui.components.GlassCard
import com.gcordero.gymtracker.ui.components.GradientHeroCard
import com.gcordero.gymtracker.ui.navigation.SessionHolder
import com.gcordero.gymtracker.ui.theme.AmberAccent
import com.gcordero.gymtracker.ui.theme.Background
import com.gcordero.gymtracker.ui.theme.GlassBorder
import com.gcordero.gymtracker.ui.theme.Primary
import com.gcordero.gymtracker.ui.theme.PrimaryDim
import com.gcordero.gymtracker.ui.theme.PrimaryLight
import com.gcordero.gymtracker.ui.theme.Danger
import com.gcordero.gymtracker.ui.theme.Secondary
import com.gcordero.gymtracker.ui.theme.SpaceGrotesk
import com.gcordero.gymtracker.ui.theme.Surface
import com.gcordero.gymtracker.ui.theme.SurfaceElevated
import com.gcordero.gymtracker.ui.theme.SurfaceModal
import com.gcordero.gymtracker.ui.theme.TextMuted
import com.gcordero.gymtracker.ui.theme.TextPrimary
import com.gcordero.gymtracker.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkoutHistoryScreen(
    onSessionClick: (String) -> Unit,
    viewModel: WorkoutHistoryViewModel = viewModel(),
    bottomBar: @Composable () -> Unit = {}
) {
    val sessions by viewModel.sessions.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val availableRoutines by viewModel.availableRoutines.collectAsState()
    val selectedRoutines by viewModel.selectedRoutines.collectAsState()
    val dateFrom by viewModel.dateFrom.collectAsState()
    val dateTo by viewModel.dateTo.collectAsState()
    val hasActiveFilters by viewModel.hasActiveFilters.collectAsState()
    val sessionsThisMonth by viewModel.sessionsThisMonth.collectAsState()
    val avgDurationMinutes by viewModel.avgDurationMinutes.collectAsState()
    val avgRpe by viewModel.avgRpe.collectAsState()
    val volumeBarHeights by viewModel.volumeBarHeights.collectAsState()

    var filtersExpanded by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<WorkoutSession?>(null) }

    // Date picker state
    var showDateFromPicker by remember { mutableStateOf(false) }
    var showDateToPicker by remember { mutableStateOf(false) }

    val datePickerStateFrom = rememberDatePickerState(
        initialSelectedDateMillis = dateFrom?.time
    )
    val datePickerStateTo = rememberDatePickerState(
        initialSelectedDateMillis = dateTo?.time
    )

    if (showDateFromPicker) {
        DatePickerDialog(
            onDismissRequest = { showDateFromPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.setDateFrom(
                        datePickerStateFrom.selectedDateMillis?.let { utcMidnightToLocalDate(it) }
                    )
                    showDateFromPicker = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDateFromPicker = false }) { Text("Cancelar") }
            }
        ) {
            DatePicker(state = datePickerStateFrom)
        }
    }

    if (showDateToPicker) {
        DatePickerDialog(
            onDismissRequest = { showDateToPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.setDateTo(
                        datePickerStateTo.selectedDateMillis?.let { utcMidnightToLocalDate(it) }
                    )
                    showDateToPicker = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDateToPicker = false }) { Text("Cancelar") }
            }
        ) {
            DatePicker(state = datePickerStateTo)
        }
    }

    // Delete confirmation dialog
    if (deleteTarget != null) {
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Eliminar sesión", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = { Text("¿Eliminar esta sesión? Esta acción no se puede deshacer.", color = TextSecondary) },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteSession(deleteTarget!!.id)
                        deleteTarget = null
                    }
                ) { Text("Eliminar", color = Danger, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("Cancelar", color = PrimaryLight) }
            },
            containerColor = SurfaceModal
        )
    }

    // Sesiones agrupadas por mes (mismo patrón visual de "carpeta" usado en Rutinas)
    val monthGroups = remember(sessions) {
        sessions.groupBy { monthYearLabel(it.startTime.toDate()) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Historial",
                        fontFamily = SpaceGrotesk,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                },
                actions = {
                    FilterChipButton(
                        active = hasActiveFilters,
                        onClick = { filtersExpanded = !filtersExpanded },
                        modifier = Modifier.padding(end = 12.dp)
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
        },
        bottomBar = bottomBar,
        containerColor = Background
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Collapsible filter section
            AnimatedVisibility(
                visible = filtersExpanded,
                enter = expandVertically(),
                exit = shrinkVertically()
            ) {
                FilterPanel(
                    availableRoutines = availableRoutines,
                    selectedRoutines = selectedRoutines,
                    dateFrom = dateFrom,
                    dateTo = dateTo,
                    onToggleRoutine = { viewModel.toggleRoutineFilter(it) },
                    onDateFromClick = { showDateFromPicker = true },
                    onDateToClick = { showDateToPicker = true },
                    onClearFilters = {
                        viewModel.clearFilters()
                    }
                )
            }

            when {
                isLoading -> {
                    Box(modifier = Modifier.fillMaxSize()) {
                        CircularProgressIndicator(
                            modifier = Modifier.align(Alignment.Center),
                            color = Primary
                        )
                    }
                }
                sessions.isEmpty() -> {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Column(
                            modifier = Modifier.align(Alignment.Center),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            // Solo en el vacío genuino (sin filtros): "sin resultados para tus
                            // filtros" es una situación distinta — el cuerpo apagado diría
                            // "todavía no entrenaste", que sería falso si el usuario sí tiene
                            // historial y solo lo filtró hasta dejarlo en cero.
                            if (!hasActiveFilters) {
                                Image(
                                    painter = painterResource(R.drawable.vacio_historial),
                                    contentDescription = null,
                                    modifier = Modifier
                                        .size(116.dp)
                                        .clip(RoundedCornerShape(16.dp)),
                                    contentScale = ContentScale.Crop
                                )
                                Spacer(Modifier.height(4.dp))
                            }
                            Text(
                                if (hasActiveFilters) "Sin resultados para los filtros aplicados"
                                else "Sin entrenamientos registrados",
                                color = TextSecondary,
                                fontSize = 15.sp
                            )
                            if (hasActiveFilters) {
                                TextButton(onClick = { viewModel.clearFilters() }) {
                                    Text("Limpiar filtros", color = Primary)
                                }
                            }
                        }
                    }
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item(key = "summary_card") {
                            HistorySummaryCard(
                                sessionsThisMonth = sessionsThisMonth,
                                avgDurationMinutes = avgDurationMinutes,
                                avgRpe = avgRpe,
                                volumeBarHeights = volumeBarHeights,
                                modifier = Modifier.padding(bottom = 4.dp)
                            )
                        }
                        monthGroups.forEach { (label, sessionsInMonth) ->
                            item(key = "header_$label") { MonthHeader(label) }
                            items(sessionsInMonth, key = { it.id }) { session ->
                                SessionHistoryItem(
                                    session = session,
                                    onClick = {
                                        SessionHolder.selectedSession = session
                                        onSessionClick(session.id)
                                    },
                                    onEdit = {
                                        SessionHolder.selectedSession = session
                                        onSessionClick(session.id)
                                    },
                                    onDelete = { deleteTarget = session }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ── Filter chip (top bar) ─────────────────────────────────────────────────────
@Composable
private fun FilterChipButton(active: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(if (active) PrimaryDim else SurfaceElevated)
            .border(
                width = 1.dp,
                color = if (active) Primary.copy(alpha = 0.4f) else GlassBorder,
                shape = RoundedCornerShape(20.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            Icons.Outlined.FilterList,
            contentDescription = null,
            tint = if (active) PrimaryLight else TextSecondary,
            modifier = Modifier.size(14.dp)
        )
        Text(
            "Filtros",
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (active) PrimaryLight else TextSecondary
        )
        if (active) {
            Box(Modifier.size(5.dp).clip(CircleShape).background(Primary))
        }
    }
}

// ── Summary card: 3 stats + mini volume bar chart ─────────────────────────────
@Composable
private fun HistorySummaryCard(
    sessionsThisMonth: Int,
    avgDurationMinutes: Int?,
    avgRpe: Double?,
    volumeBarHeights: List<Float>,
    modifier: Modifier = Modifier
) {
    GradientHeroCard(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = 20.dp,
        padding = 16.dp,
        // Fondo más apagado que el hero del Dashboard (.sumcard en el mockup, no .hero):
        // así las barras indigo→cian del gráfico no se pierden contra el gradiente de fondo.
        gradientColors = listOf(Color(0xFF15151F), Color(0xFF0E0E14)),
        topEndGlow = Color(0x2922D3EE),
        bottomStartGlow = Color(0x2E6366F1)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                SummaryStat(
                    modifier = Modifier.weight(1f),
                    value = "$sessionsThisMonth",
                    label = "Este mes"
                )
                VerticalDividerThin()
                SummaryStat(
                    modifier = Modifier.weight(1f),
                    value = avgDurationMinutes?.let { "$it min" } ?: "–",
                    label = "Duración media"
                )
                VerticalDividerThin()
                SummaryStat(
                    modifier = Modifier.weight(1f),
                    value = avgRpe?.let { "%.1f".format(it) } ?: "–",
                    label = "RPE medio"
                )
            }
            Spacer(Modifier.height(16.dp))
            MiniVolumeBarChart(volumeBarHeights)
        }
    }
}

@Composable
private fun SummaryStat(value: String, label: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, fontFamily = SpaceGrotesk, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Color.White)
        Spacer(Modifier.height(3.dp))
        Text(
            label,
            fontSize = 11.sp,
            color = Color(0xFFA6A6C4),
            textAlign = TextAlign.Center,
            lineHeight = 12.sp
        )
    }
}

@Composable
private fun VerticalDividerThin() {
    Box(
        modifier = Modifier
            .height(38.dp)
            .width(1.dp)
            .background(Color.White.copy(alpha = 0.08f))
    )
}

// Réplica del patrón de barras de WeeklyProgressCard (Dashboard), sin etiquetas
// de día — solo las 7 barras, con un degradado indigo→cian como en el mockup.
@Composable
private fun MiniVolumeBarChart(barHeights: List<Float>) {
    // Crecen escalonadas al entrar; las semanas sin volumen quedan como pista tenue de 4 dp en
    // vez de barras cian de 4 dp que se leían como datos planos.
    val grow = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(barHeights) {
        grow.snapTo(0f)
        grow.animateTo(1f, androidx.compose.animation.core.tween(1100, easing = androidx.compose.animation.core.FastOutSlowInEasing))
    }
    Canvas(modifier = Modifier.fillMaxWidth().height(52.dp)) {
        val n = barHeights.size.coerceAtLeast(1)
        val gap = 6.dp.toPx()
        val barW = (size.width - gap * (n - 1)) / n
        val minH = 4.dp.toPx()
        barHeights.forEachIndexed { i, frac ->
            val x = i * (barW + gap)
            drawRoundRect(
                color = Color.White.copy(alpha = 0.06f),
                topLeft = Offset(x, size.height - minH),
                size = Size(barW, minH),
                cornerRadius = CornerRadius(4.dp.toPx())
            )
            if (frac <= 0f) return@forEachIndexed
            val local = ((grow.value * 1100f - i * 60f) / 700f).coerceIn(0f, 1f)
            val barH = maxOf(minH, size.height * frac) * local
            val y = size.height - barH
            val alpha = 0.45f + frac * 0.55f
            drawRoundRect(
                brush = Brush.verticalGradient(
                    listOf(PrimaryLight.copy(alpha = alpha), Secondary.copy(alpha = alpha))
                ),
                topLeft = Offset(x, y),
                size = Size(barW, barH),
                cornerRadius = CornerRadius(4.dp.toPx())
            )
        }
    }
}

// ── Month "folder" header ─────────────────────────────────────────────────────
// Mismo patrón visual que PlanSectionHeader en RoutinesScreen.kt (Fase 1): ícono
// de carpeta sobre fondo indigo tenue + etiqueta en mayúsculas.
@Composable
private fun MonthHeader(label: String) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp, horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(PrimaryDim),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Folder,
                    contentDescription = null,
                    tint = PrimaryLight,
                    modifier = Modifier.size(11.dp)
                )
            }
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = PrimaryLight,
                letterSpacing = 1.sp
            )
        }
        HorizontalDivider(color = GlassBorder, thickness = 1.dp)
        Spacer(Modifier.height(2.dp))
    }
}

@Composable
private fun FilterPanel(
    availableRoutines: List<String>,
    selectedRoutines: Set<String>,
    dateFrom: Date?,
    dateTo: Date?,
    onToggleRoutine: (String) -> Unit,
    onDateFromClick: () -> Unit,
    onDateToClick: () -> Unit,
    onClearFilters: () -> Unit
) {
    val dateFormatShort = SimpleDateFormat("dd/MM/yy", Locale("es", "ES"))
    val chipColors = FilterChipDefaults.filterChipColors(
        containerColor = Surface,
        labelColor = TextSecondary,
        selectedContainerColor = PrimaryDim,
        selectedLabelColor = PrimaryLight
    )

    Surface(
        color = SurfaceElevated,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Date range row
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Fecha:", color = TextSecondary, fontSize = 12.sp)
                FilterChip(
                    selected = dateFrom != null,
                    onClick = onDateFromClick,
                    label = {
                        Text(
                            if (dateFrom != null) "Desde ${dateFormatShort.format(dateFrom)}" else "Desde",
                            fontSize = 11.sp
                        )
                    },
                    colors = chipColors
                )
                FilterChip(
                    selected = dateTo != null,
                    onClick = onDateToClick,
                    label = {
                        Text(
                            if (dateTo != null) "Hasta ${dateFormatShort.format(dateTo)}" else "Hasta",
                            fontSize = 11.sp
                        )
                    },
                    colors = chipColors
                )
            }

            // Routine chips
            if (availableRoutines.isNotEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Rutina:", color = TextSecondary, fontSize = 12.sp)
                    Spacer(Modifier.width(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(availableRoutines) { routine ->
                            FilterChip(
                                selected = selectedRoutines.contains(routine),
                                onClick = { onToggleRoutine(routine) },
                                label = {
                                    Text(
                                        routine.take(20) + if (routine.length > 20) "…" else "",
                                        fontSize = 11.sp
                                    )
                                },
                                colors = chipColors
                            )
                        }
                    }
                }
            }

            // Clear filters
            TextButton(
                onClick = onClearFilters,
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier.height(24.dp)
            ) {
                Text("Limpiar filtros", fontSize = 11.sp, color = TextSecondary)
            }
        }
    }
}

@Composable
fun SessionHistoryItem(
    session: WorkoutSession,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val date = session.startTime.toDate()
    val dayNum = remember(date) { SimpleDateFormat("dd", Locale("es", "ES")).format(date) }
    val monAbbrev = remember(date) {
        SimpleDateFormat("MMM", Locale("es", "ES")).format(date)
            .removeSuffix(".")
            .replaceFirstChar { it.uppercase() }
    }

    val durationMinutes = session.endTime?.let {
        val diffMs = it.toDate().time - session.startTime.toDate().time
        (diffMs / 60000).toInt()
    }

    var menuExpanded by remember { mutableStateOf(false) }

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        padding = 12.dp,
        cornerRadius = 14.dp,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Compact date block
            Column(
                modifier = Modifier.width(38.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    dayNum,
                    fontFamily = SpaceGrotesk,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                Text(monAbbrev, fontSize = 11.sp, color = TextSecondary, letterSpacing = 0.4.sp)
            }

            Spacer(Modifier.width(12.dp))

            // Title + icon/text stats
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = session.routineName,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                val hasStats = session.totalWeightLifted > 0 ||
                    (durationMinutes != null && durationMinutes > 0) ||
                    session.rpe != null

                if (hasStats) {
                    Spacer(Modifier.height(4.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (session.totalWeightLifted > 0) {
                            StatIconText(
                                icon = Icons.Outlined.FitnessCenter,
                                text = "${String.format(java.util.Locale("es", "CL"), "%,d", session.totalWeightLifted.toInt())} kg",
                                tint = PrimaryLight
                            )
                        }
                        if (durationMinutes != null && durationMinutes > 0) {
                            StatIconText(
                                icon = Icons.Outlined.Schedule,
                                text = "$durationMinutes min",
                                tint = Secondary
                            )
                        }
                        if (session.rpe != null) {
                            StatIconText(
                                icon = Icons.Outlined.Adjust,
                                text = "RPE ${session.rpe}",
                                tint = AmberAccent
                            )
                        }
                    }
                }
            }

            // 3-dot overflow menu
            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "Opciones",
                        tint = TextMuted,
                        modifier = Modifier.size(17.dp)
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    containerColor = SurfaceModal
                ) {
                    DropdownMenuItem(
                        text = { Text("Editar", color = TextPrimary) },
                        onClick = {
                            menuExpanded = false
                            onEdit()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Eliminar", color = Danger) },
                        onClick = {
                            menuExpanded = false
                            onDelete()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun StatIconText(icon: ImageVector, text: String, tint: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(11.dp))
        Text(text, fontSize = 11.sp, color = tint, fontWeight = FontWeight.Medium)
    }
}

private fun monthYearLabel(date: Date): String {
    val fmt = SimpleDateFormat("MMMM yyyy", Locale("es", "ES"))
    return fmt.format(date).uppercase(Locale("es", "ES"))
}

/**
 * El DatePicker de Material3 devuelve milisegundos en UTC midnight
 * (ej: 2026-02-23 00:00:00 UTC). Si el dispositivo está en UTC-6,
 * Date(utcMillis) sería las 18:00 del día anterior.
 * Esta función convierte los millis UTC al inicio del mismo día calendar
 * en la timezone local del dispositivo.
 */
private fun utcMidnightToLocalDate(utcMillis: Long): Date {
    val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
    utcCal.timeInMillis = utcMillis
    return Calendar.getInstance().apply {
        set(
            utcCal[Calendar.YEAR],
            utcCal[Calendar.MONTH],
            utcCal[Calendar.DAY_OF_MONTH],
            0, 0, 0
        )
        set(Calendar.MILLISECOND, 0)
    }.time
}
