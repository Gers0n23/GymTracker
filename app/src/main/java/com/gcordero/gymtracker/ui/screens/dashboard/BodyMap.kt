package com.gcordero.gymtracker.ui.screens.dashboard

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import com.gcordero.gymtracker.R

// Muscle polygon coordinates below are sourced from react-body-highlighter
// (c) 2020 GV79, MIT License — https://github.com/giavinh79/react-body-highlighter
// Retain this notice per the license's terms if this data is copied elsewhere.

private data class BodyPolygon(val muscleId: String?, val points: List<Offset>)

/**
 * [vx0]/[vy0]/[vx1]/[vy1] son la caja que ocupan TODOS los polígonos (incluidos los filler)
 * dentro del viewBox; [vyEntrepierna]/[vyRodilla] son las referencias de muslo (de quads en el
 * frontal, hamstrings en el dorsal). Son las mismas cuatro referencias que usa
 * `herramientas/mascara_inpaint.py` para proyectar sobre el render — se recalculan aquí en vez
 * de duplicarlas a mano para que un cambio de polígono no desalinee la ilustración.
 */
private class BodyFigure(val viewWidth: Float, val viewHeight: Float, val polygons: List<BodyPolygon>) {
    val vx0: Float
    val vy0: Float
    val vx1: Float
    val vy1: Float
    val vyEntrepierna: Float
    val vyRodilla: Float

    init {
        var minX = Float.MAX_VALUE; var maxX = -Float.MAX_VALUE
        var minY = Float.MAX_VALUE; var maxY = -Float.MAX_VALUE
        for (poly in polygons) for (p in poly.points) {
            if (p.x < minX) minX = p.x
            if (p.x > maxX) maxX = p.x
            if (p.y < minY) minY = p.y
            if (p.y > maxY) maxY = p.y
        }
        vx0 = minX; vy0 = minY; vx1 = maxX; vy1 = maxY

        val muslo = polygons.filter { it.muscleId == "quads" || it.muscleId == "hamstrings" }
            .flatMap { it.points }.map { it.y }
        if (muslo.isEmpty()) {
            vyEntrepierna = vy0 + 0.47f * (vy1 - vy0)
            vyRodilla = vy0 + 0.73f * (vy1 - vy0)
        } else {
            vyEntrepierna = muslo.min()
            vyRodilla = muslo.max()
        }
    }
}

private fun points(raw: String): List<Offset> =
    raw.trim().split(Regex("\\s+")).map { it.toFloat() }.chunked(2).map { Offset(it[0], it[1]) }

private fun region(muscleId: String?, raw: String) = BodyPolygon(muscleId, points(raw))

