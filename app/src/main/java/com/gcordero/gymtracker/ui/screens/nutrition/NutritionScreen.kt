package com.gcordero.gymtracker.ui.screens.nutrition

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.TipsAndUpdates
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gcordero.gymtracker.domain.model.MealType
import com.gcordero.gymtracker.domain.model.NutritionLog
import com.gcordero.gymtracker.ui.components.GradientHeroCard
import com.gcordero.gymtracker.ui.components.GymFab
import com.gcordero.gymtracker.ui.components.AnimatedCounter
import com.gcordero.gymtracker.ui.components.ProgressRing
import com.gcordero.gymtracker.ui.components.dashedBorder
import com.gcordero.gymtracker.ui.theme.AmberAccent
import com.gcordero.gymtracker.ui.theme.GreenAccent
import com.gcordero.gymtracker.ui.theme.Secondary
import com.gcordero.gymtracker.ui.theme.SpaceGrotesk
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

// ── Screen ─────────────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NutritionScreen(
    viewModel: NutritionViewModel = viewModel(),
    openAddOnStart: Boolean = false,
    onOpenPaywall: () -> Unit = {},
    onOpenDay: (MealType?) -> Unit = {},
    bottomBar: @Composable () -> Unit = {}
) {
    val logs             by viewModel.logs.collectAsState()
    val goals            by viewModel.goals.collectAsState()
    val fiberGoal        by viewModel.fiberGoal.collectAsState()
    val caloriesBurned   by viewModel.caloriesBurnedToday.collectAsState()
    val weeklyCalories   by viewModel.weeklyCalories.collectAsState()
    val weeklySummary    by viewModel.weeklySummary.collectAsState()
    val dismissed        by viewModel.dismissedInsights.collectAsState()
    val consistency      by viewModel.consistency.collectAsState()
    val reward           by viewModel.reward.collectAsState()

    val addFlow = rememberNutritionAddFlow()
    LaunchedEffect(openAddOnStart) {
        if (openAddOnStart) { viewModel.setPendingMealTypeFromClock(); addFlow.open() }
    }

    // Los avisos dependen de la hora, así que la pantalla necesita saber cuándo cambia
    // mientras está abierta — si no, alguien que deja la app abierta a las 15:59 nunca
    // vería el aviso de las 16:00.
    var hourOfDay by remember { mutableStateOf(currentHour()) }
    LaunchedEffect(Unit) {
        while (true) { delay(60_000); hourOfDay = currentHour() }
    }

    val logsByMeal = remember(logs) {
        logs.groupBy { runCatching { MealType.valueOf(it.mealType) }.getOrDefault(MealType.SNACK) }
    }

    val totalCal   = logs.sumOf { it.calories }
    val totalProt  = logs.sumOf { it.proteinG }
    val totalCarb  = logs.sumOf { it.carbsG }
    val totalFat   = logs.sumOf { it.fatG }
    val totalFiber = logs.sumOf { it.fiberG }

    val insight = remember(logs, goals, hourOfDay, weeklySummary, caloriesBurned) {
        buildNutritionInsight(
            totalCal = totalCal, targetCal = goals.calories,
            totalProt = totalProt, targetProt = goals.proteinG,
            totalCarb = totalCarb, targetCarb = goals.carbsG,
            totalFat = totalFat, targetFat = goals.fatG,
            ctx = DayContext(
                hourOfDay = hourOfDay,
                loggedMeals = logsByMeal.keys,
                logCount = logs.size,
                daysWithData = weeklySummary.validDays,
                trainedToday = caloriesBurned > 0,
                suppressExcess = viewModel.shouldSuppressExcessWarnings()
            )
        )
    }?.takeIf { it.ruleId !in dismissed }

    val weeklyInsight = remember(weeklySummary, goals, fiberGoal) {
        buildWeeklyInsight(
            avg = weeklySummary,
            targetProt = goals.proteinG,
            targetCarb = goals.carbsG,
            targetCal = goals.calories,
            targetFiber = fiberGoal
        )
    }

    Box(Modifier.fillMaxSize()) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(todayLabel(), fontSize = 12.sp, fontWeight = FontWeight.Medium, color = Txt2)
                        Text("Nutrición", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Txt1)
                    }
                },
                actions = {
                    // Antes era un calendario decorativo sin acción. La racha de registro es lo
                    // que se quiere ver cada vez que se abre la pestaña.
                    if (consistency.loaded) {
                        StreakChip(consistency, Modifier.padding(end = 12.dp))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
        },
        bottomBar = bottomBar,
        floatingActionButton = {
            // Único punto de entrada para registrar: antes vivía dentro de cada sección de
            // comida, así que al comprimir esas secciones había que darle un lugar propio.
            GymFab(
                icon = Icons.Default.Add,
                contentDescription = "Agregar comida",
                label = "Agregar comida",
                onClick = { viewModel.setPendingMealTypeFromClock(); addFlow.open() }
            )
        },
        containerColor = Bg
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                NutritionHeroCard(
                    totalCal = totalCal, targetCal = goals.calories, caloriesBurned = caloriesBurned,
                    totalProt = totalProt, targetProt = goals.proteinG,
                    totalCarb = totalCarb, targetCarb = goals.carbsG,
                    totalFat = totalFat, targetFat = goals.fatG,
                    totalFiber = totalFiber, targetFiber = fiberGoal,
                    alertOn = insight?.macro ?: InsightMacro.NONE
                )
            }

            // La tarjeta va pegada al hero a propósito: el badge señala el macro y esta es
            // la voz que lo explica. Separarlas rompía la conexión.
            if (insight != null) {
                item(key = "coach_${insight.ruleId}") {
                    CoachCard(
                        insight = insight,
                        onAction = { viewModel.setPendingMealTypeFromClock(); addFlow.open() },
                        onDismiss = { viewModel.dismissInsight(insight.ruleId) }
                    )
                }
            }

            item {
                MealListCard(
                    logsByMeal = logsByMeal,
                    caloriesByMeal = MealType.entries.associateWith { meal ->
                        logsByMeal[meal]?.sumOf { it.calories }
                    },
                    onOpenDay = onOpenDay
                )
            }

            if (consistency.loaded) {
                item(key = "consistency") {
                    Spacer(Modifier.height(6.dp))
                    ConsistencyCard(consistency)
                }
            }

            item {
                // Un respiro extra antes del gráfico semanal: pegado a la tarjeta de
                // comidas (borde + fondo propios) el spacedBy uniforme se sentía más
                // apretado que el resto de separaciones entre secciones.
                Spacer(Modifier.height(8.dp))
                WeeklyCaloriesCard(
                    weeklyCalories = weeklyCalories,
                    targetCal = goals.calories,
                    insight = weeklyInsight
                )
            }
        }
    }

    NutritionAddFlowHost(state = addFlow, viewModel = viewModel, onOpenPaywall = onOpenPaywall)
    RewardHost(reward = reward, onConsumed = viewModel::consumeReward)
    }
}

