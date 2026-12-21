package com.gcordero.gymtracker.session

import com.gcordero.gymtracker.domain.model.Exercise
import com.gcordero.gymtracker.domain.model.ExerciseType
import com.gcordero.gymtracker.domain.model.SetRecord
import com.gcordero.gymtracker.domain.model.WorkoutSession
import com.gcordero.gymtracker.domain.model.estimateBaseSeconds
import com.gcordero.gymtracker.domain.model.estimateRemainingSeconds
import com.gcordero.gymtracker.domain.model.estimateWorkout
import com.gcordero.gymtracker.domain.model.fitToBudget
import com.gcordero.gymtracker.domain.util.DurationCalibration
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkoutDurationTest {

    private fun ex(
        id: String,
        equipment: String = "Mancuerna",
        muscle: String = "Pecho",
        sets: Int = 3,
        rest: Int? = 90,
        unilateral: Boolean = false,
        type: ExerciseType = ExerciseType.STRENGTH,
        duration: Int? = null
    ) = Exercise(
        id = id, routineId = "r1", name = id, muscleGroup = muscle, equipment = equipment,
        targetSets = sets, repMin = 8, repMax = 12, restSeconds = rest,
        isUnilateral = unilateral, exerciseType = type.name, durationSeconds = duration
    )

    // "Mínimo Viable · Día 1" del catálogo: el seeder lo anunciaba en 40 min.
    private val minimoViable = listOf(
        ex("Sentadilla Goblet", muscle = "Cuádriceps"),
        ex("Press Banca Mancuernas"),
        ex("Remo con Mancuerna", muscle = "Espalda"),
        ex("PMR Mancuernas", muscle = "Isquiotibiales"),
        ex("Dead Bug", muscle = "Core", sets = 2, rest = 45)
    )

    @Test
    fun `rutina corta ya no se estima en 40 min`() {
        val minutes = estimateWorkout(minimoViable).minutes
        assertTrue("estimó $minutes", minutes in 45..60)
    }

    @Test
    fun `unilateral tarda mas que bilateral`() {
        val bilateral = estimateBaseSeconds(listOf(ex("a")))
        val unilateral = estimateBaseSeconds(listOf(ex("a", unilateral = true)))
        assertTrue(unilateral > bilateral)
    }

    @Test
    fun `basico con barra suma aproximacion y montaje`() {
        val withBar = estimateBaseSeconds(listOf(ex("Sentadilla", equipment = "Barra", muscle = "Cuádriceps", rest = 120)))
        val withDb = estimateBaseSeconds(listOf(ex("Goblet", muscle = "Cuádriceps", rest = 120)))
        assertTrue(withBar - withDb >= 180)
    }

    @Test
    fun `cardio usa la duracion prescrita`() {
        val cardio = ex("Trotadora", type = ExerciseType.CARDIO, sets = 1, duration = 20 * 60)
        // Abre la rutina con cardio: ese bloque es la entrada en calor, no se suman 8 min aparte.
        assertEquals(20 * 60 + 90, estimateBaseSeconds(listOf(cardio)))
    }

    @Test
    fun `lo que falta baja a medida que se registran series`() {
        val all = estimateRemainingSeconds(minimoViable, emptyMap())
        val after = estimateRemainingSeconds(minimoViable, mapOf("Sentadilla Goblet" to 3))
        assertTrue(after < all)
        assertEquals(0, estimateRemainingSeconds(minimoViable, minimoViable.associate { it.id to it.targetSets }))
    }

    @Test
    fun `ajuste al tiempo no toca los basicos`() {
        val routine = listOf(
            ex("Sentadilla", equipment = "Barra", muscle = "Cuádriceps", sets = 4, rest = 180),
            ex("Press Banca", equipment = "Barra", sets = 4, rest = 150),
            ex("Aperturas", sets = 4),
            ex("Curl", muscle = "Bíceps", sets = 4),
            ex("Extensión Tríceps", muscle = "Tríceps", sets = 4),
            ex("Elevaciones Laterales", muscle = "Hombros", sets = 4)
        )
        val full = estimateWorkout(routine).minutes
        val fit = fitToBudget(routine, budgetMinutes = 60)
        assertTrue("completa: $full", full > 60)
        assertTrue(fit.changes.isNotEmpty())
        assertTrue(fit.estimatedMinutes <= 60 || !fit.fits)
        val squat = fit.exercises.first { it.id == "Sentadilla" }
        assertEquals(4, squat.targetSets)
        assertTrue(fit.exercises.any { it.id == "Press Banca" && it.targetSets == 4 })
    }

    @Test
    fun `calibracion aprende que el usuario tarda mas`() {
        val routine = minimoViable
        val base = estimateBaseSeconds(routine)
        val sessions = (1..3).map { i ->
            WorkoutSession(
                id = "s$i", routineId = "r1",
                startTime = Timestamp(1_000_000L * i, 0),
                endTime = Timestamp(1_000_000L * i + (base * 1.5).toLong(), 0)
            )
        }
        val sets = sessions.flatMap { s ->
            routine.flatMap { e ->
                (1..e.targetSets).map { n ->
                    SetRecord(sessionId = s.id, exerciseId = e.id, exerciseName = e.name, setNumber = n, weight = 20.0, reps = 10)
                }
            }
        }
        val calibration = DurationCalibration.compute(sessions, sets, mapOf("r1" to routine))
        val (factor, samples) = calibration.factorFor("r1")
        assertEquals(1.5, factor, 0.01)
        assertEquals(3, samples)
        // Una rutina sin historial propio usa el factor global.
        assertEquals(1.5, calibration.factorFor("otra").first, 0.01)
    }

    @Test
    fun `cortar la rutina a la mitad no hace parecer al usuario mas rapido`() {
        val routine = minimoViable
        // Hizo solo los 2 primeros ejercicios, al ritmo exacto del modelo.
        val done = routine.take(2)
        val doneSeconds = estimateBaseSeconds(done)
        val sessions = (1..2).map { i ->
            WorkoutSession(
                id = "s$i", routineId = "r1",
                startTime = Timestamp(1_000_000L * i, 0),
                endTime = Timestamp(1_000_000L * i + doneSeconds, 0)
            )
        }
        val sets = sessions.flatMap { s ->
            done.flatMap { e ->
                (1..e.targetSets).map { SetRecord(sessionId = s.id, exerciseId = e.id, exerciseName = e.name, reps = 10) }
            }
        }
        val factor = DurationCalibration.compute(sessions, sets, mapOf("r1" to routine)).factorFor("r1").first
        assertEquals(1.0, factor, 0.01)
    }
}
