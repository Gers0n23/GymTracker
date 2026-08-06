package com.gcordero.gymtracker.ui.screens.nutrition

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gcordero.gymtracker.domain.model.MealType
import com.gcordero.gymtracker.domain.model.NutritionLog
import com.gcordero.gymtracker.ui.components.GradientHeroCard
import com.gcordero.gymtracker.ui.components.ProgressRing
import com.gcordero.gymtracker.ui.components.dashedBorder
import com.gcordero.gymtracker.ui.theme.Secondary
import com.gcordero.gymtracker.ui.theme.SpaceGrotesk
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Detalle del día: las comidas registradas, franja por franja, con edición y borrado.
 *
 * Salió de la pantalla principal porque en un día real son 6-15 filas — entre 400 y 900dp de
 * scroll que empujaban los avisos fuera de la vista. Aquí, en cambio, es exactamente lo que
 * el usuario vino a ver.
 *
 * Usa su propia instancia de [NutritionViewModel]: los logs llegan por un snapshot listener de
 * Firestore, así que ambas pantallas quedan sincronizadas solas sin compartir el ViewModel.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NutritionDayScreen(
    initialMeal: MealType? = null,
    viewModel: NutritionViewModel = viewModel(),
    onBack: () -> Unit = {},
    onOpenPaywall: () -> Unit = {}
) {
    val logs by viewModel.logs.collectAsState()
    val goals by viewModel.goals.collectAsState()

    val addFlow = rememberNutritionAddFlow()
    var logToDelete by remember { mutableStateOf<NutritionLog?>(null) }
    var logToEdit by remember { mutableStateOf<NutritionLog?>(null) }

    val logsByMeal = remember(logs) {
        logs.groupBy { runCatching { MealType.valueOf(it.mealType) }.getOrDefault(MealType.SNACK) }
    }

    // Comidas con registro se muestran como tarjeta completa (itemizada); las que
    // faltan quedan agrupadas al final como accesos rápidos, igual que el mockup.
    val entered = remember(logsByMeal) { MealType.entries.filter { logsByMeal[it]?.isNotEmpty() == true } }
    val pending = remember(entered) { MealType.entries.filter { it !in entered } }

    val listState = rememberLazyListState()
    LaunchedEffect(initialMeal, entered) {
        val idx = entered.indexOf(initialMeal)
        if (idx >= 0) listState.animateScrollToItem(idx + 1) // +1 por la tarjeta resumen
    }

    val totalCal = logs.sumOf { it.calories }
    val totalProt = logs.sumOf { it.proteinG }
    val totalCarb = logs.sumOf { it.carbsG }
    val totalFat = logs.sumOf { it.fatG }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Comidas de hoy", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Txt1) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver", tint = Txt1)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
        },
        floatingActionButton = {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(Brush.linearGradient(listOf(Indigo, Secondary)))
                    .clickable { viewModel.setPendingMealTypeFromClock(); addFlow.open() }
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.Add, null, tint = Color.White, modifier = Modifier.size(19.dp))
                Text("Agregar comida", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.5.sp)
            }
        },
        containerColor = Bg
    ) { padding ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "summary") {
                DaySummaryCard(totalCal, goals.calories, totalProt, totalCarb, totalFat)
            }

            items(entered, key = { "meal_${it.name}" }) { mealType ->
                MealDetailCard(
                    mealType = mealType,
                    logs = logsByMeal[mealType].orEmpty(),
                    onTap = { logToEdit = it },
                    onLongPress = { logToDelete = it }
                )
            }

            if (pending.isNotEmpty()) {
                items(pending.chunked(2), key = { row -> "empty_${row.joinToString { m -> m.name }}" }) { row ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        row.forEach { mealType ->
                            EmptyMealCard(
                                modifier = Modifier.weight(1f),
                                mealType = mealType,
                                onAddClick = { viewModel.setPendingMealType(mealType); addFlow.open() }
                            )
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }

    NutritionAddFlowHost(state = addFlow, viewModel = viewModel, onOpenPaywall = onOpenPaywall)

    logToEdit?.let { log ->
        EditLogDialog(
            log = log,
            onSave = { macros, meal -> viewModel.updateLog(log.id, macros, meal); logToEdit = null },
            onDismiss = { logToEdit = null }
        )
    }

    logToDelete?.let { log ->
        AlertDialog(
            onDismissRequest = { logToDelete = null },
            containerColor = Modal,
            title = { Text("Eliminar comida", color = Txt1, fontWeight = FontWeight.Bold) },
            text = {
                Text("¿Eliminar \"${log.description.replaceFirstChar { it.uppercase() }}\"?", color = Txt2)
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.deleteLog(log.id); logToDelete = null },
                    colors = ButtonDefaults.buttonColors(containerColor = Red)
                ) { Text("Eliminar", color = Color.White, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { logToDelete = null }) { Text("Cancelar", color = Txt2) }
            }
        )
    }
}

