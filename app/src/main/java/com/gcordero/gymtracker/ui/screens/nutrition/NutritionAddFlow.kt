package com.gcordero.gymtracker.ui.screens.nutrition

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import com.gcordero.gymtracker.data.repository.AiUsageRepository
import com.gcordero.gymtracker.domain.model.MealType
import com.gcordero.gymtracker.domain.model.NutritionLog
import com.gcordero.gymtracker.ui.components.AiQuotaLimitContent
import com.gcordero.gymtracker.ui.components.QuotaLimitActions
import com.gcordero.gymtracker.ui.screens.metrics.MacroSource
import com.gcordero.gymtracker.ui.screens.metrics.ScanState
import com.gcordero.gymtracker.ui.screens.metrics.ScannedMacros
import com.gcordero.gymtracker.ui.theme.AmberAccent
import com.gcordero.gymtracker.ui.theme.GreenAccent
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import kotlinx.coroutines.delay

/**
 * Flujo completo de "agregar comida": elección de método, cámara/galería, código de barras,
 * texto, confirmación y errores de cuota.
 *
 * Vive aparte de las pantallas porque lo comparten el resumen de Nutrición (FAB) y el detalle
 * del día (botón por franja). Antes eran ~150 líneas inline dentro de NutritionScreen, que era
 * justo lo que hacía imposible tener el mismo flujo en dos sitios.
 */
internal class NutritionAddFlowState {
    var addSheetVisible by mutableStateOf(false)
        internal set

    /** Abre la hoja de método. El tipo de comida se fija antes, en el ViewModel. */
    fun open() { addSheetVisible = true }
}

@Composable
internal fun rememberNutritionAddFlow(): NutritionAddFlowState = remember { NutritionAddFlowState() }