private val frontBodyFigure = BodyFigure(
    viewWidth = 100f,
    viewHeight = 200f,
    polygons = listOf(
        // Filler regions: head, neck, forearms/hands, abductors, knees — not tracked, always neutral
        region(null, "42.4489796 2.85714286 40 11.8367347 42.0408163 19.5918367 46.122449 23.2653061 49.7959184 25.3061224 54.6938776 22.4489796 57.5510204 19.1836735 59.1836735 10.2040816 57.1428571 2.44897959 49.7959184 0"),
        region(null, "55.5102041 23.6734694 50.6122449 33.4693878 50.6122449 39.1836735 61.6326531 40 70.6122449 44.8979592 69.3877551 36.7346939 63.2653061 35.1020408 58.3673469 30.6122449"),
        region(null, "28.9795918 44.8979592 30.2040816 37.1428571 36.3265306 35.1020408 41.2244898 30.2040816 44.4897959 24.4897959 48.9795918 33.877551 48.5714286 39.1836735 37.9591837 39.5918367"),
        region(null, "52.6530612 110.204082 54.2857143 124.897959 60 110.204082 62.0408163 100 64.8979592 94.2857143 60 92.6530612 56.7346939 104.489796"),
        region(null, "47.755102 110.612245 44.8979592 125.306122 42.0408163 115.918367 40.4081633 113.061224 39.5918367 107.346939 37.9591837 102.44898 34.6938776 93.877551 39.5918367 92.244898 41.6326531 99.1836735 43.6734694 105.306122"),
        region(null, "33.877551 140 34.6938776 143.265306 35.5102041 147.346939 36.3265306 151.020408 35.1020408 156.734694 29.7959184 156.734694 27.3469388 152.653061 27.3469388 147.346939 30.2040816 144.081633"),
        region(null, "65.7142857 140 72.244898 147.755102 72.244898 152.244898 69.7959184 157.142857 64.8979592 156.734694 62.8571429 151.020408"),
        region(null, "6.12244898 88.5714286 10.2040816 75.1020408 14.6938776 70.2040816 16.3265306 74.2857143 19.1836735 73.4693878 4.48979592 97.5510204 0 100"),
        region(null, "84.4897959 69.7959184 83.2653061 73.4693878 80 73.0612245 95.1020408 98.3673469 100 100.408163 93.4693878 89.3877551 89.7959184 76.3265306"),
        region(null, "77.5510204 72.244898 77.5510204 77.5510204 80.4081633 84.0816327 85.3061224 89.7959184 92.244898 101.22449 94.6938776 99.5918367"),
        region(null, "6.93877551 101.22449 13.4693878 90.6122449 18.7755102 84.0816327 21.6326531 77.1428571 21.2244898 71.8367347 4.89795918 98.7755102"),
        // Front triceps sliver — app only tracks triceps from the back view, matching upstream behavior
        region(null, "69.3877551 55.5102041 69.3877551 61.6326531 75.9183673 72.6530612 77.5510204 70.2040816 75.5102041 67.3469388"),
        region(null, "22.4489796 69.3877551 29.7959184 55.5102041 29.7959184 60.8163265 22.8571429 73.0612245"),

        // Chest
        region("chest", "51.8367347 41.6326531 51.0204082 55.1020408 57.9591837 57.9591837 67.755102 55.5102041 70.6122449 47.3469388 62.0408163 41.6326531"),
        region("chest", "29.7959184 46.5306122 31.4285714 55.5102041 40.8163265 57.9591837 48.1632653 55.1020408 47.755102 42.0408163 37.5510204 42.0408163"),

        // Shoulders (front deltoids)
        region("shoulders", "78.3673469 53.0612245 79.5918367 47.755102 79.1836735 41.2244898 75.9183673 37.9591837 71.0204082 36.3265306 72.244898 42.8571429 71.4285714 47.3469388"),
        region("shoulders", "28.1632653 47.3469388 21.2244898 53.0612245 20 47.755102 20.4081633 40.8163265 24.4897959 37.1428571 28.5714286 37.1428571 26.9387755 43.2653061"),

        // Biceps
        region("biceps", "16.7346939 68.1632653 17.9591837 71.4285714 22.8571429 66.122449 28.9795918 53.877551 27.755102 49.3877551 20.4081633 55.9183673"),
        region("biceps", "71.4285714 49.3877551 70.2040816 54.6938776 76.3265306 66.122449 81.6326531 71.8367347 82.8571429 68.9795918 78.7755102 55.5102041"),

        // Core (abs + obliques)
        region("core", "56.3265306 59.1836735 57.9591837 64.0816327 58.3673469 77.9591837 58.3673469 92.6530612 56.3265306 98.3673469 55.1020408 104.081633 51.4285714 107.755102 51.0204082 84.4897959 50.6122449 67.3469388 51.0204082 57.1428571"),
        region("core", "43.6734694 58.7755102 48.5714286 57.1428571 48.9795918 67.3469388 48.5714286 84.4897959 48.1632653 107.346939 44.4897959 103.673469 40.8163265 91.4285714 40.8163265 78.3673469 41.2244898 64.4897959"),
        region("core", "68.5714286 63.2653061 67.3469388 57.1428571 58.7755102 59.5918367 60 64.0816327 60.4081633 83.2653061 65.7142857 78.7755102 66.5306122 69.7959184"),
        region("core", "33.877551 78.3673469 33.0612245 71.8367347 31.0204082 63.2653061 32.244898 57.1428571 40.8163265 59.1836735 39.1836735 63.2653061 39.1836735 83.6734694"),

        // Quads
        region("quads", "34.6938776 98.7755102 37.1428571 108.163265 37.1428571 127.755102 34.2857143 137.142857 31.0204082 132.653061 29.3877551 120 28.1632653 111.428571 29.3877551 100.816327 32.244898 94.6938776"),
        region("quads", "63.2653061 105.714286 64.4897959 100 66.9387755 94.6938776 70.2040816 101.22449 71.0204082 111.836735 68.1632653 133.061224 65.3061224 137.55102 62.4489796 128.571429 62.0408163 111.428571"),
        region("quads", "38.7755102 129.387755 38.3673469 112.244898 41.2244898 118.367347 44.4897959 129.387755 42.8571429 135.102041 40 146.122449 36.3265306 146.530612 35.5102041 140"),
        region("quads", "59.5918367 145.714286 55.5102041 128.979592 60.8163265 113.877551 61.2244898 130.204082 64.0816327 139.591837 62.8571429 146.530612"),
        region("quads", "32.6530612 138.367347 26.5306122 145.714286 25.7142857 136.734694 25.7142857 127.346939 26.9387755 114.285714 29.3877551 133.469388"),
        region("quads", "71.8367347 113.061224 73.877551 124.081633 73.877551 140.408163 72.6530612 145.714286 66.5306122 138.367347 70.2040816 133.469388"),

        // Calves (front)
        region("calves", "71.4285714 160.408163 73.4693878 153.469388 76.7346939 161.22449 79.5918367 167.755102 78.3673469 187.755102 79.5918367 195.510204 74.6938776 195.510204"),
        region("calves", "24.8979592 194.693878 27.755102 164.897959 28.1632653 160.408163 26.122449 154.285714 24.8979592 157.55102 22.4489796 161.632653 20.8163265 167.755102 22.0408163 188.163265 20.8163265 195.510204"),
        region("calves", "72.6530612 195.102041 69.7959184 159.183673 65.3061224 158.367347 64.0816327 162.44898 64.0816327 165.306122 65.7142857 177.142857"),
        region("calves", "35.5102041 158.367347 35.9183673 162.44898 35.9183673 166.938776 35.1020408 172.244898 35.1020408 176.734694 32.244898 182.040816 30.6122449 187.346939 26.9387755 194.693878 27.3469388 187.755102 28.1632653 180.408163 28.5714286 175.510204 28.9795918 169.795918 29.7959184 164.081633 30.2040816 158.77551"),
    )
)