private fun currentHour(): Int =
    java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)

private fun todayLabel(): String {
    val fmt = java.text.SimpleDateFormat("EEEE d 'de' MMMM", java.util.Locale("es", "ES"))
    val text = fmt.format(java.util.Date())
    return text.replaceFirstChar { it.uppercase() }
}

// ── Nutrition hero card (anillo de calorías + macros, expandible) ─────────────────
// Tarjeta única que fusiona lo que antes eran EnergyHeroCard + MacroRow: colapsada
// muestra el remanente del día + una barra segmentada con proteína/carbos/grasas;
// al tocarla se expande a un anillo grande + el detalle de los 4 macros (reusa
// MacroRow/MacroGauge, que ya traen el badge de aviso).

@Composable
private fun NutritionHeroCard(
    totalCal: Int, targetCal: Int, caloriesBurned: Int,
    totalProt: Double, targetProt: Int,
    totalCarb: Double, targetCarb: Int,
    totalFat: Double, targetFat: Int,
    totalFiber: Double, targetFiber: Int,
    alertOn: InsightMacro
) {
    var expanded by remember { mutableStateOf(false) }
    val remaining = targetCal - totalCal
    val over      = remaining < 0
    val calPct    = if (targetCal > 0) totalCal.toFloat() / targetCal else 0f
    val calColor  = if (over) Red else Indigo
    val dayPct    = if (targetCal > 0) (totalCal.toFloat() / targetCal * 100).roundToInt() else 0

    GradientHeroCard(
        modifier = Modifier.fillMaxWidth().clickable { expanded = !expanded },
        cornerRadius = 20.dp,
        padding = 18.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (!expanded) {
                // Anillo de calorías + tres anillos de macros (lenguaje Apple/MacroFactor). Antes:
                // el número, "0 / 2304 · 0% del día" repitiendo lo mismo, una barra de 10 dp casi
                // invisible y los macros como texto plano "0/150 prot".
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    ProgressRing(progress = calPct, color = calColor, strokeWidth = 11.dp, modifier = Modifier.size(124.dp)) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            AnimatedCounter(
                                value = kotlin.math.abs(remaining),
                                format = { if (over) "+$it" else "$it" },
                                fontFamily = SpaceGrotesk, fontSize = 28.sp, fontWeight = FontWeight.Bold,
                                color = if (over) Red else Txt1
                            )
                            Text(if (over) "kcal de más" else "kcal libres", fontSize = 11.sp, color = Txt2)
                        }
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Consumido", fontSize = 12.sp, color = Txt2)
                                Row(verticalAlignment = Alignment.Bottom) {
                                    AnimatedCounter(
                                        value = totalCal,
                                        fontFamily = SpaceGrotesk, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Txt1
                                    )
                                    Text(" / $targetCal", fontSize = 13.sp, color = Txt2, modifier = Modifier.padding(bottom = 2.dp))
                                }
                            }
                            Box(
                                modifier = Modifier.size(26.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.07f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.KeyboardArrowDown, null, tint = Txt2, modifier = Modifier.size(15.dp))
                            }
                        }
                        if (caloriesBurned > 0) {
                            MiniChip(Icons.Default.LocalFireDepartment, "$caloriesBurned", AmberAccent, "quemadas")
                        }
                    }
                }
                Spacer(Modifier.height(18.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    MacroRingStat("Proteína", totalProt, targetProt, Protein, alertOn == InsightMacro.PROTEIN)
                    MacroRingStat("Carbos", totalCarb, targetCarb, Carbs, alertOn == InsightMacro.CARBS)
                    MacroRingStat("Grasas", totalFat, targetFat, Fat, alertOn == InsightMacro.FAT)
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Detalle del día", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Txt2)
                    Box(
                        modifier = Modifier.size(26.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.07f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.KeyboardArrowUp, null, tint = Txt2, modifier = Modifier.size(15.dp))
                    }
                }
                Spacer(Modifier.height(6.dp))
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    ProgressRing(progress = calPct, color = calColor, strokeWidth = 13.dp, modifier = Modifier.size(160.dp)) {
                        val remainingText = if (over) "+${-remaining}" else "$remaining"
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(120.dp)) {
                            AutoSizeText(text = remainingText, color = calColor, maxFontSize = 30.sp, minFontSize = 16.sp)
                            Text(
                                if (over) "kcal de más" else "kcal restantes",
                                fontSize = 11.sp, color = Txt2, textAlign = TextAlign.Center,
                                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "$totalCal de $targetCal",
                                fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Indigo,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(IndigoDim)
                                    .padding(horizontal = 9.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                MacroBarsDetail(
                    totalProt = totalProt, targetProt = targetProt,
                    totalCarb = totalCarb, targetCarb = targetCarb,
                    totalFat = totalFat, targetFat = targetFat,
                    totalFiber = totalFiber, targetFiber = targetFiber,
                    alertOn = alertOn
                )
            }
        }
    }
}

