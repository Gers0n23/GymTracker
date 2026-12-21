package com.gcordero.gymtracker.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import kotlin.math.hypot
import kotlin.math.min

// Muscle polygon coordinates below are sourced from react-body-highlighter
// (c) 2020 GV79, MIT License — https://github.com/giavinh79/react-body-highlighter
// Retain this notice per the license's terms if this data is copied elsewhere.
//
// Excepciones escritas a mano para esta app, marcadas una por una más abajo:
//   · la espalda baja se separó de la espalda alta en su propia región `lumbar`
//   · los abductores (cadera lateral) no existían en el original y se dibujaron aquí
//   · el corazón del pecho es un acceso a Cardio, no un músculo

/** Cara del cuerpo que se está mostrando. */
enum class BodySide { FRONT, BACK }

/**
 * Cómo se pinta una región encendida. `glowOf` devuelve `null` para apagarla: esa región
 * queda en grafito y deja de responder al toque.
 *
 * [mid] es una parada intermedia opcional del degradado. Sin ella el relleno es el mismo
 * de dos paradas que usa el mapa de recuperación del Dashboard; con ella se consigue la
 * caída crema → naranja → cobre de la brasa.
 */
data class MuscleGlow(
    val hi: Color,
    val lo: Color,
    val mid: Color? = null,
    /**
     * Filo de la pieza. Por defecto es un realce claro derivado de [hi], que es como separa
     * sus regiones el mapa de recuperación. La brasa lo quiere al revés: en la ilustración de
     * referencia la luz está dentro del músculo y lo que separa una pieza de la siguiente es
     * una sombra: con filo claro el conjunto se lee como calcomanías recortadas.
     */
    val outline: Color? = null,
    /** Halo de luz que sangra fuera del contorno. */
    val bloom: Boolean = false,
    /** Estrías internas — es lo que hace que se lea como fibra y no como una mancha. */
    val fibers: Boolean = false,
    /** Latido de intensidad (no de tamaño: mover el polígono lo desalinea del toque). */
    val pulse: Boolean = false
)

/** Color del cuerpo en reposo: relleno de las regiones apagadas y de las no rastreadas. */
data class BodyRestStyle(
    val hi: Color = Color(0xFF454A60),
    val lo: Color = Color(0xFF1E2029),
    val outline: Color = Color(0xFF5C6478)
)

/**
 * Paleta "brasa" del hero de onboarding: cuerpo de grafito casi negro y músculo ardiendo.
 * El estado de reposo ya está encendido —los grupos con ejercicios se ven vivos— y el
 * toque lo aviva, en vez de encender algo que estaba apagado.
 */
object Ember {
    val Rest = BodyRestStyle(
        hi = Color(0xFF23262E),
        lo = Color(0xFF0C0D11),
        outline = Color(0xFF3A404E)
    )

    private val Hi = Color(0xFFFFC072)
    private val Mid = Color(0xFFF4600C)
    private val Lo = Color(0xFF6E1703)

    private val HiFlare = Color(0xFFFFE0AE)
    private val MidFlare = Color(0xFFFF7C1E)
    private val LoFlare = Color(0xFF95270A)

    private val Seam = Color(0xFF2E0C03)

    // Cardio no es un músculo y no debe leerse como uno: si el corazón arde del mismo ámbar
    // que el pectoral se confunde con el fondo del pecho. Va en rojo, que además es el color
    // que todo el mundo espera de un corazón.
    private val HeartHi = Color(0xFFFFB3A2)
    private val HeartMid = Color(0xFFF01B12)
    private val HeartLo = Color(0xFF6B0703)
    private val HeartSeam = Color(0xFF350402)

    fun glow(pressed: Boolean = false): MuscleGlow =
        if (pressed) MuscleGlow(HiFlare, LoFlare, MidFlare, Seam, bloom = true, fibers = true)
        else MuscleGlow(Hi, Lo, Mid, Seam, bloom = true, fibers = true)

