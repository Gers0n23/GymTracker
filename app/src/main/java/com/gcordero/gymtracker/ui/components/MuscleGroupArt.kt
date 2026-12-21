package com.gcordero.gymtracker.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.gcordero.gymtracker.R
import com.gcordero.gymtracker.domain.model.Muscle
import com.gcordero.gymtracker.domain.model.MuscleGroups

/**
 * Arte "Anatomía Luminosa" por grupo muscular (assets/prompts/zoom_grupos_musculares.md):
 * un acercamiento generado con IA sobre el cuerpo ámbar para cada grupo de `Muscle.kt`.
 * Son genéricas por grupo, no por ejercicio, así que no compiten con las ilustraciones de
 * ejercicio (Firebase Storage, todavía sin generar).
 *
 * El mapa va por [Muscle] y no por `bodyMapId` porque Cardio no tiene región dibujable en el
 * cuerpo y aun así tiene su pieza: la figura corriendo, con el calor en el pecho
 * (assets/prompts/zoom_cardio.txt).
 */
private val MUSCLE_ART: Map<Muscle, Int> = mapOf(
    Muscle.CHEST to R.drawable.mus_chest,
    Muscle.BACK to R.drawable.mus_back,
    Muscle.LUMBAR to R.drawable.mus_lumbar,
    Muscle.SHOULDERS to R.drawable.mus_shoulders,
    Muscle.BICEPS to R.drawable.mus_biceps,
    Muscle.TRICEPS to R.drawable.mus_triceps,
    Muscle.CORE to R.drawable.mus_core,
    Muscle.QUADS to R.drawable.mus_quads,
    Muscle.HAMSTRINGS to R.drawable.mus_hamstrings,
    Muscle.GLUTES to R.drawable.mus_glutes,
    Muscle.ABDUCTORS to R.drawable.mus_abductors,
    Muscle.CALVES to R.drawable.mus_calves,
    Muscle.CARDIO to R.drawable.mus_cardio
)

/** Resuelve el drawable de "zoom" para un `muscleGroup` de catálogo (ej. "Pecho", "Espalda"). */
@DrawableRes
fun muscleArtRes(muscleGroupLabel: String?): Int? =
    MuscleGroups.normalize(muscleGroupLabel)?.let { MUSCLE_ART[it] }

/**
 * Caja cuadrada con la miniatura del grupo muscular, o [fallback] si el ejercicio no tiene uno
 * (Cardio, o un `muscleGroup` que no resuelve a ningún grupo válido).
 *
 * Solo para lugares donde se ve UNA a la vez — la tarjeta de foco de la sesión activa. En una
 * lista de ejercicios del mismo grupo se repetiría idéntica en cada fila; ahí va
 * [MuscleGroupBanner] arriba del listado en su lugar.
 */
@Composable
fun MuscleGroupThumbnail(
    muscleGroupLabel: String?,
    size: Dp,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = size * 0.3f,
    accent: Color = Color(0xFFF97316),
    fallback: @Composable () -> Unit
) {
    val res = muscleArtRes(muscleGroupLabel)
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(accent.copy(alpha = 0.15f))
            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(cornerRadius)),
        contentAlignment = Alignment.Center
    ) {
        if (res != null) {
            Image(
                painter = painterResource(res),
                contentDescription = null,
                modifier = Modifier.size(size),
                contentScale = ContentScale.Crop
            )
        } else {
            fallback()
        }
    }
}

/**
 * Encabezado ilustrado del grupo muscular seleccionado: UNA sola imagen sobre el listado que
 * cambia al cambiar de grupo, en vez de repetir la misma miniatura en cada fila.
 *
 * La ilustración es cuadrada y se muestra completa (sin recorte) centrada sobre el fondo de la
 * pantalla; [fadeColor] debe ser ese fondo, porque los bordes se desvanecen hacia él para que
 * el cuadrado del render no se note. Si el grupo no tiene arte ("Todos", o un texto que no
 * resuelve a ningún grupo) el banner no ocupa espacio.
 */
@Composable
fun MuscleGroupBanner(
    muscleGroupLabel: String?,
    fadeColor: Color,
    modifier: Modifier = Modifier,
    height: Dp = 150.dp
) {
    val res = muscleArtRes(muscleGroupLabel)
    Crossfade(
        targetState = res,
        animationSpec = tween(320),
        label = "muscleGroupBanner",
        modifier = modifier
    ) { target ->
        if (target == null) {
            // Sin arte el banner no existe: nada de hueco vacío sobre el listado.
            Box(Modifier.fillMaxWidth())
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp)
                    .height(height),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(target),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    // El arte es cuadrado: la caja del Image se ajusta a esa misma proporción
                    // para que el degradado de abajo caiga sobre el borde real del render y no
                    // sobre aire a los costados.
                    modifier = Modifier
                        .fillMaxHeight()
                        .aspectRatio(1f)
                        .drawWithContent {
                            drawContent()
                            // Desvanecido hacia el fondo por los cuatro lados: el render viene
                            // en un cuadro y sin esto se le nota el canto sobre la pantalla.
                            val fx = 0.26f
                            val fy = 0.20f
                            drawRect(
                                Brush.horizontalGradient(
                                    0f to fadeColor, fx to Color.Transparent,
                                    1f - fx to Color.Transparent, 1f to fadeColor
                                )
                            )
                            drawRect(
                                Brush.verticalGradient(
                                    0f to fadeColor, fy to Color.Transparent,
                                    1f - fy to Color.Transparent, 1f to fadeColor
                                )
                            )
                        }
                )
            }
        }
    }
}
