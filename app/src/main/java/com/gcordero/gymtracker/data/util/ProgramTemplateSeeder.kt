package com.gcordero.gymtracker.data.util

import android.util.Log
import com.gcordero.gymtracker.data.repository.ExerciseCatalogRepository
import com.gcordero.gymtracker.data.repository.ProgramTemplateRepository
import com.gcordero.gymtracker.domain.model.CatalogExercise
import com.gcordero.gymtracker.domain.model.EquipmentProfile
import com.gcordero.gymtracker.domain.model.ProgramDay
import com.gcordero.gymtracker.domain.model.ProgramExercise
import com.gcordero.gymtracker.domain.model.ProgramTemplate
import com.gcordero.gymtracker.domain.model.SplitType
import com.gcordero.gymtracker.domain.model.TrainingGoal
import com.gcordero.gymtracker.domain.model.TrainingLevel

/**
 * Pobla `program_templates/` (roadmap §16.4 paso 3, rediseno-rutinas.md §6-7).
 *
 * Nota de alcance (igual criterio que `ExerciseCatalogSeeder`): **7 programas, no 9**. Se
 * priorizaron los 4 de novato (rediseno-rutinas.md §7, incluyendo la variante `HOME_DUMBBELL`
 * que el propio documento marca como crítica para no repetir el error de un wizard que
 * recomienda gimnasio completo a quien entrena en casa) y 3 de intermedio. Se dejan fuera los
 * 2 programas Pro con periodización (`WeekOverride`, deloads programados) — dependen de campos
 * (`progressionRule`, `weekOverrides`) que se deferieron de `ProgramExercise` en esta pasada
 * porque solo tienen sentido una vez que exista el motor de progresión (Fase G del roadmap).
 *
 * `weeklySetsPerMuscle` se calcula sumando `targetSets` reales por `muscleGroupSnapshot` en
 * vez de tipearse a mano — es la red de seguridad que el propio documento pide (§6.1) contra
 * el hallazgo #1 del roadmap (rutina "Cuádriceps + Glúteos" sin ningún ejercicio de glúteo).
 */
object ProgramTemplateSeeder {
    private const val TAG = "ProgramTemplateSeeder"

