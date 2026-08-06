package com.gcordero.gymtracker.session

import com.gcordero.gymtracker.domain.model.Exercise
import com.gcordero.gymtracker.domain.model.ExerciseType
import com.gcordero.gymtracker.domain.model.SetRecord
import com.gcordero.gymtracker.domain.util.ExerciseSessionLog
import com.gcordero.gymtracker.domain.util.ProgressionEngine
import com.gcordero.gymtracker.domain.util.ProgressionSuggestion
import com.gcordero.gymtracker.domain.model.TrainingLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Fija las reglas del registro de ejercicios que antes fallaban en silencio.
 *
 * El flujo de sesión activa guardaba series que el usuario nunca hizo, aplicaba el mismo descanso
 * de 90 s a todo, y sugería saltos de carga imposibles de ejecutar. Todo eso es invisible en una
 * captura de pantalla y solo se detecta con los datos en la mano, así que conviene tenerlo atado.
 */
class SessionLoggingTest {

    // ── hasRealWork: qué cuenta como serie registrada ─────────────────────────

    @Test
    fun `una serie sembrada sin trabajo no cuenta`() {
        // Es exactamente lo que ActiveSessionViewModel crea por cada ejercicio al iniciar sesión.
        val placeholder = SetRecord(exerciseId = "e1", setNumber = 1, weight = 60.0, reps = 0)
        assertFalse(placeholder.hasRealWork)
    }

    @Test
    fun `una serie con reps cuenta aunque el peso sea cero`() {
        // Peso corporal: dominadas, fondos, flexiones.
        val bodyweight = SetRecord(exerciseId = "e1", setNumber = 1, weight = 0.0, reps = 8)
        assertTrue(bodyweight.hasRealWork)
    }

    @Test
    fun `una serie cronometrada cuenta por su duracion`() {
        val plank = SetRecord(exerciseId = "e1", setNumber = 1, reps = 0, durationSeconds = 45)
        assertTrue(plank.hasRealWork)
    }

    // ── Descansos por patrón ──────────────────────────────────────────────────

    @Test
    fun `un restSeconds explicito siempre manda`() {
        val ex = Exercise(muscleGroup = "Piernas", equipment = "Barra", restSeconds = 60)
        assertEquals(60, ex.effectiveRestSeconds)
    }

    @Test
    fun `un basico de tren inferior descansa mas que un aislamiento`() {
        val squat = Exercise(muscleGroup = "Piernas Cuádriceps", equipment = "Barra")
        val curl = Exercise(muscleGroup = "Bíceps", equipment = "Mancuerna")
        assertTrue(
            "La sentadilla necesita más descanso que un curl",
            squat.effectiveRestSeconds > curl.effectiveRestSeconds
        )
        assertEquals(180, squat.effectiveRestSeconds)
        assertEquals(75, curl.effectiveRestSeconds)
    }

    @Test
    fun `core y ejercicios cronometrados descansan poco`() {
        val plank = Exercise(muscleGroup = "Core", exerciseType = ExerciseType.TIMED.name)
        assertEquals(45, plank.effectiveRestSeconds)
    }

    // ── Incremento de carga dimensionado ──────────────────────────────────────

    private fun sessionsHittingTop(weight: Double, reps: Int, count: Int = 2): List<ExerciseSessionLog> =
        (0 until count).map { i ->
            ExerciseSessionLog(
                timestampMs = System.currentTimeMillis() - i * 86_400_000L,
                sets = listOf(
                    SetRecord(exerciseId = "e1", setNumber = 1, weight = weight, reps = reps),
                    SetRecord(exerciseId = "e1", setNumber = 2, weight = weight, reps = reps)
                )
            )
        }

    @Test
    fun `no sugiere un salto del 42 por ciento en una elevacion lateral`() {
        // 6 kg + 2.5 kg fijos era +42%: imposible de ejecutar y quema la confianza en el motor.
        val lateralRaise = Exercise(
            muscleGroup = "Hombros",
            equipment = "Mancuerna",
            repMin = 10,
            repMax = 12
        )
        val suggestion = ProgressionEngine.suggestNextLoad(
            lateralRaise,
            sessionsHittingTop(weight = 6.0, reps = 12),
            TrainingLevel.INTERMEDIATE
        )
        assertTrue(suggestion is ProgressionSuggestion.IncreaseWeight)
        val delta = (suggestion as ProgressionSuggestion.IncreaseWeight).deltaKg
        assertTrue("El incremento ($delta kg) no debería superar el 25% de 6 kg", delta <= 2.0)
    }

    @Test
    fun `en sentadilla pesada si sugiere un salto grande`() {
        val squat = Exercise(
            muscleGroup = "Piernas Cuádriceps",
            equipment = "Barra",
            repMin = 6,
            repMax = 8
        )
        val suggestion = ProgressionEngine.suggestNextLoad(
            squat,
            sessionsHittingTop(weight = 100.0, reps = 8),
            TrainingLevel.INTERMEDIATE
        )
        assertTrue(suggestion is ProgressionSuggestion.IncreaseWeight)
        assertEquals(5.0, (suggestion as ProgressionSuggestion.IncreaseWeight).deltaKg, 0.01)
    }

    @Test
    fun `el mensaje nombra el peso objetivo de hoy, no de la proxima vez`() {
        val bench = Exercise(muscleGroup = "Pecho", equipment = "Barra", repMin = 6, repMax = 8)
        val suggestion = ProgressionEngine.suggestNextLoad(
            bench,
            sessionsHittingTop(weight = 60.0, reps = 8),
            TrainingLevel.INTERMEDIATE
        )
        assertTrue(
            "El copy debe decir la cifra concreta de hoy: ${suggestion.message}",
            suggestion.message.contains("Hoy:")
        )
        assertFalse(
            "El copy no debe posponer la acción a otra sesión: ${suggestion.message}",
            suggestion.message.contains("la próxima vez")
        )
    }

    // ── Progresión de ejercicios cronometrados ────────────────────────────────

    @Test
    fun `una plancha progresa por tiempo`() {
        val plank = Exercise(
            muscleGroup = "Core",
            exerciseType = ExerciseType.TIMED.name,
            durationSeconds = 40
        )
        val history = (0 until 2).map { i ->
            ExerciseSessionLog(
                timestampMs = System.currentTimeMillis() - i * 86_400_000L,
                sets = listOf(SetRecord(exerciseId = "e1", setNumber = 1, durationSeconds = 45))
            )
        }
        val suggestion = ProgressionEngine.suggestNextLoad(plank, history, TrainingLevel.INTERMEDIATE)
        assertTrue(
            "TIMED debería sugerir subir el tiempo, no quedarse sin guía: ${suggestion.message}",
            suggestion is ProgressionSuggestion.IncreaseWeight
        )
        // Mejor serie 45 s + incremento mínimo de 5 s: el mensaje debe dar la cifra concreta.
        assertTrue(
            "Debe nombrar el nuevo objetivo en segundos: ${suggestion.message}",
            suggestion.message.contains("50s")
        )
    }

    @Test
    fun `sin historial no inventa una carga`() {
        val ex = Exercise(muscleGroup = "Pecho", equipment = "Barra")
        val suggestion = ProgressionEngine.suggestNextLoad(ex, emptyList(), TrainingLevel.INTERMEDIATE)
        assertTrue(suggestion is ProgressionSuggestion.NoHistory)
    }
}
