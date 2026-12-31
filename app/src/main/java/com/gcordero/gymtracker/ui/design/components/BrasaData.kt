package com.gcordero.gymtracker.ui.design.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gcordero.gymtracker.ui.design.BrasaColors
import com.gcordero.gymtracker.ui.design.BrasaShapes
import com.gcordero.gymtracker.ui.design.BrasaType
import com.gcordero.gymtracker.ui.theme.Spacing

// ── Cifra ────────────────────────────────────────────────────────────────────

/**
 * Una cifra con su etiqueta y, opcionalmente, contra qué se compara.
 * Regla de Instrumento: cada número dice su referencia ("vs semana pasada", "/ 30 d").
 */
data class BrasaStat(
    val label: String,
    val value: String,
    val note: String? = null,
    /** `true` solo si este dato pide atención ahora (p. ej. un músculo fatigado). */
    val highlight: Boolean = false
)

@Composable
fun BrasaStatCell(stat: BrasaStat, modifier: Modifier = Modifier) {
    Column(modifier.padding(horizontal = Spacing.base, vertical = Spacing.md)) {
        Text(stat.label, style = BrasaType.label, color = BrasaColors.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(2.dp))
        Text(
            stat.value,
            style = BrasaType.dataLarge,
            color = if (stat.highlight) BrasaColors.AccentText else BrasaColors.TextPrimary,
            maxLines = 1
        )
        if (stat.note != null) {
            Spacer(Modifier.height(2.dp))
            Text(stat.note, style = BrasaType.label, color = BrasaColors.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/**
 * Grilla de cifras en dos columnas con líneas finas entre celdas (lo que se tomó de
 * Instrumento). Pensada para 2 o 4 datos; con número impar la última celda queda sola.
 */
@Composable
fun BrasaStatGrid(stats: List<BrasaStat>, modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(BrasaShapes.large)
            .background(BrasaColors.Block)
    ) {
        stats.chunked(2).forEachIndexed { rowIndex, pair ->
            if (rowIndex > 0) BrasaDivider()
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                BrasaStatCell(pair[0], Modifier.weight(1f))
                Box(Modifier.width(1.dp).fillMaxHeight().background(BrasaColors.Line))
                if (pair.size > 1) BrasaStatCell(pair[1], Modifier.weight(1f))
                else Spacer(Modifier.weight(1f))
            }
        }
    }
}

// ── Tabla compacta ───────────────────────────────────────────────────────────

/** Columna de [BrasaDataTable]. Los números van alineados a la derecha. */
data class BrasaColumn(
    val header: String,
    val weight: Float = 1f,
    val alignEnd: Boolean = true
)

enum class BrasaRowState {
    /** Fila con datos ya registrados. */
    DONE,

    /** La fila en curso (la serie que estás haciendo): fondo naranja tenue y número en naranja. */
    CURRENT,

    /** Todavía sin datos. Texto gris. */
    PENDING
}

data class BrasaRow(val cells: List<String>, val state: BrasaRowState = BrasaRowState.DONE)

/**
 * Tabla compacta en monoespaciada para comparar: series de la sesión contra la vez
 * anterior, ejercicios de hoy con la última carga. Solo para comparaciones; una lista de
 * cosas para tocar es una lista de [BrasaListRow], no una tabla.
 */
@Composable
fun BrasaDataTable(
    columns: List<BrasaColumn>,
    rows: List<BrasaRow>,
    modifier: Modifier = Modifier
) {
    Column(modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(vertical = Spacing.xs)) {
            columns.forEach { col ->
                Text(
                    col.header,
                    style = BrasaType.label,
                    color = BrasaColors.TextSecondary,
                    textAlign = if (col.alignEnd) TextAlign.End else TextAlign.Start,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(col.weight).padding(horizontal = Spacing.xs)
                )
            }
        }
        rows.forEach { row ->
            BrasaDivider()
            val bg = if (row.state == BrasaRowState.CURRENT) BrasaColors.AccentDim else Color.Transparent
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(bg)
                    .padding(vertical = Spacing.sm)
            ) {
                columns.forEachIndexed { i, col ->
                    val color = when {
                        row.state == BrasaRowState.PENDING -> BrasaColors.TextSecondary
                        row.state == BrasaRowState.CURRENT && i == 0 -> BrasaColors.AccentText
                        else -> BrasaColors.TextPrimary
                    }
                    Text(
                        row.cells.getOrElse(i) { "" },
                        style = BrasaType.data,
                        color = color,
                        textAlign = if (col.alignEnd) TextAlign.End else TextAlign.Start,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(col.weight).padding(horizontal = Spacing.xs)
                    )
                }
            }
        }
    }
}

// ── Barra contra una meta ────────────────────────────────────────────────────

/**
 * Barra de progreso con una franja de meta, como las series semanales contra 10 a 20.
 * [value] y la franja se expresan en la misma unidad; [max] es el final de la pista.
 */
@Composable
fun BrasaGoalBar(
    value: Float,
    max: Float,
    modifier: Modifier = Modifier,
    goalFrom: Float? = null,
    goalTo: Float? = null
) {
    val frac = if (max > 0f) (value / max).coerceIn(0f, 1f) else 0f
    val inGoal = goalFrom != null && value >= goalFrom && (goalTo == null || value <= goalTo)
    Box(
        modifier
            .fillMaxWidth()
            .height(10.dp)
            .clip(BrasaShapes.pill)
            .background(BrasaColors.Line)
    ) {
        if (goalFrom != null && max > 0f) {
            val start = (goalFrom / max).coerceIn(0f, 1f)
            val end = ((goalTo ?: max) / max).coerceIn(start, 1f)
            Row(Modifier.fillMaxWidth().fillMaxHeight()) {
                if (start > 0f) Spacer(Modifier.weight(start))
                if (end > start) Box(Modifier.weight(end - start).fillMaxHeight().background(BrasaColors.TextPrimary.copy(alpha = 0.12f)))
                if (end < 1f) Spacer(Modifier.weight(1f - end))
            }
        }
        if (frac > 0f) {
            Box(
                Modifier
                    .fillMaxWidth(frac)
                    .fillMaxHeight()
                    .padding(vertical = 2.dp)
                    .clip(BrasaShapes.pill)
                    .background(if (inGoal || goalFrom == null) BrasaColors.TextPrimary else BrasaColors.TextSecondary)
            )
        }
    }
}