    /** Brasa del corazón: rojo, con latido y sin estrías — no es fibra muscular. */
    fun heartGlow(pressed: Boolean = false): MuscleGlow =
        MuscleGlow(
            hi = if (pressed) Color(0xFFFFD7CC) else HeartHi,
            lo = HeartLo,
            mid = if (pressed) Color(0xFFFF3B2A) else HeartMid,
            outline = HeartSeam,
            bloom = true,
            pulse = true
        )
}

/**
 * Paleta del mapa de recuperación del Dashboard.
 *
 * Comparte cuerpo con [Ember] —el mismo grafito, el mismo filo de sombra, las mismas estrías—
 * y sólo cambia el color de la luz según el estado del músculo. Antes el Dashboard usaba el
 * `BodyRestStyle` por defecto (gris azulado) mientras "Explorar" usaba grafito, así que la
 * misma silueta parecía dos ilustraciones distintas hechas por dos personas.
 *
 * Lo que sí debe diferir es el significado del color: aquí informa recuperación (verde/ámbar/
 * rojo), en Explorar informa "este programa trabaja esto" (brasa). Un cuerpo, dos lecturas.
 */
object Recovery {
    /** El mismo cuerpo en reposo que la brasa: es la misma persona en las dos pantallas. */
    val Rest = Ember.Rest

    private val Seam = Color(0xFF14161C)

    private fun scale(hi: Color, mid: Color, lo: Color, pressed: Boolean, pulse: Boolean = false) =
        MuscleGlow(
            hi = if (pressed) hi.copy(alpha = 1f) else hi,
            lo = lo,
            mid = mid,
            outline = Seam,
            bloom = true,
            fibers = true,
            pulse = pulse
        )

    /** Entrenado hoy: indigo, el color de "ahora" en toda la app. Late. */
    fun today(pressed: Boolean = false) =
        scale(Color(0xFFB6B9FF), Color(0xFF6366F1), Color(0xFF23268C), pressed, pulse = true)

    /** Recuperado y listo para entrenar. */
    fun ready(pressed: Boolean = false) =
        scale(Color(0xFF8FF2CE), Color(0xFF34D399), Color(0xFF0B5741), pressed)

    /** En recuperación. */
    fun recovering(pressed: Boolean = false) =
        scale(Color(0xFFFFE29A), Color(0xFFFBBF24), Color(0xFF6B4A02), pressed)

    /** Fatigado. Rojo suave: es información sobre el cuerpo, no una alarma. */
    fun fatigued(pressed: Boolean = false) =
        scale(Color(0xFFFFB4B4), Color(0xFFF87171), Color(0xFF6B1F1F), pressed)
}

/** Región especial: no es un músculo, es el acceso a Cardio dibujado sobre el esternón. */
const val CARDIO_REGION_ID = "cardio"

// ── Geometría ─────────────────────────────────────────────────────────────────────────────

private data class BodyPolygon(val muscleId: String?, val points: List<Offset>)

private data class BodyFigureData(
    val viewWidth: Float,
    val viewHeight: Float,
    val polygons: List<BodyPolygon>,
    /** Centro del corazón en coordenadas de la figura; solo la vista frontal lo tiene. */
    val heartCenter: Offset? = null
)

private fun points(raw: String): List<Offset> =
    raw.trim().split(Regex("\\s+")).map { it.toFloat() }.chunked(2).map { Offset(it[0], it[1]) }

private fun region(muscleId: String?, raw: String) = BodyPolygon(muscleId, points(raw))

// Abductores: cuña de la cadera lateral (glúteo medio / tensor de la fascia lata). No viene
// del original — allí ese punto es piel sin región, y el hueco entre los muslos que el
// original llama "abductors" es en realidad la cara interna, o sea los aductores, el músculo
// opuesto (ver la advertencia en Muscle.kt). Se dibujan después de cuádriceps y glúteos para
// quedar por encima de ellos tanto al pintar como al recibir el toque, y se quedan en la
// cadera sin bajar por el muslo: cada unidad que invaden es un toque de cuádriceps perdido.
//
// Los dos lados van escritos enteros en vez de espejar el izquierdo en código porque
// `herramientas/mascara_muscular.py` obtiene la geometría leyendo las llamadas a `region(...)`
// de este archivo con una expresión regular; un polígono construido en tiempo de ejecución
// sería invisible para el pipeline de assets y el músculo saldría sin máscara.

