package com.gcordero.gymtracker.ui.screens.session

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.outlined.HideImage
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.gcordero.gymtracker.domain.model.SetRecord
import com.gcordero.gymtracker.domain.model.WorkoutSession
import com.gcordero.gymtracker.ui.theme.Background
import com.gcordero.gymtracker.ui.theme.GlassBorder
import com.gcordero.gymtracker.ui.theme.Primary
import com.gcordero.gymtracker.ui.theme.PrimaryVariant
import com.gcordero.gymtracker.ui.theme.SpaceGrotesk
import com.gcordero.gymtracker.ui.theme.Surface
import com.gcordero.gymtracker.ui.theme.SurfaceModal
import com.gcordero.gymtracker.ui.theme.TextPrimary
import com.gcordero.gymtracker.ui.theme.TextSecondary
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * Roadmap §12 — tarjeta compartible al terminar una sesión. Todo el procesamiento
 * (composición + captura) es on-device: la foto nunca se sube a Firestore/Storage,
 * y el PNG exportado no lleva EXIF porque es un bitmap recién compuesto, no el
 * archivo original de cámara/galería.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareSessionSheet(
    session: WorkoutSession,
    sets: List<SetRecord>,
    streak: Int,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var photoBitmap by remember { mutableStateOf<Bitmap?>(null) }
    // El PR arranca encendido: es el logro que la gente comparte de verdad ("subí a 100 en banca"
    // lo entiende cualquiera) y sin él la tarjeta por defecto no tenía ningún dato destacable.
    // Volumen y calorías siguen apagados a propósito: el volumen en kg solo lo entiende otro
    // lifter, y las calorías son una estimación que no conviene exhibir como medición.
    var showVolume by remember { mutableStateOf(false) }
    var showCalories by remember { mutableStateOf(false) }
    var showPr by remember { mutableStateOf(true) }
    var isExporting by remember { mutableStateOf(false) }

    val prCount = remember(sets) { sets.count { it.isPersonalBest } }
    val durationMinutes = remember(session) {
        val end = session.endTime?.toDate()?.time ?: System.currentTimeMillis()
        ((end - session.startTime.toDate().time) / 60000L).coerceAtLeast(1L).toInt()
    }
    val dateText = remember(session) {
        SimpleDateFormat("d 'de' MMMM", Locale("es", "ES")).format(session.startTime.toDate())
    }

    // `TakePicturePreview()` devuelve el THUMBNAIL de la cámara (unos 100-200 px de ancho): la
    // foto salía irreconocible dentro de una tarjeta de 1080 px. `TakePicture()` escribe el
    // archivo a resolución completa en el destino que se le pasa.
    val cameraFileUri = remember {
        runCatching {
            val dir = File(context.cacheDir, "shared_sessions").apply { mkdirs() }
            val file = File(dir, "capture_${System.currentTimeMillis()}.jpg")
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        }.getOrNull()
    }
    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        if (success && cameraFileUri != null) {
            runCatching {
                context.contentResolver.openInputStream(cameraFileUri)?.use { BitmapFactory.decodeStream(it) }
            }.getOrNull()?.let { bmp -> photoBitmap = bmp }
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let {
            runCatching {
                BitmapFactory.decodeStream(context.contentResolver.openInputStream(uri))
            }.getOrNull()?.let { bmp -> photoBitmap = bmp }
        }
    }

    val cameraPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> if (granted) cameraFileUri?.let { cameraLauncher.launch(it) } }

    val graphicsLayer = rememberGraphicsLayer()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = SurfaceModal
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                "Comparte tu entrenamiento",
                fontFamily = SpaceGrotesk,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
                color = TextPrimary
            )

            // ── Tarjeta 9:16 ────────────────────────────────────────────────────
            // La captura se hacía sobre la vista PREVIA (`fillMaxWidth(0.62f)`), o sea unos
            // 670×1190 px en un teléfono de 1080: Instagram Stories y el estado de WhatsApp
            // esperan 1080×1920, así que la imagen salía blanda. Ahora la tarjeta se compone
            // siempre a [CARD_WIDTH_DP]×[CARD_HEIGHT_DP] (con `requiredSize`, ignorando las
            // constraints del padre) y solo se ESCALA para mostrarla pequeña: el layer se graba
            // a resolución completa.
            val previewWidth = LocalConfiguration.current.screenWidthDp.dp * 0.62f
            val previewScale = previewWidth / CARD_WIDTH_DP
            Box(
                modifier = Modifier
                    .width(previewWidth)
                    .aspectRatio(9f / 16f)
                    .clip(RoundedCornerShape(20.dp))
            ) {
                Box(
                    modifier = Modifier
                        // Anclar arriba-izquierda ANTES de requiredSize: un hijo más grande que
                        // su padre se centra por defecto (offset negativo) y, escalado desde
                        // (0,0), la vista previa quedaba corrida y recortada por la izquierda.
                        .wrapContentSize(Alignment.TopStart, unbounded = true)
                        .requiredSize(CARD_WIDTH_DP, CARD_HEIGHT_DP)
                        .graphicsLayer {
                            scaleX = previewScale
                            scaleY = previewScale
                            transformOrigin = TransformOrigin(0f, 0f)
                        }
                        .drawWithContent {
                            graphicsLayer.record { this@drawWithContent.drawContent() }
                            drawLayer(graphicsLayer)
                        }
                ) {
                ShareCardContent(
                    routineName = session.routineName,
                    dateText = dateText,
                    durationMinutes = durationMinutes,
                    streak = streak,
                    volumeKg = session.totalWeightLifted.toInt(),
                    caloriesBurned = session.caloriesBurned,
                    prCount = prCount,
                    showVolume = showVolume,
                    showCalories = showCalories,
                    showPr = showPr,
                    photoBitmap = photoBitmap?.asImageBitmap()
                )
                }
            }

            // ── Fuente de la foto ──────────────────────────────────────────────
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PhotoSourceChip(Icons.Filled.CameraAlt, "Cámara") {
                    val granted = ContextCompat.checkSelfPermission(
                        context, Manifest.permission.CAMERA
                    ) == PackageManager.PERMISSION_GRANTED
                    if (granted) cameraFileUri?.let { cameraLauncher.launch(it) }
                    else cameraPermLauncher.launch(Manifest.permission.CAMERA)
                }
                PhotoSourceChip(Icons.Filled.PhotoLibrary, "Galería") {
                    galleryLauncher.launch("image/*")
                }
                PhotoSourceChip(Icons.Outlined.HideImage, "Sin foto", isActive = photoBitmap == null) {
                    photoBitmap = null
                }
            }

            // ── Toggles de datos opcionales ─────────────────────────────────────
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Surface)
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                ShareToggleRow("Volumen total (kg)", showVolume) { showVolume = it }
                ShareToggleRow("Calorías", showCalories) { showCalories = it }
                if (prCount > 0) {
                    ShareToggleRow("Récords personales", showPr) { showPr = it }
                }
            }

            Button(
                onClick = {
                    isExporting = true
                    scope.launch {
                        val raw = graphicsLayer.toImageBitmap().asAndroidBitmap()
                        // Normaliza a 1080×1920 exactos: el tamaño real del layer depende de la
                        // densidad del dispositivo y las apps de destino esperan ese formato.
                        val bitmap = runCatching {
                            Bitmap.createScaledBitmap(raw, EXPORT_WIDTH_PX, EXPORT_HEIGHT_PX, true)
                        }.getOrDefault(raw)
                        val uri = saveShareBitmap(context, bitmap)
                        isExporting = false
                        if (uri != null) {
                            launchShareIntent(
                                context = context,
                                uri = uri,
                                routineName = session.routineName.ifEmpty { "Entrenamiento" },
                                streakWeeks = streak
                            )
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Primary),
                enabled = !isExporting
            ) {
                if (isExporting) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                } else {
                    Text("Compartir", fontWeight = FontWeight.Bold, color = Color.White)
                }
            }
        }
    }
}

