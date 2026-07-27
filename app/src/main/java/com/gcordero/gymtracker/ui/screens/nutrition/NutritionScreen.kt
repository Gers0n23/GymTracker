package com.gcordero.gymtracker.ui.screens.nutrition

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gcordero.gymtracker.domain.model.MealType
import com.gcordero.gymtracker.domain.model.NutritionLog
import com.gcordero.gymtracker.ui.screens.metrics.MacroSource
import com.gcordero.gymtracker.ui.screens.metrics.ScannedMacros
import com.gcordero.gymtracker.ui.screens.metrics.ScanState
import com.gcordero.gymtracker.ui.theme.AmberAccent
import com.gcordero.gymtracker.ui.theme.Background
import com.gcordero.gymtracker.ui.theme.GlassBorder
import com.gcordero.gymtracker.ui.theme.GreenAccent
import com.gcordero.gymtracker.ui.theme.Primary
import com.gcordero.gymtracker.ui.theme.PrimaryDim
import com.gcordero.gymtracker.ui.theme.RedAccent
import com.gcordero.gymtracker.ui.theme.Secondary
import com.gcordero.gymtracker.ui.theme.Surface
import com.gcordero.gymtracker.ui.theme.SurfaceElevated
import com.gcordero.gymtracker.ui.theme.SurfaceModal
import com.gcordero.gymtracker.ui.theme.TextMuted
import com.gcordero.gymtracker.ui.theme.TextPrimary
import com.gcordero.gymtracker.ui.theme.TextSecondary
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

// ── Design tokens (alias sobre theme/Color.kt) ─────────────────────────────────
private val Bg        = Background
private val Card      = Surface          // #161616 tarjeta nivel 1
private val CardHi     = SurfaceElevated  // #1E1E1E tarjeta nivel 2 / inputs
private val Modal     = SurfaceModal     // #1A1A1A modales
private val Indigo    = Primary
private val IndigoDim = PrimaryDim
private val Protein   = Color(0xFFFF7043) // naranja proteína
private val Carbs     = AmberAccent
private val Fat       = GreenAccent
private val Fiber     = Secondary         // cyan
private val Txt1      = TextPrimary
private val Txt2      = TextSecondary
private val Txt3      = TextMuted
private val Border    = GlassBorder
private val Red       = RedAccent

// Icono coherente por tipo de comida (en vez de emoji suelto)
private val MealType.icon: ImageVector
    get() = when (this) {
        MealType.BREAKFAST -> Icons.Default.FreeBreakfast
        MealType.LUNCH     -> Icons.Default.LunchDining
        MealType.DINNER    -> Icons.Default.DinnerDining
        MealType.SNACK     -> Icons.Default.BakeryDining
    }

