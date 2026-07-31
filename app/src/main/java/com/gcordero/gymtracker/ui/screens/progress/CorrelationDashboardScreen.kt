package com.gcordero.gymtracker.ui.screens.progress

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gcordero.gymtracker.domain.util.AdaptiveTdeeResult
import com.gcordero.gymtracker.domain.util.ReadinessInfo
import com.gcordero.gymtracker.ui.components.DualTrendChart
import com.gcordero.gymtracker.ui.components.SectionHeader
import com.gcordero.gymtracker.ui.screens.metrics.AnalysisWindow
import com.gcordero.gymtracker.ui.theme.AmberAccent
import com.gcordero.gymtracker.ui.theme.Background
import com.gcordero.gymtracker.ui.theme.GlassBorder
import com.gcordero.gymtracker.ui.theme.GreenAccent
import com.gcordero.gymtracker.ui.theme.Primary
import com.gcordero.gymtracker.ui.theme.PrimaryDim
import com.gcordero.gymtracker.ui.theme.Secondary
import com.gcordero.gymtracker.ui.theme.SpaceGrotesk
import com.gcordero.gymtracker.ui.theme.Surface
import com.gcordero.gymtracker.ui.theme.SurfaceElevated
import com.gcordero.gymtracker.ui.theme.TextMuted
import com.gcordero.gymtracker.ui.theme.TextPrimary
import com.gcordero.gymtracker.ui.theme.TextSecondary
import kotlin.math.roundToInt

// Alias sobre los tokens del theme — mismo patrón documentado en DashboardScreen.kt.
private val Bg    = Background
private val Card1  = Surface
private val Card2  = SurfaceElevated
private val Border = GlassBorder
private val Txt1   = TextPrimary
private val Txt2   = TextSecondary
private val Txt3   = TextMuted