@Composable
internal fun MacroSegmentBar(totalProt: Double, totalCarb: Double, totalFat: Double, targetCal: Int) {
    val protFrac = if (targetCal > 0) ((totalProt * 4) / targetCal).toFloat().coerceIn(0f, 1f) else 0f
    val carbFrac = if (targetCal > 0) ((totalCarb * 4) / targetCal).toFloat().coerceIn(0f, 1f) else 0f
    val fatFrac  = if (targetCal > 0) ((totalFat * 9) / targetCal).toFloat().coerceIn(0f, 1f) else 0f
    val usedFrac = (protFrac + carbFrac + fatFrac).coerceIn(0f, 1f)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(10.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(Color.Black.copy(alpha = 0.3f))
    ) {
        if (protFrac > 0f) Box(Modifier.weight(protFrac).fillMaxHeight().background(Protein))
        if (carbFrac > 0f) Box(Modifier.weight(carbFrac).fillMaxHeight().background(Carbs))
        if (fatFrac > 0f) Box(Modifier.weight(fatFrac).fillMaxHeight().background(Fat))
        if (usedFrac < 1f) Box(Modifier.weight(1f - usedFrac).fillMaxHeight())
    }
}

@Composable
private fun MacroRingStat(label: String, current: Double, target: Int, color: Color, alert: Boolean) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box {
            ProgressRing(
                progress = if (target > 0) (current / target).toFloat() else 0f,
                color = color,
                strokeWidth = 6.dp,
                trackColor = color.copy(alpha = 0.15f),
                modifier = Modifier.size(60.dp)
            ) {
                AnimatedCounter(
                    value = current.roundToInt(),
                    fontFamily = SpaceGrotesk, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Txt1
                )
            }
            if (alert) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(AmberAccent)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Txt1)
        Text("de $target g", fontSize = 11.sp, color = Txt2)
    }
}