private val backBodyFigure = BodyFigure(
    viewWidth = 100f,
    viewHeight = 220f,
    polygons = listOf(
        // Filler regions: head, forearms/hands, abductors, knees — not tracked, always neutral
        region(null, "50.6382979 0 45.9574468 0.85106383 40.8510638 5.53191489 40.4255319 12.7659574 45.106383 20 55.7446809 20 59.1489362 13.6170213 59.5744681 4.68085106 55.7446809 1.27659574"),
        region(null, "86.3829787 75.7446809 91.0638298 83.4042553 93.1914894 94.0425532 100 106.382979 96.1702128 104.255319 88.0851064 89.3617021 84.2553191 83.8297872"),
        region(null, "13.6170213 75.7446809 8.93617021 83.8297872 6.80851064 93.6170213 0 106.382979 3.82978723 104.255319 12.3404255 88.5106383 15.7446809 82.9787234"),
        region(null, "81.2765957 79.5744681 77.4468085 77.8723404 79.1489362 84.6808511 91.0638298 103.829787 93.1914894 108.93617 94.4680851 104.680851"),
        region(null, "18.7234043 79.5744681 22.1276596 77.8723404 20.8510638 84.2553191 9.36170213 102.978723 6.80851064 108.510638 5.10638298 104.680851"),
        region(null, "34.4680851 153.191489 31.0638298 159.148936 33.6170213 166.382979 37.4468085 162.553191"),
        region(null, "66.3829787 153.617021 62.9787234 162.978723 66.8085106 166.382979 69.3617021 159.148936"),
        region(null, "48.0851064 122.978723 44.6808511 122.978723 41.2765957 125.531915 45.106383 144.255319 48.5106383 135.744681 48.9361702 129.361702"),
        region(null, "51.9148936 122.553191 55.7446809 123.404255 59.1489362 125.957447 54.893617 144.255319 51.9148936 136.170213 51.0638298 129.361702"),

        // Back (trapezius + upper-back + lower-back)
        region("back", "44.6808511 21.7021277 47.6595745 21.7021277 47.2340426 38.2978723 47.6595745 64.6808511 38.2978723 53.1914894 35.3191489 40.8510638 31.0638298 36.5957447 39.1489362 33.1914894 43.8297872 27.2340426"),
        region("back", "52.3404255 21.7021277 55.7446809 21.7021277 56.5957447 27.2340426 60.8510638 32.7659574 68.9361702 36.5957447 64.6808511 40.4255319 61.7021277 53.1914894 52.3404255 64.6808511 53.1914894 38.2978723"),
        region("back", "31.0638298 38.7234043 28.0851064 48.9361702 28.5106383 55.3191489 34.0425532 75.3191489 47.2340426 71.0638298 47.2340426 66.3829787 36.5957447 54.0425532 33.6170213 41.2765957"),
        region("back", "68.9361702 38.7234043 71.9148936 49.3617021 71.4893617 56.1702128 65.9574468 75.3191489 52.7659574 71.0638298 52.7659574 66.3829787 63.4042553 54.4680851 66.3829787 41.7021277"),
        region("back", "47.6595745 72.7659574 34.4680851 77.0212766 35.3191489 83.4042553 49.3617021 102.12766 46.8085106 82.9787234"),
        region("back", "52.3404255 72.7659574 65.5319149 77.0212766 64.6808511 83.4042553 50.6382979 102.12766 53.1914894 83.8297872"),

        // Shoulders (back deltoids)
        region("shoulders", "29.3617021 37.0212766 22.9787234 39.1489362 17.4468085 44.2553191 18.2978723 53.6170213 24.2553191 49.3617021 27.2340426 46.3829787"),
        region("shoulders", "71.0638298 37.0212766 78.2978723 39.5744681 82.5531915 44.6808511 81.7021277 53.6170213 74.893617 48.9361702 72.3404255 45.106383"),

        // Triceps
        region("triceps", "26.8085106 49.787234 17.8723404 55.7446809 14.4680851 72.3404255 16.5957447 81.7021277 21.7021277 63.8297872 26.8085106 55.7446809"),
        region("triceps", "73.6170213 50.212766 82.1276596 55.7446809 85.9574468 73.1914894 83.4042553 82.1276596 77.8723404 62.9787234 73.1914894 55.7446809"),
        region("triceps", "26.8085106 58.2978723 26.8085106 68.5106383 22.9787234 75.3191489 19.1489362 77.4468085 22.5531915 65.5319149"),
        region("triceps", "72.7659574 58.2978723 77.0212766 64.6808511 80.4255319 77.4468085 76.5957447 75.3191489 72.7659574 68.9361702"),

        // Glutes
        region("glutes", "44.6808511 99.5744681 30.212766 108.510638 29.787234 118.723404 31.4893617 125.957447 47.2340426 121.276596 49.3617021 114.893617"),
        region("glutes", "55.3191489 99.1489362 51.0638298 114.468085 52.3404255 120.851064 68.0851064 125.957447 69.787234 119.148936 69.3617021 108.510638"),

        // Hamstrings
        region("hamstrings", "28.9361702 122.12766 31.0638298 129.361702 36.5957447 125.957447 35.3191489 135.319149 34.4680851 150.212766 29.3617021 158.297872 28.9361702 146.808511 27.6595745 141.276596 27.2340426 131.489362"),
        region("hamstrings", "71.4893617 121.702128 69.3617021 128.93617 63.8297872 125.957447 65.5319149 136.595745 66.3829787 150.212766 71.0638298 158.297872 71.4893617 147.659574 72.7659574 142.12766 73.6170213 131.914894"),
        region("hamstrings", "38.7234043 125.531915 44.2553191 145.957447 40.4255319 166.808511 36.1702128 152.765957 37.0212766 135.319149"),
        region("hamstrings", "61.7021277 125.531915 63.4042553 136.170213 64.2553191 153.191489 60 166.808511 56.1702128 146.382979"),

        // Calves (gastrocnemius + soleus)
        region("calves", "29.3617021 160.425532 28.5106383 167.234043 24.6808511 179.574468 23.8297872 192.765957 25.5319149 197.021277 28.5106383 193.191489 29.787234 180 31.9148936 171.06383 31.9148936 166.808511"),
        region("calves", "37.4468085 165.106383 35.3191489 167.659574 33.1914894 171.914894 31.0638298 180.425532 30.212766 191.914894 34.0425532 200 38.7234043 190.638298 39.1489362 168.93617"),
        region("calves", "62.9787234 165.106383 61.2765957 168.510638 61.7021277 190.638298 66.3829787 199.574468 70.6382979 191.914894 68.9361702 179.574468 66.8085106 170.212766"),
        region("calves", "70.6382979 160.425532 72.3404255 168.510638 75.7446809 179.148936 76.5957447 192.765957 74.4680851 196.595745 72.3404255 193.617021 70.6382979 179.574468 68.0851064 168.085106"),
        region("calves", "28.5106383 195.744681 30.212766 195.744681 33.6170213 201.702128 30.6382979 220 28.5106383 213.617021 26.8085106 198.297872"),
        region("calves", "69.787234 195.744681 71.9148936 195.744681 73.6170213 198.297872 71.9148936 213.191489 70.212766 219.574468 67.2340426 202.12766"),
    )
)

