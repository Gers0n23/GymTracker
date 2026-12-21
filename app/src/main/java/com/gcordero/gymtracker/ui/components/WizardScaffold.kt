package com.gcordero.gymtracker.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.dp
import com.gcordero.gymtracker.ui.theme.Background
import com.gcordero.gymtracker.ui.theme.GymDimens
import com.gcordero.gymtracker.ui.theme.GymShapes
import com.gcordero.gymtracker.ui.theme.Primary
import com.gcordero.gymtracker.ui.theme.PrimaryLight
import com.gcordero.gymtracker.ui.theme.Secondary
import com.gcordero.gymtracker.ui.theme.Spacing
import com.gcordero.gymtracker.ui.theme.SurfaceElevated
import com.gcordero.gymtracker.ui.theme.TextMuted
import com.gcordero.gymtracker.ui.theme.TextSecondary
import com.gcordero.gymtracker.ui.theme.diagonalTexture

/**
 * Chrome compartido para cualquier flujo de N pasos.
 *
 * No es un diseño nuevo: es el del onboarding, que quedó bien resuelto, extraído para que
 * el resto de los wizards de la app dejen de inventar el suyo. Resuelve de una vez los
 * cuatro defectos estructurales que aparecían por separado en cada uno:
 *
 *  1. **Insets.** La raíz aplica `statusBarsPadding` + `imePadding` y la barra inferior
 *     `navigationBarsPadding`. Con `enableEdgeToEdge()` activo, un `Scaffold` con `topBar`
 *     NO hace esto solo: por eso el botón de cerrar del wizard de programas quedaba
 *     literalmente debajo de la barra de estado, fuera del alcance del dedo.
 *  2. **Volver.** Botón atrás y `BackHandler` retroceden un paso en vez de abandonar el flujo.
 *  3. **Progreso finito.** `SegmentedProgress` muestra cuántos pasos faltan; una barra
 *     continua no comunica que el flujo es corto.
 *  4. **CTA fijo.** El botón principal vive fuera del scroll y siempre es alcanzable.
 */
@Composable
fun WizardScaffold(
    step: Int,
    totalSteps: Int,
    accent: Color,
    ctaLabel: String,
    ctaEnabled: Boolean,
    onCta: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    isLoading: Boolean = false,
    /** Si se entrega, el paso 0 muestra una X para salir del flujo en vez de nada. */
    onClose: (() -> Unit)? = null,
    /** Acción textual bajo el CTA: "Prefiero no responder", "Saltar por ahora". */
    secondaryLabel: String? = null,
    onSecondary: () -> Unit = {},
    /** Se oculta el CTA en pasos que se auto-avanzan al elegir una opción. */
    showCta: Boolean = true,
    overlay: @Composable (BoxScope.() -> Unit)? = null,
    content: @Composable ColumnScope.(Int) -> Unit
) {
    BackHandler(enabled = step > 0) { onBack() }

    Box(modifier = modifier.fillMaxSize().background(Background)) {
        WizardBackdrop(accent)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .imePadding()
        ) {
            WizardTopBar(
                step = step,
                totalSteps = totalSteps,
                onBack = onBack,
                onClose = onClose
            )

            Box(modifier = Modifier.weight(1f)) {
                AnimatedContent(
                    targetState = step,
                    transitionSpec = {
                        val forward = targetState > initialState
                        val enter = slideInHorizontally(tween(320)) { w -> if (forward) w / 5 else -w / 5 } +
                            fadeIn(tween(260))
                        val exit = slideOutHorizontally(tween(240)) { w -> if (forward) -w / 6 else w / 6 } +
                            fadeOut(tween(160))
                        enter togetherWith exit
                    },
                    label = "wizardStep"
                ) { currentStep ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 22.dp)
                            .padding(top = Spacing.xs, bottom = Spacing.xl),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        content(currentStep)
                    }
                }

                ScrollFadeEdge(modifier = Modifier.align(Alignment.BottomCenter))
            }

            if (showCta) {
                WizardBottomBar(
                    label = ctaLabel,
                    enabled = ctaEnabled,
                    isLoading = isLoading,
                    secondaryLabel = secondaryLabel,
                    onSecondary = onSecondary,
                    onClick = onCta
                )
            } else {
                Spacer(Modifier.navigationBarsPadding().height(Spacing.sm))
            }
        }

        overlay?.invoke(this)
    }
}

// ── Cabecera ──────────────────────────────────────────────────────────────────

@Composable
private fun WizardTopBar(
    step: Int,
    totalSteps: Int,
    onBack: () -> Unit,
    onClose: (() -> Unit)?
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = GymDimens.screenPadding, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(Spacing.md)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            when {
                step > 0 -> IconButton(onClick = onBack, modifier = Modifier.size(38.dp)) {
                    Icon(
                        Icons.Default.ArrowBack,
                        contentDescription = "Volver al paso anterior",
                        tint = TextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                onClose != null -> IconButton(onClick = onClose, modifier = Modifier.size(38.dp)) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = "Salir",
                        tint = TextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                else -> Spacer(Modifier.size(38.dp))
            }
            Spacer(Modifier.weight(1f))
            Text(
                "${(step + 1).coerceAtMost(totalSteps)} / $totalSteps",
                style = MaterialTheme.typography.titleSmall,
                color = TextSecondary
            )
            Spacer(Modifier.weight(1f))
            Spacer(Modifier.size(38.dp))
        }
        SegmentedProgress(current = step, total = totalSteps)
    }
}

