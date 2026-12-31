package com.gcordero.gymtracker.ui.design.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gcordero.gymtracker.ui.design.BrasaColors
import com.gcordero.gymtracker.ui.design.BrasaShapes
import com.gcordero.gymtracker.ui.design.BrasaSizes
import com.gcordero.gymtracker.ui.design.BrasaType
import com.gcordero.gymtracker.ui.theme.Spacing

/**
 * Bloque de contenido: reemplaza a las tarjetas con borde translúcido. Sin borde, sin
 * degradado y sin brillo: la separación la da el cambio de gris contra el fondo.
 * Un bloque nunca va dentro de otro bloque.
 */
@Composable
fun BrasaBlock(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(Spacing.base),
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(BrasaShapes.large)
            .background(BrasaColors.Block)
            .padding(contentPadding),
        content = content
    )
}

/**
 * Encabezado de un bloque o sección: título a la izquierda y, opcionalmente, un dato o
 * una acción corta a la derecha ("Ver todos", "brillo = fatiga").
 */
@Composable
fun BrasaSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    trailing: String? = null,
    onTrailingClick: (() -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            title,
            style = BrasaType.blockTitle,
            color = BrasaColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).semantics { heading() }
        )
        if (trailing != null) {
            val clickable = onTrailingClick != null
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .then(
                        if (clickable) Modifier
                            .defaultMinSize(minHeight = BrasaSizes.touchMin)
                            .clip(BrasaShapes.small)
                            .clickable(role = Role.Button, onClick = onTrailingClick!!)
                            .padding(start = Spacing.sm)
                        else Modifier
                    )
            ) {
                Text(trailing, style = BrasaType.label, color = BrasaColors.TextSecondary)
                if (clickable) {
                    Icon(
                        Icons.Filled.ChevronRight,
                        contentDescription = null,
                        tint = BrasaColors.TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

/**
 * Fila de lista navegable: título, subtítulo opcional y chevron. Mínimo 56 dp de alto.
 * Para listas dentro de un [BrasaBlock], separar filas con [BrasaDivider].
 */
@Composable
fun BrasaListRow(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leadingIcon: ImageVector? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = BrasaSizes.listRow)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leadingIcon != null) {
            Icon(leadingIcon, contentDescription = null, tint = BrasaColors.TextSecondary, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(Spacing.md))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = BrasaType.body, color = BrasaColors.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) {
                Text(subtitle, style = BrasaType.label, color = BrasaColors.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = BrasaColors.TextSecondary)
    }
}

/** Línea de 1 dp entre filas, del color de las líneas de tabla. */
@Composable
fun BrasaDivider(modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(BrasaColors.Line)
    )
}

/**
 * Estado vacío: qué falta, por qué importa y la acción que lo resuelve. La ilustración es
 * opcional y va arriba (por ejemplo, el cuerpo en reposo o una de las imágenes `vacio_*`).
 */
@Composable
fun BrasaEmptyState(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    illustration: (@Composable () -> Unit)? = null
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.xl, vertical = Spacing.xxl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.md)
    ) {
        if (illustration != null) {
            illustration()
            Spacer(Modifier.height(Spacing.sm))
        }
        Text(title, style = BrasaType.screenTitle, color = BrasaColors.TextPrimary, textAlign = TextAlign.Center)
        Text(body, style = BrasaType.body, color = BrasaColors.TextSecondary, textAlign = TextAlign.Center)
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(Spacing.sm))
            BrasaPrimaryButton(text = actionLabel, onClick = onAction)
        }
    }
}