// ── Anclas ilustradas de fondo (assets/anclas/, ver README.md) ────────────────────────────
//
// Los cuatro cuerpos están calibrados en `assets/anclas/calibracion.json` (fuente de verdad
// para las herramientas Python). Estos valores son la MISMA calibración, portada a Kotlin
// para proyectar los polígonos de arriba sobre la ilustración en tiempo de composición — no se
// recorta la imagen matemáticamente, se transforma cada punto del polígono al espacio de
// píxeles de la imagen con el mismo mapeo lineal por tramos que usa `mascara_inpaint.py`.
// Si se recalibra el JSON, hay que replicar el cambio aquí a mano.

private data class MuscleOverride(val escalaX: Float? = null, val separacion: Float? = null)

private data class BodyCalibration(
    @DrawableRes val drawableRes: Int,
    val imgWidth: Float,
    val imgHeight: Float,
    val eje: Float,
    val cabeza: Float,
    val entrepierna: Float,
    val rodilla: Float,
    val pies: Float,
    val escalaX: Float = 1f,
    val separacion: Float = 1f,
    val porMusculo: Map<String, MuscleOverride> = emptyMap()
)

// Las cuatro anclas se generaron a 864x1152; calibracion.json está anotado en ese mismo
// espacio de píxeles, así que se usa aquí tal cual — el .webp final puede pesar menos y estar
// reescalado (810x1080), pero conserva exactamente la misma proporción 3:4, así que la
// relación entre estos números y el render sigue siendo válida.
private val CALIB_MASCULINO_FRONTAL = BodyCalibration(
    drawableRes = R.drawable.cuerpo_masculino_frontal,
    imgWidth = 864f, imgHeight = 1152f,
    eje = 432f, cabeza = 32f, entrepierna = 595f, rodilla = 810f, pies = 1130f,
    escalaX = 1.20f, separacion = 1.0f
)
private val CALIB_MASCULINO_DORSAL = BodyCalibration(
    drawableRes = R.drawable.cuerpo_masculino_dorsal,
    imgWidth = 864f, imgHeight = 1152f,
    eje = 432f, cabeza = 25f, entrepierna = 610f, rodilla = 810f, pies = 1120f,
    escalaX = 1.20f, separacion = 1.0f
)
private val CALIB_FEMENINO_FRONTAL = BodyCalibration(
    drawableRes = R.drawable.cuerpo_femenino_frontal,
    imgWidth = 864f, imgHeight = 1152f,
    eje = 432f, cabeza = 42f, entrepierna = 578f, rodilla = 775f, pies = 1085f,
    escalaX = 1.05f, separacion = 1.0f
)
private val CALIB_FEMENINO_DORSAL = BodyCalibration(
    drawableRes = R.drawable.cuerpo_femenino_dorsal,
    imgWidth = 864f, imgHeight = 1152f,
    eje = 432f, cabeza = 35f, entrepierna = 585f, rodilla = 790f, pies = 1075f,
    escalaX = 1.35f, separacion = 0.72f,
    porMusculo = mapOf(
        "back" to MuscleOverride(escalaX = 1.00f, separacion = 1.0f),
        "shoulders" to MuscleOverride(escalaX = 1.00f, separacion = 1.0f),
        "triceps" to MuscleOverride(escalaX = 1.00f, separacion = 1.0f)
    )
)

