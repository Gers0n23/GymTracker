package com.gcordero.gymtracker.ui.screens.nutrition

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BakeryDining
import androidx.compose.material.icons.filled.Coffee
import androidx.compose.material.icons.filled.DinnerDining
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gcordero.gymtracker.domain.model.MealType
import com.gcordero.gymtracker.ui.theme.AmberAccent
import com.gcordero.gymtracker.ui.theme.Background
import com.gcordero.gymtracker.ui.theme.GlassBorder
import com.gcordero.gymtracker.ui.theme.Primary
import com.gcordero.gymtracker.ui.theme.PrimaryDim
import com.gcordero.gymtracker.ui.theme.PrimaryLight
import com.gcordero.gymtracker.ui.theme.RedAccent
import com.gcordero.gymtracker.ui.theme.Secondary
import com.gcordero.gymtracker.ui.theme.Surface
import com.gcordero.gymtracker.ui.theme.SurfaceElevated
import com.gcordero.gymtracker.ui.theme.SurfaceModal
import com.gcordero.gymtracker.ui.theme.TextMuted
import com.gcordero.gymtracker.ui.theme.TextPrimary
import com.gcordero.gymtracker.ui.theme.TextSecondary

// ── Design tokens (alias sobre theme/Color.kt) ─────────────────────────────────
// Viven aquí y no en NutritionScreen porque los comparten las tres pantallas del
// módulo (resumen, detalle del día y el flujo de agregar comida).

internal val Bg          = Background
internal val Card        = Surface          // #161616 tarjeta nivel 1
internal val CardHi      = SurfaceElevated  // #1E1E1E tarjeta nivel 2 / inputs
internal val Modal       = SurfaceModal     // #1A1A1A modales
internal val Indigo      = Primary
internal val IndigoLight = PrimaryLight
internal val IndigoDim   = PrimaryDim
// Colores de macro alineados al mockup (design-system/explorations/…, frame 6):
// proteína=indigo claro, carbos=cian, grasas=ámbar, fibra=teal propio (sin token
// dedicado en theme/Color.kt, por eso es un literal local solo para este anillo).
internal val Protein = PrimaryLight
internal val Carbs   = Secondary
internal val Fat     = AmberAccent
internal val Fiber   = Color(0xFF2DD4BF)
internal val Txt1    = TextPrimary
internal val Txt2    = TextSecondary
internal val Txt3    = TextMuted
internal val Border  = GlassBorder
internal val Red     = RedAccent

// Icono coherente por tipo de comida (en vez de emoji suelto). Desayuno usa una
// taza real y Almuerzo un sol, en vez de los cubiertos genéricos del mockup anterior.
internal val MealType.icon: ImageVector
    get() = when (this) {
        MealType.BREAKFAST -> Icons.Default.Coffee
        MealType.LUNCH     -> Icons.Default.WbSunny
        MealType.DINNER    -> Icons.Default.DinnerDining
        MealType.SNACK     -> Icons.Default.BakeryDining
    }

// Color de acento por tipo de comida (icon-bg/stroke del "meal-ic" del mockup),
// reusando la misma familia de 4 colores de los anillos de macro.
internal val MealType.tint: Color
    get() = when (this) {
        MealType.BREAKFAST -> Protein
        MealType.LUNCH     -> Carbs
        MealType.DINNER    -> Fat
        MealType.SNACK     -> Fiber
    }

/**
 * Tipo de comida que se asume al pulsar "Agregar comida" según la hora.
 *
 * El flujo anterior pedía taxonomía antes que contenido: primero elegías la franja,
 * después qué comiste. Ahora la franja se infiere y llega preseleccionada (y editable)
 * en el diálogo de confirmación, así que el usuario solo decide lo que importa.
 * La ventana 16-18 h cae en SNACK a propósito: en Chile/LatAm es la once, no la cena.
 */
internal fun mealTypeForHour(hour: Int): MealType = when (hour) {
    in 4..10  -> MealType.BREAKFAST
    in 11..15 -> MealType.LUNCH
    in 19..23 -> MealType.DINNER
    else      -> MealType.SNACK
}

// `ProgressRing` y `dashedBorder` vivían aquí como `internal`, así que solo nutrición podía
// usarlos. Ahora son primitivas compartidas en `ui.components` — las necesitan también el
// descanso y los ejercicios cronometrados de la sesión activa.

// ── Campos de formulario compartidos ───────────────────────────────────────────

@Composable
internal fun MealTypeSelector(selected: MealType, onSelect: (MealType) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        MealType.entries.forEach { mt ->
            val sel = selected == mt
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (sel) IndigoDim else CardHi)
                    .border(1.dp, if (sel) Indigo else Border, RoundedCornerShape(10.dp))
                    .clickable { onSelect(mt) }
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(mt.icon, null, tint = if (sel) Indigo else Txt3, modifier = Modifier.size(16.dp))
                Text(
                    mt.label,
                    fontSize = 11.sp,
                    color = if (sel) Indigo else Txt3,
                    fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
internal fun MacroEditField(
    modifier: Modifier = Modifier,
    label: String,
    value: String,
    onChange: (String) -> Unit,
    color: Color
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label, fontSize = 11.sp, color = color) },
        modifier = modifier,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = color,
            focusedLabelColor = color,
            unfocusedBorderColor = Txt3,
            unfocusedTextColor = Txt1,
            focusedTextColor = Txt1
        )
    )
}

/** Pill pequeño de macro ("P 32"), compartido por el catálogo (maqueta) y el detalle del día. */
@Composable
internal fun MacroPill(text: String, color: Color) {
    Text(
        text,
        fontSize = 11.sp, fontWeight = FontWeight.Bold, color = color,
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(color.copy(alpha = 0.15f))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    )
}

@Composable
internal fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Indigo,
    focusedLabelColor = Indigo,
    unfocusedBorderColor = Txt3,
    unfocusedTextColor = Txt1,
    focusedTextColor = Txt1
)
