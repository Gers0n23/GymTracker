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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gcordero.gymtracker.domain.model.MealType
import com.gcordero.gymtracker.domain.model.NutritionLog
import com.gcordero.gymtracker.ui.components.AiQuotaLimitContent
import com.gcordero.gymtracker.ui.components.GradientHeroCard
import com.gcordero.gymtracker.ui.components.QuotaLimitActions
import com.gcordero.gymtracker.ui.screens.metrics.MacroSource
import com.gcordero.gymtracker.ui.screens.metrics.ScannedMacros
import com.gcordero.gymtracker.ui.screens.metrics.ScanState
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
private val Bg          = Background
private val Card        = Surface          // #161616 tarjeta nivel 1
private val CardHi      = SurfaceElevated  // #1E1E1E tarjeta nivel 2 / inputs
private val Modal       = SurfaceModal     // #1A1A1A modales
private val Indigo      = Primary
private val IndigoLight = PrimaryLight
private val IndigoDim   = PrimaryDim
// Colores de macro alineados al mockup (design-system/explorations/…, frame 6):
// proteína=indigo claro, carbos=cian, grasas=ámbar, fibra=teal propio (sin token
// dedicado en theme/Color.kt, por eso es un literal local solo para este anillo).
private val Protein   = PrimaryLight
private val Carbs     = Secondary
private val Fat        = AmberAccent
private val Fiber     = Color(0xFF2DD4BF)
private val Txt1      = TextPrimary
private val Txt2      = TextSecondary
private val Txt3      = TextMuted
private val Border    = GlassBorder
private val Red       = RedAccent

// Icono coherente por tipo de comida (en vez de emoji suelto). Desayuno usa una
// taza real y Almuerzo un sol, en vez de los cubiertos genéricos del mockup anterior.
private val MealType.icon: ImageVector
    get() = when (this) {
        MealType.BREAKFAST -> Icons.Default.Coffee
        MealType.LUNCH     -> Icons.Default.WbSunny
        MealType.DINNER    -> Icons.Default.DinnerDining
        MealType.SNACK     -> Icons.Default.BakeryDining
    }

// Color de acento por tipo de comida (icon-bg/stroke del "meal-ic" del mockup),
// reusando la misma familia de 4 colores de los anillos de macro.
private val MealType.tint: Color
    get() = when (this) {
        MealType.BREAKFAST -> Protein
        MealType.LUNCH     -> Carbs
        MealType.DINNER    -> Fat
        MealType.SNACK     -> Fiber
    }