    suspend fun seedIfEmpty(
        catalogRepository: ExerciseCatalogRepository,
        templateRepository: ProgramTemplateRepository
    ): Result<Unit> {
        return try {
            if (templateRepository.isPopulated()) {
                Log.d(TAG, "Los programas ya están poblados. No se hace nada.")
                return Result.success(Unit)
            }
            val catalog = catalogRepository.getAllExercises()
            if (catalog.isEmpty()) {
                Log.w(TAG, "El catálogo de ejercicios está vacío; no se pueden sembrar programas todavía.")
                return Result.success(Unit)
            }
            val byName = catalog.associateBy { it.name }
            val templates = buildTemplates(byName)
            templates.forEach { templateRepository.addTemplate(it) }
            Log.d(TAG, "Programas sembrados: ${templates.size}.")
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Error al poblar los programas: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Resuelve un ejercicio del catálogo ya sembrado por nombre exacto y arma su
     * [ProgramExercise]. Lanza si el nombre no existe — un typo aquí debe romper el seeding
     * de forma ruidosa, no publicar un programa con un ejercicio fantasma.
     */
    private fun pe(
        byName: Map<String, CatalogExercise>,
        order: Int,
        name: String,
        sets: Int,
        repMin: Int,
        repMax: Int,
        restSeconds: Int,
        targetRir: Int? = null,
        isUnilateral: Boolean = false
    ): ProgramExercise {
        val catalogExercise = byName[name]
            ?: error("ProgramTemplateSeeder: \"$name\" no existe en el catálogo ya sembrado")
        return ProgramExercise(
            order = order,
            catalogExerciseId = catalogExercise.id,
            nameSnapshot = catalogExercise.name,
            muscleGroupSnapshot = catalogExercise.muscleGroup,
            targetSets = sets,
            repMin = repMin,
            repMax = repMax,
            targetRir = targetRir,
            restSeconds = restSeconds,
            isUnilateral = isUnilateral || catalogExercise.isUnilateral
        )
    }

    private fun day(dayIndex: Int, name: String, focus: String, exercises: List<ProgramExercise>): ProgramDay {
        val muscleGroups = exercises.map { it.muscleGroupSnapshot }.distinct()
        return ProgramDay(dayIndex = dayIndex, name = name, focus = focus, muscleGroups = muscleGroups, exercises = exercises)
    }

    /** Suma `targetSets` real por músculo a través de todos los días — nunca a mano. */
    private fun weeklySets(days: List<ProgramDay>): Map<String, Int> =
        days.flatMap { it.exercises }
            .groupBy { it.muscleGroupSnapshot }
            .mapValues { (_, exs) -> exs.sumOf { it.targetSets } }

    private fun buildTemplates(byName: Map<String, CatalogExercise>): List<ProgramTemplate> {
        fun e(order: Int, name: String, sets: Int, repMin: Int, repMax: Int, restSeconds: Int, rir: Int? = null, unilateral: Boolean = false) =
            pe(byName, order, name, sets, repMin, repMax, restSeconds, rir, unilateral)

        // ============================================================
        // NOVATO
        // ============================================================

        val baseFullBodyDays = listOf(
            day(1, "Día 1 · Full Body A", "Empuje + tren inferior", listOf(
                e(0, "Press de Banca con Mancuernas", 3, 8, 12, 90),
                e(1, "Remo con Mancuerna", 3, 8, 12, 90),
                e(2, "Prensa de Piernas", 3, 10, 15, 90),
                e(3, "Elevaciones Laterales con Mancuernas", 3, 12, 15, 60),
                e(4, "Curl Femoral", 3, 10, 15, 60),
                e(5, "Dead Bug", 3, 10, 12, 45)
            )),
            day(2, "Día 2 · Full Body B", "Tracción + cadera", listOf(
                e(0, "Sentadilla Goblet", 3, 8, 12, 90),
                e(1, "Jalón al Pecho", 3, 8, 12, 90),
                e(2, "Press de Hombros con Mancuernas", 3, 8, 12, 90),
                e(3, "Peso Muerto Rumano con Mancuernas", 3, 8, 12, 90),
                e(4, "Curl con Mancuernas Alterno", 3, 10, 12, 60),
                e(5, "Extensión de Tríceps sobre Cabeza", 3, 10, 12, 60)
            )),
            day(3, "Día 3 · Full Body C", "Volumen general", listOf(
                e(0, "Press Inclinado con Mancuernas", 3, 8, 12, 90),
                e(1, "Remo Sentado en Máquina", 3, 8, 12, 90),
                e(2, "Zancadas", 3, 10, 12, 90, unilateral = true),
                e(3, "Puente de Glúteos", 3, 12, 15, 60),
                e(4, "Pájaros / Vuelos Posteriores", 3, 12, 15, 60),
                e(5, "Crunch", 3, 15, 20, 45)
            ))
        )
        val baseFullBody = ProgramTemplate(
            slug = "base-full-body",
            name = "Base Full Body",
            subtitle = "3 días, cuerpo completo, para empezar en serio",
            level = TrainingLevel.BEGINNER.name,
            goal = TrainingGoal.HYPERTROPHY.name,
            splitType = SplitType.FULL_BODY.name,
            daysPerWeek = 3,
            durationWeeks = 8,
            estimatedSessionMinutes = 50,
            equipmentProfile = EquipmentProfile.FULL_GYM.name,
            minExperienceMonths = 0,
            forWhom = "Nunca entrenaste con pesas o volviste después de mucho tiempo y quieres una base sólida.",
            notForWhom = "Ya entrenas hace más de 6 meses — te vas a quedar corto de volumen. Mira Torso/Pierna 4 días.",
            whyThis = "Entrena cada grupo muscular 3 veces por semana, que es lo que más rinde cuando recién partes.",
            authorNote = "Sube el peso cuando completes el rango de reps alto en las 3 series con buena técnica.",
            weeklySetsPerMuscle = weeklySets(baseFullBodyDays),
            days = baseFullBodyDays
        )

        val machinesDays = listOf(
            day(1, "Día 1", "Cuerpo completo en máquinas", listOf(
                e(0, "Chest Press en Máquina", 3, 10, 12, 90),
                e(1, "Remo Sentado en Máquina", 3, 10, 12, 90),
                e(2, "Prensa de Piernas", 3, 10, 15, 90),
                e(3, "Elevaciones Laterales en Máquina", 3, 12, 15, 60),
                e(4, "Curl Femoral", 3, 10, 15, 60),
                e(5, "Extensión Lumbar en Máquina", 2, 12, 15, 60)
            )),
            day(2, "Día 2", "Cuerpo completo en máquinas", listOf(
                e(0, "Press de Hombros en Máquina", 3, 10, 12, 90),
                e(1, "Jalón al Pecho", 3, 10, 12, 90),
                e(2, "Extensión de Cuádriceps", 3, 12, 15, 60),
                e(3, "Hip Thrust en Máquina", 3, 10, 15, 90),
                e(4, "Curl Bíceps en Máquina", 3, 10, 12, 60),
                e(5, "Fondos Asistidos en Máquina", 3, 10, 12, 60)
            )),
            day(3, "Día 3", "Cuerpo completo en máquinas", listOf(
                e(0, "Pec Deck / Aperturas en Máquina", 3, 12, 15, 60),
                e(1, "Remo en Máquina Alta (Y-Row)", 3, 10, 12, 90),
                e(2, "Hack Squat en Máquina", 3, 10, 12, 90),
                e(3, "Abductores en Máquina", 2, 15, 20, 45),
                e(4, "Gemelos en Máquina", 3, 12, 15, 60),
                e(5, "Crunch", 3, 15, 20, 45)
            ))
        )
        val machinesOnly = ProgramTemplate(
            slug = "primera-vez-maquinas",
            name = "Primera vez en el gym (Máquinas)",
            subtitle = "3 días, solo máquinas, sin miedo a la barra todavía",
            level = TrainingLevel.BEGINNER.name,
            goal = TrainingGoal.GENERAL_HEALTH.name,
            splitType = SplitType.FULL_BODY.name,
            daysPerWeek = 3,
            durationWeeks = 8,
            estimatedSessionMinutes = 45,
            equipmentProfile = EquipmentProfile.MACHINES_ONLY.name,
            minExperienceMonths = 0,
            forWhom = "Llegas solo a un gimnasio y no te sientes listo para el rack de sentadillas o el área de barras libres.",
            notForWhom = "Ya te sientes cómodo con barra libre — vas a progresar más rápido con Base Full Body.",
            whyThis = "La máquina no es \"peor\": es el andamio que te deja entrenar sin que nadie tenga que corregirte la técnica.",
            authorNote = "Cuando lleves 8 semanas cómodo aquí, prueba Base Full Body con barra y mancuernas.",
            weeklySetsPerMuscle = weeklySets(machinesDays),
            days = machinesDays
        )

        val minimoViableDays = listOf(
            day(1, "Día 1", "Cuerpo completo", listOf(
                e(0, "Sentadilla Goblet", 3, 8, 12, 90),
                e(1, "Press de Banca con Mancuernas", 3, 8, 12, 90),
                e(2, "Remo con Mancuerna", 3, 8, 12, 90),
                e(3, "Peso Muerto Rumano con Mancuernas", 3, 8, 12, 90),
                e(4, "Dead Bug", 2, 10, 12, 45)
            )),
            day(2, "Día 2", "Cuerpo completo", listOf(
                e(0, "Zancadas", 3, 10, 12, 90, unilateral = true),
                e(1, "Press de Hombros con Mancuernas", 3, 8, 12, 90),
                e(2, "Jalón al Pecho", 3, 8, 12, 90),
                e(3, "Hip Thrust con Mancuerna", 3, 10, 15, 90),
                e(4, "Curl con Mancuernas Alterno", 2, 10, 12, 60)
            ))
        )
        val minimoViable = ProgramTemplate(
            slug = "minimo-viable",
            name = "Mínimo Viable",
            subtitle = "2 días, para cuando de verdad no tienes más tiempo",
            level = TrainingLevel.BEGINNER.name,
            goal = TrainingGoal.GENERAL_HEALTH.name,
            splitType = SplitType.FULL_BODY.name,
            daysPerWeek = 2,
            durationWeeks = 0,
            estimatedSessionMinutes = 40,
            equipmentProfile = EquipmentProfile.FULL_GYM.name,
            minExperienceMonths = 0,
            forWhom = "Dices \"no tengo tiempo\" y es verdad. Dos días bien hechos ganan a cinco abandonados en la semana 3.",
            notForWhom = "Puedes entrenar 3 días o más — vas a progresar más rápido con Base Full Body.",
            whyThis = "Todo el cuerpo, cada sesión, sin días que puedas saltarte sin sentir que perdiste la semana entera.",
            authorNote = "No tiene fecha de término: es tu programa base mientras el tiempo sea el limitante real.",
            weeklySetsPerMuscle = weeklySets(minimoViableDays),
            days = minimoViableDays
        )

        val homeDays = listOf(
            day(1, "Día 1", "Empuje + cuádriceps", listOf(
                e(0, "Flexiones de Pecho (Push-ups)", 3, 8, 15, 90),
                e(1, "Remo Invertido (Peso Corporal)", 3, 8, 12, 90),
                e(2, "Sentadilla con Peso Corporal (Air Squat)", 3, 12, 20, 90),
                e(3, "Elevación Lateral con Banda", 3, 12, 15, 60),
                e(4, "Puente de Isquios a Una Pierna", 3, 10, 15, 60, unilateral = true),
                e(5, "Dead Bug", 3, 10, 12, 45)
            )),
            day(2, "Día 2", "Pierna + tirón con banda", listOf(
                e(0, "Sentadilla Búlgara", 3, 8, 12, 90, unilateral = true),
                e(1, "Press de Pecho con Banda", 3, 12, 15, 60),
                e(2, "Jalón con Banda", 3, 12, 15, 60),
                e(3, "Puente de Glúteos", 3, 12, 15, 60),
                e(4, "Curl Martillo", 3, 10, 12, 60),
                e(5, "Flexiones de Tríceps (Diamond Push-up)", 3, 8, 12, 60)
            )),
            day(3, "Día 3", "Unilateral + hombro", listOf(
                e(0, "Step-up con Mancuernas", 3, 10, 12, 90, unilateral = true),
                e(1, "Pike Push-up", 3, 8, 12, 90),
                e(2, "Remo con Mancuerna", 3, 10, 12, 90),
                e(3, "Peso Muerto Rumano con Mancuernas", 3, 10, 12, 90),
                e(4, "Vuelos Posteriores con Banda", 2, 12, 15, 60),
                e(5, "Elevación de Talones con Mancuerna a Una Pierna", 3, 12, 15, 45, unilateral = true)
            ))
        )
        val home = ProgramTemplate(
            slug = "full-body-en-casa",
            name = "Full Body en Casa",
            subtitle = "3 días, mancuernas y banda, sin salir de casa",
            level = TrainingLevel.BEGINNER.name,
            goal = TrainingGoal.HYPERTROPHY.name,
            splitType = SplitType.FULL_BODY.name,
            daysPerWeek = 3,
            durationWeeks = 8,
            estimatedSessionMinutes = 45,
            equipmentProfile = EquipmentProfile.HOME_DUMBBELL.name,
            minExperienceMonths = 0,
            forWhom = "Entrenas en casa o donde te alcance con mancuernas, banda y tu propio peso.",
            notForWhom = "Tienes acceso a un gimnasio completo — vas a progresar más rápido con más variedad de carga.",
            whyThis = "Mismo esqueleto que Base Full Body, pensado desde cero para lo que de verdad tienes disponible.",
            authorNote = "Si no tienes banda, salta esos ejercicios — no los reemplaces por más series de lo que ya hiciste ese día.",
            weeklySetsPerMuscle = weeklySets(homeDays),
            days = homeDays
        )

        // ============================================================
        // INTERMEDIO
        // ============================================================

        val torsoPiernaDays = listOf(
            day(1, "Día 1 · Torso A", "Empuje + tracción, pesado", listOf(
                e(0, "Press de Banca con Barra", 4, 6, 10, 120, rir = 2),
                e(1, "Remo con Barra", 4, 6, 10, 120, rir = 2),
                e(2, "Press Militar con Barra", 3, 8, 10, 90, rir = 2),
                e(3, "Jalón Agarre Estrecho", 3, 10, 12, 90, rir = 2),
                e(4, "Elevaciones Laterales con Mancuernas", 3, 12, 15, 60, rir = 1),
                e(5, "Curl Bíceps con Barra", 3, 10, 12, 60, rir = 1),
                e(6, "Extensión de Tríceps en Polea", 3, 10, 12, 60, rir = 1)
            )),
            day(2, "Día 2 · Pierna A", "Cuádriceps dominante", listOf(
                e(0, "Sentadilla", 4, 6, 10, 150, rir = 2),
                e(1, "Peso Muerto Rumano", 3, 8, 10, 120, rir = 2),
                e(2, "Prensa de Piernas", 3, 10, 15, 90, rir = 1),
                e(3, "Hip Thrust con Barra", 3, 8, 12, 90, rir = 2),
                e(4, "Gemelos en Máquina", 4, 12, 15, 60, rir = 1),
                e(5, "Ab Wheel Rollout (Rueda Abdominal)", 3, 8, 12, 60, rir = 1)
            )),
            day(3, "Día 3 · Torso B", "Volumen accesorio", listOf(
                e(0, "Press Inclinado con Mancuernas", 4, 8, 12, 120, rir = 2),
                e(1, "Jalón al Pecho", 4, 8, 12, 120, rir = 2),
                e(2, "Press de Hombros con Mancuernas", 3, 10, 12, 90, rir = 2),
                e(3, "Remo Sentado en Máquina", 3, 10, 12, 90, rir = 1),
                e(4, "Cruce de Poleas", 3, 12, 15, 60, rir = 1),
                e(5, "Curl Martillo", 3, 10, 12, 60, rir = 1),
                e(6, "Fondos en Paralelas", 3, 8, 12, 60, rir = 1)
            )),
            day(4, "Día 4 · Pierna B", "Cadera dominante", listOf(
                e(0, "Sentadilla Frontal", 4, 6, 10, 150, rir = 2),
                e(1, "Peso Muerto", 3, 5, 8, 150, rir = 2),
                e(2, "Zancadas", 3, 10, 12, 90, rir = 1, unilateral = true),
                e(3, "Curl Femoral", 3, 10, 15, 90, rir = 1),
                e(4, "Abductores en Máquina", 3, 15, 20, 60, rir = 1),
                e(5, "Pallof Press en Polea", 3, 10, 12, 60, rir = 1)
            ))
        )
        val torsoPierna = ProgramTemplate(
            slug = "torso-pierna-4-dias",
            name = "Torso/Pierna 4 días",
            subtitle = "El estándar de quien ya entrena en serio",
            level = TrainingLevel.INTERMEDIATE.name,
            goal = TrainingGoal.HYPERTROPHY.name,
            splitType = SplitType.UPPER_LOWER.name,
            daysPerWeek = 4,
            durationWeeks = 12,
            estimatedSessionMinutes = 65,
            equipmentProfile = EquipmentProfile.FULL_GYM.name,
            minExperienceMonths = 6,
            forWhom = "Llevas 6+ meses entrenando y quieres frecuencia 2x por grupo con volumen real.",
            notForWhom = "Recién empiezas — el volumen aquí es demasiado para adaptarte bien. Mira Base Full Body.",
            whyThis = "12-16 series semanales por grupo grande con frecuencia 2x, el estándar de cualquiera que ya entrena en serio.",
            authorNote = "El RIR objetivo baja con cada semana del bloque; en la semana 4 considera una semana más liviana.",
            weeklySetsPerMuscle = weeklySets(torsoPiernaDays),
            days = torsoPiernaDays
        )

        val pplDays = listOf(
            day(1, "Día 1 · Empuje", "Pecho, hombro, tríceps", listOf(
                e(0, "Press de Banca con Barra", 4, 6, 10, 120, rir = 2),
                e(1, "Press Militar con Barra", 3, 8, 10, 90, rir = 2),
                e(2, "Press Inclinado con Mancuernas", 3, 10, 12, 90, rir = 1),
                e(3, "Elevaciones Laterales con Mancuernas", 3, 12, 15, 60, rir = 1),
                e(4, "Extensión de Tríceps sobre Cabeza en Polea", 3, 10, 12, 60, rir = 1),
                e(5, "Fondos en Paralelas", 3, 8, 12, 60, rir = 1)
            )),
            day(2, "Día 2 · Tirón", "Espalda, bíceps", listOf(
                e(0, "Dominadas", 4, 6, 10, 120, rir = 2),
                e(1, "Remo con Barra", 4, 8, 10, 120, rir = 2),
                e(2, "Jalón Agarre Estrecho", 3, 10, 12, 90, rir = 1),
                e(3, "Pájaros / Vuelos Posteriores", 3, 12, 15, 60, rir = 1),
                e(4, "Curl Bíceps con Barra", 3, 10, 12, 60, rir = 1),
                e(5, "Curl Martillo", 3, 10, 12, 60, rir = 1)
            )),
            day(3, "Día 3 · Pierna", "Cuádriceps, isquios, glúteo", listOf(
                e(0, "Sentadilla", 4, 6, 10, 150, rir = 2),
                e(1, "Peso Muerto Rumano", 3, 8, 10, 120, rir = 2),
                e(2, "Prensa de Piernas", 3, 10, 15, 90, rir = 1),
                e(3, "Hip Thrust con Barra", 3, 8, 12, 90, rir = 1),
                e(4, "Curl Femoral", 3, 10, 15, 90, rir = 1),
                e(5, "Gemelos en Prensa", 4, 12, 15, 60, rir = 1)
            )),
            day(4, "Día 4 · Empuje 2", "Volumen accesorio", listOf(
                e(0, "Press de Banca con Mancuernas", 4, 8, 12, 120, rir = 2),
                e(1, "Press de Hombros en Máquina", 3, 10, 12, 90, rir = 2),
                e(2, "Pec Deck / Aperturas en Máquina", 3, 12, 15, 60, rir = 1),
                e(3, "Elevación Lateral con Banda", 3, 15, 20, 45, rir = 1),
                e(4, "Tríceps Francés", 3, 10, 12, 60, rir = 1),
                e(5, "Flexiones de Tríceps (Diamond Push-up)", 3, 10, 15, 60, rir = 1)
            )),
            day(5, "Día 5 · Tirón 2", "Volumen accesorio", listOf(
                e(0, "Jalón al Pecho", 4, 8, 12, 120, rir = 2),
                e(1, "Remo Sentado en Máquina", 3, 10, 12, 90, rir = 1),
                e(2, "Face Pull", 3, 12, 15, 60, rir = 1),
                e(3, "Curl Bíceps en Máquina", 3, 10, 12, 60, rir = 1),
                e(4, "Curl Scott", 3, 10, 12, 60, rir = 1),
                e(5, "Elevación de Rodillas en Banco", 3, 10, 15, 60, rir = 1)
            ))
        )
        val ppl = ProgramTemplate(
            slug = "empuje-tiron-pierna",
            name = "Empuje/Tirón/Pierna",
            subtitle = "5 días, alto volumen, para quien ya sabe lo que hace",
            level = TrainingLevel.INTERMEDIATE.name,
            goal = TrainingGoal.HYPERTROPHY.name,
            splitType = SplitType.PPL.name,
            daysPerWeek = 5,
            durationWeeks = 12,
            estimatedSessionMinutes = 70,
            equipmentProfile = EquipmentProfile.FULL_GYM.name,
            minExperienceMonths = 6,
            forWhom = "Puedes ir al gimnasio 5 días a la semana de forma realista y quieres volumen alto.",
            notForWhom = "Solo puedes ir 3-4 días — un split PPL a medias rinde peor que Torso/Pierna completo.",
            whyThis = "Cada grupo se entrena 2 veces por semana con más series totales que un torso/pierna de 4 días.",
            authorNote = "Si tres sesiones seguidas se sienten pesadas, mueve el día 5 a la semana siguiente antes que forzarlo.",
            weeklySetsPerMuscle = weeklySets(pplDays),
            days = pplDays
        )

        val recompDays = listOf(
            day(1, "Día 1 · Torso A", "Mantener carga, volumen recortado", listOf(
                e(0, "Press de Banca con Barra", 3, 6, 10, 120, rir = 3),
                e(1, "Remo con Barra", 3, 6, 10, 120, rir = 3),
                e(2, "Press Militar con Barra", 3, 8, 10, 90, rir = 3),
                e(3, "Curl Polea Baja", 2, 10, 12, 60, rir = 2),
                e(4, "Extensión de Tríceps en Polea", 2, 10, 12, 60, rir = 2)
            )),
            day(2, "Día 2 · Pierna A", "Mantener carga, volumen recortado", listOf(
                e(0, "Sentadilla", 3, 6, 10, 150, rir = 3),
                e(1, "Peso Muerto Rumano", 3, 8, 10, 120, rir = 3),
                e(2, "Prensa de Piernas", 2, 10, 15, 90, rir = 2),
                e(3, "Elevación de Piernas Colgado (Hanging Leg Raise)", 3, 10, 15, 60, rir = 2)
            )),
            day(3, "Día 3 · Torso B", "Mantener carga, volumen recortado", listOf(
                e(0, "Press Inclinado con Mancuernas", 3, 8, 12, 120, rir = 3),
                e(1, "Jalón al Pecho", 3, 8, 12, 120, rir = 3),
                e(2, "Press de Hombros con Mancuernas", 3, 10, 12, 90, rir = 3),
                e(3, "Elevaciones Laterales con Mancuernas", 2, 12, 15, 60, rir = 2),
                e(4, "Fondos Asistidos en Máquina", 2, 10, 12, 60, rir = 2)
            )),
            day(4, "Día 4 · Pierna B", "Mantener carga, volumen recortado", listOf(
                e(0, "Peso Muerto Sumo", 3, 5, 8, 150, rir = 3),
                e(1, "Zancadas", 3, 10, 12, 90, rir = 2, unilateral = true),
                e(2, "Hip Thrust con Barra", 3, 8, 12, 90, rir = 2),
                e(3, "Pallof Press en Polea", 3, 10, 12, 60, rir = 2)
            ))
        )
        val recomp = ProgramTemplate(
            slug = "recomposicion",
            name = "Recomposición",
            subtitle = "4 días de fuerza, en déficit, sumando cardio aparte",
            level = TrainingLevel.INTERMEDIATE.name,
            goal = TrainingGoal.FAT_LOSS.name,
            splitType = SplitType.UPPER_LOWER.name,
            daysPerWeek = 4,
            durationWeeks = 12,
            estimatedSessionMinutes = 55,
            equipmentProfile = EquipmentProfile.FULL_GYM.name,
            minExperienceMonths = 6,
            forWhom = "Estás en déficit calórico y quieres mantener la fuerza y el músculo que ya tienes.",
            notForWhom = "Tu objetivo es ganar músculo — en déficit vas a progresar más lento por diseño; mira Torso/Pierna.",
            whyThis = "Mantiene la carga principal y recorta ~20% del volumen accesorio, con RIR más conservador — así se entrena en déficit sin quemarte.",
            authorNote = "Agrega 2 sesiones de cardio Z2 (30-40 min, ritmo conversacional) en días separados de las de fuerza — no reemplazan las series de arriba.",
            weeklySetsPerMuscle = weeklySets(recompDays),
            days = recompDays
        )

        return listOf(baseFullBody, machinesOnly, minimoViable, home, torsoPierna, ppl, recomp)
    }
}
