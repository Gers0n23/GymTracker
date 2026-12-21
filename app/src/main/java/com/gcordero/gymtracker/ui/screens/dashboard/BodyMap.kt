package com.gcordero.gymtracker.ui.screens.dashboard

import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import com.gcordero.gymtracker.ui.components.BodyFigure
import com.gcordero.gymtracker.ui.components.BodySide
import com.gcordero.gymtracker.ui.components.MuscleGlow
import com.gcordero.gymtracker.ui.components.Recovery

/**
 * Mapa de recuperación del Dashboard. La geometría y el trazado viven en
 * `ui/components/BodyFigure.kt`, compartidos con el selector de ejercicios de Explorar.
 *
 * Usa la paleta [Recovery], que comparte cuerpo con la brasa de Explorar y sólo cambia el
 * color de la luz. Antes esta pantalla dibujaba con el `BodyRestStyle` por defecto y glows
 * planos de dos tonos, así que la misma silueta se leía como otra ilustración.
 */
private fun glowForStatus(status: MuscleStatus, pressed: Boolean): MuscleGlow = when (status) {
    MuscleStatus.TODAY      -> Recovery.today(pressed)
    MuscleStatus.READY      -> Recovery.ready(pressed)
    MuscleStatus.RECOVERING -> Recovery.recovering(pressed)
    MuscleStatus.FATIGUED   -> Recovery.fatigued(pressed)
}

@Composable
private fun StatusBodyFigure(
    side: BodySide,
    heightDp: Dp,
    muscleGroups: Map<String, MuscleGroup>,
    onMuscleSelected: (MuscleGroup) -> Unit
) {
    BodyFigure(
        side = side,
        modifier = Modifier.height(heightDp),
        restStyle = Recovery.Rest,
        glowOf = { muscleId, pressed -> muscleGroups[muscleId]?.let { glowForStatus(it.status, pressed) } },
        onRegionSelected = { muscleId -> muscleGroups[muscleId]?.let(onMuscleSelected) }
    )
}

@Composable
fun FrontBodyFigure(heightDp: Dp, muscleGroups: Map<String, MuscleGroup>, onMuscleSelected: (MuscleGroup) -> Unit) {
    StatusBodyFigure(BodySide.FRONT, heightDp, muscleGroups, onMuscleSelected)
}

@Composable
fun BackBodyFigure(heightDp: Dp, muscleGroups: Map<String, MuscleGroup>, onMuscleSelected: (MuscleGroup) -> Unit) {
    StatusBodyFigure(BodySide.BACK, heightDp, muscleGroups, onMuscleSelected)
}