// ── Screen ─────────────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NutritionScreen(
    viewModel: NutritionViewModel = viewModel(),
    bottomBar: @Composable () -> Unit = {}
) {
    val context        = LocalContext.current
    val logs           by viewModel.logs.collectAsState()
    val goals          by viewModel.goals.collectAsState()
    val fiberGoal      by viewModel.fiberGoal.collectAsState()
    val scanState      by viewModel.scanState.collectAsState()
    val pendingMeal    by viewModel.pendingMealType.collectAsState()
    val caloriesBurned by viewModel.caloriesBurnedToday.collectAsState()

    var showAddSheet         by remember { mutableStateOf(false) }
    var showImageSourceSheet by remember { mutableStateOf(false) }
    var showTextInputDialog  by remember { mutableStateOf(false) }
    var logToDelete          by remember { mutableStateOf<NutritionLog?>(null) }
    var logToEdit            by remember { mutableStateOf<NutritionLog?>(null) }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicturePreview()
    ) { bitmap -> bitmap?.let { viewModel.scanFood(it) } }

    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let {
            runCatching {
                val bmp = BitmapFactory.decodeStream(context.contentResolver.openInputStream(uri))
                bmp?.let { b -> viewModel.scanFood(b) }
            }
        }
    }

    val cameraPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> if (granted) cameraLauncher.launch(null) }

    val logsByMeal = remember(logs) {
        logs.groupBy { runCatching { MealType.valueOf(it.mealType) }.getOrDefault(MealType.SNACK) }
    }

    val totalCal  = logs.sumOf { it.calories }
    val totalProt = logs.sumOf { it.proteinG }
    val totalCarb = logs.sumOf { it.carbsG }
    val totalFat  = logs.sumOf { it.fatG }
    val totalFiber = logs.sumOf { it.fiberG }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text("Nutrición", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Txt1)
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
        },
        bottomBar = bottomBar,
        containerColor = Bg
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                DailySummaryCard(
                    totalCal = totalCal, targetCal = goals.calories,
                    totalProt = totalProt, targetProt = goals.proteinG,
                    totalCarb = totalCarb, targetCarb = goals.carbsG,
                    totalFat = totalFat, targetFat = goals.fatG,
                    totalFiber = totalFiber, targetFiber = fiberGoal,
                    caloriesBurned = caloriesBurned
                )
            }

            MealType.entries.forEach { mealType ->
                val mealLogs = logsByMeal[mealType] ?: emptyList()
                val mealCal  = mealLogs.sumOf { it.calories }

                item(key = "header_${mealType.name}") {
                    MealSectionHeader(mealType, mealCal) {
                        viewModel.setPendingMealType(mealType)
                        showAddSheet = true
                    }
                }

                if (mealLogs.isEmpty()) {
                    item(key = "empty_${mealType.name}") { EmptyMealPlaceholder() }
                } else {
                    mealLogs.forEach { log ->
                        item(key = log.id) {
                            MealLogItem(
                                log = log,
                                onTap = { logToEdit = log },
                                onLongPress = { logToDelete = log }
                            )
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    // ── Loading overlay con estados ─────────────────────────────────────────
    if (scanState is ScanState.Loading) AnalyzingDialog()

    // ── Add meal bottom sheet ───────────────────────────────────────────────
    if (showAddSheet) {
        AddMealBottomSheet(
            mealType = pendingMeal,
            onDismiss = { showAddSheet = false },
            onPhoto = { showAddSheet = false; showImageSourceSheet = true },
            onBarcode = {
                showAddSheet = false
                launchBarcodeScanner(context) { viewModel.scanBarcode(it) }
            },
            onText = { showAddSheet = false; showTextInputDialog = true }
        )
    }

    if (showImageSourceSheet) {
        ImageSourceSheet(
            onDismiss = { showImageSourceSheet = false },
            onCamera = {
                showImageSourceSheet = false
                val granted = ContextCompat.checkSelfPermission(
                    context, Manifest.permission.CAMERA
                ) == PackageManager.PERMISSION_GRANTED
                if (granted) cameraLauncher.launch(null)
                else cameraPermLauncher.launch(Manifest.permission.CAMERA)
            },
            onGallery = {
                showImageSourceSheet = false
                galleryLauncher.launch("image/*")
            }
        )
    }

    if (showTextInputDialog) {
        TextFoodDialog(
            onDismiss = { showTextInputDialog = false },
            onAnalyze = { text -> showTextInputDialog = false; viewModel.analyzeText(text) }
        )
    }

    if (scanState is ScanState.Success) {
        ConfirmMealDialog(
            initial = (scanState as ScanState.Success).result,
            mealType = pendingMeal,
            onConfirm = { macros, meal -> viewModel.logNutrition(macros, meal) },
            onReanalyze = { text -> viewModel.analyzeText(text) },
            onDismiss = { viewModel.dismissScan() }
        )
    }

    if (scanState is ScanState.Error) {
        var showRetryText by remember { mutableStateOf(false) }
        var retryInput    by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { viewModel.dismissScan() },
            containerColor = Modal,
            icon = { Icon(Icons.Default.ErrorOutline, null, tint = Red) },
            title = { Text("No se pudo analizar", color = Txt1, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text((scanState as ScanState.Error).message, color = Txt2, fontSize = 13.sp)
                    OutlinedButton(
                        onClick = { showRetryText = !showRetryText },
                        modifier = Modifier.fillMaxWidth(),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Indigo.copy(alpha = 0.4f))
                    ) { Text("Describir con texto", color = Indigo, fontSize = 13.sp) }
                    AnimatedVisibility(visible = showRetryText) {
                        OutlinedTextField(
                            value = retryInput,
                            onValueChange = { retryInput = it },
                            label = { Text("Ej: 2 huevos revueltos con tostada") },
                            modifier = Modifier.fillMaxWidth(),
                            colors = fieldColors()
                        )
                    }
                }
            },
            confirmButton = {
                if (showRetryText) {
                    Button(
                        onClick = { if (retryInput.isNotBlank()) viewModel.analyzeText(retryInput) },
                        colors = ButtonDefaults.buttonColors(containerColor = Indigo),
                        enabled = retryInput.isNotBlank()
                    ) { Text("Analizar", color = Color.White) }
                } else {
                    Button(
                        onClick = { viewModel.dismissScan() },
                        colors = ButtonDefaults.buttonColors(containerColor = Indigo)
                    ) { Text("OK", color = Color.White) }
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissScan() }) { Text("Cancelar", color = Txt2) }
            }
        )
    }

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

// ── Barcode scanner ────────────────────────────────────────────────────────────

private fun launchBarcodeScanner(context: Context, onResult: (String) -> Unit) {
    val options = GmsBarcodeScannerOptions.Builder()
        .setBarcodeFormats(
            Barcode.FORMAT_EAN_13, Barcode.FORMAT_EAN_8,
            Barcode.FORMAT_UPC_A, Barcode.FORMAT_UPC_E
        )
        .build()
    GmsBarcodeScanning.getClient(context, options).startScan()
        .addOnSuccessListener { it.rawValue?.let(onResult) }
}

// ── Progress ring (reusable) ────────────────────────────────────────────────────

@Composable
private fun ProgressRing(
    progress: Float,
    color: Color,
    modifier: Modifier = Modifier,
    strokeWidth: Dp = 10.dp,
    trackColor: Color = Color.White.copy(alpha = 0.06f),
    content: @Composable () -> Unit = {}
) {
    val animated by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(600),
        label = "ring"
    )
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = strokeWidth.toPx()
            val inset = stroke / 2f
            val arc = Size(size.width - stroke, size.height - stroke)
            drawArc(
                color = trackColor, startAngle = -90f, sweepAngle = 360f, useCenter = false,
                topLeft = Offset(inset, inset), size = arc,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            drawArc(
                color = color, startAngle = -90f, sweepAngle = 360f * animated, useCenter = false,
                topLeft = Offset(inset, inset), size = arc,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
        }
        content()
    }
}