@Composable
internal fun NutritionAddFlowHost(
    state: NutritionAddFlowState,
    viewModel: NutritionViewModel,
    onOpenPaywall: () -> Unit
) {
    val context = LocalContext.current
    val scanState by viewModel.scanState.collectAsState()
    val pendingMeal by viewModel.pendingMealType.collectAsState()
    val aiQuotaRemaining by viewModel.aiQuotaRemaining.collectAsState()

    var showImageSourceSheet by remember { mutableStateOf(false) }
    var showTextInputDialog by remember { mutableStateOf(false) }
    var showCatalogSheet by remember { mutableStateOf(false) }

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

    if (scanState is ScanState.Loading) AnalyzingDialog()

    if (state.addSheetVisible) {
        AddMealBottomSheet(
            mealType = pendingMeal,
            // Roadmap §3: "2 de 5 análisis gratis este mes" — null (Pro o sin cargar aún) no muestra nada.
            quotaLabel = aiQuotaRemaining?.let {
                "Te queda${if (it == 1) "" else "n"} $it de ${AiUsageRepository.MONTHLY_FREE_LIMIT} análisis IA este mes"
            },
            aiRemaining = aiQuotaRemaining,
            onDismiss = { state.addSheetVisible = false },
            onCatalogo = { state.addSheetVisible = false; showCatalogSheet = true },
            onPhoto = { state.addSheetVisible = false; showImageSourceSheet = true },
            onBarcode = {
                state.addSheetVisible = false
                launchBarcodeScanner(context) { viewModel.scanBarcode(it) }
            },
            onText = { state.addSheetVisible = false; showTextInputDialog = true }
        )
    }

    if (showCatalogSheet) {
        FoodCatalogSheet(
            onBack = { showCatalogSheet = false; state.addSheetVisible = true },
            onDismiss = { showCatalogSheet = false },
            onAdd = { macros -> showCatalogSheet = false; viewModel.logNutrition(macros, pendingMeal) }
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
        var retryInput by remember { mutableStateOf("") }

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
    aiRemaining: Int? = null,
    onDismiss: () -> Unit,
    onCatalogo: () -> Unit,
    onPhoto: () -> Unit,
    onBarcode: () -> Unit,
    onText: () -> Unit
) {
    // `skipPartiallyExpanded`: la hoja abre completa. Por defecto Material la abre a media
    // altura, así que la última opción — "Describir con texto" — quedaba fuera de pantalla y
    // había que arrastrar la hoja hacia arriba para verla. Nadie descubre eso solo.
    //
    // `navigationBarsPadding` reemplaza un `padding(bottom = 40.dp)` que adivinaba la altura
    // de la barra del sistema: con navegación de 3 botones no alcanzaba y recortaba la fila.
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Modal,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .navigationBarsPadding()
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Agregar comida", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Txt1)
            // La franja se infiere de la hora y se puede cambiar al confirmar: decidir
            // "esto es un almuerzo" antes de decir qué comiste era pedir taxonomía
            // antes que contenido.
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(mealType.icon, null, tint = mealType.tint, modifier = Modifier.size(14.dp))
                Text(
                    "Se guardará en ${mealType.label} · puedes cambiarlo al confirmar",
                    fontSize = 12.sp, color = Txt2
                )
            }
            Spacer(Modifier.height(2.dp))

            // El catálogo (Firebase, gratis e instantáneo) encabeza la lista: no gasta
            // cuota de IA ni depende de una foto/descripción ambigua. Las tres vías con
            // IA quedan agrupadas debajo de un separador, marcadas como Premium.
            AddMethodRow(
                icon = Icons.Default.Restaurant,
                iconTint = IndigoLight,
                iconBg = Indigo.copy(alpha = 0.22f),
                title = "Catálogo de alimentos",
                subtitle = "Macros exactas de tus alimentos guardados",
                badge = { FreeBadge() },
                containerColor = Indigo.copy(alpha = 0.13f),
                borderColor = Indigo.copy(alpha = 0.35f),
                onClick = onCatalogo
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(vertical = 4.dp)
            ) {
                HorizontalDivider(modifier = Modifier.weight(1f), color = Border)
                Text(
                    "ESTIMAR CON IA",
                    fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Txt3,
                    letterSpacing = 0.5.sp
                )
                HorizontalDivider(modifier = Modifier.weight(1f), color = Border)
            }

            // El código de barras (Open Food Facts) no gasta cuota de IA — solo foto/texto la usan.
            if (quotaLabel != null) {
                Text(quotaLabel, fontSize = 11.sp, color = Txt3)
            }

            AddMethodRow(
                icon = Icons.Default.CameraAlt,
                iconTint = AmberAccent,
                iconBg = AmberAccent.copy(alpha = 0.11f),
                title = "Foto del plato",
                subtitle = "Macros estimadas en segundos, editables",
                badge = aiBadge(aiRemaining),
                onClick = onPhoto
            )
            AddMethodRow(
                icon = Icons.Default.QrCodeScanner,
                iconTint = Carbs,
                iconBg = Carbs.copy(alpha = 0.11f),
                title = "Código de barras",
                subtitle = "Datos exactos de productos envasados",
                // Open Food Facts, sin IA ni cuota: marcarlo "Premium" era falso.
                badge = { FreeBadge() },
                onClick = onBarcode
            )
            AddMethodRow(
                icon = Icons.Default.EditNote,
                iconTint = GreenAccent,
                iconBg = GreenAccent.copy(alpha = 0.11f),
                title = "Describir con texto",
                subtitle = "\"2 huevos y una taza de arroz\"",
                badge = aiBadge(aiRemaining),
                onClick = onText
            )
        }
    }
}

@Composable
private fun AddMethodRow(
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    badge: (@Composable () -> Unit)? = null,
    containerColor: Color = CardHi,
    borderColor: Color = Border
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(containerColor)
            .border(1.dp, borderColor, RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(iconBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, tint = iconTint, modifier = Modifier.size(21.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                Text(title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Txt1)
                badge?.invoke()
            }
            Text(subtitle, fontSize = 11.sp, color = Txt3)
        }
        Icon(Icons.Default.ChevronRight, null, tint = Txt3, modifier = Modifier.size(18.dp))
    }
}