/** Resumen fino del día para no perder el contexto de los anillos al bajar al detalle. */
@Composable
private fun DaySummaryCard(
    totalCal: Int,
    targetCal: Int,
    totalProt: Double,
    totalCarb: Double,
    totalFat: Double
) {
    GradientHeroCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 16.dp, padding = 16.dp) {
        // El content de GradientHeroCard es un BoxScope: sin este Column, cada hijo se
        // apila en (0,0) uno encima del otro en vez de fluir verticalmente.
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                Text(
                    "$totalCal",
                    fontFamily = SpaceGrotesk, fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Txt1
                )
                Text("/ $targetCal kcal", fontSize = 12.5.sp, color = Txt2, modifier = Modifier.padding(bottom = 3.dp))
            }
            Spacer(Modifier.height(11.dp))
            MacroSegmentBar(totalProt, totalCarb, totalFat, targetCal)
            Spacer(Modifier.height(9.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                MacroDot("P", "${totalProt.roundToInt()}g", Protein)
                MacroDot("C", "${totalCarb.roundToInt()}g", Carbs)
                MacroDot("G", "${totalFat.roundToInt()}g", Fat)
            }
        }
    }
}

// ── Meal detail card (comida con registros) ────────────────────────────────────────
// Header con degradado tintado al color de la franja (icono, hora del primer registro,
// cantidad de items, kcal) + los items itemizados abajo, cada uno con pills de macro.

private val hourFormatter = SimpleDateFormat("H:mm", Locale("es", "ES"))

@Composable
private fun MealDetailCard(
    mealType: MealType,
    logs: List<NutritionLog>,
    onTap: (NutritionLog) -> Unit,
    onLongPress: (NutritionLog) -> Unit
) {
    val tint = mealType.tint
    val totalCal = logs.sumOf { it.calories }
    val timeLabel = remember(logs) {
        logs.minByOrNull { it.timestamp.seconds }?.let { hourFormatter.format(it.timestamp.toDate()) }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Card)
            .border(1.dp, Border, RoundedCornerShape(16.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(listOf(tint.copy(alpha = 0.20f), tint.copy(alpha = 0.04f))))
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(11.dp)
        ) {
            Box(
                modifier = Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(tint.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(mealType.icon, null, tint = tint, modifier = Modifier.size(19.dp))
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(mealType.label, fontSize = 15.sp, lineHeight = 17.sp, fontWeight = FontWeight.Bold, color = Txt1)
                Text(
                    if (timeLabel != null) "$timeLabel · ${logs.size} item${if (logs.size == 1) "" else "s"}" else "${logs.size} items",
                    fontSize = 11.sp, lineHeight = 13.sp, color = Txt2
                )
            }
            Text("$totalCal kcal", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Txt1)
        }
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)) {
            logs.forEachIndexed { index, log ->
                MealDetailItemRow(log = log, onTap = { onTap(log) }, onLongPress = { onLongPress(log) })
                if (index != logs.lastIndex) {
                    HorizontalDivider(color = Color.White.copy(alpha = 0.05f))
                }
            }
        }
        Spacer(Modifier.height(6.dp))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MealDetailItemRow(log: NutritionLog, onTap: () -> Unit, onLongPress: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onTap, onLongClick = onLongPress)
            .padding(vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(11.dp)
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(
                log.description.replaceFirstChar { it.uppercase() },
                fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = Txt1,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                MacroPill("P ${log.proteinG.roundToInt()}", Protein)
                MacroPill("C ${log.carbsG.roundToInt()}", Carbs)
                MacroPill("G ${log.fatG.roundToInt()}", Fat)
            }
        }
        Text("${log.calories}", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Txt2)
    }
}

// ── Empty meal card (sin registros, agrupadas de a 2 al final) ────────────────────

@Composable
private fun EmptyMealCard(modifier: Modifier = Modifier, mealType: MealType, onAddClick: () -> Unit) {
    val tint = mealType.tint
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .dashedBorder(Border, 16.dp)
            .clickable(onClick = onAddClick)
            .padding(vertical = 14.dp, horizontal = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Box(
            modifier = Modifier.size(34.dp).clip(RoundedCornerShape(12.dp)).background(tint.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(mealType.icon, null, tint = tint, modifier = Modifier.size(18.dp))
        }
        Text(mealType.label, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = Txt1)
        Text("Sin registros", fontSize = 11.sp, color = Txt3)
        Text(
            "+ Añadir",
            fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = Indigo,
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(IndigoDim)
                .padding(horizontal = 12.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun MacroDot(prefix: String, value: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(Modifier.size(5.dp).clip(RoundedCornerShape(2.5.dp)).background(color))
        Text("$prefix $value", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = Txt2)
    }
}