// ── Screen ─────────────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NutritionScreen(
    viewModel: NutritionViewModel = viewModel(),
    openAddOnStart: Boolean = false,
    onOpenPaywall: () -> Unit = {},
    bottomBar: @Composable () -> Unit = {}
) {
    val context        = LocalContext.current
    val logs           by viewModel.logs.collectAsState()
    val goals          by viewModel.goals.collectAsState()
    val fiberGoal      by viewModel.fiberGoal.collectAsState()
    val scanState      by viewModel.scanState.collectAsState()
    val aiQuotaRemaining by viewModel.aiQuotaRemaining.collectAsState()
    val pendingMeal    by viewModel.pendingMealType.collectAsState()
    val caloriesBurned by viewModel.caloriesBurnedToday.collectAsState()
    val weeklyCalories by viewModel.weeklyCalories.collectAsState()

    var showAddSheet         by remember { mutableStateOf(false) }
    LaunchedEffect(openAddOnStart) { if (openAddOnStart) showAddSheet = true }
    var showImageSourceSheet by remember { mutableStateOf(false) }
    var showTextInputDialog  by remember { mutableStateOf(false) }
    var logToDelete          by remember { mutableStateOf<NutritionLog?>(null) }
    var logToEdit            by remember { mutableStateOf<NutritionLog?>(null) }

    // Overrides manuales de expandir/ocultar por sección — si el usuario no tocó el
    // chevron, la sección se expande sola cuando tiene registros y se oculta cuando
    // está vacía (igual que el mockup: "Almuerzo" sin registros nace colapsado).
    val expandedOverrides = remember { mutableStateMapOf<MealType, Boolean>() }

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
                EnergyHeroCard(
                    totalCal = totalCal,
                    targetCal = goals.calories,
                    caloriesBurned = caloriesBurned
                )
            }

            item {
                MacroRow(
                    totalProt = totalProt, targetProt = goals.proteinG,
                    totalCarb = totalCarb, targetCarb = goals.carbsG,
                    totalFat = totalFat, targetFat = goals.fatG,
                    totalFiber = totalFiber, targetFiber = fiberGoal
                )
            }

            item {
                WeeklyCaloriesCard(weeklyCalories = weeklyCalories, targetCal = goals.calories)
            }

            item {
                val insight = remember(totalCal, totalProt, totalCarb, totalFat, goals) {
                    buildNutritionInsight(
                        totalCal, goals.calories, totalProt, goals.proteinG,
                        totalCarb, goals.carbsG, totalFat, goals.fatG
                    )
                }
                InsightBanner(insight)
            }

            MealType.entries.forEach { mealType ->
                val mealLogs   = logsByMeal[mealType] ?: emptyList()
                val mealCal    = mealLogs.sumOf { it.calories }
                val hasEntries = mealLogs.isNotEmpty()
                val isExpanded = expandedOverrides[mealType] ?: hasEntries

                item(key = "header_${mealType.name}") {
                    MealSectionHeader(
                        mealType = mealType,
                        totalCal = mealCal,
                        hasEntries = hasEntries,
                        expanded = isExpanded,
                        onToggle = { expandedOverrides[mealType] = !isExpanded },
                        onAddClick = {
                            viewModel.setPendingMealType(mealType)
                            showAddSheet = true
                        }
                    )
                }

                if (isExpanded) {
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
            // Roadmap §3: "2 de 5 análisis gratis este mes" — null (Pro o sin cargar aún) no muestra nada.
            quotaLabel = aiQuotaRemaining?.let { "Te queda${if (it == 1) "" else "n"} $it de ${com.gcordero.gymtracker.data.repository.AiUsageRepository.MONTHLY_FREE_LIMIT} análisis IA este mes" },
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
        val quotaInfo = (scanState as ScanState.Error).quotaInfo
        var showRetryText by remember { mutableStateOf(false) }
        var retryInput    by remember { mutableStateOf("") }

        if (quotaInfo != null) {
            // Momento "llegaste al límite de IA de este mes" (diseñado con product-design-expert
            // tras feedback directo del usuario sobre la primera versión) — es un medidor lleno,
            // no un error: sin icon/title del AlertDialog (fuerza centrado), todo alineado a la
            // izquierda dentro del slot de texto, y los dos botones con el mismo peso visual
            // viven juntos en confirmButton para que Material no los trate como rangos distintos.
            AlertDialog(
                onDismissRequest = { viewModel.dismissScan() },
                containerColor = Modal,
                shape = RoundedCornerShape(24.dp),
                text = {
                    AiQuotaLimitContent(
                        used = quotaInfo.used,
                        limit = quotaInfo.limit,
                        resetDateLabel = quotaInfo.resetDateLabel
                    )
                },
                confirmButton = {
                    QuotaLimitActions(
                        primaryLabel = "Ser Pro",
                        onPrimary = { viewModel.dismissScan(); onOpenPaywall() },
                        secondaryLabel = "Ahora no",
                        onSecondary = { viewModel.dismissScan() }
                    )
                }
            )
        } else {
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

// ── Energy hero card (anillo de calorías + quemadas) ──────────────────────────────
// Réplica de .energycard del mockup: tarjeta con degradado + textura diagonal
// (GradientHeroCard) conteniendo SOLO el anillo de calorías y el chip de
// quemadas/neto — los macros y el consejo viven en tarjetas propias debajo.

@Composable
private fun EnergyHeroCard(
    totalCal: Int,
    targetCal: Int,
    caloriesBurned: Int
) {
    val remaining = (targetCal - totalCal)
    val over      = remaining < 0
    val calPct    = if (targetCal > 0) totalCal.toFloat() / targetCal else 0f
    val calColor  = if (over) Red else Indigo

    GradientHeroCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 20.dp,
        padding = 18.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ProgressRing(
                progress = calPct,
                color = calColor,
                strokeWidth = 10.dp,
                modifier = Modifier.size(100.dp)
            ) {
                val remainingText = if (over) "+${-remaining}" else "$remaining"
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.width(74.dp)
                ) {
                    AutoSizeText(
                        text = remainingText,
                        color = calColor,
                        maxFontSize = 19.sp,
                        minFontSize = 11.sp
                    )
                    Text(
                        if (over) "kcal de más" else "kcal restantes",
                        fontSize = 8.sp,
                        color = Txt2,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        "$totalCal",
                        fontFamily = SpaceGrotesk, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Txt1,
                        maxLines = 1
                    )
                    Text(
                        "/ $targetCal kcal",
                        fontSize = 12.sp, color = Txt2, maxLines = 1,
                        modifier = Modifier.padding(bottom = 2.dp)
                    )
                }
                if (caloriesBurned > 0) {
                    Spacer(Modifier.height(8.dp))
                    MiniChip(Icons.Default.LocalFireDepartment, "$caloriesBurned", AmberAccent, "quemadas")
                } else {
                    Spacer(Modifier.height(8.dp))
                    Text("Consumidas hoy", fontSize = 11.sp, color = Txt3)
                }
            }
        }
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
        Text(label, fontSize = 10.sp, color = Txt3)
    }
}

