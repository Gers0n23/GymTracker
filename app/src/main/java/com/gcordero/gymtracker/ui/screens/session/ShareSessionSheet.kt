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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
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
    var showVolume by remember { mutableStateOf(false) }
    var showCalories by remember { mutableStateOf(false) }
    var showPr by remember { mutableStateOf(false) }
    var isExporting by remember { mutableStateOf(false) }

    val prCount = remember(sets) { sets.count { it.isPersonalBest } }
    val durationMinutes = remember(session) {
        val end = session.endTime?.toDate()?.time ?: System.currentTimeMillis()
        ((end - session.startTime.toDate().time) / 60000L).coerceAtLeast(1L).toInt()
    }
    val dateText = remember(session) {
        SimpleDateFormat("d 'de' MMMM", Locale("es", "ES")).format(session.startTime.toDate())
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicturePreview()
    ) { bitmap -> bitmap?.let { photoBitmap = it } }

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
    ) { granted -> if (granted) cameraLauncher.launch(null) }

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
                fontSize = 18.sp,
                color = TextPrimary
            )

            // ── Tarjeta 9:16 — la misma vista se usa para previsualizar y capturar ──
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.62f)
                    .aspectRatio(9f / 16f)
                    .clip(RoundedCornerShape(20.dp))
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

            // ── Fuente de la foto ──────────────────────────────────────────────
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PhotoSourceChip(Icons.Filled.CameraAlt, "Cámara") {
                    val granted = ContextCompat.checkSelfPermission(
                        context, Manifest.permission.CAMERA
                    ) == PackageManager.PERMISSION_GRANTED
                    if (granted) cameraLauncher.launch(null)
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
                        val bitmap = graphicsLayer.toImageBitmap().asAndroidBitmap()
                        val uri = saveShareBitmap(context, bitmap)
                        isExporting = false
                        if (uri != null) launchShareIntent(context, uri)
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
                    Text("COMPARTIR", fontWeight = FontWeight.Bold, color = Color.White)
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
            Text(dateText, fontSize = 10.sp, color = Color.White.copy(alpha = 0.75f))
            Text(
                routineName.ifBlank { "Entrenamiento" },
                fontFamily = SpaceGrotesk,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                color = Color.White,
                maxLines = 2
            )

            Spacer(Modifier.height(4.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                ShareStat("$durationMinutes min")
                if (streak > 0) ShareStat("🔥 $streak días")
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

private fun saveShareBitmap(context: Context, bitmap: Bitmap): android.net.Uri? {
    return runCatching {
        val dir = File(context.cacheDir, "shared_sessions").apply { mkdirs() }
        val file = File(dir, "session_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { out -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, out) }
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }.getOrNull()
}

private fun launchShareIntent(context: Context, uri: android.net.Uri) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Compartir entrenamiento"))
}