/**
 * "Premium" junto a "te quedan 5 de 5" se contradecía: el usuario free SÍ puede usarlo. La
 * insignia dice lo que pasa al tocar: cuántos le quedan, o Premium sólo cuando se agotaron.
 * Null (Pro, o la cuota aún no cargó) no muestra insignia.
 */
private fun aiBadge(remaining: Int?): (@Composable () -> Unit)? = when {
    remaining == null -> null
    remaining > 0 -> { { QuotaBadge(remaining) } }
    else -> { { PremiumBadge() } }
}

@Composable
private fun QuotaBadge(remaining: Int) {
    Text(
        "$remaining gratis",
        fontSize = 11.sp, fontWeight = FontWeight.Bold, color = IndigoLight,
        letterSpacing = 0.4.sp,
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(Indigo.copy(alpha = 0.16f))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    )
}

@Composable
private fun FreeBadge() {
    Text(
        "Gratis",
        fontSize = 11.sp, fontWeight = FontWeight.Bold, color = GreenAccent,
        letterSpacing = 0.4.sp,
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(GreenAccent.copy(alpha = 0.14f))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    )
}

@Composable
private fun PremiumBadge() {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(AmberAccent.copy(alpha = 0.13f))
            .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(Icons.Default.Star, null, tint = AmberAccent, modifier = Modifier.size(9.dp))
        Text(
            "Premium",
            fontSize = 11.sp, fontWeight = FontWeight.Bold, color = AmberAccent, letterSpacing = 0.4.sp
        )
    }
}

// ── Catálogo de alimentos ────────────────────────────────────────────────────────
// Lista corta de porciones comunes con macros fijas. Todavía sin colección Firestore ni
// búsqueda real, pero "Agregar" registra la porción elegida (sin IA, no gasta cuota).

private data class CatalogFoodMock(
    val name: String,
    val portion: String,
    val kcal: Int,
    val protein: Int,
    val carbs: Int,
    val fat: Int,
    val icon: ImageVector,
    val iconTint: Color,
    val iconBg: Color
)

private val catalogMockItems = listOf(
    CatalogFoodMock("Pechuga de pollo", "150 g", 240, 46, 0, 5, Icons.Default.SetMeal, IndigoLight, Indigo.copy(alpha = 0.14f)),
    CatalogFoodMock("Arroz cocido", "1 taza", 205, 4, 45, 1, Icons.Default.RiceBowl, Carbs, Carbs.copy(alpha = 0.12f)),
    CatalogFoodMock("Palta", "½ unidad", 160, 2, 6, 15, Icons.Default.Eco, Fiber, Fiber.copy(alpha = 0.12f)),
    CatalogFoodMock("Huevo entero", "2 u", 156, 13, 1, 11, Icons.Default.Egg, Fat, Fat.copy(alpha = 0.12f))
)