// ── Macro row (4 anillos: proteína / carbos / grasas / fibra) ────────────────────
// Réplica de .macrow del mockup: fila de 4 tarjetas "macard" directamente sobre
// el fondo (no envueltas en una tarjeta contenedora). La fibra deja de ser una
// barra lineal aparte y pasa a ser un 4º anillo, misma familia visual que los
// otros tres macros.

@Composable
private fun MacroRow(
    totalProt: Double, targetProt: Int,
    totalCarb: Double, targetCarb: Int,
    totalFat: Double, targetFat: Int,
    totalFiber: Double, targetFiber: Int
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        MacroGauge(Modifier.weight(1f), "Proteína", totalProt, targetProt, Protein)
        MacroGauge(Modifier.weight(1f), "Carbos",   totalCarb, targetCarb, Carbs)
        MacroGauge(Modifier.weight(1f), "Grasas",   totalFat,  targetFat,  Fat)
        MacroGauge(Modifier.weight(1f), "Fibra",    totalFiber, targetFiber, Fiber)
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
        ProgressRing(progress = pct, color = color, strokeWidth = 5.dp, modifier = Modifier.size(44.dp)) {
            Text("${current.roundToInt()}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Txt1)
        }
        Text(label, fontSize = 10.sp, color = Txt2)
        Text("de ${target}g", fontSize = 9.sp, color = Txt3)
    }
}

// ── Weekly calories card ("Últimos 7 días") ───────────────────────────────────────
// Mismo patrón de barras que WeeklyProgressCard (Dashboard) / MiniVolumeBarChart
// (Historial), adaptado a calorías: 6 días + el día de hoy resaltado, con una
// línea de meta discontinua y el promedio del período en la cabecera.

@Composable
private fun WeeklyCaloriesCard(weeklyCalories: List<Int>, targetCal: Int) {
    if (weeklyCalories.isEmpty()) return

    val avgCal = remember(weeklyCalories) { weeklyCalories.average().roundToInt() }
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
                Text("Prom. $avgCal kcal", fontSize = 10.5.sp, color = Txt2)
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
                    val frac = (kcal / maxVal).coerceIn(0f, 1f)
                    val minH = 4.dp.toPx()
                    val barH = maxOf(minH, size.height * frac)
                    val y = size.height - barH
                    val isToday = i == weeklyCalories.lastIndex
                    val overGoal = targetCal > 0 && kcal > targetCal
                    when {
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
                        fontSize = 9.sp,
                        fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                        color = if (isToday) Indigo else Txt3
                    )
                }
            }
        }
    }
}

// ── Insight banner (consejo del día) ──────────────────────────────────────────────
// Reutiliza la forma de SmartTipCard del Dashboard: badge de ícono + columna de
// título y descripción, en vez del bloque de banner plano anterior.