// ── Daily summary card ───────────────────────────────────────────────────────────

@Composable
private fun DailySummaryCard(
    totalCal: Int, targetCal: Int,
    totalProt: Double, targetProt: Int,
    totalCarb: Double, targetCarb: Int,
    totalFat: Double, targetFat: Int,
    totalFiber: Double, targetFiber: Int,
    caloriesBurned: Int
) {
    val remaining = (targetCal - totalCal)
    val over      = remaining < 0
    val calPct    = if (targetCal > 0) totalCal.toFloat() / targetCal else 0f
    val calColor  = if (over) Red else Indigo

    val insight = remember(totalCal, totalProt, totalCarb, totalFat, targetCal) {
        buildNutritionInsight(
            totalCal, targetCal, totalProt, targetProt,
            totalCarb, targetCarb, totalFat, targetFat
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Card)
            .border(1.dp, Border, RoundedCornerShape(24.dp))
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Hero: anillo de calorías
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ProgressRing(
                progress = calPct,
                color = calColor,
                strokeWidth = 11.dp,
                modifier = Modifier.size(128.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        if (over) "+${-remaining}" else "$remaining",
                        fontSize = 30.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = calColor,
                        lineHeight = 30.sp
                    )
                    Text(
                        if (over) "kcal de más" else "kcal restantes",
                        fontSize = 10.sp,
                        color = Txt3
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("$totalCal", fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = Txt1)
                    Text("/ $targetCal kcal", fontSize = 13.sp, color = Txt2, modifier = Modifier.padding(bottom = 3.dp))
                }
                if (caloriesBurned > 0) {
                    val net = totalCal - caloriesBurned
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MiniChip(Icons.Default.LocalFireDepartment, "$caloriesBurned", Protein, "quemadas")
                        MiniChip(Icons.Default.Balance, "$net", if (net > targetCal) Red else Fat, "neto")
                    }
                } else {
                    Text("Consumidas hoy", fontSize = 11.sp, color = Txt3)
                }
            }
        }

        // Macros como mini-gauges
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MacroGauge(Modifier.weight(1f), "Proteína", totalProt, targetProt, Protein)
            MacroGauge(Modifier.weight(1f), "Carbos",   totalCarb, targetCarb, Carbs)
            MacroGauge(Modifier.weight(1f), "Grasas",   totalFat,  targetFat,  Fat)
        }

        // Fibra (barra fina)
        FiberBar(totalFiber, targetFiber)

        // Banner de coaching accionable
        InsightBanner(insight)
    }
}