/** Interpolación lineal por tramos entre 4 puntos, igual a `np.interp` (clampa en los bordes). */
private fun interpPiecewise(y: Float, xs: FloatArray, ys: FloatArray): Float {
    if (y <= xs[0]) return ys[0]
    if (y >= xs[xs.lastIndex]) return ys[ys.lastIndex]
    for (i in 0 until xs.size - 1) {
        if (y <= xs[i + 1]) {
            val t = (y - xs[i]) / (xs[i + 1] - xs[i])
            return ys[i] + t * (ys[i + 1] - ys[i])
        }
    }
    return ys[ys.lastIndex]
}

/** Proyecta un polígono del viewBox 100x[fig.viewHeight] al espacio de píxeles de la imagen. */
private fun projectPolygonToImage(polygon: BodyPolygon, fig: BodyFigure, calib: BodyCalibration): List<Offset> {
    val xsMapa = floatArrayOf(fig.vy0, fig.vyEntrepierna, fig.vyRodilla, fig.vy1)
    val ysImg = floatArrayOf(calib.cabeza, calib.entrepierna, calib.rodilla, calib.pies)

    val override = polygon.muscleId?.let { calib.porMusculo[it] }
    val escalaX = override?.escalaX ?: calib.escalaX
    val separacion = override?.separacion ?: calib.separacion

    val k = ((calib.rodilla - calib.entrepierna) / (fig.vyRodilla - fig.vyEntrepierna)) * escalaX
    val cxMapa = (fig.vx0 + fig.vx1) / 2f
    val cxPol = polygon.points.sumOf { it.x.toDouble() }.toFloat() / polygon.points.size
    val cxImg = calib.eje + (cxPol - cxMapa) * k * separacion

    return polygon.points.map { p ->
        Offset(cxImg + (p.x - cxPol) * k, interpPiecewise(p.y, xsMapa, ysImg))
    }
}

