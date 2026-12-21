package com.gcordero.gymtracker.ui.theme

import androidx.compose.ui.unit.dp

/**
 * Escala de espaciado con base 4. Todo padding, gap y margen sale de aquí.
 *
 * No existe un paso de 6, 7, 9, 11, 13 ni 15 a propósito: esos valores sueltos
 * son exactamente lo que hacía que dos pantallas vecinas se vieran hechas por
 * personas distintas.
 */
object Spacing {
    val xxs = 2.dp
    val xs  = 4.dp
    val sm  = 8.dp
    val md  = 12.dp
    val base = 16.dp
    val lg  = 20.dp
    val xl  = 24.dp
    val xxl = 32.dp
    val xxxl = 48.dp
}

/**
 * Medidas de composición de pantalla. Estas son las que resuelven los defectos
 * estructurales del informe: contenido tapado por el FAB, cabeceras a distinta
 * altura y márgenes laterales que cambian entre pantallas.
 */
object GymDimens {
    /** Margen lateral de página. Idéntico en todas las pantallas. */
    val screenPadding = 20.dp

    /** Separación entre secciones de una pantalla con scroll. */
    val sectionGap = 28.dp

    /** Padding interno de una tarjeta estándar. */
    val cardPadding = 16.dp

    /** Separación entre elementos consecutivos de una lista. */
    val listGap = 10.dp

    /**
     * Espacio muerto al final de una lista con FAB. Es la altura del FAB (56)
     * más su margen (16) más un respiro (24). Sin esto, el último elemento
     * queda debajo del botón — el defecto que aparece en tres pantallas.
     */
    val fabSafeZone = 96.dp

    /** Altura de la cabecera de pantalla, sin contar la barra de estado. */
    val headerHeight = 56.dp

    /** Área táctil mínima. Ningún control interactivo baja de aquí. */
    val minTouchTarget = 48.dp

    /** Grosor de borde de vidrio. */
    val hairline = 1.dp
}
