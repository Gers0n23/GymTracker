package com.gcordero.gymtracker.ui.design.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Straighten
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.gcordero.gymtracker.ui.design.BrasaColors
import com.gcordero.gymtracker.ui.design.BrasaTheme
import com.gcordero.gymtracker.ui.design.BrasaType
import com.gcordero.gymtracker.ui.theme.Spacing

/**
 * Catálogo de los componentes del rediseño con datos de ejemplo. Ábrelo en el panel de
 * vista previa de Android Studio para revisar el estilo sin correr la app.
 * Es la misma composición que la pantalla de sesión de la página de mockups.
 */
@Preview(name = "Brasa · componentes", widthDp = 390, heightDp = 1900, showBackground = true, backgroundColor = 0xFF0A0A0A)
@Composable
private fun BrasaGalleryPreview() {
    BrasaTheme {
        var weight by remember { mutableStateOf(26.0) }
        var reps by remember { mutableStateOf(8) }
        var rir by remember { mutableStateOf<String?>("2") }
        var tab by remember { mutableStateOf("Recuperación") }

        Column(
            Modifier
                .background(BrasaColors.Background)
                .verticalScroll(rememberScrollState())
                .padding(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.md)
        ) {
            Text("Hola, Ger", style = BrasaType.screenTitle, color = BrasaColors.TextPrimary)

            BrasaBlock {
                Text("Hoy · Día 2 de 4", style = BrasaType.label, color = BrasaColors.AccentText)
                Spacer(Modifier.height(Spacing.xs))
                Text("Empuje: pecho y hombros".uppercase(), style = BrasaType.headline, color = BrasaColors.TextPrimary)
                Text("6 ejercicios · unos 55 min", style = BrasaType.bodySmall, color = BrasaColors.TextSecondary)
                Spacer(Modifier.height(Spacing.md))
                BrasaDataTable(
                    columns = listOf(BrasaColumn("Ejercicio", weight = 2.2f, alignEnd = false), BrasaColumn("Última"), BrasaColumn("Hoy")),
                    rows = listOf(
                        BrasaRow(listOf("Press banca", "58×8", "60×8")),
                        BrasaRow(listOf("Press inclinado", "24×10", "26×8")),
                        BrasaRow(listOf("Press militar", "40×8", "40×9"))
                    )
                )
                Spacer(Modifier.height(Spacing.base))
                BrasaStartButton("Iniciar entrenamiento", onClick = {})
            }

            BrasaStatGrid(
                listOf(
                    BrasaStat("Semana", "2/4", "quedan 4 días"),
                    BrasaStat("Volumen", "8.420", "kg · ▲ 12 %"),
                    BrasaStat("Fuerza 4 sem", "+3,1 %", "5 de 7 suben"),
                    BrasaStat("Racha", "4 sem", "mejor: 6")
                )
            )

            BrasaBlock {
                Text("Press inclinado con mancuernas".uppercase(), style = BrasaType.headline, color = BrasaColors.TextPrimary)
                Text("Pecho superior · objetivo 8 a 10 reps · RIR 2", style = BrasaType.label, color = BrasaColors.TextSecondary)
                Spacer(Modifier.height(Spacing.sm))
                BrasaDataTable(
                    columns = listOf(BrasaColumn("Serie", 0.8f, alignEnd = false), BrasaColumn("kg"), BrasaColumn("reps"), BrasaColumn("RIR"), BrasaColumn("vez ant.", 1.6f)),
                    rows = listOf(
                        BrasaRow(listOf("1", "26", "10", "3", "24×10 ▲")),
                        BrasaRow(listOf("2", "26", "9", "2", "24×10 ▲")),
                        BrasaRow(listOf("3", "26", "8", "2", "24×9"), BrasaRowState.CURRENT),
                        BrasaRow(listOf("4", "·", "·", "·", "24×9"), BrasaRowState.PENDING)
                    )
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                BrasaStepper(
                    label = "Peso · kg",
                    value = if (weight % 1.0 == 0.0) "${weight.toInt()}" else "$weight".replace('.', ','),
                    onDecrement = { weight = (weight - 0.5).coerceAtLeast(0.0) },
                    onIncrement = { weight += 0.5 },
                    unit = "kilos",
                    modifier = Modifier.weight(1f)
                )
                BrasaStepper(
                    label = "Reps",
                    value = "$reps",
                    onDecrement = { reps = (reps - 1).coerceAtLeast(0) },
                    onIncrement = { reps += 1 },
                    modifier = Modifier.weight(1f)
                )
            }

            Text("¿Cuántas reps te sobraron? (RIR)", style = BrasaType.label, color = BrasaColors.TextSecondary)
            BrasaSegmentedChoice(
                options = listOf("0", "1", "2", "3", "4+"),
                selected = rir,
                onSelect = { rir = it },
                numeric = true
            )
            BrasaPrimaryButton("Serie 3 hecha", onClick = {}, detail = "descanso 1:30")

            BrasaSegmentedChoice(
                options = listOf("Recuperación", "Series de la semana"),
                selected = tab,
                onSelect = { tab = it }
            )

            BrasaBlock {
                BrasaSectionHeader("Series de la semana", trailing = "meta 10 a 20")
                Spacer(Modifier.height(Spacing.sm))
                listOf("Espalda" to 12f, "Cuádriceps" to 10f, "Pecho" to 8f, "Gemelos" to 4f).forEach { (name, sets) ->
                    Row(Modifier.fillMaxWidth().padding(vertical = Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                        Text(name, style = BrasaType.body, color = BrasaColors.TextPrimary, modifier = Modifier.width(Spacing.xxxl * 2))
                        BrasaGoalBar(value = sets, max = 20f, goalFrom = 10f, goalTo = 20f, modifier = Modifier.weight(1f))
                        Spacer(Modifier.width(Spacing.sm))
                        Text("${sets.toInt()}", style = BrasaType.data, color = BrasaColors.TextPrimary)
                    }
                }
            }

            BrasaBlock(contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = Spacing.base)) {
                BrasaListRow("Medidas", onClick = {}, subtitle = "cintura 84 cm", leadingIcon = Icons.Outlined.Straighten)
                BrasaDivider()
                BrasaListRow("Historial de peso", onClick = {}, subtitle = "12 registros")
            }

            BrasaBlock {
                BrasaEmptyState(
                    title = "Aún no hay mediciones",
                    body = "Con una medición por semana ves si bajas grasa o subes músculo, no solo peso.",
                    actionLabel = "Agregar medición",
                    onAction = {}
                )
            }
        }
    }
}