private val frontBodyFigure = BodyFigureData(
    viewWidth = 100f,
    viewHeight = 200f,
    heartCenter = Offset(50f, 49f),
    polygons = listOf(
        // Filler regions: head, neck, forearms/hands, adductors, knees — not tracked, always neutral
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

        // Abductores (añadido, ver arriba) — al final para quedar sobre el cuádriceps
        region("abductors", "28.5 95.0  32.0 97.5  31.2 104.0  29.8 110.0  27.6 113.5  25.8 108.0  26.2 100.0"),
        region("abductors", "71.5 95.0  68.0 97.5  68.8 104.0  70.2 110.0  72.4 113.5  74.2 108.0  73.8 100.0")
    )
)

private val backBodyFigure = BodyFigureData(
    viewWidth = 100f,
    viewHeight = 220f,
    polygons = listOf(
        // Filler regions: head, forearms/hands, adductors, knees — not tracked, always neutral
        region(null, "50.6382979 0 45.9574468 0.85106383 40.8510638 5.53191489 40.4255319 12.7659574 45.106383 20 55.7446809 20 59.1489362 13.6170213 59.5744681 4.68085106 55.7446809 1.27659574"),
        region(null, "86.3829787 75.7446809 91.0638298 83.4042553 93.1914894 94.0425532 100 106.382979 96.1702128 104.255319 88.0851064 89.3617021 84.2553191 83.8297872"),
        region(null, "13.6170213 75.7446809 8.93617021 83.8297872 6.80851064 93.6170213 0 106.382979 3.82978723 104.255319 12.3404255 88.5106383 15.7446809 82.9787234"),
        region(null, "81.2765957 79.5744681 77.4468085 77.8723404 79.1489362 84.6808511 91.0638298 103.829787 93.1914894 108.93617 94.4680851 104.680851"),
        region(null, "18.7234043 79.5744681 22.1276596 77.8723404 20.8510638 84.2553191 9.36170213 102.978723 6.80851064 108.510638 5.10638298 104.680851"),
        region(null, "34.4680851 153.191489 31.0638298 159.148936 33.6170213 166.382979 37.4468085 162.553191"),
        region(null, "66.3829787 153.617021 62.9787234 162.978723 66.8085106 166.382979 69.3617021 159.148936"),
        region(null, "48.0851064 122.978723 44.6808511 122.978723 41.2765957 125.531915 45.106383 144.255319 48.5106383 135.744681 48.9361702 129.361702"),
        region(null, "51.9148936 122.553191 55.7446809 123.404255 59.1489362 125.957447 54.893617 144.255319 51.9148936 136.170213 51.0638298 129.361702"),

        // Espalda (trapecio + dorsal ancho)
        region("back", "44.6808511 21.7021277 47.6595745 21.7021277 47.2340426 38.2978723 47.6595745 64.6808511 38.2978723 53.1914894 35.3191489 40.8510638 31.0638298 36.5957447 39.1489362 33.1914894 43.8297872 27.2340426"),
        region("back", "52.3404255 21.7021277 55.7446809 21.7021277 56.5957447 27.2340426 60.8510638 32.7659574 68.9361702 36.5957447 64.6808511 40.4255319 61.7021277 53.1914894 52.3404255 64.6808511 53.1914894 38.2978723"),
        region("back", "31.0638298 38.7234043 28.0851064 48.9361702 28.5106383 55.3191489 34.0425532 75.3191489 47.2340426 71.0638298 47.2340426 66.3829787 36.5957447 54.0425532 33.6170213 41.2765957"),
        region("back", "68.9361702 38.7234043 71.9148936 49.3617021 71.4893617 56.1702128 65.9574468 75.3191489 52.7659574 71.0638298 52.7659574 66.3829787 63.4042553 54.4680851 66.3829787 41.7021277"),

        // Lumbar: en el original estos dos polígonos eran parte de "back". Se separan porque
        // la app tiene ejercicios de lumbar propios y entrenar erectores no es entrenar dorsal.
        region("lumbar", "47.6595745 72.7659574 34.4680851 77.0212766 35.3191489 83.4042553 49.3617021 102.12766 46.8085106 82.9787234"),
        region("lumbar", "52.3404255 72.7659574 65.5319149 77.0212766 64.6808511 83.4042553 50.6382979 102.12766 53.1914894 83.8297872"),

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

        // Abductores (añadido, ver arriba) — al final para quedar sobre el glúteo
        region("abductors", "30.0 100.5  32.6 104.0  31.6 110.0  30.6 117.0  28.2 118.5  26.6 112.0  27.4 104.0"),
        region("abductors", "70.0 100.5  67.4 104.0  68.4 110.0  69.4 117.0  71.8 118.5  73.4 112.0  72.6 104.0")
    )
)