@Composable
private fun MiniChip(icon: ImageVector, value: String, color: Color, label: String) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(color.copy(alpha = 0.10f))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(icon, null, tint = color, modifier = Modifier.size(13.dp))
        Text(value, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = color)
        Text(label, fontSize = 10.sp, color = Txt3)
    }
}

@Composable
private fun MacroGauge(
    modifier: Modifier,
    label: String,
    current: Double,
    target: Int,
    color: Color
) {
    val pct = if (target > 0) (current / target).toFloat() else 0f
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(CardHi)
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        ProgressRing(progress = pct, color = color, strokeWidth = 5.dp, modifier = Modifier.size(46.dp)) {
            Text("${current.roundToInt()}", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Txt1)
        }
        Text(label, fontSize = 10.sp, color = Txt2)
        Text("de ${target}g", fontSize = 9.sp, color = Txt3)
    }
}

@Composable
private fun FiberBar(current: Double, target: Int) {
    val pct = if (target > 0) (current / target).toFloat().coerceIn(0f, 1f) else 0f
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Icon(Icons.Default.Grass, null, tint = Fiber, modifier = Modifier.size(13.dp))
                Text("Fibra", fontSize = 12.sp, color = Txt2)
            }
            Text("%.0f / %dg".format(current, target), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Fiber)
        }
        LinearProgressIndicator(
            progress = { pct },
            modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)),
            color = Fiber,
            trackColor = Color.White.copy(alpha = 0.06f)
        )
    }
}

@Composable
private fun InsightBanner(insight: NutritionInsight) {
    val (color, icon) = when (insight.tone) {
        InsightTone.GOOD -> Fat to Icons.Default.CheckCircle
        InsightTone.WARN -> Carbs to Icons.Default.Info
        InsightTone.OVER -> Red to Icons.Default.Warning
        InsightTone.INFO -> Indigo to Icons.Default.TipsAndUpdates
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(color.copy(alpha = 0.10f))
            .border(1.dp, color.copy(alpha = 0.22f), RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(icon, null, tint = color, modifier = Modifier.size(18.dp))
        Text(insight.headline, fontSize = 12.sp, color = Txt1, fontWeight = FontWeight.Medium, lineHeight = 16.sp)
    }
}

// ── Meal section header ──────────────────────────────────────────────────────────

@Composable
private fun MealSectionHeader(mealType: MealType, totalCal: Int, onAddClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                modifier = Modifier.size(30.dp).clip(RoundedCornerShape(9.dp)).background(IndigoDim),
                contentAlignment = Alignment.Center
            ) {
                Icon(mealType.icon, null, tint = Indigo, modifier = Modifier.size(17.dp))
            }
            Text(mealType.label, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Txt1)
            if (totalCal > 0) Text("$totalCal kcal", fontSize = 11.sp, color = Txt3)
        }
        IconButton(
            onClick = onAddClick,
            modifier = Modifier.size(32.dp).clip(RoundedCornerShape(8.dp)).background(IndigoDim)
        ) {
            Icon(Icons.Default.Add, "Agregar comida", tint = Indigo, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun EmptyMealPlaceholder() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Card.copy(alpha = 0.5f))
            .padding(vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text("Sin registros", fontSize = 12.sp, color = Txt3)
    }
}

