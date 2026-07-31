package com.gcordero.gymtracker.ui.components

import android.media.AudioManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.gcordero.gymtracker.data.util.MediaKeyDispatcher
import com.gcordero.gymtracker.ui.theme.Glass
import com.gcordero.gymtracker.ui.theme.GlassBorder
import com.gcordero.gymtracker.ui.theme.Primary
import com.gcordero.gymtracker.ui.theme.PrimaryLight
import com.gcordero.gymtracker.ui.theme.SpaceGrotesk
import com.gcordero.gymtracker.ui.theme.SurfaceModal
import com.gcordero.gymtracker.ui.theme.TextPrimary
import com.gcordero.gymtracker.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * Burbuja flotante que aparece solo mientras suena música en el dispositivo (se detecta
 * con AudioManager.isMusicActive, sin permisos especiales). Al tocarla abre un mini panel
 * con anterior/play-pausa/siguiente; los comandos se envían como teclas multimedia del
 * sistema, igual que un botón de auriculares, así que el sistema los enruta a la app que
 * esté sonando sin que GymTracker necesite saber cuál es.
 *
 * Se puede reposicionar verticalmente con toque largo + arrastre, por si en algún
 * ejercicio llega a quedar sobre un control importante.
 */
@Composable
fun MusicControlBubble(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var isMusicActive by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val audioManager = context.getSystemService(AudioManager::class.java)
        while (true) {
            isMusicActive = audioManager?.isMusicActive == true
            delay(1500)
        }
    }

    AnimatedVisibility(
        visible = isMusicActive,
        modifier = modifier,
        enter = fadeIn() + scaleIn(initialScale = 0.6f),
        exit = fadeOut() + scaleOut(targetScale = 0.6f)
    ) {
        var showModal by remember { mutableStateOf(false) }
        val density = LocalDensity.current
        val screenHeightPx = with(density) { LocalConfiguration.current.screenHeightDp.dp.toPx() }
        var offsetY by remember { mutableStateOf(0f) }
        val maxOffset = screenHeightPx / 3f

        val infiniteTransition = rememberInfiniteTransition(label = "musicBubbleGlow")
        val glowAlpha by infiniteTransition.animateFloat(
            initialValue = 0.20f,
            targetValue = 0.45f,
            animationSpec = infiniteRepeatable(
                animation = tween(1400, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "musicBubbleGlowAlpha"
        )

        Box(
            modifier = Modifier
                .offset { IntOffset(0, offsetY.roundToInt()) }
                .size(56.dp)
                .pointerInput(Unit) {
                    detectDragGesturesAfterLongPress(
                        onDrag = { change, dragAmount ->
                            change.consume()
                            offsetY = (offsetY + dragAmount.y).coerceIn(-maxOffset, maxOffset)
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            // Glow "respirando" detrás del ícono, mismo lenguaje visual que
            // GradientHeroCard / RestOverlay — auto-explica que hay audio activo.
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .background(
                        Brush.radialGradient(listOf(Primary.copy(alpha = glowAlpha), Color.Transparent)),
                        CircleShape
                    )
            )
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Glass)
                    .border(1.dp, Primary.copy(alpha = 0.5f), CircleShape)
                    .clickable { showModal = true },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Filled.MusicNote,
                    contentDescription = "Control de música",
                    tint = PrimaryLight,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        if (showModal) {
            MusicControlModal(onDismiss = { showModal = false })
        }
    }
}

@Composable
private fun MusicControlModal(onDismiss: () -> Unit) {
    val context = LocalContext.current
    var isPlayingGuess by remember { mutableStateOf(true) }

    Dialog(onDismissRequest = onDismiss) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(24.dp))
                .background(SurfaceModal)
                .border(1.dp, GlassBorder, RoundedCornerShape(24.dp))
                .padding(24.dp)
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    Icons.Filled.MusicNote,
                    contentDescription = null,
                    tint = PrimaryLight,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Control de música",
                    fontFamily = SpaceGrotesk,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Se envía a la app que esté sonando ahora",
                    fontSize = 12.sp,
                    color = TextSecondary
                )
                Spacer(Modifier.height(20.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MediaControlButton(
                        icon = Icons.Filled.SkipPrevious,
                        size = 48.dp,
                        onClick = { MediaKeyDispatcher.skipPrevious(context) }
                    )
                    MediaControlButton(
                        icon = if (isPlayingGuess) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        size = 64.dp,
                        primary = true,
                        onClick = {
                            isPlayingGuess = !isPlayingGuess
                            MediaKeyDispatcher.playPause(context)
                        }
                    )
                    MediaControlButton(
                        icon = Icons.Filled.SkipNext,
                        size = 48.dp,
                        onClick = { MediaKeyDispatcher.skipNext(context) }
                    )
                }
            }
        }
    }
}

@Composable
private fun MediaControlButton(
    icon: ImageVector,
    size: Dp,
    primary: Boolean = false,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(if (primary) Primary else Glass)
            .border(1.dp, if (primary) Primary else GlassBorder, CircleShape)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = if (primary) Color.White else TextPrimary,
            modifier = Modifier.size(size * 0.45f)
        )
    }
}
