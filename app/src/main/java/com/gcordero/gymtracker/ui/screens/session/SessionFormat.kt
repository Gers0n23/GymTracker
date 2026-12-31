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
import com.gcordero.gymtracker.ui.theme.AmberAccent
import com.gcordero.gymtracker.ui.theme.Background
import com.gcordero.gymtracker.ui.theme.Glass
import com.gcordero.gymtracker.ui.theme.GlassBorder
import com.gcordero.gymtracker.ui.theme.GreenAccent
import com.gcordero.gymtracker.ui.theme.Primary
import com.gcordero.gymtracker.ui.theme.PrimaryDim
import com.gcordero.gymtracker.ui.theme.PrimaryLight
import com.gcordero.gymtracker.ui.theme.RedAccent
import com.gcordero.gymtracker.ui.theme.Secondary
import com.gcordero.gymtracker.ui.theme.SpaceGrotesk
import com.gcordero.gymtracker.ui.theme.SurfaceElevated
import com.gcordero.gymtracker.ui.theme.SurfaceModal
import com.gcordero.gymtracker.ui.theme.TextMuted
import com.gcordero.gymtracker.ui.theme.TextPrimary
import com.gcordero.gymtracker.ui.theme.TextSecondary
import com.gcordero.gymtracker.ui.theme.diagonalTexture
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

// Formato de series y fechas que comparten la tarjeta del ejercicio y el historial.

/** "Hoy" / "Ayer" / "Hace N días", para no repetir fechas exactas en toda la pantalla. */
internal fun relativeDayLabel(date: java.util.Date?): String {
    if (date == null) return ""
    val days = ((System.currentTimeMillis() - date.time) / 86_400_000L).toInt()
    return when {
        days <= 0 -> "Hoy"
        days == 1 -> "Ayer"
        else -> "Hace $days días"
    }
}

/** Una sola serie formateada ("24×20", "42s", "8.5 km/h · 20 min") según el tipo de ejercicio. */
internal fun formatSet(set: SetRecord, type: ExerciseType): String = when (type) {
    ExerciseType.TIMED -> "${set.durationSeconds ?: 0}s"
    ExerciseType.CARDIO -> {
        val mins = (set.durationSeconds ?: 0) / 60
        listOfNotNull(
            set.speedKmh?.takeIf { it > 0 }?.let { "${it.formatInput()} km/h" },
            mins.takeIf { it > 0 }?.let { "$it min" }
        ).joinToString(" · ").ifEmpty { "—" }
    }
    ExerciseType.STRENGTH -> "${set.weight.formatInput()}×${set.reps}"
}

/** Resumen de series ("24×20 · 24×18 · ...") según el tipo de ejercicio. Sin calentamientos. */
internal fun setsSummary(sets: List<SetRecord>, type: ExerciseType): String {
    val effective = sets.filterNot { it.isWarmup }.ifEmpty { sets }
    return effective.joinToString("  ·  ") { formatSet(it, type) }
}

/** Puntaje comparable de una sesión completa: volumen (STRENGTH), duración (TIMED) o distancia (CARDIO). */
internal fun sessionScore(sets: List<SetRecord>, type: ExerciseType): Double {
    val effective = sets.filterNot { it.isWarmup }
    return when (type) {
        ExerciseType.STRENGTH -> effective.sumOf { it.weight * it.reps }
        ExerciseType.TIMED -> effective.sumOf { (it.durationSeconds ?: 0).toDouble() }
        ExerciseType.CARDIO -> effective.sumOf { it.distanceKm ?: 0.0 }
    }
}

internal fun formatSessionScore(score: Double, type: ExerciseType): String = when (type) {
    // Volumen (kg×reps) promediado: los decimales no aportan y alargaban la cifra.
    ExerciseType.STRENGTH -> "${kotlin.math.round(score).toLong()} kg"
    ExerciseType.TIMED -> "${score.toInt()} s"
    ExerciseType.CARDIO -> "${"%.2f".format(score)} km"
}