@Composable
private fun LegendDot(label: String, current: Double, target: Int, color: Color, alert: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(contentAlignment = Alignment.Center) {
            Box(Modifier.size(8.dp).clip(RoundedCornerShape(3.dp)).background(color))
            if (alert) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 4.dp, y = (-3).dp)
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(AmberAccent)
                )
            }
        }
        Text(
            buildString {
                append(current.roundToInt())
                append("/"); append(target); append(" "); append(label)
            },
            fontSize = 12.sp, color = Txt2
        )
    }
}

// Texto que reduce su tamaño de fuente en pasos de 1sp hasta caber en el ancho
// disponible (didOverflowWidth), en vez de un umbral fijo por cantidad de dígitos
// — así el número de calorías restantes nunca se desborda del anillo sin importar
// cuántos dígitos tenga. drawWithContent oculta el primer frame (mientras todavía
// mide con maxFontSize) para que no se vea un parpadeo del tamaño grande.
@Composable
private fun AutoSizeText(
    text: String,
    color: Color,
    maxFontSize: TextUnit,
    minFontSize: TextUnit
) {
    var fontSize by remember(text) { mutableStateOf(maxFontSize) }
    var readyToDraw by remember(text) { mutableStateOf(false) }
    Text(
        text,
        fontFamily = SpaceGrotesk,
        fontSize = fontSize,
        fontWeight = FontWeight.Bold,
        color = color,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Clip,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .drawWithContent { if (readyToDraw) drawContent() },
        onTextLayout = { result ->
            if (result.didOverflowWidth && fontSize > minFontSize) {
                fontSize = (fontSize.value - 1).sp
            } else {
                readyToDraw = true
            }
        }
    )
}

@Composable
private fun MiniChip(icon: ImageVector, value: String, color: Color, label: String) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(color.copy(alpha = 0.14f))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(icon, null, tint = color, modifier = Modifier.size(13.dp))
        Text(value, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = color)
        Text(label, fontSize = 11.sp, color = Txt3)
    }
}

// ── Macro bars (detalle expandido: proteína / carbos / grasas / fibra) ────────────
// Réplica de las barras horizontales del mockup (label fijo + track + "actual / meta
// g"), en vez de los anillos que se usan en otras pantallas del módulo.

@Composable
private fun MacroBarsDetail(
    totalProt: Double, targetProt: Int,
    totalCarb: Double, targetCarb: Int,
    totalFat: Double, targetFat: Int,
    totalFiber: Double, targetFiber: Int,
    alertOn: InsightMacro
) {
    Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
        MacroBarRow("Proteína", totalProt, targetProt, Protein, alertOn == InsightMacro.PROTEIN)
        MacroBarRow("Carbos", totalCarb, targetCarb, Carbs, alertOn == InsightMacro.CARBS)
        MacroBarRow("Grasas", totalFat, targetFat, Fat, alertOn == InsightMacro.FAT)
        // La fibra nunca lleva badge: es el macro informativo por definición y su
        // feedback es semanal, no de "corrígelo en la próxima comida".
        MacroBarRow("Fibra", totalFiber, targetFiber, Fiber, false)
    }
}