private fun pointInPolygon(point: Offset, polygon: List<Offset>): Boolean {
    var inside = false
    var j = polygon.size - 1
    for (i in polygon.indices) {
        val a = polygon[i]
        val b = polygon[j]
        if ((a.y > point.y) != (b.y > point.y) &&
            point.x < (b.x - a.x) * (point.y - a.y) / (b.y - a.y) + a.x
        ) {
            inside = !inside
        }
        j = i
    }
    return inside
}

private fun gradientColors(status: MuscleStatus?): Pair<Color, Color> = when (status) {
    MuscleStatus.TODAY      -> Color(0xFF9498F7) to Color(0xFF5457D6)
    MuscleStatus.READY      -> Color(0xFF6EE6B8) to Color(0xFF26B384)
    MuscleStatus.RECOVERING -> Color(0xFFFDD670) to Color(0xFFE0A512)
    MuscleStatus.FATIGUED   -> Color(0xFFFB9C9C) to Color(0xFFDD5555)
    null                    -> Color(0xFF454A60) to Color(0xFF1E2029)
}

// Mirrors the SVG source's objectBoundingBox radial gradient (cx 30%, cy 20%, r 90%),
// computed per polygon so each muscle piece gets its own light sheen like the original.
private fun polygonBrush(pxPoints: List<Offset>, hi: Color, lo: Color): Brush {
    var minX = Float.MAX_VALUE
    var maxX = -Float.MAX_VALUE
    var minY = Float.MAX_VALUE
    var maxY = -Float.MAX_VALUE
    for (p in pxPoints) {
        if (p.x < minX) minX = p.x
        if (p.x > maxX) maxX = p.x
        if (p.y < minY) minY = p.y
        if (p.y > maxY) maxY = p.y
    }
    val w = maxX - minX
    val h = maxY - minY
    val radius = maxOf(maxOf(w, h), 1f) * 0.9f
    return Brush.radialGradient(
        colors = listOf(hi, lo),
        center = Offset(minX + w * 0.3f, minY + h * 0.2f),
        radius = radius
    )
}

// Con la ilustración detrás, un relleno opaco taparía el arte por completo — el brillo pasa a
// ser un lavado translúcido que dibuja el calor por encima, no una silueta plana. "Sin dato"
// casi no se nota (para que se lea como "aún no hay info", no como una región apagada más),
// y TODAY usa el mismo rango pero modulado por el pulso de arriba.
private const val WASH_SIN_DATO = 0.12f
private const val WASH_ESTADO = 0.58f