private fun figureOf(side: BodySide) = when (side) {
    BodySide.FRONT -> frontBodyFigure
    BodySide.BACK -> backBodyFigure
}

/** Semiancho del corazón en unidades de la figura. El alto sale de la propia curva. */
private const val HEART_HALF_WIDTH = 6.2f

/** Radio de toque del corazón: más generoso que el dibujo, porque es pequeño. */
private const val HEART_TAP_RADIUS = 9.5f

private fun heartPath(center: Offset, scale: Float): Path {
    val hw = HEART_HALF_WIDTH * scale
    val cx = center.x * scale
    val cy = center.y * scale
    val top = cy - hw * 0.45f
    val bottom = cy + hw * 1.15f
    return Path().apply {
        moveTo(cx, bottom)
        cubicTo(cx - hw * 1.5f, cy - hw * 0.1f, cx - hw * 0.95f, top - hw * 0.6f, cx, top)
        cubicTo(cx + hw * 0.95f, top - hw * 0.6f, cx + hw * 1.5f, cy - hw * 0.1f, cx, bottom)
        close()
    }
}

// ── Trazado ───────────────────────────────────────────────────────────────────────────────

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

/** Distancia del punto al borde del polígono — para la tolerancia del toque. */
private fun distanceToPolygon(point: Offset, polygon: List<Offset>): Float {
    var best = Float.MAX_VALUE
    var j = polygon.size - 1
    for (i in polygon.indices) {
        val a = polygon[i]
        val b = polygon[j]
        val dx = b.x - a.x
        val dy = b.y - a.y
        val lenSq = dx * dx + dy * dy
        val t = if (lenSq <= 0f) 0f
        else (((point.x - a.x) * dx + (point.y - a.y) * dy) / lenSq).coerceIn(0f, 1f)
        val d = hypot(point.x - (a.x + t * dx), point.y - (a.y + t * dy))
        if (d < best) best = d
        j = i
    }
    return best
}

// Los polígonos de react-body-highlighter son cadenas de segmentos rectos: dibujados tal cual
// se ven como recortes de papel con esquinas en punta. Cada vértice se reemplaza por una curva
// cuadrática que usa el propio vértice como punto de control, con el radio recortado a un
// tercio del lado más corto que llega a esa esquina para que las piezas angostas (bíceps,
// gemelos, oblicuos) se suavicen sin deformarse.
private const val CORNER_RADIUS_VB = 2.4f
private const val OUTLINE_WIDTH_VB = 0.75f

/** Separación de las estrías, en unidades de la figura. */
private const val FIBER_STEP_VB = 1.9f

/** Tolerancia del toque, en unidades de la figura: sin esto quedan zonas muertas entre piezas. */
private const val TAP_TOLERANCE_VB = 3.2f

