package com.gcordero.gymtracker.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Color de un cambio numérico.
 *
 * Existe porque la app pintaba de rojo cualquier valor que subiera. Con objetivo "ganar
 * músculo", subir 1,7 kg salía en rojo — el usuario cumplió su meta y la app se lo mostró
 * como alerta. La dirección de un número no es buena ni mala por sí misma: depende de la
 * métrica y del objetivo, y esa decisión tiene que estar en el sitio que llama, no en el color.
 *
 * @param delta variación respecto de la medición anterior
 * @param higherIsBetter true si subir acerca al objetivo (volumen, fuerza, masa magra en
 *   superávit); false si acercarse implica bajar (cintura, grasa en déficit)
 * @param neutralThreshold por debajo de este valor absoluto el cambio se considera ruido de
 *   medición y se muestra neutro, sin premio ni castigo
 */
fun deltaColor(
    delta: Double,
    higherIsBetter: Boolean,
    neutralThreshold: Double = 0.0
): Color = when {
    kotlin.math.abs(delta) <= neutralThreshold -> TextSecondary
    (delta > 0) == higherIsBetter -> Success
    else -> Warning
}

/**
 * Igual que [deltaColor] pero para enteros (series, repeticiones, sesiones).
 */
fun deltaColor(
    delta: Int,
    higherIsBetter: Boolean
): Color = deltaColor(delta.toDouble(), higherIsBetter, 0.0)

/**
 * Un retroceso se pinta de [Warning], nunca de [Danger].
 *
 * `Danger` está reservado a lo que rompe o borra algo: eliminar una sesión, cerrar sesión,
 * un error de red. Bajar de volumen una semana es información, no una falla — y teñirlo del
 * mismo rojo que "Eliminar" enseña al usuario a ignorar ambos.
 */
val TrendDown: Color = Warning

/** Progreso hacia el objetivo. */
val TrendUp: Color = Success

/** Sin cambio relevante, o sin datos suficientes para juzgar. */
val TrendFlat: Color = TextSecondary
