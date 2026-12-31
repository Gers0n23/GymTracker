package com.gcordero.gymtracker.ui.design

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.gcordero.gymtracker.R

/**
 * Tres familias, cada una con un trabajo:
 *
 *  - **Barlow Condensed**: lo que se lee de lejos. Nombre del ejercicio, cifra principal de
 *    una pantalla (peso, reps, kcal), título de pantalla.
 *  - **JetBrains Mono**: lo que se compara. Tablas de series, "la vez anterior", grillas de
 *    datos, cronómetro. Cifras de ancho fijo para que las columnas se alineen.
 *  - **Sistema (Roboto)**: lo que se lee de corrido. Frases, etiquetas, botones.
 *
 * Regla para no volver a la app de 23 tamaños: una pantalla migrada no escribe `fontSize`.
 * Usa uno de estos estilos y, si hace falta, cambia solo el color.
 * Nada baja de 13 sp: en el gym el teléfono se lee a un brazo de distancia.
 */
val BarlowCondensed = FontFamily(
    Font(R.font.barlow_condensed_semibold, FontWeight.SemiBold),
    Font(R.font.barlow_condensed_bold, FontWeight.Bold)
)

val JetBrainsMono = FontFamily(
    Font(R.font.jetbrains_mono_medium, FontWeight.Medium),
    Font(R.font.jetbrains_mono_bold, FontWeight.Bold)
)

private const val TABULAR = "tnum"

object BrasaType {

    // ── Barlow Condensed: se lee de lejos ───────────────────────────────────────
    /** Cifra héroe: el peso en el stepper de la sesión, el peso corporal en "Tú". */
    val hero = TextStyle(
        fontFamily = BarlowCondensed, fontWeight = FontWeight.Bold,
        fontSize = 64.sp, lineHeight = 64.sp, fontFeatureSettings = TABULAR
    )

    /** Cifra de un stepper compacto o de un bloque destacado. */
    val number = TextStyle(
        fontFamily = BarlowCondensed, fontWeight = FontWeight.Bold,
        fontSize = 44.sp, lineHeight = 46.sp, fontFeatureSettings = TABULAR
    )

    /** Título de pantalla ("Músculos", "Hola, Ger"). */
    val screenTitle = TextStyle(
        fontFamily = BarlowCondensed, fontWeight = FontWeight.Bold,
        fontSize = 34.sp, lineHeight = 36.sp
    )

    /**
     * Nombre del ejercicio o de la rutina de hoy. Pensado para ir en mayúsculas con
     * `text.uppercase()`: la condensada en mayúsculas es lo que da el carácter de Brasa.
     */
    val headline = TextStyle(
        fontFamily = BarlowCondensed, fontWeight = FontWeight.Bold,
        fontSize = 30.sp, lineHeight = 31.sp, letterSpacing = 0.2.sp
    )

    // ── Sistema: se lee de corrido ──────────────────────────────────────────────
    /** Título de un bloque ("Recuperación", "Metas diarias"). */
    val blockTitle = TextStyle(
        fontWeight = FontWeight.SemiBold, fontSize = 17.sp, lineHeight = 22.sp
    )

    val body = TextStyle(
        fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 23.sp
    )

    val bodySmall = TextStyle(
        fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp
    )

    /** Etiqueta sobre un dato ("Peso · kg", "Esta semana"). El mínimo de la app. */
    val label = TextStyle(
        fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 17.sp
    )

    /** Texto de botón. En frase normal, nunca en mayúsculas. */
    val button = TextStyle(
        fontWeight = FontWeight.Bold, fontSize = 17.sp, lineHeight = 20.sp
    )

    // ── JetBrains Mono: se compara ──────────────────────────────────────────────
    /** Valor de una celda de la grilla de datos ("8.420", "+3,1 %"). */
    val dataLarge = TextStyle(
        fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold,
        fontSize = 24.sp, lineHeight = 28.sp, fontFeatureSettings = TABULAR
    )

    /** Celda de tabla y comparaciones ("24×10", "34,7 kg"). */
    val data = TextStyle(
        fontFamily = JetBrainsMono, fontWeight = FontWeight.Medium,
        fontSize = 14.sp, lineHeight = 19.sp, fontFeatureSettings = TABULAR
    )

    /** Cronómetro de la barra superior de la sesión. */
    val timer = TextStyle(
        fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold,
        fontSize = 22.sp, lineHeight = 26.sp, fontFeatureSettings = TABULAR
    )
}