private fun roundedPath(points: List<Offset>, radius: Float): Path {
    val path = Path()
    val n = points.size
    if (n < 3) {
        if (n > 0) {
            path.moveTo(points[0].x, points[0].y)
            for (i in 1 until n) path.lineTo(points[i].x, points[i].y)
            path.close()
        }
        return path
    }
    var started = false
    for (i in 0 until n) {
        val prev = points[(i - 1 + n) % n]
        val curr = points[i]
        val next = points[(i + 1) % n]

        val inX = curr.x - prev.x
        val inY = curr.y - prev.y
        val outX = next.x - curr.x
        val outY = next.y - curr.y
        val lenIn = hypot(inX, inY)
        val lenOut = hypot(outX, outY)

        // Vértices duplicados o lados degenerados: se pasa recto por el punto, sin curva.
        if (lenIn < 0.01f || lenOut < 0.01f) {
            if (started) path.lineTo(curr.x, curr.y) else { path.moveTo(curr.x, curr.y); started = true }
            continue
        }

        val r = min(radius, min(lenIn, lenOut) / 3f)
        val startX = curr.x - inX / lenIn * r
        val startY = curr.y - inY / lenIn * r
        val endX = curr.x + outX / lenOut * r
        val endY = curr.y + outY / lenOut * r

        if (started) path.lineTo(startX, startY) else { path.moveTo(startX, startY); started = true }
        path.quadraticBezierTo(curr.x, curr.y, endX, endY)
    }
    path.close()
    return path
}

// Mirrors the SVG source's objectBoundingBox radial gradient (cx 30%, cy 20%, r 90%),
// computed per polygon so each muscle piece gets its own light sheen like the original.
private fun polygonBrush(bounds: Bounds, glow: MuscleGlow?, rest: BodyRestStyle): Brush {
    val radius = maxOf(maxOf(bounds.w, bounds.h), 1f) * 0.9f
    val center = Offset(bounds.minX + bounds.w * 0.3f, bounds.minY + bounds.h * 0.2f)
    val stops: List<Pair<Float, Color>> = when {
        glow == null -> listOf(0f to rest.hi, 1f to rest.lo)
        glow.mid == null -> listOf(0f to glow.hi, 1f to glow.lo)
        // Tres paradas: el claro queda reducido a un núcleo pequeño y la mayor parte de la
        // pieza es el tono medio. Con el claro extendido la brasa se aguaba a naranja pastel.
        else -> listOf(0f to glow.hi, 0.28f to glow.mid, 1f to glow.lo)
    }
    return Brush.radialGradient(colorStops = stops.toTypedArray(), center = center, radius = radius)
}

private data class Bounds(val minX: Float, val minY: Float, val maxX: Float, val maxY: Float) {
    val w get() = maxX - minX
    val h get() = maxY - minY
}

private fun boundsOf(points: List<Offset>): Bounds {
    var minX = Float.MAX_VALUE
    var maxX = -Float.MAX_VALUE
    var minY = Float.MAX_VALUE
    var maxY = -Float.MAX_VALUE
    for (p in points) {
        if (p.x < minX) minX = p.x
        if (p.x > maxX) maxX = p.x
        if (p.y < minY) minY = p.y
        if (p.y > maxY) maxY = p.y
    }
    return Bounds(minX, minY, maxX, maxY)
}

/**
 * Estrías paralelas al eje largo de la pieza, recortadas a su silueta. Es la capa que más
 * aporta al parecido con la ilustración: sin ella el músculo encendido es una mancha.
 */
private fun DrawScope.drawFibers(path: Path, bounds: Bounds, color: Color, step: Float, width: Float) {
    clipPath(path) {
        if (bounds.w >= bounds.h) {
            var y = bounds.minY + step * 0.5f
            while (y < bounds.maxY) {
                drawLine(color, Offset(bounds.minX, y), Offset(bounds.maxX, y), width)
                y += step
            }
        } else {
            var x = bounds.minX + step * 0.5f
            while (x < bounds.maxX) {
                drawLine(color, Offset(x, bounds.minY), Offset(x, bounds.maxY), width)
                x += step
            }
        }
    }
}

