package com.gcordero.gymtracker.ui.design.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gcordero.gymtracker.ui.design.BrasaColors
import com.gcordero.gymtracker.ui.design.BrasaShapes
import com.gcordero.gymtracker.ui.design.BrasaSizes
import com.gcordero.gymtracker.ui.design.BrasaType
import com.gcordero.gymtracker.ui.theme.Spacing

/**
 * Botón principal de una pantalla. Uno por pantalla, siempre naranja, 56 dp de alto.
 *
 * [detail] va a la derecha del texto con menos peso: "Serie hecha · descanso 1:30".
 * Texto en frase normal: nada de "FIN ENTRENAMIENTO".
 */
@Composable
fun BrasaPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    detail: String? = null,
    enabled: Boolean = true
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(BrasaSizes.primaryButton)
            .clip(BrasaShapes.medium)
            .background(if (enabled) BrasaColors.Accent else BrasaColors.Control)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = Spacing.base),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        val content = if (enabled) BrasaColors.OnAccent else BrasaColors.TextDisabled
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(Spacing.sm))
        }
        Text(text, style = BrasaType.button, color = content, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (detail != null) {
            Spacer(Modifier.width(Spacing.sm))
            Text(
                "· $detail",
                style = BrasaType.data,
                color = content,
                maxLines = 1,
                modifier = Modifier.alpha(if (enabled) 0.75f else 1f)
            )
        }
    }
}

/** Botón principal con el ícono de "empezar", para "Iniciar entrenamiento". */
@Composable
fun BrasaStartButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) =
    BrasaPrimaryButton(text = text, onClick = onClick, modifier = modifier, icon = Icons.Filled.PlayArrow)

/**
 * Stepper de peso o reps. Los botones −/+ miden 56 dp (antes 38 dp) y la cifra va en la
 * condensada grande para leerla a un brazo de distancia.
 *
 * @param value texto ya formateado ("26", "22,5"). El formato vive en la pantalla.
 * @param compact `true` para ponerlo en dos columnas (peso y reps lado a lado);
 *   `false` para una fila completa con la cifra héroe.
 */
@Composable
fun BrasaStepper(
    label: String,
    value: String,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = true,
    unit: String? = null
) {
    Column(modifier) {
        Text(label, style = BrasaType.label, color = BrasaColors.TextSecondary)
        Spacer(Modifier.height(Spacing.xs))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(BrasaShapes.large)
                .background(BrasaColors.Block)
                .padding(Spacing.xs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            StepButton(Icons.Filled.Remove, "Bajar $label", onDecrement)
            Text(
                value,
                style = if (compact) BrasaType.number else BrasaType.hero,
                color = BrasaColors.TextPrimary,
                textAlign = TextAlign.Center,
                maxLines = 1,
                modifier = Modifier
                    .weight(1f)
                    .semantics { contentDescription = if (unit != null) "$label: $value $unit" else "$label: $value" }
            )
            StepButton(Icons.Filled.Add, "Subir $label", onIncrement)
        }
    }
}

@Composable
private fun StepButton(icon: ImageVector, description: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(BrasaSizes.touchLarge)
            .clip(BrasaShapes.medium)
            .background(BrasaColors.Control)
            .clickable(role = Role.Button, onClickLabel = description, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = BrasaColors.TextPrimary, modifier = Modifier.size(26.dp))
    }
}

/**
 * Selector de una opción entre pocas, con segmentos de 56 dp.
 *
 * Sirve para el RIR (0, 1, 2, 3, 4+) y para pestañas dentro de una pantalla
 * ("Recuperación" / "Series de la semana"). El seleccionado va en blanco, no en naranja:
 * el naranja queda para el botón que avanza.
 */
@Composable
fun <T> BrasaSegmentedChoice(
    options: List<T>,
    selected: T?,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    label: (T) -> String = { it.toString() },
    numeric: Boolean = false
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(BrasaShapes.medium)
            .background(BrasaColors.Block)
            .padding(Spacing.xs)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
    ) {
        options.forEach { option ->
            val isSelected = option == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(if (numeric) BrasaSizes.touchLarge else BrasaSizes.touchMin)
                    .clip(BrasaShapes.small)
                    .background(if (isSelected) BrasaColors.TextPrimary else BrasaColors.Control)
                    .selectable(selected = isSelected, role = Role.RadioButton, onClick = { onSelect(option) })
                    .semantics { stateDescription = if (isSelected) "Elegido" else "No elegido" },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    label(option),
                    style = if (numeric) BrasaType.dataLarge else BrasaType.bodySmall,
                    color = if (isSelected) BrasaColors.Background else BrasaColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
