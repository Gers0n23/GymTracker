package com.gcordero.gymtracker.data.util

import android.content.Context

/**
 * Recuerda qué pistas contextuales de la sesión activa ya vio el usuario.
 *
 * Antes había una sola bandera global para un tutorial de 4 pantallas modales que se interponían
 * entre el usuario y su primer ejercicio: aparecían de pie en el gimnasio, con el ánimo alto y
 * listo para levantar, y explicaban cosas (RIR, cronómetro, cardio) que aún no estaban en
 * pantalla — o que no se verían hasta tres semanas después.
 *
 * Ahora cada pista tiene su propia bandera y se dispara en el instante en que su habilidad hace
 * falta, que es cuando el usuario está dispuesto a leerla.
 */
object ExerciseLoggingTutorialPreferences {
    private const val PREFS_NAME = "gymtracker_tutorial_prefs"

    /** Bandera del tutorial modal antiguo. Se conserva para no volver a mostrarlo a quien ya lo vio. */
    private const val KEY_SEEN_EXERCISE_LOGGING = "seen_exercise_logging_tutorial"

    /** Identificadores de las pistas contextuales. */
    enum class Hint(val key: String) {
        /** Campo de peso vacío y sin histórico: "¿cuánto peso uso?". */
        FIRST_WEIGHT("hint_first_weight"),

        /** Primera vez que aparece la fila de RIR. */
        RIR("hint_rir"),

        /** Primera vez que se cierra una serie y arranca el descanso. */
        REST("hint_rest"),

        /** Primer ejercicio cronometrado (plancha, isométrico). */
        TIMED("hint_timed"),

        /** Primer bloque de cardio. */
        CARDIO("hint_cardio")
    }

    fun hasSeenTutorial(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_SEEN_EXERCISE_LOGGING, false)

    fun markTutorialSeen(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_SEEN_EXERCISE_LOGGING, true)
            .apply()
    }

    fun hasSeen(context: Context, hint: Hint): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(hint.key, false)

    fun markSeen(context: Context, hint: Hint) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(hint.key, true)
            .apply()
    }
}
