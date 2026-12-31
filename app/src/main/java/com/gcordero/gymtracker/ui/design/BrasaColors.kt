package com.gcordero.gymtracker.ui.design

import androidx.compose.ui.graphics.Color

/**
 * Paleta del rediseño "Brasa + Instrumento" (diciembre 2026).
 *
 * Una sola regla: **la app tiene un solo color de acento**. El naranja de la brasa significa
 * "lo que está encendido": la serie que estás haciendo, el botón que avanza, el músculo
 * fatigado. Todo lo demás es blanco (hecho, dato principal) o gris (secundario, pendiente).
 *
 * Contrastes medidos sobre [Background] (#0A0A0A) salvo que se diga otra cosa:
 *  - [TextPrimary] 19,8:1 · [TextSecondary] 7,6:1 (7,0:1 sobre [Block])
 *  - [Accent] como texto 6,9:1 · [OnAccent] sobre [Accent] 6,9:1
 *  - [TextDisabled] 3,7:1: solo controles deshabilitados, nunca texto que se lea.
 *
 * Esta paleta convive con la de `ui/theme` mientras se migran las pantallas. Una pantalla
 * migrada usa solo esto; no mezcla colores de los dos sistemas.
 */
object BrasaColors {

    // ── Superficies: tres niveles, ni uno más ───────────────────────────────────
    /** Fondo de pantalla. */
    val Background = Color(0xFF0A0A0A)

    /** Bloque de contenido (lo que antes era una tarjeta). Sin borde. */
    val Block = Color(0xFF151515)

    /** Control dentro de un bloque: botones −/+, segmentos inactivos, campos. */
    val Control = Color(0xFF1F1F1F)

    /** Líneas de tabla, separadores y pistas de barras. */
    val Line = Color(0xFF262626)

    // ── Texto ──────────────────────────────────────────────────────────────────
    val TextPrimary = Color(0xFFFFFFFF)
    val TextSecondary = Color(0xFFA0A0A0)
    val TextDisabled = Color(0xFF6B6B6B)

    // ── Acento único ───────────────────────────────────────────────────────────
    /** Lo que está encendido: acción principal, serie en curso, fatiga. */
    val Accent = Color(0xFFFF6A1A)

    /** Acento como texto pequeño sobre [Block], un poco más claro para no vibrar. */
    val AccentText = Color(0xFFFF8A4C)

    /** Texto e íconos sobre [Accent]. */
    val OnAccent = Color(0xFF0A0A0A)

    /** Relleno tenue del acento: fila de la serie en curso en una tabla. */
    val AccentDim = Color(0x1FFF6A1A)

    // ── Estados que no son acento ──────────────────────────────────────────────
    /**
     * Error real o acción destructiva. Es el único otro color con significado, y aparece
     * solo en diálogos de borrar y mensajes de error, nunca en datos del entrenamiento.
     */
    val Danger = Color(0xFFF05252)

    // ── Escala de calor muscular (misma familia que `Ember` en BodyFigure.kt) ───
    /** Fatigado: brasa encendida. */
    val HeatHotHi = Color(0xFFFFC072)
    val HeatHotMid = Color(0xFFF4600C)
    val HeatHotLo = Color(0xFF6E1703)

    /** En recuperación: brasa que se apaga. */
    val HeatWarmHi = Color(0xFF8F5430)
    val HeatWarmMid = Color(0xFF5A2408)
    val HeatWarmLo = Color(0xFF241008)

    /** Recuperado: grafito frío, el cuerpo en reposo. */
    val HeatColdHi = Color(0xFF3A3E4A)
    val HeatColdLo = Color(0xFF1B1C22)
}
