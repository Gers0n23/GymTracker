package com.gcordero.gymtracker.ui.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.gcordero.gymtracker.MainActivity
import com.gcordero.gymtracker.data.widget.NutritionWidgetRepository
import com.gcordero.gymtracker.data.widget.NutritionWidgetSnapshot

/** Extra de Intent que MainActivity lee para abrir directo la hoja de "Agregar comida". */
val OpenNutritionAddParam = androidx.glance.action.ActionParameters.Key<Boolean>("open_nutrition_add")

// Acentos de marca: fijos siempre, no siguen el tema del sistema (a diferencia del
// fondo/texto del widget, que sí lo hacen vía GlanceTheme).
private const val IndigoArgb = 0xFF6366F1.toInt()
private const val IndigoLightArgb = 0xFF818CF8.toInt() // proteína
private const val CyanArgb = 0xFF22D3EE.toInt()        // carbos
private const val AmberArgb = 0xFFFBBF24.toInt()       // grasa
private const val TealArgb = 0xFF2DD4BF.toInt()        // meta cumplida (mismo tono que fibra)
private const val TrackArgb = 0x1F808080               // gris neutro ~12%, legible en claro y oscuro

private val RootPadding = 14.dp
private val RingSizeWide = 64.dp
private val RingGap = 12.dp

class NutritionWidget : GlanceAppWidget() {

    // Exact (no Responsive con tamaños fijos): el widget debe estirarse a lo que
    // el usuario/lanzador le den (hasta ocupar el ancho completo de la pantalla),
    // no quedar clampeado a un par de tamaños predeclarados.
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent {
            val snapshot by NutritionWidgetRepository.observe(context)
                .collectAsState(initial = NutritionWidgetSnapshot())
            GlanceTheme {
                NutritionWidgetContent(snapshot)
            }
        }
    }
}

@Composable
private fun NutritionWidgetContent(snapshot: NutritionWidgetSnapshot) {
    val context = LocalContext.current
    val isWide = LocalSize.current.width >= 180.dp

    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(GlanceTheme.colors.widgetBackground)
            .appWidgetBackground()
            .cornerRadius(24.dp)
            .clickable(actionStartActivity<MainActivity>(actionParametersOf(OpenNutritionAddParam to true)))
            .padding(RootPadding)
    ) {
        if (isWide) WideLayout(context, snapshot) else SmallLayout(context, snapshot)
    }
}

@Composable
private fun SmallLayout(context: Context, snapshot: NutritionWidgetSnapshot) {
    val ringBitmap = remember(snapshot.caloriesProgress, snapshot.goalReached) {
        renderRingBitmap(
            context = context,
            progressFraction = if (snapshot.goalReached) 1f else snapshot.caloriesProgress,
            ringColor = if (snapshot.goalReached) TealArgb else IndigoArgb,
            trackColor = TrackArgb,
            sizeDp = 60
        )
    }
    Column(
        modifier = GlanceModifier.fillMaxSize(),
        horizontalAlignment = Alignment.Horizontal.CenterHorizontally,
        verticalAlignment = Alignment.Vertical.CenterVertically
    ) {
        Text(
            text = "NUTRICIÓN",
            style = TextStyle(
                color = GlanceTheme.colors.onSurfaceVariant,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold
            )
        )
        Spacer(modifier = GlanceModifier.height(6.dp))
        Box(contentAlignment = Alignment.Center) {
            Image(
                provider = ImageProvider(ringBitmap),
                contentDescription = null,
                modifier = GlanceModifier.size(60.dp)
            )
            Column(horizontalAlignment = Alignment.Horizontal.CenterHorizontally) {
                Text(
                    text = "${snapshot.caloriesRemaining}",
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurface,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
                Text(
                    text = "kcal",
                    style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 8.sp)
                )
            }
        }
    }
}

