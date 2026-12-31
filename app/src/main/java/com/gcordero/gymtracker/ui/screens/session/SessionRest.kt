package com.gcordero.gymtracker.ui.screens.session

import com.gcordero.gymtracker.domain.util.formatWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.SpanStyle
import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gcordero.gymtracker.data.repository.personalBestScore
import com.gcordero.gymtracker.data.util.ExerciseLoggingTutorialPreferences
import com.gcordero.gymtracker.domain.model.CatalogExercise
import com.gcordero.gymtracker.domain.model.Exercise
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import com.gcordero.gymtracker.domain.model.ExerciseType
import com.gcordero.gymtracker.domain.model.SetRecord
import com.gcordero.gymtracker.domain.model.TrainingLevel
import com.gcordero.gymtracker.domain.util.DeloadSignal
import com.gcordero.gymtracker.domain.util.ExerciseSessionLog
import com.gcordero.gymtracker.domain.util.ProgressionSuggestion
import com.gcordero.gymtracker.ui.components.GlassCard
import com.gcordero.gymtracker.ui.components.MuscleGroupThumbnail
import com.gcordero.gymtracker.ui.components.MusicControlBubble
import com.gcordero.gymtracker.ui.components.ProgressRing
import com.gcordero.gymtracker.ui.design.BarlowCondensed
import com.gcordero.gymtracker.ui.design.BrasaColors
import com.gcordero.gymtracker.ui.design.JetBrainsMono
import com.gcordero.gymtracker.ui.theme.diagonalTexture
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

// Descanso entre series: barra minimizada y pantalla completa.

/**
 * Descanso en estado colapsado: una barra anclada abajo que NO bloquea la pantalla.
 *
 * El overlay a pantalla completa se comía entre 30 y 60 minutos acumulados por sesión en los que
 * no se podía corregir la serie recién registrada, revisar las notas del ejercicio ni mirar el
 * siguiente. Es también el momento exacto en que el usuario se va a otra app y no vuelve.
 *
 * La protección anti-desconexión se mantiene intacta: al llegar a 0 el descanso se expande solo a
 * pantalla completa y sigue exigiendo confirmación explícita.
 */
@Composable
internal fun RestBar(
    secondsLeft: Int,
    totalSeconds: Int,
    nextSetInfo: String,
    onExpand: () -> Unit,
    onAdjustTime: (Int) -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier
) {
    val progress = if (totalSeconds > 0) secondsLeft.toFloat() / totalSeconds else 0f
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
            .background(BrasaColors.Block)
            .border(
                1.dp,
                BrasaColors.Line,
                RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)
            )
            .clickable { onExpand() }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                "%02d:%02d".format(secondsLeft / 60, secondsLeft % 60),
                fontFamily = BarlowCondensed,
                fontSize = 26.sp,
                fontWeight = FontWeight.ExtraBold,
                color = BrasaColors.AccentText
            )
            Text(
                nextSetInfo,
                fontSize = 13.sp,
                color = BrasaColors.TextSecondary,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = { onAdjustTime(30) }) {
                Text("+30s", color = BrasaColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
            TextButton(onClick = onSkip) {
                Text("Saltar", color = BrasaColors.TextSecondary, fontSize = 13.sp)
            }
        }
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp)),
            color = BrasaColors.AccentText,
            trackColor = BrasaColors.Control,
            drawStopIndicator = {}
        )
    }
}