// ── Barra de acción fija ──────────────────────────────────────────────────────

@Composable
private fun WizardBottomBar(
    label: String,
    enabled: Boolean,
    isLoading: Boolean,
    secondaryLabel: String?,
    onSecondary: () -> Unit,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Background)
            .navigationBarsPadding()
            .padding(horizontal = 22.dp)
            .padding(top = 6.dp, bottom = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Button(
            onClick = onClick,
            enabled = enabled && !isLoading,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .clip(RoundedCornerShape(15.dp))
                .background(
                    if (enabled && !isLoading) {
                        Brush.horizontalGradient(listOf(Primary, PrimaryLight))
                    } else {
                        SolidColor(SurfaceElevated)
                    }
                ),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color.Transparent,
                disabledContainerColor = Color.Transparent,
                contentColor = Color.White,
                disabledContentColor = TextMuted
            ),
            elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
            shape = RoundedCornerShape(15.dp)
        ) {
            if (isLoading) {
                CircularProgressIndicator(Modifier.size(22.dp), color = Color.White, strokeWidth = 2.dp)
            } else {
                Text(label, style = MaterialTheme.typography.labelLarge)
            }
        }
        if (secondaryLabel != null) {
            TextButton(onClick = onSecondary) {
                Text(secondaryLabel, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            }
        }
    }
}

// ── Piezas compartidas ────────────────────────────────────────────────────────

/**
 * Desvanecido al pie de un área con scroll.
 *
 * Es la respuesta al defecto de "contenido cortado": una tarjeta que termina justo en el
 * borde de la pantalla se lee como rota, mientras que una que se desvanece se lee como
 * continua. Sin esto el usuario no sabe que hay más abajo y no intenta desplazarse.
 */
@Composable
fun ScrollFadeEdge(
    modifier: Modifier = Modifier,
    color: Color = Background,
    height: androidx.compose.ui.unit.Dp = 22.dp
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .background(Brush.verticalGradient(listOf(Color.Transparent, color)))
    )
}

/**
 * Progreso por segmentos: un tramo por paso.
 *
 * Deja ver de inmediato que el flujo es corto y finito, que es lo que sostiene la tasa de
 * finalización. Una barra continua sólo dice "vas por la mitad de algo de largo desconocido".
 */
@Composable
fun SegmentedProgress(current: Int, total: Int, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
    ) {
        repeat(total) { index ->
            val done = index < current
            val isCurrent = index == current
            val color by animateColorAsState(
                if (done) Primary.copy(alpha = 0.55f) else Color(0xFF262626),
                tween(400),
                label = "segment"
            )
            val alpha by animateFloatAsState(if (isCurrent) 1f else 0.9f, tween(400), label = "segmentAlpha")
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(Spacing.xs)
                    .clip(GymShapes.bar)
                    .background(
                        if (isCurrent) {
                            Brush.horizontalGradient(listOf(Primary, PrimaryLight))
                        } else {
                            SolidColor(color.copy(alpha = color.alpha * alpha))
                        }
                    )
            )
        }
    }
}

/**
 * Fondo animado: dos halos radiales que derivan lentamente sobre la textura diagonal.
 *
 * El halo superior toma el color del paso actual, así que el fondo cambia de temperatura
 * a medida que el usuario avanza sin necesidad de una transición dura.
 */
@Composable
fun WizardBackdrop(accent: Color, modifier: Modifier = Modifier) {
    val transition = androidx.compose.animation.core.rememberInfiniteTransition(label = "backdrop")
    val drift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(16000, easing = LinearEasing), RepeatMode.Reverse),
        label = "drift"
    )
    val breathe by transition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(tween(6500, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "breathe"
    )
    val animatedAccent by animateColorAsState(accent, tween(700), label = "backdropAccent")

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .diagonalTexture(Color.White.copy(alpha = 0.022f), 34f)
    ) {
        val topCenter = Offset(size.width * (0.16f + 0.34f * drift), size.height * 0.10f)
        val topRadius = size.width * 0.95f * breathe
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(animatedAccent.copy(alpha = 0.20f), Color.Transparent),
                center = topCenter,
                radius = topRadius
            ),
            radius = topRadius,
            center = topCenter
        )

        val bottomCenter = Offset(size.width * (0.88f - 0.36f * drift), size.height * 0.84f)
        val bottomRadius = size.width * 0.80f * (2f - breathe)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Secondary.copy(alpha = 0.10f), Color.Transparent),
                center = bottomCenter,
                radius = bottomRadius
            ),
            radius = bottomRadius,
            center = bottomCenter
        )
    }
}