@Composable
private fun MacroBarRow(label: String, current: Double, target: Int, color: Color, alert: Boolean) {
    val pct = if (target > 0) (current / target).toFloat().coerceIn(0f, 1f) else 0f
    Row(
        modifier = Modifier
            .fillMaxWidth()
            // mergeDescendants: sin esto TalkBack leería la descripción Y además cada Text
            // suelto de la fila, repitiendo el número dos veces.
            .semantics(mergeDescendants = true) {
                contentDescription = "$label, ${current.roundToInt()} de $target gramos" +
                    if (alert) ", con aviso" else ""
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(11.dp)
    ) {
        Row(
            modifier = Modifier.width(64.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Txt1, maxLines = 1)
            // El punto ámbar reemplaza el badge del anillo: sigue anclado al macro
            // concreto, no a la tarjeta completa.
            if (alert) Box(Modifier.size(6.dp).clip(CircleShape).background(AmberAccent))
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .height(7.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(Color.Black.copy(alpha = 0.35f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(pct)
                    .clip(RoundedCornerShape(999.dp))
                    .background(color)
            )
        }
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(color = Txt1, fontWeight = FontWeight.Bold)) { append("${current.roundToInt()}") }
                withStyle(SpanStyle(color = Txt2)) { append(" / $target g") }
            },
            fontSize = 12.sp,
            textAlign = TextAlign.End,
            modifier = Modifier.width(64.dp)
        )
    }
}

// ── Coach card (el aviso del día) ─────────────────────────────────────────────────

@Composable
private fun CoachCard(
    insight: NutritionInsight,
    onAction: () -> Unit,
    onDismiss: () -> Unit
) {
    val (accent, icon) = when (insight.tone) {
        InsightTone.GOOD -> GreenAccent to Icons.Default.CheckCircle
        InsightTone.WARN -> AmberAccent to Icons.Default.Warning
        InsightTone.OVER -> Red to Icons.Default.Warning
        InsightTone.INFO -> Indigo to Icons.Default.TipsAndUpdates
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clip(RoundedCornerShape(16.dp))
            .background(Card)
            .border(1.dp, accent.copy(alpha = 0.28f), RoundedCornerShape(16.dp))
    ) {
        // Barra de acento: da jerarquía sin gritar, y es lo que hace que la tarjeta se
        // lea como "esto es para ti ahora" y no como una fila más de datos.
        Box(Modifier.width(3.dp).fillMaxHeight().background(accent))
        Row(
            modifier = Modifier.padding(13.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(11.dp)
        ) {
            Box(
                modifier = Modifier.size(32.dp).clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = accent, modifier = Modifier.size(16.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    insight.title,
                    fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Txt1, lineHeight = 17.sp
                )
                Spacer(Modifier.height(3.dp))
                Text(insight.body, fontSize = 12.sp, color = Txt2, lineHeight = 16.sp)
                if (insight.actionLabel != null) {
                    Spacer(Modifier.height(9.dp))
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(9.dp))
                            .background(IndigoDim)
                            .clickable(onClick = onAction)
                            .padding(horizontal = 11.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(insight.actionLabel, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Indigo)
                        Icon(Icons.Default.ChevronRight, null, tint = Indigo, modifier = Modifier.size(14.dp))
                    }
                }
            }
            // Si el usuario dice que no le sirve, se le cree: ese aviso no vuelve hoy.
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onDismiss),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Close, "Descartar aviso", tint = Txt3, modifier = Modifier.size(14.dp))
            }
        }
    }
}

// ── Meal list (comidas de hoy) ────────────────────────────────────────────────────
// Lista dentro de una tarjeta, como el mockup: cada franja es una fila con lo que se
// comió (o "+ Añadir" si aún no hay registro). El desglose itemizado completo sigue
// viviendo en NutritionDayScreen — aquí solo va la descripción corta como preview.

