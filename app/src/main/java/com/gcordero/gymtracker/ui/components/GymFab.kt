package com.gcordero.gymtracker.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.gcordero.gymtracker.ui.theme.GymShapes
import com.gcordero.gymtracker.ui.theme.Primary
import com.gcordero.gymtracker.ui.theme.PrimaryVariant
import com.gcordero.gymtracker.ui.theme.Spacing

/**
 * El botón flotante de la app. Uno solo, para las cuatro pantallas que lo usan.
 *
 * Antes cada una tenía el suyo: gradiente indigo→cyan en Nutrición, gradiente indigo vertical
 * en Rutinas y un `ExtendedFloatingActionButton` de Material con texto negro en Detalle de
 * sesión. Tres acciones equivalentes con tres aspectos distintos.
 *
 * El degradado vertical dentro de la familia indigo es el que se conserva: el indigo→cyan
 * mezclaba dos colores de marca y competía con el contenido; el texto negro sobre indigo no
 * llegaba al contraste mínimo.
 *
 * Recuerda dejar `GymDimens.fabSafeZone` al final de la lista que hay debajo.
 */
@Composable
fun GymFab(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    /** Con etiqueta el botón se extiende; sin ella queda circular. */
    label: String? = null,
    isLoading: Boolean = false
) {
    val gradient = Brush.verticalGradient(listOf(Primary, PrimaryVariant))

    if (label == null) {
        Box(
            modifier = modifier
                .size(56.dp)
                .clip(GymShapes.pill)
                .background(gradient)
                .clickable(onClick = onClick)
                .semantics {
                    this.contentDescription = contentDescription
                    role = Role.Button
                },
            contentAlignment = Alignment.Center
        ) {
            FabGlyph(icon = icon, isLoading = isLoading)
        }
    } else {
        Row(
            modifier = modifier
                .clip(GymShapes.pill)
                .background(gradient)
                .clickable(onClick = onClick)
                .padding(horizontal = Spacing.lg, vertical = 14.dp)
                .semantics { role = Role.Button },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
        ) {
            FabGlyph(icon = icon, isLoading = isLoading)
            Text(label, style = MaterialTheme.typography.labelLarge, color = Color.White)
        }
    }
}

@Composable
private fun FabGlyph(icon: ImageVector, isLoading: Boolean) {
    if (isLoading) {
        CircularProgressIndicator(
            modifier = Modifier.size(19.dp),
            color = Color.White,
            strokeWidth = 2.dp
        )
    } else {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(21.dp))
    }
}