private val catalogMockCategories = listOf("Frecuentes", "Proteínas", "Carbos", "Frutas")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FoodCatalogSheet(onBack: () -> Unit, onDismiss: () -> Unit, onAdd: (ScannedMacros) -> Unit) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(catalogMockCategories.first()) }
    var selected by remember { mutableStateOf<CatalogFoodMock?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Modal,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(modifier = Modifier.fillMaxWidth().heightIn(min = 480.dp).navigationBarsPadding()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack, "Volver", tint = Txt1,
                    modifier = Modifier.size(21.dp).clickable(onClick = onBack)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text("Catálogo de alimentos", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Txt1)
                    Text("Macros exactas · sin IA", fontSize = 11.sp, color = Txt3)
                }
                FreeBadge()
            }

            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Buscar arroz, pollo, avena…", fontSize = 13.sp, color = Txt3) },
                leadingIcon = { Icon(Icons.Default.Search, null, tint = Txt3, modifier = Modifier.size(17.dp)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                shape = RoundedCornerShape(12.dp),
                colors = fieldColors()
            )

            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                catalogMockCategories.forEach { category ->
                    val sel = category == selectedCategory
                    Text(
                        category,
                        fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                        color = if (sel) Color.White else Txt1,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (sel) Indigo else CardHi)
                            .border(1.dp, if (sel) Indigo else Border, RoundedCornerShape(999.dp))
                            .clickable { selectedCategory = category }
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                catalogMockItems.forEach { food ->
                    CatalogFoodRow(food = food, selected = selected == food) {
                        selected = if (selected == food) null else food
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            HorizontalDivider(color = Border)
            val ctaLabel = selected?.let { "Agregar 1 alimento · ${it.kcal} kcal" } ?: "Elige un alimento"
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(vertical = 16.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (selected != null) Indigo else CardHi)
                    .clickable(enabled = selected != null) {
                        // Antes era una maqueta con Toast "disponible pronto" que no guardaba
                        // nada, pese a ofrecerse como "Gratis · macros exactas". Las porciones de
                        // la lista ya traen sus macros: se registran tal cual.
                        selected?.let { f ->
                            onAdd(
                                ScannedMacros(
                                    description = "${f.name} · ${f.portion}",
                                    calories = f.kcal,
                                    proteinG = f.protein.toDouble(),
                                    carbsG = f.carbs.toDouble(),
                                    fatG = f.fat.toDouble(),
                                    fiberG = 0.0,
                                    confidence = "alta",
                                    source = MacroSource.BARCODE_DB
                                )
                            )
                        }
                    }
                    .padding(14.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    ctaLabel, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                    color = if (selected != null) Color.White else Txt3
                )
            }
        }
    }
}

@Composable
private fun CatalogFoodRow(food: CatalogFoodMock, selected: Boolean, onToggle: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(CardHi)
            .border(1.dp, if (selected) Indigo.copy(alpha = 0.5f) else Border, RoundedCornerShape(16.dp))
            .clickable(onClick = onToggle)
            .padding(horizontal = 13.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(food.iconBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(food.icon, null, tint = food.iconTint, modifier = Modifier.size(18.dp))
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("${food.name} · ${food.portion}", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Txt1)
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                MacroPill("P ${food.protein}", Protein)
                MacroPill("C ${food.carbs}", Carbs)
                MacroPill("G ${food.fat}", Fat)
            }
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text("${food.kcal}", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Txt1)
                Text(" kcal", fontSize = 11.sp, color = Txt3)
            }
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Indigo.copy(alpha = if (selected) 0.35f else 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (selected) Icons.Default.Check else Icons.Default.Add,
                    null, tint = Indigo, modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

// ── Image source sheet ───────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ImageSourceSheet(onDismiss: () -> Unit, onCamera: () -> Unit, onGallery: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Modal,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .navigationBarsPadding()
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Escanear tu plato", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Txt1)
            Text(
                "Enfoca el plato de frente y con buena luz. El plato y los cubiertos se usan como referencia de tamaño.",
                fontSize = 12.sp, color = Txt2, lineHeight = 16.sp
            )
            Spacer(Modifier.height(4.dp))
            AddMethodRow(
                icon = Icons.Default.CameraAlt, iconTint = Indigo, iconBg = Indigo.copy(alpha = 0.16f),
                title = "Usar cámara", subtitle = "Toma una foto ahora", onClick = onCamera
            )
            AddMethodRow(
                icon = Icons.Default.PhotoLibrary, iconTint = Txt2, iconBg = CardHi,
                title = "Elegir de galería", subtitle = "Selecciona una imagen", onClick = onGallery
            )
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
        Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = color)
    }
}

// ── Edit log dialog ──────────────────────────────────────────────────────────────

@Composable
internal fun EditLogDialog(
    log: NutritionLog,
    onSave: (ScannedMacros, MealType) -> Unit,
    onDismiss: () -> Unit
) {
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
