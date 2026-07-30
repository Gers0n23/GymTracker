package com.gcordero.gymtracker.ui.theme

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

// Textura diagonal sutil, como el repeating-linear-gradient del ::before del hero en
// design-system/explorations/home-redesign-icon-exploration.html. El ::before del mockup
// se pinta ANTES que el resto de hijos de la tarjeta (queda detrás del contenido); por eso
// aquí dibujamos las líneas primero y llamamos a drawContent() después, para que quede
// detrás de los números/anillos y no se vea "encima" de ellos.
fun Modifier.diagonalTexture(
    color: Color = Color.White.copy(alpha = 0.035f),
    spacingDp: Float = 22f
) = this.drawWithContent {
    val spacing = spacingDp.dp.toPx()
    val strokeW = 1.6.dp.toPx()
    val span = size.width + size.height
    var offset = -size.height
    while (offset < span) {
        drawLine(
            color = color,
            start = Offset(offset, 0f),
            end = Offset(offset + size.height, size.height),
            strokeWidth = strokeW
        )
        offset += spacing
    }
    drawContent()
}
