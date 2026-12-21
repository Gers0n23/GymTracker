package com.gcordero.gymtracker.domain.util

import java.util.Locale

/**
 * Peso para mostrar o prellenar: máximo 2 decimales y sin ceros sobrantes.
 * 60.0 → "60", 22.5 → "22.5", 1.25 → "1.25", 102.33333 → "102.33".
 *
 * Antes cada pantalla usaba `toString()` o `toInt()`: un promedio (102.333…) o la deriva
 * de sumar escalones de 1.25 (22.500000000000004) desbordaba las filas del historial, y
 * `toInt()` mostraba 102.5 kg como "102 kg". Punto como separador, igual que los campos
 * de entrada (que aceptan coma o punto).
 */
fun formatWeight(value: Double): String {
    if (value.isNaN() || value.isInfinite()) return "0"
    val rounded = Math.round(value * 100) / 100.0
    if (rounded % 1.0 == 0.0) return rounded.toLong().toString()
    return String.format(Locale.US, "%.2f", rounded).trimEnd('0').trimEnd('.')
}