// ── Meal log item ────────────────────────────────────────────────────────────────

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun MealLogItem(log: NutritionLog, onTap: () -> Unit, onLongPress: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Card)
            .border(1.dp, Border, RoundedCornerShape(14.dp))
            .combinedClickable(onClick = onTap, onLongClick = onLongPress)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier.size(38.dp).clip(RoundedCornerShape(11.dp)).background(CardHi),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Restaurant, null, tint = Indigo, modifier = Modifier.size(18.dp))
            }
            Column(verticalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.weight(1f)) {
                Text(
                    log.description.replaceFirstChar { it.uppercase() },
                    fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Txt1, maxLines = 1
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MacroDot("${log.proteinG.roundToInt()}g", Protein)
                    MacroDot("${log.carbsG.roundToInt()}g", Carbs)
                    MacroDot("${log.fatG.roundToInt()}g", Fat)
                }
            }
        }
        Text("${log.calories} kcal", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Txt1)
    }
}

@Composable
private fun MacroDot(text: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        Box(Modifier.size(6.dp).clip(RoundedCornerShape(3.dp)).background(color))
        Text(text, fontSize = 10.sp, color = Txt2)
    }
}

// ── Analyzing dialog (loading con estados) ──────────────────────────────────────

@Composable
private fun AnalyzingDialog() {
    val steps = listOf("Identificando alimentos…", "Estimando porciones…", "Calculando macros…")
    var step by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) { delay(1400); step = (step + 1) % steps.size }
    }
    Dialog(onDismissRequest = {}) {
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(Modal)
                .padding(horizontal = 28.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            CircularProgressIndicator(color = Indigo, modifier = Modifier.size(42.dp), strokeWidth = 3.dp)
            Text(steps[step], fontSize = 13.sp, color = Txt1, fontWeight = FontWeight.Medium)
        }
    }
}

// ── Add meal bottom sheet ────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddMealBottomSheet(
    mealType: MealType,
    onDismiss: () -> Unit,
    onPhoto: () -> Unit,
    onBarcode: () -> Unit,
    onText: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Modal) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(mealType.icon, null, tint = Indigo, modifier = Modifier.size(20.dp))
                Text("Agregar a ${mealType.label}", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Txt1)
            }
            Text("Elige cómo registrar tu comida:", fontSize = 12.sp, color = Txt2)
            Spacer(Modifier.height(4.dp))
            AddMethodRow(Icons.Default.CameraAlt, "Foto con IA", "Estima macros de un plato", true, onPhoto)
            AddMethodRow(Icons.Default.QrCodeScanner, "Código de barras", "Datos exactos de productos envasados", false, onBarcode)
            AddMethodRow(Icons.Default.EditNote, "Describir con texto", "Escribe lo que comiste", false, onText)
        }
    }
}

@Composable
private fun AddMethodRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    primary: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (primary) Indigo else CardHi)
            .border(1.dp, if (primary) Color.Transparent else Border, RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, null, tint = if (primary) Color.White else Indigo, modifier = Modifier.size(22.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = if (primary) Color.White else Txt1)
            Text(subtitle, fontSize = 11.sp, color = if (primary) Color.White.copy(alpha = 0.8f) else Txt3)
        }
        Icon(Icons.Default.ChevronRight, null, tint = if (primary) Color.White else Txt3, modifier = Modifier.size(18.dp))
    }
}

// ── Image source sheet ───────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ImageSourceSheet(onDismiss: () -> Unit, onCamera: () -> Unit, onGallery: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Modal) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Escanear comida con IA", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Txt1)
            Text(
                "Enfoca el plato de frente y con buena luz. La IA usa el plato y los cubiertos como referencia de tamaño.",
                fontSize = 12.sp, color = Txt2, lineHeight = 16.sp
            )
            Spacer(Modifier.height(4.dp))
            AddMethodRow(Icons.Default.CameraAlt, "Usar cámara", "Toma una foto ahora", true, onCamera)
            AddMethodRow(Icons.Default.PhotoLibrary, "Elegir de galería", "Selecciona una imagen", false, onGallery)
        }
    }
}

// ── Text food dialog ─────────────────────────────────────────────────────────────