@Composable
private fun ShareCardContent(
    routineName: String,
    dateText: String,
    durationMinutes: Int,
    streak: Int,
    volumeKg: Int,
    caloriesBurned: Int,
    prCount: Int,
    showVolume: Boolean,
    showCalories: Boolean,
    showPr: Boolean,
    photoBitmap: ImageBitmap?
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                if (photoBitmap == null) {
                    Brush.linearGradient(
                        listOf(PrimaryVariant, Color(0xFF141230), Background)
                    )
                } else Brush.linearGradient(listOf(Color.Transparent, Color.Transparent))
            )
    ) {
        // "Anatomía Luminosa", solo cuando no hay foto propia: la silueta apagada con un halo
        // ámbar muy tenue detrás de la marca. Es textura de fondo, no una ilustración de
        // ejercicio — no enciende ningún músculo puntual, así que no reclama nada que la
        // sesión no midió. Opacidad baja a propósito: las cifras (PR, duración) siguen siendo
        // el foco, esto solo evita el degradado plano.
        if (photoBitmap == null) {
            Image(
                painter = painterResource(com.gcordero.gymtracker.R.drawable.textura_compartir),
                contentDescription = null,
                modifier = Modifier.fillMaxSize().alpha(0.4f),
                contentScale = ContentScale.Crop
            )
        }
        photoBitmap?.let {
            Image(
                bitmap = it,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            // Scrim inferior para que el texto sea legible sobre cualquier foto.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.4f to Color.Transparent,
                            1f to Color(0xE6000000)
                        )
                    )
            )
        }

        // Marca de agua
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(Icons.Filled.FitnessCenter, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
            Text("GymTracker", fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = Color.White)
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(dateText, fontSize = 11.sp, color = Color.White.copy(alpha = 0.75f))
            Text(
                routineName.ifBlank { "Entrenamiento" },
                fontFamily = SpaceGrotesk,
                fontWeight = FontWeight.Bold,
                fontSize = 19.sp,
                color = Color.White,
                maxLines = 2
            )

            Spacer(Modifier.height(4.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                ShareStat("$durationMinutes min")
                // La racha es semanal (ver StreakCalculator): "1 día" era el número que veía casi
                // siempre quien entrena lunes/miércoles/viernes, y como alarde era contraproducente.
                if (streak > 0) ShareStat("🔥 $streak ${if (streak == 1) "semana" else "semanas"}")
            }
            if (showVolume || showCalories || (showPr && prCount > 0)) {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    if (showVolume) ShareStat("$volumeKg kg")
                    if (showCalories && caloriesBurned > 0) ShareStat("$caloriesBurned kcal")
                    if (showPr && prCount > 0) ShareStat("🏆 $prCount PR" + if (prCount > 1) "s" else "")
                }
            }
        }
    }
}

