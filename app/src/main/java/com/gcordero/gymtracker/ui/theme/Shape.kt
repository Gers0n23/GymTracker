package com.gcordero.gymtracker.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

// La app usaba 24 radios distintos (1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13,
// 14, 15, 16, 18, 20, 21, 24, 25, 28, 50, 100, 999). Cinco de esos valores
// cubren el 90% de los casos; el resto era ruido.

val Shapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small      = RoundedCornerShape(10.dp),
    medium     = RoundedCornerShape(14.dp),
    large      = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

/** Formas con nombre por rol. Se elige por lo que es, no por cuántos dp mide. */
object GymShapes {
    /** Cápsula. Chips, badges, botones de filtro. */
    val pill = RoundedCornerShape(50)

    /** Tarjeta estándar de lista o de sección. */
    val card = RoundedCornerShape(16.dp)

    /** Tarjeta destacada: hero del dashboard, tarjeta de programa. */
    val cardLarge = RoundedCornerShape(20.dp)

    /** Elemento anidado dentro de una tarjeta. */
    val cardInner = RoundedCornerShape(10.dp)

    /** Campos de texto, selectores, controles de formulario. */
    val field = RoundedCornerShape(12.dp)

    /** Bottom sheet y modales: solo esquinas superiores. */
    val sheet = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)

    /** Barras de progreso y anillos segmentados. */
    val bar = RoundedCornerShape(4.dp)

    /** Iconos en contenedor cuadrado (avatar de ejercicio, logo de sección). */
    val icon = RoundedCornerShape(12.dp)
}