@Composable
private fun InsightBanner(insight: NutritionInsight) {
    val (color, icon, title) = when (insight.tone) {
        InsightTone.GOOD -> Triple(GreenAccent, Icons.Default.CheckCircle, "Vas muy bien")
        InsightTone.WARN -> Triple(AmberAccent, Icons.Default.Info, "Aviso nutricional")
        InsightTone.OVER -> Triple(Red, Icons.Default.Warning, "Exceso calórico")
        InsightTone.INFO -> Triple(Indigo, Icons.Default.TipsAndUpdates, "Consejo del día")
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Card)
            .border(1.dp, Border, RoundedCornerShape(14.dp))
            .padding(13.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(11.dp)
    ) {
        Box(
            modifier = Modifier.size(30.dp).clip(RoundedCornerShape(9.dp)).background(color.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, tint = color, modifier = Modifier.size(15.dp))
        }
        Column {
            Text(title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Txt1)
            Spacer(Modifier.height(2.dp))
            Text(insight.headline, fontSize = 11.sp, color = Txt2, lineHeight = 15.sp)
        }
    }
}

// ── Meal section header ──────────────────────────────────────────────────────────

@Composable
private fun MealSectionHeader(
    mealType: MealType,
    totalCal: Int,
    hasEntries: Boolean,
    expanded: Boolean,
    onToggle: () -> Unit,
    onAddClick: () -> Unit
) {
    val tint = mealType.tint
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .weight(1f)
                .then(if (hasEntries) Modifier.clickable(onClick = onToggle) else Modifier)
        ) {
            Box(
                modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(tint.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(mealType.icon, null, tint = tint, modifier = Modifier.size(16.dp))
            }
            Text(mealType.label, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, fontFamily = SpaceGrotesk, color = Txt1)
            Text(
                if (hasEntries) "$totalCal kcal" else "Sin registros",
                fontSize = 11.sp, color = Txt3, maxLines = 1
            )
        }
        if (hasEntries) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.White.copy(alpha = 0.05f))
                    .clickable(onClick = onToggle),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                    contentDescription = if (expanded) "Ocultar" else "Mostrar",
                    tint = Txt3,
                    modifier = Modifier.size(15.dp)
                )
            }
            Spacer(Modifier.width(8.dp))
        }
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(IndigoDim)
                .clickable(onClick = onAddClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.Add, "Agregar comida", tint = Indigo, modifier = Modifier.size(15.dp))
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
                Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    MacroDot("P", "${log.proteinG.roundToInt()}g", Protein)
                    MacroDot("C", "${log.carbsG.roundToInt()}g", Carbs)
                    MacroDot("G", "${log.fatG.roundToInt()}g", Fat)
                }
            }
        }
        Text("${log.calories} kcal", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Txt1)
    }
}

@Composable
private fun MacroDot(prefix: String, value: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(Modifier.size(5.dp).clip(RoundedCornerShape(2.5.dp)).background(color))
        Text("$prefix $value", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = Txt2)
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
    quotaLabel: String? = null,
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
            // El código de barras (Open Food Facts) no gasta cuota de IA — solo foto/texto la usan.
            if (quotaLabel != null) {
                Text(quotaLabel, fontSize = 11.sp, color = Txt3)
            }
            Spacer(Modifier.height(4.dp))
            AddMethodRow(Icons.Default.CameraAlt, "Foto del plato", "Macros estimadas en segundos, siempre editables", true, onPhoto)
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
            Text("Escanear tu plato", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Txt1)
            Text(
                "Enfoca el plato de frente y con buena luz. El plato y los cubiertos se usan como referencia de tamaño.",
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
    // Colores de estado (no de macro): usan los tokens base directamente para no
    // depender de cómo estén mapeados Protein/Carbs/Fat en un momento dado.
    val (label, color, icon) = when (source) {
        MacroSource.BARCODE_DB -> Triple("Exacto", GreenAccent, Icons.Default.QrCodeScanner)
        MacroSource.LABEL_OCR  -> Triple("Etiqueta", Indigo, Icons.Default.Description)
        // Aquí la etiqueta "IA" se mantiene a propósito: en este punto es un descargo
        // de responsabilidad sobre un dato estimado, no un argumento de venta.
        MacroSource.AI_ESTIMATE -> when (confidence) {
            "alta" -> Triple("Estimación IA · alta", GreenAccent, Icons.Default.AutoAwesome)
            "baja" -> Triple("Estimación IA · baja", Red, Icons.Default.AutoAwesome)
            else   -> Triple("Estimación IA · media", AmberAccent, Icons.Default.AutoAwesome)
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