/** Halo: trazos anchos y muy tenues por debajo del relleno, de fuera hacia dentro. */
private fun DrawScope.drawBloom(path: Path, color: Color, scale: Float, alpha: Float) {
    val passes = listOf(7.5f to 0.05f, 4.5f to 0.08f, 2.5f to 0.13f)
    passes.forEach { (widthVb, a) ->
        drawPath(
            path,
            color = color,
            alpha = a * alpha,
            style = Stroke(width = widthVb * scale, join = StrokeJoin.Round)
        )
    }
}

// ── Composable ────────────────────────────────────────────────────────────────────────────

/**
 * Figura corporal tocable. El tamaño lo decide el llamador por [modifier]: con
 * `Modifier.fillMaxWidth()` se ajusta al ancho de la pantalla y crece a lo alto, con
 * `Modifier.height(x)` al revés. La proporción se respeta siempre y el dibujo se centra.
 *
 * [glowOf] decide región por región: devolver `null` la deja apagada y no tocable, que es
 * como se marcan los grupos sin ejercicios. Recibe si esa región está presionada para poder
 * avivarla — el componente no cambia colores por su cuenta.
 *
 * [showCardio] dibuja el corazón sobre el esternón (solo tiene sentido de frente) y lo trata
 * como una región más, con id [CARDIO_REGION_ID].
 */
@Composable
fun BodyFigure(
    side: BodySide,
    glowOf: (muscleId: String, pressed: Boolean) -> MuscleGlow?,
    modifier: Modifier = Modifier,
    restStyle: BodyRestStyle = BodyRestStyle(),
    showCardio: Boolean = false,
    onRegionSelected: (String) -> Unit = {}
) {
    val figure = figureOf(side)
    var pressedId by remember(side) { mutableStateOf<String?>(null) }

    // El latido es de intensidad, no de tamaño: mover el polígono lo desalinearía del toque.
    val pulseTransition = rememberInfiniteTransition(label = "bodyFigurePulse")
    val pulse by pulseTransition.animateFloat(
        initialValue = 0.78f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "bodyFigurePulseAlpha"
    )

    // Regiones tocables: las que `glowOf` enciende, más el corazón si se está mostrando.
    val hitRegions: List<BodyPolygon> = remember(figure) { figure.polygons.reversed() }

    Canvas(
        modifier = modifier
            .aspectRatio(figure.viewWidth / figure.viewHeight)
            .pointerInput(figure, showCardio) {
                detectTapGestures(
                    onPress = { offset ->
                        val hit = hitTest(offset, figure, size.width.toFloat(), size.height.toFloat(), showCardio, hitRegions, glowOf)
                        pressedId = hit
                        tryAwaitRelease()
                        pressedId = null
                    },
                    onTap = { offset ->
                        hitTest(offset, figure, size.width.toFloat(), size.height.toFloat(), showCardio, hitRegions, glowOf)
                            ?.let(onRegionSelected)
                    }
                )
            }
    ) {
        val scale = min(size.width / figure.viewWidth, size.height / figure.viewHeight)
        val drawW = figure.viewWidth * scale
        val drawH = figure.viewHeight * scale
        val cornerRadius = CORNER_RADIUS_VB * scale
        val outlineWidth = (OUTLINE_WIDTH_VB * scale).coerceAtLeast(1f)

        translate(left = (size.width - drawW) / 2f, top = (size.height - drawH) / 2f) {
            figure.polygons.forEach { polygon ->
                val glow = polygon.muscleId?.let { glowOf(it, it == pressedId) }
                val pxPoints = polygon.points.map { Offset(it.x * scale, it.y * scale) }
                val bounds = boundsOf(pxPoints)
                val path = roundedPath(pxPoints, cornerRadius)
                val alpha = if (glow?.pulse == true) pulse else 1f

                if (glow?.bloom == true) drawBloom(path, glow.mid ?: glow.hi, scale, alpha)
                drawPath(path, brush = polygonBrush(bounds, glow, restStyle), alpha = alpha)
                if (glow?.fibers == true) {
                    drawFibers(
                        path = path,
                        bounds = bounds,
                        color = glow.lo.copy(alpha = 0.42f * alpha),
                        step = FIBER_STEP_VB * scale,
                        width = (0.55f * scale).coerceAtLeast(0.8f)
                    )
                }
                drawPath(
                    path,
                    color = when {
                        glow == null -> restStyle.outline
                        glow.outline != null -> glow.outline
                        else -> lerp(glow.hi, Color.White, 0.42f)
                    },
                    alpha = alpha * when {
                        glow == null -> 0.55f
                        glow.outline != null -> 0.9f
                        else -> 0.8f
                    },
                    style = Stroke(
                        width = if (glow?.outline != null) outlineWidth * 1.6f else outlineWidth,
                        join = StrokeJoin.Round
                    )
                )
            }

            if (showCardio && figure.heartCenter != null) {
                val glow = glowOf(CARDIO_REGION_ID, CARDIO_REGION_ID == pressedId)
                if (glow != null) {
                    val path = heartPath(figure.heartCenter, scale)
                    val alpha = if (glow.pulse) pulse else 1f
                    if (glow.bloom) drawBloom(path, glow.mid ?: glow.hi, scale, alpha)
                    drawPath(
                        path,
                        brush = polygonBrush(boundsOf(listOf(
                            Offset((figure.heartCenter.x - HEART_HALF_WIDTH * 1.5f) * scale, (figure.heartCenter.y - HEART_HALF_WIDTH) * scale),
                            Offset((figure.heartCenter.x + HEART_HALF_WIDTH * 1.5f) * scale, (figure.heartCenter.y + HEART_HALF_WIDTH * 1.2f) * scale)
                        )), glow, restStyle),
                        alpha = alpha
                    )
                    drawPath(
                        path,
                        color = glow.outline ?: lerp(glow.hi, Color.White, 0.5f),
                        alpha = alpha * 0.85f,
                        style = Stroke(width = outlineWidth * 1.6f, join = StrokeJoin.Round)
                    )
                }
            }
        }
    }
}