@Composable
private fun MealListCard(
    logsByMeal: Map<MealType, List<NutritionLog>>,
    caloriesByMeal: Map<MealType, Int?>,
    onOpenDay: (MealType?) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Comidas de hoy",
                    fontFamily = SpaceGrotesk, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Txt1
                )
                Spacer(Modifier.width(10.dp))
                MainMealsProgress(mainMealsOf(logsByMeal.values.flatten()))
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onOpenDay(null) }
                    .padding(horizontal = 6.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Ver día", fontSize = 12.sp, color = Indigo, fontWeight = FontWeight.SemiBold)
                Icon(Icons.Default.ChevronRight, null, tint = Indigo, modifier = Modifier.size(15.dp))
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Card)
                .border(1.dp, Border, RoundedCornerShape(16.dp))
        ) {
            MealType.entries.forEachIndexed { index, meal ->
                MealRow(
                    mealType = meal,
                    calories = caloriesByMeal[meal],
                    logs = logsByMeal[meal].orEmpty(),
                    onClick = { onOpenDay(meal) }
                )
                if (index != MealType.entries.lastIndex) {
                    HorizontalDivider(color = Color.White.copy(alpha = 0.05f))
                }
            }
        }
    }
}

@Composable
private fun MealRow(
    mealType: MealType,
    calories: Int?,
    logs: List<NutritionLog>,
    onClick: () -> Unit
) {
    val logged = calories != null && calories > 0
    val tint = mealType.tint
    val subtitle = if (logged) {
        logs.joinToString(", ") { it.description }.let { if (it.length > 34) it.take(34) + "…" else it }
    } else {
        "Sin registrar"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(11.dp)
    ) {
        Box(
            modifier = Modifier.size(30.dp).popWhen(logged).clip(RoundedCornerShape(10.dp))
                .background(tint.copy(alpha = if (logged) 0.16f else 0.08f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                mealType.icon, null,
                tint = if (logged) tint else tint.copy(alpha = 0.55f),
                modifier = Modifier.size(15.dp)
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                mealType.label, fontSize = 13.sp, lineHeight = 15.sp, fontWeight = FontWeight.SemiBold,
                color = if (logged) Txt1 else Txt2
            )
            Text(
                subtitle, fontSize = 11.sp, lineHeight = 13.sp, color = Txt3,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
        if (logged) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text("$calories", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Txt1)
                Text(" kcal", fontSize = 11.sp, color = Txt3)
            }
        } else {
            Text(
                "+ Añadir",
                fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Indigo,
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(IndigoDim)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
    }
}

// ── Weekly calories card ("Últimos 7 días") ───────────────────────────────────────
// Mismo patrón de barras que WeeklyProgressCard (Dashboard) / MiniVolumeBarChart
// (Historial), adaptado a calorías: 6 días + el día de hoy resaltado, con una
// línea de meta discontinua y el promedio del período en la cabecera.

@Composable
private fun WeeklyCaloriesCard(
    weeklyCalories: List<Int>,
    targetCal: Int,
    insight: WeeklyInsight?
) {
    if (weeklyCalories.isEmpty()) return

    // Promedio sólo de los días con registro: un día sin anotar no es un día de 0 kcal.
    val loggedDays = weeklyCalories.filter { it > 0 }
    val avgCal = remember(weeklyCalories) { if (loggedDays.isEmpty()) 0 else loggedDays.average().roundToInt() }
    val grow = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(weeklyCalories) {
        grow.snapTo(0f)
        grow.animateTo(1f, androidx.compose.animation.core.tween(900, easing = androidx.compose.animation.core.FastOutSlowInEasing))
    }
    val dayLetters = remember {
        val today = java.util.Calendar.getInstance()
        (6 downTo 0).map { daysAgo ->
            val c = today.clone() as java.util.Calendar
            c.add(java.util.Calendar.DAY_OF_YEAR, -daysAgo)
            when (c.get(java.util.Calendar.DAY_OF_WEEK)) {
                java.util.Calendar.MONDAY    -> "L"
                java.util.Calendar.TUESDAY   -> "M"
                java.util.Calendar.WEDNESDAY -> "X"
                java.util.Calendar.THURSDAY  -> "J"
                java.util.Calendar.FRIDAY    -> "V"
                java.util.Calendar.SATURDAY  -> "S"
                else                          -> "D"
            }
        }
    }

    GradientHeroCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 20.dp,
        padding = 16.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Text("Últimos 7 días", fontFamily = SpaceGrotesk, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Txt1)
                Text(
                    if (loggedDays.isEmpty()) "Aún sin registros" else "Prom. $avgCal kcal · ${loggedDays.size} días",
                    fontSize = 11.sp, color = Txt2
                )
            }
            Spacer(Modifier.height(12.dp))
            Canvas(modifier = Modifier.fillMaxWidth().height(64.dp)) {
                val n = weeklyCalories.size
                val gap = 6.dp.toPx()
                val barW = (size.width - gap * (n - 1)) / n
                val maxVal = maxOf(weeklyCalories.maxOrNull() ?: 0, targetCal, 1).toFloat() * 1.12f

                // Línea de meta discontinua
                if (targetCal > 0) {
                    val goalY = (size.height * (1 - targetCal / maxVal)).coerceIn(0f, size.height)
                    drawLine(
                        color = Color.White.copy(alpha = 0.18f),
                        start = Offset(0f, goalY),
                        end = Offset(size.width, goalY),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))
                    )
                }

                weeklyCalories.forEachIndexed { i, kcal ->
                    val x = i * (barW + gap)
                    // Crecimiento escalonado: cada barra arranca 8 % del recorrido después de la anterior.
                    val local = ((grow.value - i * 0.08f) / (1f - 0.48f)).coerceIn(0f, 1f)
                    val frac = (kcal / maxVal).coerceIn(0f, 1f) * local
                    val minH = 4.dp.toPx()
                    val barH = maxOf(minH, size.height * frac)
                    val y = size.height - barH
                    val isToday = i == weeklyCalories.lastIndex
                    val overGoal = targetCal > 0 && kcal > targetCal
                    when {
                        // Día sin registro: pista fantasma, no una barra de color que parezca dato.
                        kcal == 0 -> drawRoundRect(
                            color = Color.White.copy(alpha = 0.07f),
                            topLeft = Offset(x, size.height - minH), size = Size(barW, minH),
                            cornerRadius = CornerRadius(4.dp.toPx())
                        )
                        isToday -> drawRoundRect(
                            color = Indigo,
                            topLeft = Offset(x, y), size = Size(barW, barH),
                            cornerRadius = CornerRadius(4.dp.toPx())
                        )
                        overGoal -> drawRoundRect(
                            color = AmberAccent,
                            topLeft = Offset(x, y), size = Size(barW, barH),
                            cornerRadius = CornerRadius(4.dp.toPx())
                        )
                        else -> drawRoundRect(
                            brush = Brush.verticalGradient(
                                listOf(IndigoLight.copy(alpha = 0.85f), Secondary.copy(alpha = 0.85f))
                            ),
                            topLeft = Offset(x, y), size = Size(barW, barH),
                            cornerRadius = CornerRadius(4.dp.toPx())
                        )
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                dayLetters.forEachIndexed { i, letter ->
                    val isToday = i == dayLetters.lastIndex
                    Text(
                        if (isToday) "Hoy" else letter,
                        fontSize = 11.sp,
                        fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                        color = if (isToday) Indigo else Txt3
                    )
                }
            }

            // El patrón de la semana va DENTRO del gráfico que lo explica: un insight sin
            // su dato al lado es una afirmación sin evidencia.
            if (insight != null) {
                Spacer(Modifier.height(14.dp))
                HorizontalDivider(color = Color.White.copy(alpha = 0.07f))
                Spacer(Modifier.height(12.dp))
                val accent = when (insight.tone) {
                    InsightTone.GOOD -> GreenAccent
                    InsightTone.WARN -> AmberAccent
                    InsightTone.OVER -> Red
                    InsightTone.INFO -> Indigo
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                    Box(
                        modifier = Modifier.size(26.dp).clip(RoundedCornerShape(8.dp))
                            .background(accent.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.TrendingUp, null, tint = accent, modifier = Modifier.size(14.dp))
                    }
                    Column {
                        Text(
                            insight.title,
                            fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Txt1, lineHeight = 16.sp
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(insight.body, fontSize = 11.sp, color = Txt2, lineHeight = 15.5.sp)
                    }
                }
            }
        }
    }
}