@Composable
private fun WideLayout(context: Context, snapshot: NutritionWidgetSnapshot) {
    // El contenido crece con el alto real (no solo se re-centra): anillo más grande,
    // 4ª fila de Fibra, y un hint al pie cuando sobra espacio de verdad.
    val isTall = LocalSize.current.height >= 150.dp
    val ringSize = if (isTall) 84.dp else RingSizeWide
    val ringSizeDp = ringSize.value.toInt()

    val ringBitmap = remember(snapshot.caloriesProgress, snapshot.goalReached, ringSizeDp) {
        renderRingBitmap(
            context = context,
            progressFraction = if (snapshot.goalReached) 1f else snapshot.caloriesProgress,
            ringColor = if (snapshot.goalReached) TealArgb else IndigoArgb,
            trackColor = TrackArgb,
            sizeDp = ringSizeDp
        )
    }

    val proteinFraction = fractionOf(snapshot.proteinG, snapshot.proteinGoal)
    val carbsFraction = fractionOf(snapshot.carbsG, snapshot.carbsGoal)
    val fatFraction = fractionOf(snapshot.fatG, snapshot.fatGoal)
    val fiberFraction = fractionOf(snapshot.fiberG, snapshot.fiberGoal)

    // El ancho de las barras se calcula del ancho REAL del widget (Exact), para que
    // ocupen todo el espacio disponible en vez de quedarse en un ancho fijo pequeño.
    val barWidth = (LocalSize.current.width - RootPadding * 2 - ringSize - RingGap)
        .coerceAtLeast(80.dp)
    val barWidthDp = barWidth.value.toInt()

    val proteinBar = remember(proteinFraction, barWidthDp) {
        renderBarBitmap(context, proteinFraction, IndigoLightArgb, TrackArgb, widthDp = barWidthDp, heightDp = 5)
    }
    val carbsBar = remember(carbsFraction, barWidthDp) {
        renderBarBitmap(context, carbsFraction, CyanArgb, TrackArgb, widthDp = barWidthDp, heightDp = 5)
    }
    val fatBar = remember(fatFraction, barWidthDp) {
        renderBarBitmap(context, fatFraction, AmberArgb, TrackArgb, widthDp = barWidthDp, heightDp = 5)
    }
    val fiberBar = remember(fiberFraction, barWidthDp) {
        renderBarBitmap(context, fiberFraction, TealArgb, TrackArgb, widthDp = barWidthDp, heightDp = 5)
    }

    Column(
        modifier = GlanceModifier.fillMaxSize(),
        verticalAlignment = Alignment.Vertical.CenterVertically
    ) {
        Text(
            text = "NUTRICIÓN HOY",
            style = TextStyle(
                color = GlanceTheme.colors.onSurfaceVariant,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold
            )
        )
        Spacer(modifier = GlanceModifier.height(8.dp))
        Row(verticalAlignment = Alignment.Vertical.CenterVertically) {
            Box(contentAlignment = Alignment.Center) {
                Image(
                    provider = ImageProvider(ringBitmap),
                    contentDescription = null,
                    modifier = GlanceModifier.size(ringSize)
                )
                Column(horizontalAlignment = Alignment.Horizontal.CenterHorizontally) {
                    Text(
                        text = "${snapshot.caloriesRemaining}",
                        style = TextStyle(
                            color = GlanceTheme.colors.onSurface,
                            fontSize = if (isTall) 19.sp else 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Text(
                        text = "kcal rest.",
                        style = TextStyle(
                            color = GlanceTheme.colors.onSurfaceVariant,
                            fontSize = if (isTall) 8.sp else 7.sp
                        )
                    )
                }
            }
            Spacer(modifier = GlanceModifier.width(RingGap))
            Column {
                MacroRow("Proteína", snapshot.proteinG, snapshot.proteinGoal, proteinBar, barWidth)
                Spacer(modifier = GlanceModifier.height(6.dp))
                MacroRow("Carbos", snapshot.carbsG, snapshot.carbsGoal, carbsBar, barWidth)
                Spacer(modifier = GlanceModifier.height(6.dp))
                MacroRow("Grasa", snapshot.fatG, snapshot.fatGoal, fatBar, barWidth)
                if (isTall) {
                    Spacer(modifier = GlanceModifier.height(6.dp))
                    MacroRow("Fibra", snapshot.fiberG, snapshot.fiberGoal, fiberBar, barWidth)
                }
            }
        }
        if (isTall) {
            Spacer(modifier = GlanceModifier.defaultWeight())
            Text(
                text = "Toca para agregar comida",
                style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 10.sp)
            )
        }
    }
}

@Composable
private fun MacroRow(label: String, value: Int, goal: Int, barBitmap: Bitmap, barWidth: Dp) {
    Column {
        Row(modifier = GlanceModifier.width(barWidth)) {
            Text(
                text = label,
                style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 9.sp),
                modifier = GlanceModifier.defaultWeight()
            )
            Text(
                text = "$value/${goal}g",
                style = TextStyle(
                    color = GlanceTheme.colors.onSurface,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Medium
                )
            )
        }
        Spacer(modifier = GlanceModifier.height(3.dp))
        Image(
            provider = ImageProvider(barBitmap),
            contentDescription = null,
            modifier = GlanceModifier.width(barWidth).height(5.dp)
        )
    }
}

private fun fractionOf(value: Int, goal: Int): Float =
    if (goal <= 0) 0f else (value.toFloat() / goal).coerceIn(0f, 1f)

/** Glance no dibuja arcos nativos: el anillo se renderiza aparte como Bitmap. */
private fun renderRingBitmap(
    context: Context,
    progressFraction: Float,
    ringColor: Int,
    trackColor: Int,
    sizeDp: Int,
    strokeDp: Int = 9
): Bitmap {
    val density = context.resources.displayMetrics.density
    val sizePx = (sizeDp * density).toInt().coerceAtLeast(1)
    val strokePx = strokeDp * density

    val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val inset = strokePx / 2f
    val rect = RectF(inset, inset, sizePx - inset, sizePx - inset)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = strokePx
        strokeCap = Paint.Cap.ROUND
    }

    paint.color = trackColor
    canvas.drawArc(rect, -90f, 360f, false, paint)

    paint.color = ringColor
    canvas.drawArc(rect, -90f, 360f * progressFraction.coerceIn(0f, 1f), false, paint)

    return bitmap
}

private fun renderBarBitmap(
    context: Context,
    progressFraction: Float,
    fillColor: Int,
    trackColor: Int,
    widthDp: Int,
    heightDp: Int
): Bitmap {
    val density = context.resources.displayMetrics.density
    val w = (widthDp * density).toInt().coerceAtLeast(1)
    val h = (heightDp * density).toInt().coerceAtLeast(1)

    val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val radius = h / 2f
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    paint.color = trackColor
    canvas.drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), radius, radius, paint)

    val fillWidth = w * progressFraction.coerceIn(0f, 1f)
    if (fillWidth > 0f) {
        paint.color = fillColor
        canvas.drawRoundRect(RectF(0f, 0f, fillWidth, h.toFloat()), radius, radius, paint)
    }

    return bitmap
}