/**
 * Devuelve el id de la región tocada, o null. El corazón se prueba primero porque se dibuja
 * encima del pectoral, y los polígonos en orden inverso al de pintado para que la pieza de
 * arriba gane. Si el toque no cae dentro de nada, se acepta la región encendida más cercana
 * dentro de [TAP_TOLERANCE_VB]: sin eso las juntas entre piezas son zonas muertas.
 */
private fun hitTest(
    tap: Offset,
    figure: BodyFigureData,
    canvasW: Float,
    canvasH: Float,
    showCardio: Boolean,
    reversedPolygons: List<BodyPolygon>,
    glowOf: (String, Boolean) -> MuscleGlow?
): String? {
    val scale = min(canvasW / figure.viewWidth, canvasH / figure.viewHeight)
    if (scale <= 0f) return null
    val offsetX = (canvasW - figure.viewWidth * scale) / 2f
    val offsetY = (canvasH - figure.viewHeight * scale) / 2f
    val local = Offset((tap.x - offsetX) / scale, (tap.y - offsetY) / scale)

    if (showCardio && figure.heartCenter != null && glowOf(CARDIO_REGION_ID, false) != null) {
        if ((local - figure.heartCenter).getDistance() <= HEART_TAP_RADIUS) return CARDIO_REGION_ID
    }

    reversedPolygons.forEach { polygon ->
        val id = polygon.muscleId ?: return@forEach
        if (glowOf(id, false) == null) return@forEach
        if (pointInPolygon(local, polygon.points)) return id
    }

    var bestId: String? = null
    var bestDistance = TAP_TOLERANCE_VB
    reversedPolygons.forEach { polygon ->
        val id = polygon.muscleId ?: return@forEach
        if (glowOf(id, false) == null) return@forEach
        val d = distanceToPolygon(local, polygon.points)
        if (d < bestDistance) {
            bestDistance = d
            bestId = id
        }
    }
    return bestId
}