@Composable
fun RestOverlay(
    secondsLeft: Int,
    totalSeconds: Int = 0,
    restCompleted: Boolean = false,
    onContinue: () -> Unit = {},
    onSkip: () -> Unit,
    onCollapse: () -> Unit = {},
    onAdjustTime: (Int) -> Unit = {},
    nextSetInfo: String,
    restNextAction: String = "serie",
    onToggleNextAction: (String) -> Unit = {},
    restMessage: String = "",
    nextExerciseName: String = "",
    nextExerciseMediaUrl: String = ""
) {
    val context = LocalContext.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            // Fondo sólido: la textura de rayas diagonales y el 2% de transparencia dejaban ver
            // el ejercicio por detrás como un fantasma, y se leía barato.
            .background(BrasaColors.Background)
    ) {
        // Glow sutil detrás del timer, mismo lenguaje visual que GradientHeroCard
        Box(
            modifier = Modifier
                .size(280.dp)
                .align(Alignment.TopCenter)
                .offset(y = 60.dp)
                .background(Brush.radialGradient(listOf(BrasaColors.Accent.copy(alpha = 0.28f), Color.Transparent)), CircleShape)
        )

        if (restCompleted) {
            RestCompletedContent(
                nextSetInfo = nextSetInfo,
                restNextAction = restNextAction,
                nextExerciseName = nextExerciseName,
                onContinue = onContinue
            )
        } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                "DESCANSANDO",
                fontSize = 14.sp,
                color = BrasaColors.TextSecondary,
                letterSpacing = 3.sp
            )
            Spacer(Modifier.height(16.dp))
            // Anillo + número: antes era solo el número. Para saber si quedaban 20 s o 70 s había
            // que leer y procesar dígitos; un anillo se lee de reojo desde el banco.
            ProgressRing(
                progress = if (totalSeconds > 0) secondsLeft.toFloat() / totalSeconds else 0f,
                color = BrasaColors.AccentText,
                strokeWidth = 14.dp,
                animated = false,
                modifier = Modifier.size(240.dp)
            ) {
                Text(
                    "%02d:%02d".format(secondsLeft / 60, secondsLeft % 60),
                    fontFamily = BarlowCondensed,
                    fontSize = 60.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = BrasaColors.AccentText
                )
            }
            Spacer(Modifier.height(20.dp))

            // Ajuste de tiempo: eran `OutlinedButton` de 40dp con borde al 7% de opacidad,
            // prácticamente invisibles. Ahora son targets de 56dp con fondo propio.
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                RestAdjustButton("−30s", Modifier.weight(1f)) { onAdjustTime(-30) }
                RestAdjustButton("+30s", Modifier.weight(1f)) { onAdjustTime(30) }
                RestAdjustButton("Minimizar", Modifier.weight(1f)) { onCollapse() }
            }

            // Mensaje de estado: texto plano. En cápsula con borde parecía un botón.
            if (restMessage.isNotEmpty()) {
                Spacer(Modifier.height(20.dp))
                Text(
                    restMessage,
                    color = BrasaColors.TextPrimary,
                    fontFamily = BarlowCondensed,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 17.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(20.dp))
            } else {
                Spacer(Modifier.height(32.dp))
            }

            // Toggle: ¿Qué hacemos al terminar el descanso?
            GlassCard(modifier = Modifier.fillMaxWidth(), padding = 16.dp) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        "AL TERMINAR EL DESCANSO",
                        fontSize = 13.sp,
                        color = BrasaColors.TextSecondary,
                        letterSpacing = 1.sp
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .clip(RoundedCornerShape(25.dp))
                            .background(BrasaColors.Background.copy(alpha = 0.4f))
                            .border(1.dp, BrasaColors.Line, RoundedCornerShape(25.dp))
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize()
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .padding(4.dp)
                                    .clip(RoundedCornerShape(21.dp))
                                    .background(if (restNextAction == "serie") BrasaColors.Accent else Color.Transparent)
                                    .clickable { onToggleNextAction("serie") },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "Otra serie",
                                    color = if (restNextAction == "serie") BrasaColors.OnAccent else BrasaColors.TextSecondary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .padding(4.dp)
                                    .clip(RoundedCornerShape(21.dp))
                                    .background(if (restNextAction == "ejercicio") BrasaColors.TextPrimary else Color.Transparent)
                                    .clickable { onToggleNextAction("ejercicio") },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "Sig. ejercicio",
                                    color = if (restNextAction == "ejercicio") Color.Black else BrasaColors.TextSecondary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }
                }
            }

            // Lo más útil durante el descanso: qué viene. Con "Otra serie", la serie con su carga.
            if (restNextAction == "serie" && nextSetInfo.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                GlassCard(modifier = Modifier.fillMaxWidth(), padding = 14.dp) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "SIGUIENTE",
                            fontSize = 13.sp,
                            color = BrasaColors.AccentText,
                            letterSpacing = 1.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            nextSetInfo,
                            fontFamily = JetBrainsMono,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = BrasaColors.TextPrimary
                        )
                    }
                }
            }
            // Preview del siguiente ejercicio (solo visible cuando el toggle es "ejercicio")
            if (restNextAction == "ejercicio" && nextExerciseName.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                GlassCard(modifier = Modifier.fillMaxWidth(), padding = 12.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "SIGUIENTE EJERCICIO",
                                fontSize = 13.sp,
                                color = BrasaColors.TextPrimary,
                                letterSpacing = 1.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                nextExerciseName,
                                fontFamily = JetBrainsMono,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = BrasaColors.TextPrimary
                            )
                        }
                        if (nextExerciseMediaUrl.isNotEmpty()) {
                            Spacer(Modifier.width(12.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(BrasaColors.Control)
                                    .border(1.dp, BrasaColors.Line, RoundedCornerShape(8.dp))
                                    .clickable {
                                        try {
                                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(nextExerciseMediaUrl))
                                            context.startActivity(intent)
                                        } catch (_: Exception) {}
                                    }
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Default.PlayArrow,
                                    contentDescription = "Ver video del siguiente ejercicio",
                                    tint = BrasaColors.TextPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            TextButton(onClick = onSkip) {
                Text("Saltar descanso", color = BrasaColors.TextSecondary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            }
        }
        }
    }
}

@Composable
internal fun RestAdjustButton(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .height(56.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(BrasaColors.Control)
            .border(1.dp, BrasaColors.Line, RoundedCornerShape(16.dp))
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = BrasaColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
    }
}

/**
 * Modal grande mostrado cuando el descanso llega a 0. Requiere que el usuario
 * confirme explícitamente "Continuar" para avanzar de serie — así no se pierde
 * el hilo si estaba en otra app (ej. YouTube) cuando sonó la alarma.
 */
@Composable
internal fun RestCompletedContent(
    nextSetInfo: String,
    restNextAction: String,
    nextExerciseName: String,
    onContinue: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            Icons.Filled.CheckCircle,
            contentDescription = null,
            tint = BrasaColors.TextPrimary,
            modifier = Modifier.size(88.dp)
        )
        Spacer(Modifier.height(20.dp))
        Text(
            "¡DESCANSO TERMINADO!",
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = BrasaColors.TextSecondary,
            letterSpacing = 2.sp
        )
        Spacer(Modifier.height(8.dp))
        Text(
            if (restNextAction == "ejercicio") nextExerciseName else nextSetInfo,
            fontFamily = BarlowCondensed,
            fontSize = 26.sp,
            fontWeight = FontWeight.ExtraBold,
            color = BrasaColors.TextPrimary,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(40.dp))
        Button(
            onClick = onContinue,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = RoundedCornerShape(28.dp),
            colors = ButtonDefaults.buttonColors(containerColor = BrasaColors.Accent)
        ) {
            Text("Continuar", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = BrasaColors.OnAccent)
        }
    }
}