@Composable
private fun TextFoodDialog(onDismiss: () -> Unit, onAnalyze: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Modal,
        title = { Text("Describir comida", color = Txt1, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Incluye cantidades para más precisión (ej: 150g de pollo).",
                    fontSize = 12.sp, color = Txt2, lineHeight = 16.sp
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Ej: 2 huevos revueltos con tostada integral") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = fieldColors()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { if (text.isNotBlank()) onAnalyze(text) },
                enabled = text.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = Indigo)
            ) { Text("Analizar", color = Color.White, fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar", color = Txt2) } }
    )
}

// ── Confirm meal dialog ──────────────────────────────────────────────────────────

@Composable
private fun ConfirmMealDialog(
    initial: ScannedMacros,
    mealType: MealType,
    onConfirm: (ScannedMacros, MealType) -> Unit,
    onReanalyze: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var description  by remember(initial) { mutableStateOf(initial.description) }
    var calories     by remember(initial) { mutableStateOf(initial.calories.toString()) }
    var protein      by remember(initial) { mutableStateOf("%.1f".format(initial.proteinG)) }
    var carbs        by remember(initial) { mutableStateOf("%.1f".format(initial.carbsG)) }
    var fat          by remember(initial) { mutableStateOf("%.1f".format(initial.fatG)) }
    var fiber        by remember(initial) { mutableStateOf("%.1f".format(initial.fiberG)) }
    var selectedMeal by remember { mutableStateOf(mealType) }
    var showRetry    by remember { mutableStateOf(false) }
    var retryText    by remember { mutableStateOf("") }

    Dialog(
        onDismissRequest = { },
        properties = androidx.compose.ui.window.DialogProperties(
            dismissOnClickOutside = false, dismissOnBackPress = false
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(Modal)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Comida detectada", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Txt1, modifier = Modifier.weight(1f))
                SourceBadge(initial.source, initial.confidence)
            }

            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Descripción", fontSize = 12.sp) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                colors = fieldColors()
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MacroEditField(Modifier.weight(1f), "kcal", calories, { calories = it }, Indigo)
                MacroEditField(Modifier.weight(1f), "Prot (g)", protein, { protein = it }, Protein)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MacroEditField(Modifier.weight(1f), "Carbs (g)", carbs, { carbs = it }, Carbs)
                MacroEditField(Modifier.weight(1f), "Grasas (g)", fat, { fat = it }, Fat)
            }
            MacroEditField(Modifier.fillMaxWidth(), "Fibra (g)", fiber, { fiber = it }, Fiber)

            Text("Comida del día", fontSize = 11.sp, color = Txt2)
            MealTypeSelector(selectedMeal) { selectedMeal = it }

            // Corrección
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(CardHi)
                    .clickable { showRetry = !showRetry }
                    .padding(10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("No es correcto", fontSize = 12.sp, color = Txt2)
                Icon(
                    if (showRetry) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                    null, tint = Txt3, modifier = Modifier.size(16.dp)
                )
            }
            AnimatedVisibility(visible = showRetry, enter = expandVertically(), exit = shrinkVertically()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = retryText,
                        onValueChange = { retryText = it },
                        label = { Text("Describe la comida correcta", fontSize = 11.sp) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = fieldColors()
                    )
                    Button(
                        onClick = { if (retryText.isNotBlank()) onReanalyze(retryText) },
                        enabled = retryText.isNotBlank(),
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Indigo),
                        shape = RoundedCornerShape(10.dp)
                    ) { Text("Reanalizar", color = Color.White, fontWeight = FontWeight.Bold) }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Txt3),
                    shape = RoundedCornerShape(10.dp)
                ) { Text("Cancelar", color = Txt2) }
                Button(
                    onClick = {
                        onConfirm(
                            ScannedMacros(
                                description = description.ifBlank { "Comida" },
                                calories = calories.toIntOrNull() ?: initial.calories,
                                proteinG = protein.toDoubleOrNull() ?: initial.proteinG,
                                carbsG   = carbs.toDoubleOrNull() ?: initial.carbsG,
                                fatG     = fat.toDoubleOrNull() ?: initial.fatG,
                                fiberG   = fiber.toDoubleOrNull() ?: initial.fiberG,
                                confidence = initial.confidence,
                                source = initial.source
                            ),
                            selectedMeal
                        )
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = Indigo),
                    shape = RoundedCornerShape(10.dp)
                ) { Text("Agregar", color = Color.White, fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@Composable
private fun SourceBadge(source: MacroSource, confidence: String) {
    val (label, color, icon) = when (source) {
        MacroSource.BARCODE_DB -> Triple("Exacto", Fat, Icons.Default.QrCodeScanner)
        MacroSource.LABEL_OCR  -> Triple("Etiqueta", Indigo, Icons.Default.Description)
        MacroSource.AI_ESTIMATE -> when (confidence) {
            "alta" -> Triple("IA · alta", Fat, Icons.Default.AutoAwesome)
            "baja" -> Triple("IA · baja", Red, Icons.Default.AutoAwesome)
            else   -> Triple("IA · media", Carbs, Icons.Default.AutoAwesome)
        }
    }
    Row(
        modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(color.copy(alpha = 0.12f))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(icon, null, tint = color, modifier = Modifier.size(12.dp))
        Text(label, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = color)
    }
}

// ── Edit log dialog ──────────────────────────────────────────────────────────────

@Composable
private fun EditLogDialog(log: NutritionLog, onSave: (ScannedMacros, MealType) -> Unit, onDismiss: () -> Unit) {
    val initialMeal = runCatching { MealType.valueOf(log.mealType) }.getOrDefault(MealType.SNACK)
    var description  by remember { mutableStateOf(log.description) }
    var calories     by remember { mutableStateOf(log.calories.toString()) }
    var protein      by remember { mutableStateOf("%.1f".format(log.proteinG)) }
    var carbs        by remember { mutableStateOf("%.1f".format(log.carbsG)) }
    var fat          by remember { mutableStateOf("%.1f".format(log.fatG)) }
    var fiber        by remember { mutableStateOf("%.1f".format(log.fiberG)) }
    var selectedMeal by remember { mutableStateOf(initialMeal) }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Modal).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("Editar comida", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Txt1)
            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Descripción", fontSize = 12.sp) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                colors = fieldColors()
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MacroEditField(Modifier.weight(1f), "kcal", calories, { calories = it }, Indigo)
                MacroEditField(Modifier.weight(1f), "Prot (g)", protein, { protein = it }, Protein)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MacroEditField(Modifier.weight(1f), "Carbs (g)", carbs, { carbs = it }, Carbs)
                MacroEditField(Modifier.weight(1f), "Grasas (g)", fat, { fat = it }, Fat)
            }
            MacroEditField(Modifier.fillMaxWidth(), "Fibra (g)", fiber, { fiber = it }, Fiber)

            Text("Comida del día", fontSize = 11.sp, color = Txt2)
            MealTypeSelector(selectedMeal) { selectedMeal = it }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Txt3),
                    shape = RoundedCornerShape(10.dp)
                ) { Text("Cancelar", color = Txt2) }
                Button(
                    onClick = {
                        onSave(
                            ScannedMacros(
                                description = description.ifBlank { "Comida" },
                                calories = calories.toIntOrNull() ?: log.calories,
                                proteinG = protein.toDoubleOrNull() ?: log.proteinG,
                                carbsG   = carbs.toDoubleOrNull() ?: log.carbsG,
                                fatG     = fat.toDoubleOrNull() ?: log.fatG,
                                fiberG   = fiber.toDoubleOrNull() ?: log.fiberG
                            ),
                            selectedMeal
                        )
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = Indigo),
                    shape = RoundedCornerShape(10.dp)
                ) { Text("Guardar", color = Color.White, fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@Composable
private fun MealTypeSelector(selected: MealType, onSelect: (MealType) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        MealType.entries.forEach { mt ->
            val sel = selected == mt
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (sel) IndigoDim else CardHi)
                    .border(1.dp, if (sel) Indigo else Border, RoundedCornerShape(10.dp))
                    .clickable { onSelect(mt) }
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(mt.icon, null, tint = if (sel) Indigo else Txt3, modifier = Modifier.size(16.dp))
                Text(
                    mt.label,
                    fontSize = 9.sp,
                    color = if (sel) Indigo else Txt3,
                    fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun MacroEditField(
    modifier: Modifier = Modifier,
    label: String,
    value: String,
    onChange: (String) -> Unit,
    color: Color
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label, fontSize = 11.sp, color = color) },
        modifier = modifier,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = color,
            focusedLabelColor = color,
            unfocusedBorderColor = Txt3,
            unfocusedTextColor = Txt1,
            focusedTextColor = Txt1
        )
    )
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Indigo,
    focusedLabelColor = Indigo,
    unfocusedBorderColor = Txt3,
    unfocusedTextColor = Txt1,
    focusedTextColor = Txt1
)