@Composable
private fun ShareStat(text: String) {
    Text(text, fontFamily = SpaceGrotesk, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = Color.White)
}

@Composable
private fun PhotoSourceChip(icon: ImageVector, label: String, isActive: Boolean = false, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (isActive) Primary.copy(alpha = 0.18f) else Surface)
            .border(1.dp, if (isActive) Primary else GlassBorder, RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Icon(icon, contentDescription = null, tint = if (isActive) Primary else TextSecondary, modifier = Modifier.size(20.dp))
        Spacer(Modifier.height(4.dp))
        Text(label, fontSize = 11.sp, color = if (isActive) Primary else TextSecondary)
    }
}

@Composable
private fun ShareToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 13.sp, color = TextPrimary)
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedTrackColor = Primary)
        )
    }
}

/** Tamaño de composición de la tarjeta. En densidad 3 equivale ya a 1080×1920 px reales. */
private val CARD_WIDTH_DP = 360.dp
private val CARD_HEIGHT_DP = 640.dp

/** Formato que esperan Instagram Stories y el estado de WhatsApp. */
private const val EXPORT_WIDTH_PX = 1080
private const val EXPORT_HEIGHT_PX = 1920

private fun saveShareBitmap(context: Context, bitmap: Bitmap): android.net.Uri? {
    return runCatching {
        val dir = File(context.cacheDir, "shared_sessions").apply { mkdirs() }
        val file = File(dir, "session_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { out -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, out) }
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }.getOrNull()
}

/**
 * Comparte la tarjeta con imagen **y texto**.
 *
 * El intent solo llevaba `EXTRA_STREAM`. En WhatsApp —que es el canal real en Chile/LatAm— el
 * texto acompaña a la imagen y es lo que provoca la pregunta "¿qué app es esa?"; sin él, la única
 * referencia a la marca era una marca de agua de 11sp que no sobrevive a la compresión. Sin texto
 * el loop de crecimiento simplemente no cierra.
 */
private fun launchShareIntent(
    context: Context,
    uri: android.net.Uri,
    routineName: String,
    streakWeeks: Int
) {
    val streakLine = if (streakWeeks > 0) {
        " ${streakWeeks} ${if (streakWeeks == 1) "semana seguida" else "semanas seguidas"}."
    } else ""
    val caption = "Entrenamiento de hoy: $routineName.$streakLine\n" +
        "Registrado con GymTracker — https://play.google.com/store/apps/details?id=${context.packageName}&referrer=utm_source%3Dshare_session"

    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_TEXT, caption)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Compartir entrenamiento"))
}
