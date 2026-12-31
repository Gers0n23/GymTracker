package com.gcordero.gymtracker.ui.screens.session

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Timer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.gcordero.gymtracker.domain.model.ExerciseType
import com.gcordero.gymtracker.ui.theme.AmberAccent
import com.gcordero.gymtracker.ui.theme.GreenAccent
import com.gcordero.gymtracker.ui.theme.Primary
import com.gcordero.gymtracker.ui.theme.Danger
import com.gcordero.gymtracker.ui.theme.Secondary
import com.gcordero.gymtracker.ui.theme.TextSecondary
import com.gcordero.gymtracker.ui.design.BrasaColors

/**
 * Tokens del módulo de sesión, equivalente a `NutritionTokens` para nutrición.
 *
 * Sin este archivo, `ActiveSessionScreen` reinventaba lo suyo: un `typeColor()` privado que
 * también necesitan RoutineDetail y SessionDetail, un rojo puro hardcodeado, y un uso de color
 * sin sistema — verde significaba a la vez "ejercicio completado", "serie extra" y "terminar
 * entrenamiento"; ámbar significaba a la vez "estás editando" y "cuidado, descarga".
 *
 * Rediseño Brasa + Instrumento (dic 2026): "ahora" es el naranja único de la app, "hecho" es
 * blanco y el récord usa el naranja claro. Ver docs/diseno/brasa-instrumento.md.
 *
 * ## Regla cromática (cuatro estados, legibles a 2 m)
 *
 * | Color  | Significado único |
 * |--------|-------------------|
 * | indigo | **ahora** — lo que estás haciendo en este momento |
 * | verde  | **hecho** — trabajo efectivo completado |
 * | ámbar  | **logro** — récord personal, y nada más |
 * | rojo   | **cuidado** — advertencia o acción destructiva |
 *
 * El deload pasó de ámbar a rojo suave justamente para no competir con el PR, que es la única
 * celebración del flujo y necesita un color propio.
 */
object SessionTokens {
    /** Lo que estás haciendo ahora: serie en curso, ejercicio activo, CTA principal. */
    val Now: Color = BrasaColors.Accent

    /** Trabajo efectivo completado. Nunca se usa para calentamiento ni para "terminar". */
    val Done: Color = BrasaColors.TextPrimary

    /** Logro. Uso exclusivo: récord personal. */
    val Achievement: Color = BrasaColors.AccentText

    /** Advertencia o acción destructiva: señal de descarga, borrar serie, abandonar. */
    val Caution: Color = BrasaColors.Danger

    /** Pendiente / secundario. Sustituye a `TextMuted`, que no llega a contraste AA. */
    val Pending: Color = BrasaColors.TextSecondary

    /** Carril inactivo de las barras de progreso (ejercicios, series). Del mockup 2a: #262626. */
    val ProgressTrack: Color = BrasaColors.Line

    /**
     * Tramo del carril de series que ya tiene datos registrados, pero no es la serie en curso.
     *
     * Un gris apenas más claro que [ProgressTrack], no un color con significado: el carril indica
     * en qué serie estás, y sin este tercer estado no se veía cuántas llevabas hechas. Verde o
     * ámbar aquí competirían con el CTA y con el récord.
     */
    val ProgressTrackFilled: Color = BrasaColors.TextPrimary
}

/**
 * Estado visual de una serie dentro del ejercicio en curso.
 *
 * Antes no existía ninguna representación de "serie completada" —ni color ni forma— porque la UI
 * no mostraba las series hechas en absoluto.
 */
enum class SetState {
    /** Aún no registrada. */
    PENDING,

    /** La que estás registrando ahora. */
    ACTIVE,

    /** Registrada con trabajo real. */
    DONE,

    /** Aproximación: no cuenta para volumen, PR ni motor de progresión. */
    WARMUP,

    /** Superó la mejor marca histórica del ejercicio. */
    RECORD
}

val SetState.accent: Color
    get() = when (this) {
        SetState.PENDING -> SessionTokens.Pending
        SetState.ACTIVE -> SessionTokens.Now
        SetState.DONE -> SessionTokens.Done
        SetState.WARMUP -> SessionTokens.Pending
        SetState.RECORD -> SessionTokens.Achievement
    }

/**
 * Color de acento por tipo de ejercicio. Vivía como `private fun typeColor()` dentro de
 * `ActiveSessionScreen`, así que ninguna otra pantalla podía ser consistente con él.
 */
val ExerciseType.accent: Color
    get() = when (this) {
        ExerciseType.STRENGTH -> Primary
        ExerciseType.TIMED -> AmberAccent
        ExerciseType.CARDIO -> Secondary
    }

/** Icono por tipo de ejercicio, en vez de los emojis sueltos que quedaban en los botones. */
val ExerciseType.icon: ImageVector
    get() = when (this) {
        ExerciseType.STRENGTH -> Icons.Filled.FitnessCenter
        ExerciseType.TIMED -> Icons.Filled.Timer
        ExerciseType.CARDIO -> Icons.Filled.DirectionsRun
    }