/**
 * Dashboard de correlación (roadmap §5, Fase F): cruza volumen por grupo
 * muscular, calorías/peso y medidas de cinta como tendencias paralelas —
 * nunca como un coeficiente numérico (regla dura del roadmap).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CorrelationDashboardScreen(
    onBack: () -> Unit,
    viewModel: CorrelationViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    Scaffold(
        containerColor = Bg,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Panorama de progreso",
                        fontFamily = SpaceGrotesk,
                        fontWeight = FontWeight.Bold,
                        color = Txt1,
                        fontSize = 17.sp
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Volver", tint = Txt2)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding).background(Bg)) {
            when {
                uiState.isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Primary)
                }
                !uiState.readiness.isReady -> BuildingDashboardCard(uiState.readiness)
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    item {
                        WindowChips(selected = uiState.selectedWindow, onSelect = viewModel::selectWindow)
                    }
                    item {
                        Column {
                            SectionHeader("TENDENCIAS EN PARALELO")
                            if (uiState.regionCards.isEmpty()) {
                                InfoNote("Aún no hay suficiente volumen registrado en este periodo para cruzarlo con tus medidas.")
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    uiState.regionCards.forEach { RegionCorrelationCard(it) }
                                }
                            }
                        }
                    }
                    item {
                        Column {
                            SectionHeader("TU BALANCE CALÓRICO REAL")
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                WeightVsCaloriesCard(uiState.weightTrend, uiState.calorieTrend, uiState.hasAnyNutritionData)
                                AdaptiveTdeeCard(uiState.adaptiveTdee, uiState.formulaTdeeKcal)
                                AdherenceCard(uiState.adherencePercent, uiState.hasAnyNutritionData)
                            }
                        }
                    }
                }
            }
        }
    }
}

// ── Estado vacío global ─────────────────────────────────────────────────────

@Composable
private fun BuildingDashboardCard(readiness: ReadinessInfo) {
    Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Card2)
                .border(1.dp, Primary.copy(alpha = 0.2f), RoundedCornerShape(18.dp))
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(Icons.Outlined.Insights, contentDescription = null, tint = Primary, modifier = Modifier.size(36.dp))
            Text("Construyendo tu panorama", color = Txt1, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Text(
                "Te faltan ${(readiness.requiredDays - readiness.daysSinceFirstDataPoint).coerceAtLeast(0)} días de datos " +
                    "para ver tendencias confiables entre tu entrenamiento, tu nutrición y tus medidas.",
                color = Txt2,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                lineHeight = 17.sp
            )
            val progress = (readiness.daysSinceFirstDataPoint.toFloat() / readiness.requiredDays.toFloat()).coerceIn(0f, 1f)
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                color = Primary,
                trackColor = Border
            )
            Text(
                "${readiness.daysSinceFirstDataPoint} de ${readiness.requiredDays} días",
                color = Txt3, fontSize = 10.5.sp
            )
        }
    }
}

// ── Selector de ventana ──────────────────────────────────────────────────────

@Composable
private fun WindowChips(selected: AnalysisWindow, onSelect: (AnalysisWindow) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        AnalysisWindow.entries.forEach { window ->
            val isSelected = window == selected
            FilterChip(
                selected = isSelected,
                onClick  = { onSelect(window) },
                label    = { Text(window.labelEs, fontSize = 12.sp) },
                colors   = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = PrimaryDim,
                    selectedLabelColor     = Primary
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled             = true,
                    selected            = isSelected,
                    selectedBorderColor = Primary,
                    borderColor         = Color.White.copy(alpha = 0.12f)
                )
            )
        }
    }
}

// ── Tarjetas ──────────────────────────────────────────────────────────────

@Composable
private fun InfoNote(text: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Card2)
            .border(1.dp, Border, RoundedCornerShape(14.dp))
            .padding(14.dp)
    ) {
        Text(text, color = Txt2, fontSize = 12.sp, lineHeight = 17.sp)
    }
}

@Composable
private fun RegionCorrelationCard(card: RegionCorrelationUi) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Card1)
            .border(1.dp, Border, RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(card.name, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Txt1)
        Text("Series directas por semana", fontSize = 9.5.sp, color = Txt3)
        DirectSetsBars(card.weeklyDirectSets)
        if (card.measurementLabel != null && card.measurementValues.size >= 2) {
            Text("${card.measurementLabel} (cm)", fontSize = 9.5.sp, color = Txt3)
            DualTrendChart(
                seriesA = card.measurementValues,
                seriesB = emptyList(),
                colorA  = Secondary,
                heightDp = 36
            )
        }
        Text(card.headline, fontSize = 11.5.sp, color = Txt2, lineHeight = 15.sp)
    }
}

@Composable
private fun DirectSetsBars(values: List<Int>) {
    if (values.isEmpty()) return
    Canvas(modifier = Modifier.fillMaxWidth().height(40.dp)) {
        val n = values.size
        val gap = 4.dp.toPx()
        val barW = (size.width - gap * (n - 1)) / n
        val maxV = (values.maxOrNull() ?: 0).coerceAtLeast(1).toFloat()
        values.forEachIndexed { i, v ->
            val x = i * (barW + gap)
            val frac = (v / maxV).coerceIn(0f, 1f)
            val minH = 3.dp.toPx()
            val barH = maxOf(minH, size.height * frac)
            val y = size.height - barH
            drawRoundRect(
                color = Primary.copy(alpha = if (v > 0) 1f else 0.25f),
                topLeft = Offset(x, y),
                size = Size(barW, barH),
                cornerRadius = CornerRadius(3.dp.toPx())
            )
        }
    }
}

@Composable
private fun WeightVsCaloriesCard(
    weightTrend: List<Float>,
    calorieTrend: List<Float>,
    hasAnyNutritionData: Boolean
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Card1)
            .border(1.dp, Border, RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            LegendDot(Primary, "Peso (suavizado)")
            LegendDot(Secondary, "Calorías (prom. 7 días)")
        }
        if (weightTrend.size >= 2 && calorieTrend.size >= 2) {
            DualTrendChart(seriesA = weightTrend, seriesB = calorieTrend, heightDp = 72)
        } else {
            InfoNote(
                if (!hasAnyNutritionData)
                    "Registra tus comidas durante unos días para ver esta tendencia junto a tu peso."
                else
                    "Necesitas más mediciones de peso y comidas registradas en este periodo para ver la tendencia."
            )
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(modifier = Modifier.size(8.dp).clip(RoundedCornerShape(4.dp)).background(color))
        Text(label, fontSize = 10.sp, color = Txt3)
    }
}

@Composable
private fun AdaptiveTdeeCard(adaptive: AdaptiveTdeeResult?, formulaTdeeKcal: Int?) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Card1)
            .border(1.dp, Border, RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("Tu gasto calórico real (TDEE)", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Txt1)
        if (adaptive == null) {
            Text(
                "Aún no hay suficientes datos para estimarlo — necesitamos al menos 10 días con peso y comidas registradas.",
                fontSize = 11.5.sp, color = Txt2, lineHeight = 16.sp
            )
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                Column {
                    Text("${adaptive.tdeeKcal} kcal", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = GreenAccent)
                    Text("Adaptativo (real)", fontSize = 9.5.sp, color = Txt3)
                }
                if (formulaTdeeKcal != null) {
                    Column {
                        Text("$formulaTdeeKcal kcal", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Txt2)
                        Text("De fórmula", fontSize = 9.5.sp, color = Txt3)
                    }
                }
            }
            Text(
                "Estimado con tu peso y calorías de los últimos ${adaptive.daysSpan} días (${adaptive.daysWithLogs} con registro) — " +
                    "es una estimación, no una medición exacta.",
                fontSize = 10.5.sp, color = Txt3, lineHeight = 15.sp
            )
        }
    }
}

@Composable
private fun AdherenceCard(percent: Double, hasAnyNutritionData: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Card1)
            .border(1.dp, Border, RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        val color = when {
            percent >= 70 -> GreenAccent
            percent >= 40 -> AmberAccent
            else          -> Txt3
        }
        Text("${percent.roundToInt()}%", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = color)
        Column {
            Text("Días con registro nutricional", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Txt1)
            Text(
                if (hasAnyNutritionData)
                    "Con más días registrados, estas tendencias serán más confiables."
                else
                    "Registra tus comidas para que estas tendencias tengan sentido.",
                fontSize = 10.5.sp, color = Txt2, lineHeight = 14.sp
            )
        }
    }
}