@Composable
private fun BodyFigureCanvas(
    figure: BodyFigure,
    heightDp: Dp,
    muscleGroups: Map<String, MuscleGroup>,
    onMuscleSelected: (MuscleGroup) -> Unit,
    calibracion: BodyCalibration
) {
    // La caja del composable sigue la proporción real de la ilustración (3:4), no la del
    // viewBox del SVG original (más angosto): si no, el cuerpo se estira al llenar el marco.
    val widthDp = heightDp * (calibracion.imgWidth / calibracion.imgHeight)

    // El grupo entrenado hoy (TODAY) respira: un pulso sutil de intensidad, no de tamaño,
    // para no desalinear el polígono con el punto de tap. READY/RECOVERING/FATIGUED se
    // quedan estáticos como antes — el pulso es la señal de "esto es lo que trabajaste hoy".
    val todayTransition = rememberInfiniteTransition(label = "todayMusclePulse")
    val todayPulse by todayTransition.animateFloat(
        initialValue = 0.72f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "todayPulseAlpha"
    )

    // Los polígonos ya proyectados al espacio de píxeles de la imagen (no cambian entre
    // recomposiciones si la calibración es la misma), listos para reusarse en el tap y el draw.
    val projected = remember(figure, calibracion) {
        figure.polygons.map { it to projectPolygonToImage(it, figure, calibracion) }
    }

    Box(modifier = Modifier.height(heightDp).width(widthDp)) {
        Image(
            painter = painterResource(calibracion.drawableRes),
            contentDescription = null,
            modifier = Modifier.matchParentSize(),
            contentScale = ContentScale.FillBounds
        )
        Canvas(
            modifier = Modifier
                .matchParentSize()
                .pointerInput(figure, calibracion) {
                    detectTapGestures { tap ->
                        val scale = size.height / calibracion.imgHeight
                        val local = Offset(tap.x / scale, tap.y / scale)
                        val hitId = projected.firstOrNull { (polygon, pts) ->
                            polygon.muscleId != null && pointInPolygon(local, pts)
                        }?.first?.muscleId
                        hitId?.let { muscleGroups[it]?.let(onMuscleSelected) }
                    }
                }
        ) {
            val scale = size.height / calibracion.imgHeight
            projected.forEach { (polygon, imgPoints) ->
                // Las regiones sin músculo (cabeza, antebrazos, huecos de encuadre…) no se
                // pintan: es exactamente lo que deja ver la ilustración detrás sin taparla.
                val muscleId = polygon.muscleId ?: return@forEach
                val status = muscleGroups[muscleId]?.status
                val pxPoints = imgPoints.map { Offset(it.x * scale, it.y * scale) }
                val (hi, lo) = gradientColors(status)
                val path = Path().apply {
                    moveTo(pxPoints[0].x, pxPoints[0].y)
                    for (i in 1 until pxPoints.size) lineTo(pxPoints[i].x, pxPoints[i].y)
                    close()
                }
                val alpha = when (status) {
                    MuscleStatus.TODAY -> WASH_ESTADO * todayPulse
                    null -> WASH_SIN_DATO
                    else -> WASH_ESTADO
                }
                drawPath(path, brush = polygonBrush(pxPoints, hi, lo), alpha = alpha)
            }
        }
    }
}

@Composable
fun FrontBodyFigure(
    heightDp: Dp,
    muscleGroups: Map<String, MuscleGroup>,
    onMuscleSelected: (MuscleGroup) -> Unit,
    isMale: Boolean = true
) {
    BodyFigureCanvas(
        figure = frontBodyFigure,
        heightDp = heightDp,
        muscleGroups = muscleGroups,
        onMuscleSelected = onMuscleSelected,
        calibracion = if (isMale) CALIB_MASCULINO_FRONTAL else CALIB_FEMENINO_FRONTAL
    )
}

@Composable
fun BackBodyFigure(
    heightDp: Dp,
    muscleGroups: Map<String, MuscleGroup>,
    onMuscleSelected: (MuscleGroup) -> Unit,
    isMale: Boolean = true
) {
    BodyFigureCanvas(
        figure = backBodyFigure,
        heightDp = heightDp,
        muscleGroups = muscleGroups,
        onMuscleSelected = onMuscleSelected,
        calibracion = if (isMale) CALIB_MASCULINO_DORSAL else CALIB_FEMENINO_DORSAL
    )
}
