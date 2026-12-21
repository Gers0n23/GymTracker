package com.gcordero.gymtracker.data.util

import android.util.Log
import com.gcordero.gymtracker.data.repository.ExerciseCatalogRepository
import com.gcordero.gymtracker.domain.model.CatalogExercise
import com.gcordero.gymtracker.domain.model.EquipmentCategory
import com.gcordero.gymtracker.domain.model.ExerciseType
import com.gcordero.gymtracker.domain.model.MovementPattern
import com.gcordero.gymtracker.domain.model.SkillLevel

/**
 * Pobla el catálogo global de ejercicios en Firestore.
 * Solo debe ejecutarse una vez (valida si el catálogo ya existe antes de insertar).
 *
 * Roadmap §16.4 paso 2b (rediseno-rutinas.md §8): de 64 a ~106 ejercicios, con la
 * taxonomía de tres ejes (equipmentCategory/movementPattern/skillLevel) y sin el
 * `mediaUrl` de búsqueda de YouTube — decisión ya tomada de no vender "biblioteca con
 * video" hasta tenerlo; la técnica vive en `notes`, escrita de verdad.
 *
 * Nota de alcance: no se crean grupos musculares nuevos (Trapecio/Antebrazo/Deltoides
 * posterior como categorías propias) porque `Muscle.kt` es la fuente única de verdad
 * también del mapa de recuperación del Dashboard — tocarla es un cambio más grande que
 * esta pasada. El trabajo de trapecio/antebrazo se cuelga como `secondaryMuscles` de
 * ejercicios ya clasificados en Espalda/Bíceps.
 */
object ExerciseCatalogSeeder {
    private const val TAG = "ExerciseCatalogSeeder"

    /**
     * Agrega al catálogo global los ejercicios de [buildCatalog] que todavía no existen por
     * nombre. No es un simple "si ya hay algo, no toques nada": el catálogo compartido en
     * Firestore puede haberse sembrado en una versión anterior de este archivo (ej. la expansión
     * de 64 a ~106 ejercicios, ver comentario de clase) y quedarse corto para siempre si solo se
     * comprobara "¿hay al menos un documento?" — `ProgramTemplateSeeder` referencia ejercicios
     * por nombre exacto, así que un catálogo incompleto rompe el seeding de programas.
     */
    suspend fun seedIfEmpty(repository: ExerciseCatalogRepository): Result<Unit> {
        return try {
            val existingNames = repository.getAllExercises().map { it.name }.toSet()
            val missing = buildCatalog().filterNot { it.name in existingNames }
            if (missing.isEmpty()) {
                Log.d(TAG, "El catálogo ya está completo. No se hace nada.")
                return Result.success(Unit)
            }
            Log.d(TAG, "Agregando ${missing.size} ejercicios faltantes al catálogo...")
            missing.forEach { repository.addExerciseToCatalog(it) }
            repository.invalidateCache()
            Log.d(TAG, "Catálogo actualizado.")
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Error al poblar el catálogo: ${e.message}", e)
            Result.failure(e)
        }
    }

    private fun buildCatalog(): List<CatalogExercise> = listOf(

        // ============================================================
        // ESPALDA
        // ============================================================
        CatalogExercise(
            name = "Jalón al Pecho",
            muscleGroup = "Espalda",
            secondaryMuscles = listOf("Bíceps", "Romboides"),
            equipment = "Polea alta",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Retrae las escápulas antes de jalar. Saca el pecho al frente. Lleva los codos hacia las caderas, no hacia atrás. Baja la barra hasta el mentón. Controla la subida 2 segundos.",
            aliases = listOf("Lat Pulldown", "Jalón Dorsal", "Jalón en Polea", "Polea al Pecho", "Pull-down", "Pulldown", "Lat pull", "Jalón frontal"),
            equipmentCategory = EquipmentCategory.POLEA.name,
            movementPattern = MovementPattern.TRACCION_VERTICAL.name,
            isCompound = true,
            skillLevel = SkillLevel.BEGINNER.name
        ),
        CatalogExercise(
            name = "Remo Sentado en Máquina",
            muscleGroup = "Espalda",
            secondaryMuscles = listOf("Bíceps", "Romboides", "Trapecio"),
            equipment = "Polea baja",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Pecho afuera, hombros hacia atrás y abajo. Jala hacia el ombligo, no el pecho. Codos cerca del cuerpo. Pausa 1 segundo detrás. No uses el torso para impulsar.",
            aliases = listOf("Seated Row", "Remo en Polea", "Cable Row", "Remo bajo", "Remo en máquina", "Remo en cable"),
            equipmentCategory = EquipmentCategory.POLEA.name,
            movementPattern = MovementPattern.TRACCION_HORIZONTAL.name,
            isCompound = true,
            skillLevel = SkillLevel.BEGINNER.name
        ),
        CatalogExercise(
            name = "Jalón Agarre Estrecho",
            muscleGroup = "Espalda",
            secondaryMuscles = listOf("Bíceps", "Redondo mayor"),
            equipment = "Polea alta",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Agarre neutro si la máquina lo permite. Mayor énfasis en dorsal bajo y redondo mayor. Mismos principios del jalón ancho. Lleva el agarre al esternón con codos pegados.",
            aliases = listOf("Close Grip Pulldown", "Jalón agarre cerrado", "Jalón neutro", "Pulldown agarre estrecho"),
            equipmentCategory = EquipmentCategory.POLEA.name,
            movementPattern = MovementPattern.TRACCION_VERTICAL.name,
            isCompound = true,
            skillLevel = SkillLevel.BEGINNER.name
        ),
        CatalogExercise(
            name = "Remo con Barra",
            muscleGroup = "Espalda",
            secondaryMuscles = listOf("Bíceps", "Isquiotibiales", "Glúteos"),
            equipment = "Barra",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Espalda recta, torso a 45°. Jala la barra hacia el abdomen. Codos deslizándose hacia atrás y arriba. Pausa 1 segundo arriba.",
            aliases = listOf("Barbell Row", "Remo inclinado", "Bent over row", "Remo libre", "Remo barra"),
            equipmentCategory = EquipmentCategory.BARRA.name,
            movementPattern = MovementPattern.TRACCION_HORIZONTAL.name,
            isCompound = true,
            skillLevel = SkillLevel.ADVANCED.name,
            axialLoad = true,
            contraindicatedFor = listOf("lumbar")
        ),
        CatalogExercise(
            name = "Remo con Mancuerna",
            muscleGroup = "Espalda",
            secondaryMuscles = listOf("Bíceps", "Romboides"),
            equipment = "Mancuernas",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Apóyate en un banco. Jala la mancuerna hacia la cadera con el codo cerca del cuerpo. Pausa arriba y baja controlado.",
            aliases = listOf("Dumbbell Row", "Remo unilateral", "Single arm row", "Remo a un brazo", "Remo mancuerna"),
            equipmentCategory = EquipmentCategory.MANCUERNAS.name,
            movementPattern = MovementPattern.TRACCION_HORIZONTAL.name,
            isCompound = true,
            isUnilateral = true,
            skillLevel = SkillLevel.INTERMEDIATE.name
        ),
        CatalogExercise(
            name = "Dominadas",
            muscleGroup = "Espalda",
            secondaryMuscles = listOf("Bíceps", "Core"),
            equipment = "Barra de dominadas",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Agarre pronado más ancho que hombros. Retrae escápulas antes de jalar. Sube hasta que el mentón supere la barra. Baja completamente.",
            aliases = listOf("Pull-ups", "Pullups", "Jalón en barra", "Barras", "Pull up"),
            equipmentCategory = EquipmentCategory.PESO_CORPORAL.name,
            movementPattern = MovementPattern.TRACCION_VERTICAL.name,
            isCompound = true,
            skillLevel = SkillLevel.INTERMEDIATE.name
        ),
        CatalogExercise(
            name = "Face Pull",
            muscleGroup = "Espalda",
            secondaryMuscles = listOf("Hombros", "Romboides", "Manguito rotador"),
            equipment = "Polea alta",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Polea a la altura de la cara o superior. Jala hacia la nariz separando los codos. Rota los hombros hacia afuera al final.",
            aliases = listOf("Jalón a la cara", "Jalo facial", "Cable face pull", "Face pull polea"),
            equipmentCategory = EquipmentCategory.POLEA.name,
            movementPattern = MovementPattern.TRACCION_HORIZONTAL.name,
            skillLevel = SkillLevel.BEGINNER.name
        ),
        CatalogExercise(
            name = "Remo en Máquina Alta (Y-Row)",
            muscleGroup = "Espalda",
            secondaryMuscles = listOf("Deltoides posterior", "Trapecio", "Romboides"),
            equipment = "Máquina de remo alto",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Codos suben en diagonal hacia arriba, no a los lados. Aprieta los omóplatos abajo y adentro al final. Es de las pocas máquinas que sí atacan el deltoides posterior en volumen real.",
            aliases = listOf("Reverse Row Machine", "High Row", "Remo alto máquina", "Y-Row"),
            equipmentCategory = EquipmentCategory.MAQUINA.name,
            movementPattern = MovementPattern.TRACCION_HORIZONTAL.name,
            isCompound = true,
            skillLevel = SkillLevel.BEGINNER.name
        ),
        CatalogExercise(
            name = "Remo Invertido (Peso Corporal)",
            muscleGroup = "Espalda",
            secondaryMuscles = listOf("Bíceps", "Core"),
            equipment = "Barra baja o TRX",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Cuerpo recto de talones a cabeza, como una plancha invertida. Cuanto más horizontal el torso, más difícil. Jala el pecho hacia la barra. Sustituto de casa del remo con barra.",
            aliases = listOf("Inverted Row", "Australian Pull-up", "Remo australiano", "Remo TRX"),
            equipmentCategory = EquipmentCategory.PESO_CORPORAL.name,
            movementPattern = MovementPattern.TRACCION_HORIZONTAL.name,
            isCompound = true,
            skillLevel = SkillLevel.INTERMEDIATE.name
        ),
        CatalogExercise(
            name = "Jalón con Banda",
            muscleGroup = "Espalda",
            secondaryMuscles = listOf("Bíceps"),
            equipment = "Banda de resistencia",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Ancla la banda arriba (marco de puerta o barra alta). Mismos principios del jalón al pecho: escápulas primero, codos hacia las caderas. Variante de casa sin polea.",
            aliases = listOf("Band Pulldown", "Jalón banda elástica", "Lat pulldown banda"),
            equipmentCategory = EquipmentCategory.BANDA.name,
            movementPattern = MovementPattern.TRACCION_VERTICAL.name,
            skillLevel = SkillLevel.BEGINNER.name
        ),
        CatalogExercise(
            name = "Encogimientos de Hombros con Mancuerna",
            muscleGroup = "Espalda",
            secondaryMuscles = listOf("Trapecio"),
            equipment = "Mancuernas",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Sube los hombros directo hacia arriba, sin rodarlos. Pausa 1 segundo arriba apretando el trapecio. Baja controlado hasta estiramiento completo.",
            aliases = listOf("Shrugs", "Encogimientos", "Dumbbell Shrug", "Trapecio mancuernas"),
            equipmentCategory = EquipmentCategory.MANCUERNAS.name,
            movementPattern = MovementPattern.AISLAMIENTO.name,
            skillLevel = SkillLevel.BEGINNER.name
        ),
        CatalogExercise(
            name = "Dead Hang / Colgado en Barra",
            muscleGroup = "Espalda",
            secondaryMuscles = listOf("Antebrazo", "Agarre"),
            equipment = "Barra de dominadas",
            exerciseType = ExerciseType.TIMED.name,
            notes = "Cuélgate con brazos extendidos, hombros activos (no colgando muertos). Sostén el mayor tiempo posible. Mejora fuerza de agarre y descomprime la columna.",
            aliases = listOf("Dead hang", "Colgado pasivo", "Hang", "Bar hang", "Colgarse de la barra"),
            equipmentCategory = EquipmentCategory.PESO_CORPORAL.name,
            movementPattern = MovementPattern.AISLAMIENTO.name,
            skillLevel = SkillLevel.BEGINNER.name
        ),

        // ============================================================
        // LUMBAR
        // ============================================================
        CatalogExercise(
            name = "Extensión Lumbar en Máquina",
            muscleGroup = "Lumbar",
            secondaryMuscles = listOf("Glúteos", "Isquiotibiales"),
            equipment = "Máquina lumbar",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Movimiento suave y controlado, sin hiperextender. Aprieta la espalda baja suavemente al subir. Baja controlado. Usa poco peso.",
            aliases = listOf("Back extension", "Extensión de espalda baja", "Hiperextensión", "Lumbar extension", "Roman chair"),
            equipmentCategory = EquipmentCategory.MAQUINA.name,
            movementPattern = MovementPattern.AISLAMIENTO.name,
            skillLevel = SkillLevel.BEGINNER.name
        ),
        CatalogExercise(
            name = "Superman",
            muscleGroup = "Lumbar",
            secondaryMuscles = listOf("Glúteos"),
            equipment = "Suelo",
            exerciseType = ExerciseType.TIMED.name,
            notes = "Boca abajo, eleva brazos y piernas simultáneamente unos centímetros. Aprieta glúteos y espalda baja. Sostén 2-3 segundos. Sin rebotes.",
            aliases = listOf("Superman ejercicio", "Extensión de espalda suelo", "Superman hold"),
            equipmentCategory = EquipmentCategory.PESO_CORPORAL.name,
            movementPattern = MovementPattern.AISLAMIENTO.name,
            skillLevel = SkillLevel.BEGINNER.name
        ),
        CatalogExercise(
            name = "Good Morning con Barra",
            muscleGroup = "Lumbar",
            secondaryMuscles = listOf("Isquiotibiales", "Glúteos"),
            equipment = "Barra",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Barra sobre los trapecios como en sentadilla. Bisagra de cadera manteniendo la espalda plana, rodillas con leve flexión fija. Baja solo hasta donde la espalda se mantenga neutra. Peso bajo, técnica exigente.",
            aliases = listOf("Good Morning", "Buenos días con barra"),
            equipmentCategory = EquipmentCategory.BARRA.name,
            movementPattern = MovementPattern.DOMINANTE_CADERA.name,
            isCompound = true,
            skillLevel = SkillLevel.ADVANCED.name,
            axialLoad = true,
            contraindicatedFor = listOf("lumbar")
        ),

        // ============================================================
        // PECHO
        // ============================================================
        CatalogExercise(
            name = "Chest Press en Máquina",
            muscleGroup = "Pecho",
            secondaryMuscles = listOf("Tríceps", "Deltoides anterior"),
            equipment = "Máquina de pecho",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Retrae las escápulas antes de empujar. Saca el pecho. Codos NO detrás del plano del cuerpo. Empuja fuerte, regresa lento 2-3 segundos.",
            aliases = listOf("Press de pecho en máquina", "Machine chest press", "Press plano máquina", "Press pecho sentado", "Peck deck press"),
            equipmentCategory = EquipmentCategory.MAQUINA.name,
            movementPattern = MovementPattern.EMPUJE_HORIZONTAL.name,
            isCompound = true,
            skillLevel = SkillLevel.BEGINNER.name
        ),
        CatalogExercise(
            name = "Press de Banca con Barra",
            muscleGroup = "Pecho",
            secondaryMuscles = listOf("Tríceps", "Deltoides anterior"),
            equipment = "Barra",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Espalda levemente arqueada, pies en el suelo. Baja la barra al pecho medio-bajo. Empuja verticalmente. Escápulas retraídas y deprimidas.",
            aliases = listOf("Bench Press", "Press Plano", "Press Plano Barra", "Banco Plano", "Flat bench press", "Bench"),
            equipmentCategory = EquipmentCategory.BARRA.name,
            movementPattern = MovementPattern.EMPUJE_HORIZONTAL.name,
            isCompound = true,
            skillLevel = SkillLevel.ADVANCED.name,
            contraindicatedFor = listOf("hombro")
        ),
        CatalogExercise(
            name = "Press de Banca con Mancuernas",
            muscleGroup = "Pecho",
            secondaryMuscles = listOf("Tríceps", "Deltoides anterior"),
            equipment = "Mancuernas",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Mayor rango de movimiento que con barra. Mancuernas se juntan arriba. Controla la bajada más allá del pecho. Nunca dejes las mancuernas caer.",
            aliases = listOf("Dumbbell Bench Press", "Press banca mancuernas", "Press plano con mancuernas", "Dumbbell press", "DB Press"),
            equipmentCategory = EquipmentCategory.MANCUERNAS.name,
            movementPattern = MovementPattern.EMPUJE_HORIZONTAL.name,
            isCompound = true,
            skillLevel = SkillLevel.INTERMEDIATE.name
        ),
        CatalogExercise(
            name = "Press Inclinado con Barra",
            muscleGroup = "Pecho",
            secondaryMuscles = listOf("Deltoides anterior", "Tríceps"),
            equipment = "Barra",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Banco a 30-45°. Baja la barra a la clavícula. Énfasis en pecho superior. Misma técnica de escápulas que press plano.",
            aliases = listOf("Incline Bench Press", "Press inclinado", "Incline press", "Press banco inclinado"),
            equipmentCategory = EquipmentCategory.BARRA.name,
            movementPattern = MovementPattern.EMPUJE_HORIZONTAL.name,
            isCompound = true,
            skillLevel = SkillLevel.ADVANCED.name,
            contraindicatedFor = listOf("hombro")
        ),
        CatalogExercise(
            name = "Press Inclinado con Mancuernas",
            muscleGroup = "Pecho",
            secondaryMuscles = listOf("Deltoides anterior", "Tríceps"),
            equipment = "Mancuernas",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Banco a 30-45°. Mayor rango de movimiento que con barra. Mancuernas se juntan arriba sin chocar. Controla la bajada.",
            aliases = listOf("Incline Dumbbell Press", "Press inclinado mancuernas", "DB Incline Press"),
            equipmentCategory = EquipmentCategory.MANCUERNAS.name,
            movementPattern = MovementPattern.EMPUJE_HORIZONTAL.name,
            isCompound = true,
            skillLevel = SkillLevel.INTERMEDIATE.name
        ),
        CatalogExercise(
            name = "Pec Deck / Aperturas en Máquina",
            muscleGroup = "Pecho",
            secondaryMuscles = listOf("Deltoides anterior"),
            equipment = "Pec Deck",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Leve flexión en codos. Al cerrar, imagina abrazar un árbol. Aprieta el pecho 1 segundo. No abras más de lo que el hombro permita.",
            aliases = listOf("Pec Deck", "Aperturas máquina", "Butterfly", "Chest fly máquina", "Fly máquina", "Apertura de pecho"),
            equipmentCategory = EquipmentCategory.MAQUINA.name,
            movementPattern = MovementPattern.AISLAMIENTO.name,
            skillLevel = SkillLevel.BEGINNER.name
        ),
        CatalogExercise(
            name = "Aperturas con Mancuernas",
            muscleGroup = "Pecho",
            secondaryMuscles = listOf("Deltoides anterior"),
            equipment = "Mancuernas",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Leve flexión en codos durante todo el movimiento. Abre hasta sentir estiramiento del pecho. Cierra siguiendo un arco, no empujes.",
            aliases = listOf("Dumbbell Fly", "Chest Fly mancuernas", "Fly", "Apertura pecho mancuernas"),
            equipmentCategory = EquipmentCategory.MANCUERNAS.name,
            movementPattern = MovementPattern.AISLAMIENTO.name,
            skillLevel = SkillLevel.INTERMEDIATE.name,
            contraindicatedFor = listOf("hombro")
        ),
        CatalogExercise(
            name = "Cruce de Poleas",
            muscleGroup = "Pecho",
            secondaryMuscles = listOf("Deltoides anterior"),
            equipment = "Poleas",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Cruza las manos al frente para máxima contracción. Controla la apertura. Varía la altura de poleas para enfatizar partes distintas del pecho.",
            aliases = listOf("Cable Crossover", "Cross de poleas", "Cruce de cables", "Pec fly cable", "Cables pecho"),
            equipmentCategory = EquipmentCategory.POLEA.name,
            movementPattern = MovementPattern.AISLAMIENTO.name,
            skillLevel = SkillLevel.INTERMEDIATE.name
        ),
        CatalogExercise(
            name = "Flexiones de Pecho (Push-ups)",
            muscleGroup = "Pecho",
            secondaryMuscles = listOf("Tríceps", "Deltoides anterior", "Core"),
            equipment = "Peso corporal",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Manos un poco más anchas que hombros. Cuerpo en línea recta de cabeza a talones, sin hundir la cadera. Baja hasta que el pecho casi toque el suelo.",
            aliases = listOf("Push-up", "Pushup", "Flexiones", "Lagartijas", "Planchas de brazos"),
            equipmentCategory = EquipmentCategory.PESO_CORPORAL.name,
            movementPattern = MovementPattern.EMPUJE_HORIZONTAL.name,
            isCompound = true,
            skillLevel = SkillLevel.BEGINNER.name
        ),
        CatalogExercise(
            name = "Press de Pecho con Banda",
            muscleGroup = "Pecho",
            secondaryMuscles = listOf("Tríceps", "Deltoides anterior"),
            equipment = "Banda de resistencia",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Ancla la banda detrás (marco de puerta o poste). Empuja al frente manteniendo el core firme. Controla el regreso, no dejes que la banda te jale de golpe.",
            aliases = listOf("Band Chest Press", "Press pecho banda elástica", "Resistance band press"),
            equipmentCategory = EquipmentCategory.BANDA.name,
            movementPattern = MovementPattern.EMPUJE_HORIZONTAL.name,
            skillLevel = SkillLevel.BEGINNER.name
        ),

        // ============================================================
        // HOMBROS
        // ============================================================
        CatalogExercise(
            name = "Press de Hombros en Máquina",
            muscleGroup = "Hombros",
            secondaryMuscles = listOf("Tríceps", "Trapecio"),
            equipment = "Máquina de hombros",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "No arquees la espalda baja. Hombros abajo durante todo el movimiento. Empuja en línea recta. Core apretado para proteger la espalda baja.",
            aliases = listOf("Shoulder Press Machine", "Press militar máquina", "Overhead press máquina", "Press hombros sentado"),
            equipmentCategory = EquipmentCategory.MAQUINA.name,
            movementPattern = MovementPattern.EMPUJE_VERTICAL.name,
            isCompound = true,
            skillLevel = SkillLevel.BEGINNER.name
        ),
        CatalogExercise(
            name = "Press Militar con Barra",
            muscleGroup = "Hombros",
            secondaryMuscles = listOf("Tríceps", "Trapecio"),
            equipment = "Barra",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Barra baja desde la clavícula. Empuja verticalmente. Core muy apretado para proteger la columna. No bloquees codos arriba.",
            aliases = listOf("Military Press", "Overhead Press", "Press sobre cabeza", "OH Press", "Barbell shoulder press"),
            equipmentCategory = EquipmentCategory.BARRA.name,
            movementPattern = MovementPattern.EMPUJE_VERTICAL.name,
            isCompound = true,
            skillLevel = SkillLevel.ADVANCED.name,
            axialLoad = true,
            contraindicatedFor = listOf("hombro", "lumbar")
        ),
        CatalogExercise(
            name = "Press de Hombros con Mancuernas",
            muscleGroup = "Hombros",
            secondaryMuscles = listOf("Tríceps"),
            equipment = "Mancuernas",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Mancuernas a altura de orejas. Empuja hacia arriba y levemente al centro. Controla la bajada. No arquees la espalda.",
            aliases = listOf("Dumbbell Shoulder Press", "Dumbbell Overhead Press", "Arnold Press", "Press mancuernas hombro"),
            equipmentCategory = EquipmentCategory.MANCUERNAS.name,
            movementPattern = MovementPattern.EMPUJE_VERTICAL.name,
            isCompound = true,
            skillLevel = SkillLevel.INTERMEDIATE.name
        ),
        CatalogExercise(
            name = "Elevaciones Laterales en Máquina",
            muscleGroup = "Hombros",
            secondaryMuscles = listOf("Trapecio"),
            equipment = "Máquina lateral",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Codos ligeramente doblados. Levanta hasta nivel de hombros. Codo ligeramente sobre la mano al subir. Baja lento.",
            aliases = listOf("Lateral raises machine", "Elevación lateral máquina", "Vuelos laterales máquina", "Shoulder lateral machine"),
            equipmentCategory = EquipmentCategory.MAQUINA.name,
            movementPattern = MovementPattern.AISLAMIENTO.name,
            skillLevel = SkillLevel.BEGINNER.name
        ),
        CatalogExercise(
            name = "Elevaciones Laterales con Mancuernas",
            muscleGroup = "Hombros",
            secondaryMuscles = listOf("Trapecio"),
            equipment = "Mancuernas",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Codo ligeramente por encima de la mano. Levanta hasta el nivel del hombro. Baja 3 segundos. No uses impulso.",
            aliases = listOf("Lateral Raise", "Vuelos laterales", "Lateral raises", "Hombros laterales", "Elevaciones mancuernas"),
            equipmentCategory = EquipmentCategory.MANCUERNAS.name,
            movementPattern = MovementPattern.AISLAMIENTO.name,
            skillLevel = SkillLevel.BEGINNER.name
        ),
        CatalogExercise(
            name = "Elevaciones Frontales",
            muscleGroup = "Hombros",
            secondaryMuscles = listOf("Pecho", "Deltoides anterior"),
            equipment = "Mancuernas",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Levanta al frente hasta la altura del hombro. Codos ligeramente flexionados. Control en la bajada.",
            aliases = listOf("Front Raise", "Elevaciones delanteras", "Front raise mancuernas", "Elevaciones frontales mancuernas"),
            equipmentCategory = EquipmentCategory.MANCUERNAS.name,
            movementPattern = MovementPattern.AISLAMIENTO.name,
            skillLevel = SkillLevel.BEGINNER.name
        ),
        CatalogExercise(
            name = "Pájaros / Vuelos Posteriores",
            muscleGroup = "Hombros",
            secondaryMuscles = listOf("Romboides", "Trapecio"),
            equipment = "Mancuernas",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Torso inclinado. Abre los brazos hacia los lados con codos ligeramente flexionados. Lleva la mirada al suelo.",
            aliases = listOf("Reverse Fly", "Pájaros", "Rear delt fly", "Vuelos posteriores", "Reverse delt fly"),
            equipmentCategory = EquipmentCategory.MANCUERNAS.name,
            movementPattern = MovementPattern.AISLAMIENTO.name,
            skillLevel = SkillLevel.BEGINNER.name
        ),
        CatalogExercise(
            name = "Pike Push-up",
            muscleGroup = "Hombros",
            secondaryMuscles = listOf("Tríceps", "Core"),
            equipment = "Peso corporal",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Cadera elevada formando una V invertida. Baja la cabeza hacia el suelo entre las manos, como un press militar de pie invertido. Sustituto de casa del press de hombros.",
            aliases = listOf("Pike push up", "Flexión pica", "Handstand progression"),
            equipmentCategory = EquipmentCategory.PESO_CORPORAL.name,
            movementPattern = MovementPattern.EMPUJE_VERTICAL.name,
            isCompound = true,
            skillLevel = SkillLevel.INTERMEDIATE.name,
            contraindicatedFor = listOf("hombro")
        ),
        CatalogExercise(
            name = "Elevación Lateral con Banda",
            muscleGroup = "Hombros",
            secondaryMuscles = listOf("Trapecio"),
            equipment = "Banda de resistencia",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Pisa el centro de la banda, un extremo en cada mano. Misma técnica que la elevación lateral con mancuernas: codo sobre la mano, sin impulso.",
            aliases = listOf("Band Lateral Raise", "Elevación lateral banda elástica"),
            equipmentCategory = EquipmentCategory.BANDA.name,
            movementPattern = MovementPattern.AISLAMIENTO.name,
            skillLevel = SkillLevel.BEGINNER.name
        ),
        CatalogExercise(
            name = "Vuelos Posteriores con Banda",
            muscleGroup = "Hombros",
            secondaryMuscles = listOf("Romboides", "Trapecio"),
            equipment = "Banda de resistencia",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Banda al frente a la altura del pecho, brazos extendidos. Abre separando las manos hacia los lados, apretando los omóplatos. Variante de casa para el deltoides posterior.",
            aliases = listOf("Band Reverse Fly", "Pájaros con banda", "Face pull banda"),
            equipmentCategory = EquipmentCategory.BANDA.name,
            movementPattern = MovementPattern.AISLAMIENTO.name,
            skillLevel = SkillLevel.BEGINNER.name
        ),

        // ============================================================
        // BÍCEPS
        // ============================================================
        CatalogExercise(
            name = "Curl Bíceps en Máquina",
            muscleGroup = "Bíceps",
            secondaryMuscles = listOf("Braquial"),
            equipment = "Máquina de curl",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Codos fijos sobre el soporte. Sin balanceo de torso. Contrae fuerte arriba 1 segundo. Baja lento 2-3 segundos.",
            aliases = listOf("Machine curl", "Curl en máquina", "Bicep machine curl", "Curl máquina bíceps", "Preacher curl máquina"),
            equipmentCategory = EquipmentCategory.MAQUINA.name,
            movementPattern = MovementPattern.AISLAMIENTO.name,
            skillLevel = SkillLevel.BEGINNER.name
        ),
        CatalogExercise(
            name = "Curl Bíceps con Barra",
            muscleGroup = "Bíceps",
            secondaryMuscles = listOf("Braquial", "Braquiorradial"),
            equipment = "Barra",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Codos fijos a los costados. Sin balanceo de torso. Sube controlado y baja lento.",
            aliases = listOf("Barbell Curl", "Curl con barra", "Bicep curl barra", "Curl barra recta", "EZ bar curl"),
            equipmentCategory = EquipmentCategory.BARRA.name,
            movementPattern = MovementPattern.AISLAMIENTO.name,
            skillLevel = SkillLevel.INTERMEDIATE.name
        ),
        CatalogExercise(
            name = "Curl Polea Baja",
            muscleGroup = "Bíceps",
            secondaryMuscles = listOf("Braquial"),
            equipment = "Polea baja",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Codos fijos a los costados. Supina las muñecas al subir. Controla hasta la extensión total. Parado derecho, sin arquear espalda.",
            aliases = listOf("Cable Curl", "Curl en cable", "Curl bíceps cable", "Low cable curl", "Curl polea"),
            equipmentCategory = EquipmentCategory.POLEA.name,
            movementPattern = MovementPattern.AISLAMIENTO.name,
            skillLevel = SkillLevel.BEGINNER.name
        ),
        CatalogExercise(
            name = "Curl Martillo",
            muscleGroup = "Bíceps",
            secondaryMuscles = listOf("Braquiorradial", "Braquial"),
            equipment = "Mancuernas",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Agarre neutro (palmas enfrentadas) durante todo el movimiento. Trabaja más el braquiorradial. Sin balanceo.",
            aliases = listOf("Hammer Curl", "Curl neutro", "Hammers", "Curl hammer", "Martillo bíceps"),
            equipmentCategory = EquipmentCategory.MANCUERNAS.name,
            movementPattern = MovementPattern.AISLAMIENTO.name,
            skillLevel = SkillLevel.BEGINNER.name
        ),
        CatalogExercise(
            name = "Curl Scott",
            muscleGroup = "Bíceps",
            secondaryMuscles = listOf("Braquial"),
            equipment = "Predicador",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Codos sobre el pad, sin levantarlos. Baja hasta extensión completa. Sube de forma controlada. Contrae fuerte arriba.",
            aliases = listOf("Preacher Curl", "Curl predicador", "Scott curl", "Curl en predicador"),
            equipmentCategory = EquipmentCategory.MAQUINA.name,
            movementPattern = MovementPattern.AISLAMIENTO.name,
            skillLevel = SkillLevel.BEGINNER.name
        ),
        CatalogExercise(
            name = "Curl con Mancuernas Alterno",
            muscleGroup = "Bíceps",
            secondaryMuscles = listOf("Braquial"),
            equipment = "Mancuernas",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Alterna brazos manteniendo el no activo quieto. Supina la muñeca al subir. Codos fijos.",
            aliases = listOf("Alternating Dumbbell Curl", "Curl mancuernas alternos", "Dumbbell curl", "Curl alterno mancuernas"),
            equipmentCategory = EquipmentCategory.MANCUERNAS.name,
            movementPattern = MovementPattern.AISLAMIENTO.name,
            skillLevel = SkillLevel.BEGINNER.name
        ),
        CatalogExercise(
            name = "Curl de Muñeca con Barra",
            muscleGroup = "Bíceps",
            secondaryMuscles = listOf("Antebrazo"),
            equipment = "Barra",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Antebrazos apoyados en el muslo o en un banco, muñecas al borde. Sube solo la muñeca en un arco corto. Rango de movimiento pequeño a propósito.",
            aliases = listOf("Wrist Curl", "Curl de muñecas", "Antebrazo barra"),
            equipmentCategory = EquipmentCategory.BARRA.name,
            movementPattern = MovementPattern.AISLAMIENTO.name,
            skillLevel = SkillLevel.BEGINNER.name
        ),

        // ============================================================
        // TRÍCEPS
        // ============================================================
        CatalogExercise(
            name = "Extensión de Tríceps en Polea",
            muscleGroup = "Tríceps",
            secondaryMuscles = emptyList(),
            equipment = "Polea alta",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Codos FIJOS a los costados. Empuja hacia abajo contrayendo el tríceps. Mantén 1 segundo extendido. Baja lento.",
            aliases = listOf("Tricep Pushdown", "Press de tríceps polea", "Cable pushdown", "Pushdown cuerda", "Pushdown barra", "Tríceps polea", "Extension triceps cable"),
            equipmentCategory = EquipmentCategory.POLEA.name,
            movementPattern = MovementPattern.AISLAMIENTO.name,
            skillLevel = SkillLevel.BEGINNER.name
        ),
        CatalogExercise(
            name = "Fondos Asistidos en Máquina",
            muscleGroup = "Tríceps",
            secondaryMuscles = listOf("Pecho", "Deltoides anterior"),
            equipment = "Máquina de fondos",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Para tríceps: cuerpo vertical, codos cerca del cuerpo. Para pecho: inclínate hacia adelante. Baja hasta 90°. Hombros abajo.",
            aliases = listOf("Assisted Dips", "Fondos en máquina", "Dips asistidos", "Dips máquina", "Machine dips"),
            equipmentCategory = EquipmentCategory.MAQUINA.name,
            movementPattern = MovementPattern.EMPUJE_VERTICAL.name,
            isCompound = true,
            skillLevel = SkillLevel.BEGINNER.name
        ),
        CatalogExercise(
            name = "Tríceps Francés",
            muscleGroup = "Tríceps",
            secondaryMuscles = emptyList(),
            equipment = "Barra EZ",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Acostado, baja la barra EZ hacia la frente con codos apuntando al techo. Codos fijos. Extiende completamente.",
            aliases = listOf("Skull Crusher", "EZ curl press", "French Press", "Triceps francés", "JM Press", "Lying tricep extension"),
            equipmentCategory = EquipmentCategory.BARRA.name,
            movementPattern = MovementPattern.AISLAMIENTO.name,
            skillLevel = SkillLevel.INTERMEDIATE.name
        ),
        CatalogExercise(
            name = "Extensión de Tríceps sobre Cabeza",
            muscleGroup = "Tríceps",
            secondaryMuscles = emptyList(),
            equipment = "Mancuernas",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Codos apuntando al techo, cerca de la cabeza. Baja la mancuerna detrás de la cabeza. Extiende sin mover los codos.",
            aliases = listOf("Overhead Tricep Extension", "Extensión tríceps alta", "Mancuerna sobre cabeza", "Tricep overhead"),
            equipmentCategory = EquipmentCategory.MANCUERNAS.name,
            movementPattern = MovementPattern.AISLAMIENTO.name,
            skillLevel = SkillLevel.INTERMEDIATE.name
        ),
        CatalogExercise(
            name = "Extensión de Tríceps sobre Cabeza en Polea",
            muscleGroup = "Tríceps",
            secondaryMuscles = emptyList(),
            equipment = "Polea baja",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "De espaldas a la polea baja, cuerda por encima de la cabeza. Codos fijos cerca de las orejas. Extiende hacia el frente y arriba. Tensión constante, a diferencia de la variante con mancuerna.",
            aliases = listOf("Cable Overhead Extension", "Tríceps polea sobre cabeza", "Overhead cable extension"),
            equipmentCategory = EquipmentCategory.POLEA.name,
            movementPattern = MovementPattern.AISLAMIENTO.name,
            skillLevel = SkillLevel.INTERMEDIATE.name
        ),
        CatalogExercise(
            name = "Fondos en Paralelas",
            muscleGroup = "Tríceps",
            secondaryMuscles = listOf("Pecho", "Deltoides anterior"),
            equipment = "Paralelas",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Cuerpo vertical para enfatizar tríceps. Baja hasta que los brazos formen 90°. Hombros abajo en todo momento.",
            aliases = listOf("Dips", "Paralelas", "Fondos paralelas", "Tricep dips", "Bar dips"),
            equipmentCategory = EquipmentCategory.PESO_CORPORAL.name,
            movementPattern = MovementPattern.EMPUJE_VERTICAL.name,
            isCompound = true,
            skillLevel = SkillLevel.ADVANCED.name,
            contraindicatedFor = listOf("hombro")
        ),
        CatalogExercise(
            name = "Flexiones de Tríceps (Diamond Push-up)",
            muscleGroup = "Tríceps",
            secondaryMuscles = listOf("Pecho"),
            equipment = "Peso corporal",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Manos juntas formando un diamante bajo el pecho, codos cerca del cuerpo. Baja controlado. Mucho más exigente para el tríceps que una flexión normal.",
            aliases = listOf("Diamond Push-up", "Flexión diamante", "Close grip push up"),
            equipmentCategory = EquipmentCategory.PESO_CORPORAL.name,
            movementPattern = MovementPattern.EMPUJE_HORIZONTAL.name,
            isCompound = true,
            skillLevel = SkillLevel.INTERMEDIATE.name
        ),

        // ============================================================
        // CUÁDRICEPS
        // ============================================================
        CatalogExercise(
            name = "Prensa de Piernas",
            muscleGroup = "Cuádriceps",
            secondaryMuscles = listOf("Glúteos", "Isquiotibiales"),
            equipment = "Prensa de piernas",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Pies al ancho de hombros. Rodillas en línea con dedos. NUNCA bloquees las rodillas. Espalda baja pegada al respaldo. Baja hasta ~90° sin que la cadera se levante.",
            aliases = listOf("Leg Press", "Prensa piernas", "Leg press máquina", "Prensa", "Machine leg press"),
            equipmentCategory = EquipmentCategory.MAQUINA.name,
            movementPattern = MovementPattern.DOMINANTE_RODILLA.name,
            isCompound = true,
            skillLevel = SkillLevel.BEGINNER.name
        ),
        CatalogExercise(
            name = "Extensión de Cuádriceps",
            muscleGroup = "Cuádriceps",
            secondaryMuscles = emptyList(),
            equipment = "Máquina de extensión",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Alinea la rodilla con el eje de la máquina. Contrae completamente el cuádriceps arriba. Baja 2-3 segundos. Sin balanceo.",
            aliases = listOf("Leg Extension", "Extensión de piernas", "Cuádriceps máquina", "Quad extension", "Leg curl máquina frente"),
            equipmentCategory = EquipmentCategory.MAQUINA.name,
            movementPattern = MovementPattern.AISLAMIENTO.name,
            skillLevel = SkillLevel.BEGINNER.name
        ),
        CatalogExercise(
            name = "Sentadilla",
            muscleGroup = "Cuádriceps",
            secondaryMuscles = listOf("Glúteos", "Isquiotibiales", "Core"),
            equipment = "Barra",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Pies al ancho de hombros o más. Rodillas siguen la dirección de los pies. Baja hasta paralelo o más. Espalda neutra. Empuja a través de toda la planta.",
            aliases = listOf("Squat", "Back Squat", "Sentadilla trasera", "Squat con barra", "Squats", "Cuclillas"),
            equipmentCategory = EquipmentCategory.BARRA.name,
            movementPattern = MovementPattern.DOMINANTE_RODILLA.name,
            isCompound = true,
            skillLevel = SkillLevel.ADVANCED.name,
            axialLoad = true,
            contraindicatedFor = listOf("rodilla", "lumbar")
        ),
        CatalogExercise(
            name = "Zancadas",
            muscleGroup = "Cuádriceps",
            secondaryMuscles = listOf("Glúteos", "Isquiotibiales"),
            equipment = "Mancuernas",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Rodilla trasera baja casi al suelo. Rodilla delantera no supera la punta del pie. Torso erguido. Empuja desde el talón delantero para volver.",
            aliases = listOf("Lunges", "Estocadas", "Split squat", "Lunge", "Zancada"),
            equipmentCategory = EquipmentCategory.MANCUERNAS.name,
            movementPattern = MovementPattern.UNILATERAL_PIERNA.name,
            isCompound = true,
            isUnilateral = true,
            skillLevel = SkillLevel.INTERMEDIATE.name,
            contraindicatedFor = listOf("rodilla")
        ),
        CatalogExercise(
            name = "Sentadilla Goblet",
            muscleGroup = "Cuádriceps",
            secondaryMuscles = listOf("Glúteos", "Core"),
            equipment = "Mancuernas",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Sostén la mancuerna a la altura del pecho. Pies al ancho de hombros. Baja manteniendo el torso erguido. Codos empujan las rodillas.",
            aliases = listOf("Goblet Squat", "Sentadilla copa", "Squat copa", "Goblet"),
            equipmentCategory = EquipmentCategory.MANCUERNAS.name,
            movementPattern = MovementPattern.DOMINANTE_RODILLA.name,
            isCompound = true,
            skillLevel = SkillLevel.BEGINNER.name,
            contraindicatedFor = listOf("rodilla")
        ),
        CatalogExercise(
            name = "Sentadilla con Peso Corporal (Air Squat)",
            muscleGroup = "Cuádriceps",
            secondaryMuscles = listOf("Glúteos"),
            equipment = "Peso corporal",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Pies al ancho de hombros, brazos al frente para el balance. Baja hasta donde la técnica se mantenga limpia. Punto de entrada para quien nunca ha sentadillado.",
            aliases = listOf("Air Squat", "Sentadilla sin peso", "Bodyweight squat"),
            equipmentCategory = EquipmentCategory.PESO_CORPORAL.name,
            movementPattern = MovementPattern.DOMINANTE_RODILLA.name,
            isCompound = true,
            skillLevel = SkillLevel.BEGINNER.name
        ),
        CatalogExercise(
            name = "Sentadilla Búlgara",
            muscleGroup = "Cuádriceps",
            secondaryMuscles = listOf("Glúteos"),
            equipment = "Mancuernas",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Pie trasero elevado en un banco. Baja recto hacia el suelo con la pierna delantera. Exige equilibrio: empieza sin peso hasta dominar la técnica.",
            aliases = listOf("Bulgarian Split Squat", "Búlgara", "Split squat elevado"),
            equipmentCategory = EquipmentCategory.MANCUERNAS.name,
            movementPattern = MovementPattern.UNILATERAL_PIERNA.name,
            isCompound = true,
            isUnilateral = true,
            skillLevel = SkillLevel.INTERMEDIATE.name,
            contraindicatedFor = listOf("rodilla")
        ),
        CatalogExercise(
            name = "Sentadilla Frontal",
            muscleGroup = "Cuádriceps",
            secondaryMuscles = listOf("Core", "Glúteos"),
            equipment = "Barra",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Barra sobre los deltoides anteriores, codos altos. Torso más vertical que en sentadilla trasera, mayor énfasis en cuádriceps. Exige movilidad de muñeca y tobillo.",
            aliases = listOf("Front Squat", "Sentadilla frontal barra"),
            equipmentCategory = EquipmentCategory.BARRA.name,
            movementPattern = MovementPattern.DOMINANTE_RODILLA.name,
            isCompound = true,
            skillLevel = SkillLevel.ADVANCED.name,
            axialLoad = true,
            contraindicatedFor = listOf("rodilla", "lumbar")
        ),
        CatalogExercise(
            name = "Hack Squat en Máquina",
            muscleGroup = "Cuádriceps",
            secondaryMuscles = listOf("Glúteos"),
            equipment = "Máquina hack squat",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Espalda y hombros pegados al respaldo en todo momento. Baja controlado hasta 90°. Mismo patrón de sentadilla, con el balance resuelto por la máquina.",
            aliases = listOf("Hack Squat", "Sentadilla hack", "Hack squat máquina"),
            equipmentCategory = EquipmentCategory.MAQUINA.name,
            movementPattern = MovementPattern.DOMINANTE_RODILLA.name,
            isCompound = true,
            skillLevel = SkillLevel.INTERMEDIATE.name,
            contraindicatedFor = listOf("rodilla")
        ),
        CatalogExercise(
            name = "Step-up con Mancuernas",
            muscleGroup = "Cuádriceps",
            secondaryMuscles = listOf("Glúteos"),
            equipment = "Mancuernas",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Sube a un banco o cajón con una pierna, sin impulsarte con la de abajo. Controla la bajada. Altura del banco a la rodilla o más bajo al empezar.",
            aliases = listOf("Step Up", "Subida al cajón", "Box step up"),
            equipmentCategory = EquipmentCategory.MANCUERNAS.name,
            movementPattern = MovementPattern.UNILATERAL_PIERNA.name,
            isCompound = true,
            isUnilateral = true,
            skillLevel = SkillLevel.INTERMEDIATE.name,
            contraindicatedFor = listOf("rodilla")
        ),

        // ============================================================
        // ISQUIOTIBIALES / FEMORAL
        // ============================================================
        CatalogExercise(
            name = "Curl Femoral",
            muscleGroup = "Isquiotibiales",
            secondaryMuscles = listOf("Gemelos"),
            equipment = "Máquina de curl femoral",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Sin arquear la espalda baja. Contrae los isquiotibiales completamente. Baja lento y controlado. Cadera no se levanta.",
            aliases = listOf("Leg Curl", "Curl de piernas", "Curl isquiotibial", "Hamstring curl", "Femoral curl", "Curl bíceps femoral"),
            equipmentCategory = EquipmentCategory.MAQUINA.name,
            movementPattern = MovementPattern.AISLAMIENTO.name,
            skillLevel = SkillLevel.BEGINNER.name
        ),
        CatalogExercise(
            name = "Peso Muerto Rumano",
            muscleGroup = "Isquiotibiales",
            secondaryMuscles = listOf("Glúteos", "Lumbar"),
            equipment = "Barra",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Espalda plana en todo momento. Baja la barra deslizándola por las piernas. Siente el estiramiento en isquios. Rodillas ligeramente flexionadas.",
            aliases = listOf("Romanian Deadlift", "RDL", "Peso muerto piernas rectas", "Deadlift rumano", "Peso muerto isquios"),
            equipmentCategory = EquipmentCategory.BARRA.name,
            movementPattern = MovementPattern.DOMINANTE_CADERA.name,
            isCompound = true,
            skillLevel = SkillLevel.ADVANCED.name,
            contraindicatedFor = listOf("lumbar")
        ),
        CatalogExercise(
            name = "Peso Muerto",
            muscleGroup = "Isquiotibiales",
            secondaryMuscles = listOf("Glúteos", "Lumbar", "Trapecios", "Cuádriceps"),
            equipment = "Barra",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Espalda plana. Caderas bajas al inicio. Empuja el suelo al levantarte. Barra pegada al cuerpo. Bloqueo de caderas al final.",
            aliases = listOf("Deadlift", "Weight lifting", "Peso muerto estándar", "Conventional deadlift", "Levantamiento de peso"),
            equipmentCategory = EquipmentCategory.BARRA.name,
            movementPattern = MovementPattern.DOMINANTE_CADERA.name,
            isCompound = true,
            skillLevel = SkillLevel.ADVANCED.name,
            axialLoad = true,
            contraindicatedFor = listOf("lumbar", "rodilla")
        ),
        CatalogExercise(
            name = "Peso Muerto Sumo",
            muscleGroup = "Isquiotibiales",
            secondaryMuscles = listOf("Glúteos", "Aductores", "Lumbar"),
            equipment = "Barra",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Pies más separados, puntas hacia afuera. Rodillas siguen los pies. Espalda plana. La barra recorre menos distancia.",
            aliases = listOf("Sumo Deadlift", "Deadlift sumo", "Peso muerto pies abiertos"),
            equipmentCategory = EquipmentCategory.BARRA.name,
            movementPattern = MovementPattern.DOMINANTE_CADERA.name,
            isCompound = true,
            skillLevel = SkillLevel.ADVANCED.name,
            axialLoad = true,
            contraindicatedFor = listOf("lumbar", "rodilla")
        ),
        CatalogExercise(
            name = "Peso Muerto Rumano con Mancuernas",
            muscleGroup = "Isquiotibiales",
            secondaryMuscles = listOf("Glúteos", "Lumbar"),
            equipment = "Mancuernas",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Mismos principios que la versión con barra: espalda plana, bisagra de cadera, mancuernas pegadas a las piernas. Variante de casa, más fácil de aprender que con barra.",
            aliases = listOf("Dumbbell RDL", "RDL mancuernas", "Peso muerto rumano mancuernas"),
            equipmentCategory = EquipmentCategory.MANCUERNAS.name,
            movementPattern = MovementPattern.DOMINANTE_CADERA.name,
            isCompound = true,
            skillLevel = SkillLevel.INTERMEDIATE.name,
            contraindicatedFor = listOf("lumbar")
        ),
        CatalogExercise(
            name = "Curl Femoral Nórdico (Peso Corporal)",
            muscleGroup = "Isquiotibiales",
            secondaryMuscles = listOf("Glúteos"),
            equipment = "Peso corporal",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Rodillas ancladas (alguien las sostiene o bajo un mueble fijo), baja el torso lo más lento posible resistiendo con los isquiotibiales. Exigente: empieza con rango parcial y ayuda de las manos.",
            aliases = listOf("Nordic Curl", "Nordic Hamstring Curl", "Curl nórdico"),
            equipmentCategory = EquipmentCategory.PESO_CORPORAL.name,
            movementPattern = MovementPattern.AISLAMIENTO.name,
            skillLevel = SkillLevel.ADVANCED.name
        ),
        CatalogExercise(
            name = "Puente de Isquios a Una Pierna",
            muscleGroup = "Isquiotibiales",
            secondaryMuscles = listOf("Glúteos"),
            equipment = "Peso corporal",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Talón apoyado en el suelo o en un banco bajo, una sola pierna trabaja. Empuja a través del talón, cadera nivelada. Variante de casa sin ningún equipo.",
            aliases = listOf("Single Leg Glute Bridge", "Puente unilateral isquios", "Hamstring bridge"),
            equipmentCategory = EquipmentCategory.PESO_CORPORAL.name,
            movementPattern = MovementPattern.DOMINANTE_CADERA.name,
            isUnilateral = true,
            skillLevel = SkillLevel.INTERMEDIATE.name
        ),
        CatalogExercise(
            name = "Curl Femoral con Banda",
            muscleGroup = "Isquiotibiales",
            secondaryMuscles = emptyList(),
            equipment = "Banda de resistencia",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Banda anclada baja frente a ti, tobillo dentro del lazo. Acostado boca abajo, flexiona la rodilla llevando el talón al glúteo. Variante de casa del curl femoral.",
            aliases = listOf("Band Leg Curl", "Curl femoral elástico"),
            equipmentCategory = EquipmentCategory.BANDA.name,
            movementPattern = MovementPattern.AISLAMIENTO.name,
            skillLevel = SkillLevel.BEGINNER.name
        ),

        // ============================================================
        // GLÚTEOS
        // ============================================================
        CatalogExercise(
            name = "Hip Thrust en Máquina",
            muscleGroup = "Glúteos",
            secondaryMuscles = listOf("Isquiotibiales"),
            equipment = "Máquina hip thrust",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Empuja a través de los talones. Aprieta los glúteos FUERTE en la posición alta 1-2 segundos. Mentón al pecho. Rodillas al ancho de hombros.",
            aliases = listOf("Hip thrust máquina", "Elevación de cadera máquina", "Glute bridge máquina"),
            equipmentCategory = EquipmentCategory.MAQUINA.name,
            movementPattern = MovementPattern.DOMINANTE_CADERA.name,
            isCompound = true,
            skillLevel = SkillLevel.BEGINNER.name
        ),
        CatalogExercise(
            name = "Hip Thrust con Barra",
            muscleGroup = "Glúteos",
            secondaryMuscles = listOf("Isquiotibiales"),
            equipment = "Barra",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Espalda apoyada en banco. Barra sobre las caderas con almohadilla. Empuja a través de los talones. Aprieta los glúteos al tope.",
            aliases = listOf("Hip thrust", "Glute bridge barra", "Hip thrust barra", "Barbell hip thrust", "Elevación de caderas"),
            equipmentCategory = EquipmentCategory.BARRA.name,
            movementPattern = MovementPattern.DOMINANTE_CADERA.name,
            isCompound = true,
            skillLevel = SkillLevel.INTERMEDIATE.name,
            contraindicatedFor = listOf("lumbar")
        ),
        CatalogExercise(
            name = "Puente de Glúteos",
            muscleGroup = "Glúteos",
            secondaryMuscles = listOf("Core"),
            equipment = "Suelo",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Pies apoyados planos, al ancho de los hombros. Empuja a través de los talones. Aprieta los glúteos en la parte alta 1-2 segundos.",
            aliases = listOf("Glute Bridge", "Elevación glúteos suelo", "Bridge gluteos", "Puente de glute"),
            equipmentCategory = EquipmentCategory.PESO_CORPORAL.name,
            movementPattern = MovementPattern.DOMINANTE_CADERA.name,
            isCompound = true,
            skillLevel = SkillLevel.BEGINNER.name
        ),
        CatalogExercise(
            name = "Prensa de Piernas (Pies Altos)",
            muscleGroup = "Glúteos",
            secondaryMuscles = listOf("Isquiotibiales", "Cuádriceps"),
            equipment = "Prensa de piernas",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Pies en la parte alta de la plataforma, ligeramente más abiertos. Traslada el énfasis a glúteos e isquiotibiales. Mayor rango de movimiento posible.",
            aliases = listOf("High feet leg press", "Prensa pies arriba", "Leg press glúteos", "Prensa isquios"),
            equipmentCategory = EquipmentCategory.MAQUINA.name,
            movementPattern = MovementPattern.DOMINANTE_CADERA.name,
            isCompound = true,
            skillLevel = SkillLevel.BEGINNER.name
        ),
        CatalogExercise(
            name = "Hip Thrust Unilateral",
            muscleGroup = "Glúteos",
            secondaryMuscles = listOf("Core"),
            equipment = "Suelo",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Una sola pierna empuja. Mantén la pelvis nivelada. El glúteo de la pierna que trabaja debe contraerse fuertemente.",
            aliases = listOf("Single leg hip thrust", "Hip thrust una pierna", "Glute bridge unilateral"),
            equipmentCategory = EquipmentCategory.PESO_CORPORAL.name,
            movementPattern = MovementPattern.DOMINANTE_CADERA.name,
            isUnilateral = true,
            skillLevel = SkillLevel.INTERMEDIATE.name
        ),
        CatalogExercise(
            name = "Hip Thrust con Mancuerna",
            muscleGroup = "Glúteos",
            secondaryMuscles = listOf("Isquiotibiales"),
            equipment = "Mancuernas",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Espalda apoyada en banco, mancuerna sobre la cadera sostenida con ambas manos. Mismos principios del hip thrust con barra, más fácil de cargar y descargar.",
            aliases = listOf("Dumbbell Hip Thrust", "Hip thrust mancuerna"),
            equipmentCategory = EquipmentCategory.MANCUERNAS.name,
            movementPattern = MovementPattern.DOMINANTE_CADERA.name,
            isCompound = true,
            skillLevel = SkillLevel.INTERMEDIATE.name
        ),
        CatalogExercise(
            name = "Patada de Glúteo en Polea",
            muscleGroup = "Glúteos",
            secondaryMuscles = listOf("Isquiotibiales"),
            equipment = "Polea baja",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Tobillera en el pie, de pie frente a la polea baja. Empuja la pierna hacia atrás y arriba sin arquear la espalda. Contrae el glúteo arriba, no uses impulso.",
            aliases = listOf("Cable Kickback", "Glute Kickback", "Patada de glúteo polea", "Cable glute kickback"),
            equipmentCategory = EquipmentCategory.POLEA.name,
            movementPattern = MovementPattern.AISLAMIENTO.name,
            isUnilateral = true,
            skillLevel = SkillLevel.INTERMEDIATE.name
        ),
        CatalogExercise(
            name = "Patada de Glúteo en Máquina",
            muscleGroup = "Glúteos",
            secondaryMuscles = listOf("Isquiotibiales"),
            equipment = "Máquina de patada de glúteo",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Rodilla apoyada en el pad, empuja hacia atrás y arriba con la pierna casi extendida. Aprieta el glúteo al final del recorrido. Sin arquear la espalda baja.",
            aliases = listOf("Glute Kickback Machine", "Patada de glúteo máquina"),
            equipmentCategory = EquipmentCategory.MAQUINA.name,
            movementPattern = MovementPattern.AISLAMIENTO.name,
            isUnilateral = true,
            skillLevel = SkillLevel.BEGINNER.name
        ),
        CatalogExercise(
            name = "Peso Muerto a Una Pierna (Single Leg RDL)",
            muscleGroup = "Glúteos",
            secondaryMuscles = listOf("Isquiotibiales", "Core"),
            equipment = "Mancuernas",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Sobre una pierna, bisagra de cadera mientras la otra pierna se extiende atrás para el balance. Espalda plana. Exige equilibrio: domina el peso corporal antes de cargar mancuernas.",
            aliases = listOf("Single Leg RDL", "Peso muerto unilateral", "B-Stance RDL"),
            equipmentCategory = EquipmentCategory.MANCUERNAS.name,
            movementPattern = MovementPattern.UNILATERAL_PIERNA.name,
            isCompound = true,
            isUnilateral = true,
            skillLevel = SkillLevel.ADVANCED.name,
            contraindicatedFor = listOf("lumbar", "rodilla")
        ),
        CatalogExercise(
            name = "Puente de Glúteos con Banda en Rodillas",
            muscleGroup = "Glúteos",
            secondaryMuscles = listOf("Abductores"),
            equipment = "Banda de resistencia",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Banda mini alrededor de las rodillas. Empuja hacia afuera contra la banda mientras subes la cadera. Activa glúteo medio además del mayor.",
            aliases = listOf("Banded Glute Bridge", "Puente con banda", "Glute bridge mini band"),
            equipmentCategory = EquipmentCategory.BANDA.name,
            movementPattern = MovementPattern.AISLAMIENTO.name,
            skillLevel = SkillLevel.BEGINNER.name
        ),

        // ============================================================
        // ABDUCTORES
        // ============================================================
        CatalogExercise(
            name = "Abductores en Máquina",
            muscleGroup = "Abductores",
            secondaryMuscles = listOf("Glúteos medios"),
            equipment = "Máquina abductores",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Movimiento controlado, sin impulso ni rebotes. Pausa 1 segundo en posición abierta. La pelvis no debe rotar.",
            aliases = listOf("Hip Abduction", "Aductores", "Abductores máquina", "Outer thigh machine", "Abductor machine", "Aductor máquina"),
            equipmentCategory = EquipmentCategory.MAQUINA.name,
            movementPattern = MovementPattern.AISLAMIENTO.name,
            skillLevel = SkillLevel.BEGINNER.name
        ),
        CatalogExercise(
            name = "Abductores / Aductores en Máquina",
            muscleGroup = "Abductores",
            secondaryMuscles = listOf("Glúteos medios", "Aductores"),
            equipment = "Máquina abductores",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Para abductores: abre las piernas controlado, pausa. Para aductores: cierra lento, sin rebote. Pelvis neutra.",
            aliases = listOf("Inner outer thigh", "Adductor abductor machine", "Máquina piernas", "Aductor abductor"),
            equipmentCategory = EquipmentCategory.MAQUINA.name,
            movementPattern = MovementPattern.AISLAMIENTO.name,
            skillLevel = SkillLevel.BEGINNER.name
        ),
        CatalogExercise(
            name = "Almeja con Banda (Clamshell)",
            muscleGroup = "Abductores",
            secondaryMuscles = listOf("Glúteos medios"),
            equipment = "Banda de resistencia",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Acostado de lado, rodillas flexionadas, banda mini sobre los muslos. Abre la rodilla superior sin mover la pelvis ni los pies. Movimiento pequeño y controlado.",
            aliases = listOf("Clamshell", "Almeja glúteo medio", "Clamshell band"),
            equipmentCategory = EquipmentCategory.BANDA.name,
            movementPattern = MovementPattern.AISLAMIENTO.name,
            skillLevel = SkillLevel.BEGINNER.name
        ),
        CatalogExercise(
            name = "Monster Walk con Banda",
            muscleGroup = "Abductores",
            secondaryMuscles = listOf("Glúteos medios"),
            equipment = "Banda de resistencia",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Banda alrededor de los tobillos o sobre las rodillas, en semi-sentadilla. Camina lateralmente en pasos cortos, manteniendo tensión constante en la banda.",
            aliases = listOf("Monster Walk", "Lateral band walk", "Caminata lateral banda"),
            equipmentCategory = EquipmentCategory.BANDA.name,
            movementPattern = MovementPattern.AISLAMIENTO.name,
            skillLevel = SkillLevel.BEGINNER.name
        ),
        CatalogExercise(
            name = "Abducción de Cadera de Pie en Polea",
            muscleGroup = "Abductores",
            secondaryMuscles = listOf("Glúteos medios"),
            equipment = "Polea baja",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Tobillera en el pie, de lado a la polea. Lleva la pierna hacia afuera manteniendo el torso estable. Sin balancear la cadera.",
            aliases = listOf("Cable Hip Abduction", "Abducción cadera polea"),
            equipmentCategory = EquipmentCategory.POLEA.name,
            movementPattern = MovementPattern.AISLAMIENTO.name,
            isUnilateral = true,
            skillLevel = SkillLevel.BEGINNER.name
        ),

        // ============================================================
        // GEMELOS
        // ============================================================
        CatalogExercise(
            name = "Gemelos en Máquina",
            muscleGroup = "Gemelos",
            secondaryMuscles = listOf("Sóleo"),
            equipment = "Máquina de gemelos",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Rango de movimiento COMPLETO: baja hasta sentir el estiramiento total. Sube lo más alto posible. Pausa 1 segundo abajo. Sin rebotar.",
            aliases = listOf("Calf Raise Machine", "Elevaciones de talones máquina", "Standing calf raise", "Gemelos sentado máquina", "Pantorrillas máquina"),
            equipmentCategory = EquipmentCategory.MAQUINA.name,
            movementPattern = MovementPattern.AISLAMIENTO.name,
            skillLevel = SkillLevel.BEGINNER.name
        ),
        CatalogExercise(
            name = "Gemelos en Prensa",
            muscleGroup = "Gemelos",
            secondaryMuscles = listOf("Sóleo"),
            equipment = "Prensa de piernas",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Solo los antepies apoyados en la plataforma. Extiende y flexiona el tobillo en rango completo. Pausa en la posición estirada.",
            aliases = listOf("Calf raise en prensa", "Gemelos prensa", "Leg press calf raise", "Pantorrilla prensa"),
            equipmentCategory = EquipmentCategory.MAQUINA.name,
            movementPattern = MovementPattern.AISLAMIENTO.name,
            skillLevel = SkillLevel.BEGINNER.name
        ),
        CatalogExercise(
            name = "Elevación de Talones de Pie (Peso Corporal)",
            muscleGroup = "Gemelos",
            secondaryMuscles = listOf("Sóleo"),
            equipment = "Peso corporal",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "De pie, sube en punta de pies lo más alto posible. Apóyate en una pared o silla solo para el balance, no para empujar. Pausa arriba, baja con control total.",
            aliases = listOf("Bodyweight Calf Raise", "Elevación de talones sin peso", "Calf raise peso corporal"),
            equipmentCategory = EquipmentCategory.PESO_CORPORAL.name,
            movementPattern = MovementPattern.AISLAMIENTO.name,
            skillLevel = SkillLevel.BEGINNER.name
        ),
        CatalogExercise(
            name = "Elevación de Talones con Mancuerna a Una Pierna",
            muscleGroup = "Gemelos",
            secondaryMuscles = listOf("Sóleo"),
            equipment = "Mancuernas",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Una mancuerna en la mano del mismo lado que la pierna que trabaja, otra mano apoyada en la pared. Sube en punta de pie con rango completo. Mucho más exigente que la versión bipodal.",
            aliases = listOf("Single Leg Dumbbell Calf Raise", "Gemelos unilateral mancuerna"),
            equipmentCategory = EquipmentCategory.MANCUERNAS.name,
            movementPattern = MovementPattern.AISLAMIENTO.name,
            isUnilateral = true,
            skillLevel = SkillLevel.INTERMEDIATE.name
        ),

        // ============================================================
        // CORE
        // ============================================================
        CatalogExercise(
            name = "Plancha Frontal",
            muscleGroup = "Core",
            secondaryMuscles = listOf("Hombros", "Glúteos"),
            equipment = "Suelo",
            exerciseType = ExerciseType.TIMED.name,
            notes = "Cuerpo en línea recta. Aprieta glúteos y abdomen. Empuja el suelo con los antebrazos. Cabeza neutra. Respira constantemente.",
            aliases = listOf("Plank", "Plancha abdominal", "Forearm plank", "Plancha prona", "Tabla", "Core plank"),
            equipmentCategory = EquipmentCategory.PESO_CORPORAL.name,
            movementPattern = MovementPattern.ANTI_EXTENSION.name,
            skillLevel = SkillLevel.BEGINNER.name
        ),
        CatalogExercise(
            name = "Plancha Lateral",
            muscleGroup = "Core",
            secondaryMuscles = listOf("Hombros", "Glúteos medios"),
            equipment = "Suelo",
            exerciseType = ExerciseType.TIMED.name,
            notes = "Caderas completamente alineadas. Cuerpo en línea recta. Aprieta los oblicuos activamente. Respira constantemente.",
            aliases = listOf("Side Plank", "Plancha lateral oblicuos", "Lateral plank", "Plancha de lado"),
            equipmentCategory = EquipmentCategory.PESO_CORPORAL.name,
            movementPattern = MovementPattern.ANTI_FLEXION_LATERAL.name,
            isUnilateral = true,
            skillLevel = SkillLevel.BEGINNER.name
        ),
        CatalogExercise(
            name = "Bird Dog",
            muscleGroup = "Core",
            secondaryMuscles = listOf("Lumbar", "Glúteos"),
            equipment = "Suelo",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Columna neutra. Brazo y pierna contraria simultáneamente, lento 3 seg. Pausa 2 segundos. Mira al suelo.",
            aliases = listOf("Bird dog", "Perro apuntador", "Cuadrupedia extensión", "Quadruped extension"),
            equipmentCategory = EquipmentCategory.PESO_CORPORAL.name,
            movementPattern = MovementPattern.ANTI_ROTACION.name,
            skillLevel = SkillLevel.BEGINNER.name
        ),
        CatalogExercise(
            name = "Bird Dog Pausado",
            muscleGroup = "Core",
            secondaryMuscles = listOf("Lumbar", "Glúteos"),
            equipment = "Suelo",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Igual que el bird dog estándar, pero mantén la posición extendida 3-5 segundos. Más lento y deliberado.",
            aliases = listOf("Bird dog isométrico", "Slow bird dog", "Perro apuntador pausado"),
            equipmentCategory = EquipmentCategory.PESO_CORPORAL.name,
            movementPattern = MovementPattern.ANTI_ROTACION.name,
            skillLevel = SkillLevel.INTERMEDIATE.name
        ),
        CatalogExercise(
            name = "Dead Bug",
            muscleGroup = "Core",
            secondaryMuscles = listOf("Lumbar"),
            equipment = "Suelo",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Espalda baja PEGADA al suelo. Baja brazo y pierna opuesta simultáneamente, lento. Exhala al bajar. Pausa 1 segundo extendido.",
            aliases = listOf("Gusano muerto", "Dead bug core", "Insecto muerto"),
            equipmentCategory = EquipmentCategory.PESO_CORPORAL.name,
            movementPattern = MovementPattern.ANTI_EXTENSION.name,
            skillLevel = SkillLevel.BEGINNER.name
        ),
        CatalogExercise(
            name = "Pallof Press en Polea",
            muscleGroup = "Core",
            secondaryMuscles = listOf("Hombros", "Glúteos"),
            equipment = "Polea",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "De lado a la polea, pies al ancho de hombros. El objetivo es NO rotar. Glúteos apretados. Empieza con poco peso.",
            aliases = listOf("Pallof press", "Press antirotación", "Anti-rotation press", "Cable antirotation"),
            equipmentCategory = EquipmentCategory.POLEA.name,
            movementPattern = MovementPattern.ANTI_ROTACION.name,
            skillLevel = SkillLevel.INTERMEDIATE.name
        ),
        CatalogExercise(
            name = "Crunch en Polea",
            muscleGroup = "Core",
            secondaryMuscles = emptyList(),
            equipment = "Polea alta",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "De rodillas, agarra la cuerda detrás de la cabeza. Dobla SOLO la columna. No jales con brazos ni hombros. 1 segundo contraído. Baja lento.",
            aliases = listOf("Cable crunch", "Crunch polea", "Abdominal polea", "Abs cable", "Crunch en cable"),
            equipmentCategory = EquipmentCategory.POLEA.name,
            movementPattern = MovementPattern.AISLAMIENTO.name,
            skillLevel = SkillLevel.BEGINNER.name
        ),
        CatalogExercise(
            name = "Elevación de Rodillas en Banco",
            muscleGroup = "Core",
            secondaryMuscles = listOf("Flexores de cadera"),
            equipment = "Banco",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Sin impulso. Sube las rodillas contrayendo el abdomen. Baja lento. Espalda baja apoyada en el banco.",
            aliases = listOf("Knee raise", "Elevación de rodillas", "Hanging knee raise", "Elevación piernas banco"),
            equipmentCategory = EquipmentCategory.PESO_CORPORAL.name,
            movementPattern = MovementPattern.AISLAMIENTO.name,
            skillLevel = SkillLevel.INTERMEDIATE.name
        ),
        CatalogExercise(
            name = "Crunch",
            muscleGroup = "Core",
            secondaryMuscles = emptyList(),
            equipment = "Suelo",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Solo flexiona la parte superior de la columna. No jalones el cuello con las manos. Exhala al contraer.",
            aliases = listOf("Abdominal crunch", "Abdominal", "Crunch abdominal", "Sit up", "Abdominales"),
            equipmentCategory = EquipmentCategory.PESO_CORPORAL.name,
            movementPattern = MovementPattern.AISLAMIENTO.name,
            skillLevel = SkillLevel.BEGINNER.name
        ),
        CatalogExercise(
            name = "Ab Wheel Rollout (Rueda Abdominal)",
            muscleGroup = "Core",
            secondaryMuscles = listOf("Hombros", "Lumbar"),
            equipment = "Rueda abdominal",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "De rodillas, rueda hacia adelante manteniendo el abdomen apretado y la espalda sin hundirse. Solo avanza hasta donde puedas volver con control. Empieza con rango parcial.",
            aliases = listOf("Ab Rollout", "Rueda abdominal", "Wheel rollout"),
            equipmentCategory = EquipmentCategory.PESO_CORPORAL.name,
            movementPattern = MovementPattern.ANTI_EXTENSION.name,
            skillLevel = SkillLevel.ADVANCED.name,
            contraindicatedFor = listOf("lumbar")
        ),
        CatalogExercise(
            name = "Suitcase Carry (Paseo Maleta)",
            muscleGroup = "Core",
            secondaryMuscles = listOf("Antebrazo", "Trapecio"),
            equipment = "Mancuernas",
            exerciseType = ExerciseType.TIMED.name,
            notes = "Carga una sola mancuerna pesada de un lado y camina manteniendo el torso recto, sin inclinarte hacia el peso. Los oblicuos del lado contrario trabajan para evitar la flexión lateral.",
            aliases = listOf("Suitcase Carry", "Paseo del maletín", "Farmer carry unilateral"),
            equipmentCategory = EquipmentCategory.MANCUERNAS.name,
            movementPattern = MovementPattern.ANTI_FLEXION_LATERAL.name,
            isUnilateral = true,
            skillLevel = SkillLevel.INTERMEDIATE.name
        ),
        CatalogExercise(
            name = "Russian Twist con Mancuerna",
            muscleGroup = "Core",
            secondaryMuscles = listOf("Oblicuos"),
            equipment = "Mancuernas",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Sentado con el torso inclinado atrás, pies apoyados o elevados. Rota el peso de lado a lado con control, sin usar solo los brazos.",
            aliases = listOf("Russian Twist", "Giro ruso", "Twist con peso"),
            equipmentCategory = EquipmentCategory.MANCUERNAS.name,
            movementPattern = MovementPattern.AISLAMIENTO.name,
            skillLevel = SkillLevel.BEGINNER.name
        ),
        CatalogExercise(
            name = "Plancha con Toque de Hombro",
            muscleGroup = "Core",
            secondaryMuscles = listOf("Hombros"),
            equipment = "Suelo",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "En posición de plancha con manos, toca el hombro contrario con una mano sin dejar que la cadera rote. Alterna lados. El objetivo es que la cadera se quede quieta.",
            aliases = listOf("Plank Shoulder Tap", "Plancha toques de hombro"),
            equipmentCategory = EquipmentCategory.PESO_CORPORAL.name,
            movementPattern = MovementPattern.ANTI_ROTACION.name,
            skillLevel = SkillLevel.INTERMEDIATE.name
        ),
        CatalogExercise(
            name = "Elevación de Piernas Colgado (Hanging Leg Raise)",
            muscleGroup = "Core",
            secondaryMuscles = listOf("Flexores de cadera", "Antebrazo"),
            equipment = "Barra de dominadas",
            exerciseType = ExerciseType.STRENGTH.name,
            notes = "Colgado de la barra, sube las piernas rectas o con rodillas flexionadas sin balancearte. Baja con control total. Mucho más exigente que la versión en banco.",
            aliases = listOf("Hanging Leg Raise", "Elevación de piernas colgado", "Hanging knee raise"),
            equipmentCategory = EquipmentCategory.PESO_CORPORAL.name,
            movementPattern = MovementPattern.AISLAMIENTO.name,
            skillLevel = SkillLevel.ADVANCED.name,
            contraindicatedFor = listOf("hombro")
        ),

        // ============================================================
        // CARDIO
        // ============================================================
        CatalogExercise(
            name = "Trotadora",
            muscleGroup = "Cardio",
            secondaryMuscles = emptyList(),
            equipment = "Cardio",
            exerciseType = ExerciseType.CARDIO.name,
            notes = "Intensidad moderada: debes poder mantener una conversación. Espalda erguida, hombros relajados.",
            aliases = listOf("Caminadora", "Cinta", "Treadmill", "Running", "Correr", "Cardio cinta"),
            equipmentCategory = EquipmentCategory.CARDIO.name,
            movementPattern = MovementPattern.LOCOMOCION.name,
            skillLevel = SkillLevel.BEGINNER.name
        ),
        CatalogExercise(
            name = "Elíptica",
            muscleGroup = "Cardio",
            secondaryMuscles = emptyList(),
            equipment = "Cardio",
            exerciseType = ExerciseType.CARDIO.name,
            notes = "Intensidad moderada. Usa también los brazos para trabajo de cuerpo completo. Postura erguida.",
            aliases = listOf("Elliptical", "Eliptico", "Cross trainer", "Elíptico"),
            equipmentCategory = EquipmentCategory.CARDIO.name,
            movementPattern = MovementPattern.LOCOMOCION.name,
            skillLevel = SkillLevel.BEGINNER.name
        ),
        CatalogExercise(
            name = "Bicicleta Estática",
            muscleGroup = "Cardio",
            secondaryMuscles = emptyList(),
            equipment = "Cardio",
            exerciseType = ExerciseType.CARDIO.name,
            notes = "Ajusta el asiento para que la rodilla quede con leve flexión al extender. Pedales completos.",
            aliases = listOf("Stationary bike", "Bici estática", "Spinning", "Bike", "Cycling", "Bici"),
            equipmentCategory = EquipmentCategory.CARDIO.name,
            movementPattern = MovementPattern.LOCOMOCION.name,
            skillLevel = SkillLevel.BEGINNER.name
        ),
        CatalogExercise(
            name = "Remo Ergómetro",
            muscleGroup = "Cardio",
            secondaryMuscles = listOf("Espalda", "Piernas"),
            equipment = "Cardio",
            exerciseType = ExerciseType.CARDIO.name,
            notes = "Secuencia: piernas-torso-brazos al jalar. Brazos-torso-piernas al volver. No encorves la espalda.",
            aliases = listOf("Rowing machine", "Remo máquina", "Ergómetro de remo", "Rowing ergometro"),
            equipmentCategory = EquipmentCategory.CARDIO.name,
            movementPattern = MovementPattern.LOCOMOCION.name,
            isCompound = true,
            skillLevel = SkillLevel.INTERMEDIATE.name
        ),
        CatalogExercise(
            name = "Escaladora (StairMaster)",
            muscleGroup = "Cardio",
            secondaryMuscles = listOf("Glúteos", "Cuádriceps"),
            equipment = "Cardio",
            exerciseType = ExerciseType.CARDIO.name,
            notes = "Postura erguida, evita apoyarte todo el peso en los pasamanos. Pasos completos, no pasitos cortos.",
            aliases = listOf("Stair Climber", "Máquina de escaleras", "Stepper", "Escalera"),
            equipmentCategory = EquipmentCategory.CARDIO.name,
            movementPattern = MovementPattern.LOCOMOCION.name,
            skillLevel = SkillLevel.INTERMEDIATE.name
        ),
        CatalogExercise(
            name = "Salto de Cuerda (Jump Rope)",
            muscleGroup = "Cardio",
            secondaryMuscles = listOf("Gemelos", "Core"),
            equipment = "Cuerda",
            exerciseType = ExerciseType.CARDIO.name,
            notes = "Saltos pequeños, apoyo en la punta de los pies, muñecas hacen girar la cuerda (no los hombros). Alto impacto: progresar gradualmente si hay molestias de rodilla.",
            aliases = listOf("Jump Rope", "Comba", "Cuerda para saltar", "Skipping"),
            equipmentCategory = EquipmentCategory.CARDIO.name,
            movementPattern = MovementPattern.LOCOMOCION.name,
            skillLevel = SkillLevel.INTERMEDIATE.name,
            contraindicatedFor = listOf("rodilla")
        )
    ).map(::withPrescription)

    /**
     * Completa repMin/repMax/restSeconds/targetRir/setupNote a partir de los ejes ya
     * clasificados a mano arriba (exerciseType/isCompound/axialLoad/skillLevel/isUnilateral/
     * equipmentCategory), en vez de escribir esos ~5 campos x 106 ejercicios uno por uno.
     * Nunca pisa un valor que ya venga seteado explícitamente en la definición de arriba.
     *
     * Reglas validadas con personal-trainer-expert (ver tabla completa en el historial de
     * este cambio): el descanso y el RIR responden principalmente a fatiga neural/sistémica
     * (compuesto+axial > compuesto > aislamiento), no al nivel del usuario — el único eje que
     * sí varía por `skillLevel` es el RIR objetivo (más margen de fallo cuanto menos
     * experiencia). `axialLoad=true` nunca baja de RIR 2, ni siquiera en ADVANCED: es la regla
     * de seguridad no negociable para carga espinal (sentadilla/peso muerto/press militar).
     */
    private fun withPrescription(exercise: CatalogExercise): CatalogExercise {
        val p = suggestedPrescription(exercise)
        return exercise.copy(
            repMin = exercise.repMin ?: p.repMin,
            repMax = exercise.repMax ?: p.repMax,
            restSeconds = exercise.restSeconds ?: p.restSeconds,
            targetRir = exercise.targetRir ?: p.targetRir,
            setupNote = exercise.setupNote.ifEmpty { p.setupNote }
        )
    }

    private data class Prescription(
        val repMin: Int?,
        val repMax: Int?,
        val restSeconds: Int?,
        val targetRir: Int?,
        val setupNote: String
    )

    private fun suggestedPrescription(exercise: CatalogExercise): Prescription {
        val setupNote = setupNoteTemplate(exercise.equipmentCategoryEnum)

        return when (exercise.type) {
            // La prescripción real de cardio vive en otros campos de la sesión (duración,
            // velocidad, inclinación) — nunca en repMin/restSeconds/targetRir.
            ExerciseType.CARDIO -> Prescription(null, null, null, null, setupNote)

            // Sin campo de duración dedicado en el catálogo: para TIMED, repMin/repMax se leen
            // como segundos de hold objetivo (min/max), igual que ya interpreta la UI de sesión
            // activa por `exerciseType`. RIR no aplica a isométricos (no hay "fallo" dinámico
            // que medir) — se deja null a propósito en vez de forzar un número sin sentido.
            ExerciseType.TIMED -> {
                val (holdMin, holdMax) = when (exercise.skillLevelEnum) {
                    SkillLevel.BEGINNER -> 20 to 30
                    SkillLevel.INTERMEDIATE -> 30 to 45
                    SkillLevel.ADVANCED -> 45 to 60
                }
                Prescription(holdMin, holdMax, 60, null, setupNote)
            }

            ExerciseType.STRENGTH -> {
                var repMin: Int
                var repMax: Int
                var rest: Int
                var rir: Int
                when {
                    exercise.isCompound && exercise.axialLoad -> {
                        repMin = 5; repMax = 8; rest = 180
                        rir = when (exercise.skillLevelEnum) {
                            SkillLevel.BEGINNER -> 4
                            SkillLevel.INTERMEDIATE -> 3
                            SkillLevel.ADVANCED -> 2
                        }
                    }
                    exercise.isCompound -> {
                        repMin = 6; repMax = 10; rest = 120
                        rir = when (exercise.skillLevelEnum) {
                            SkillLevel.BEGINNER -> 3
                            SkillLevel.INTERMEDIATE -> 2
                            SkillLevel.ADVANCED -> 1
                        }
                    }
                    else -> {
                        repMin = 10; repMax = 15; rest = 75
                        rir = when (exercise.skillLevelEnum) {
                            SkillLevel.BEGINNER -> 2
                            SkillLevel.INTERMEDIATE -> 1
                            SkillLevel.ADVANCED -> 0
                        }
                    }
                }
                // El unilateral solo se penaliza en compuestos: en aislamiento unilateral
                // (curl a un brazo, extensión a una pierna) el estímulo ya es local y no cambia
                // nada. En compuesto unilateral el límite suele ser equilibrio/coordinación
                // antes que el músculo objetivo, así que conviene más rango de reps y más
                // margen de RIR; el descanso sube porque cada "serie" cubre ambos lados.
                if (exercise.isUnilateral && exercise.isCompound) {
                    repMax += 2
                    rest += 15
                    rir += 1
                }
                Prescription(repMin, repMax, rest, rir, setupNote)
            }
        }
    }

    private fun setupNoteTemplate(category: EquipmentCategory): String = when (category) {
        EquipmentCategory.BARRA ->
            "Ajusta los soportes del rack a la altura de tus hombros y verifica los seguros/collares antes de cargar peso."
        EquipmentCategory.MAQUINA ->
            "Ajusta el asiento y respaldo para que la articulación quede alineada con el eje de la máquina antes de seleccionar el peso."
        EquipmentCategory.POLEA ->
            "Selecciona la altura de polea indicada y verifica que el cable corra libre antes de iniciar el movimiento."
        EquipmentCategory.MANCUERNAS ->
            "Elige un peso que te permita completar el rango de repeticiones con buena técnica; ten dónde dejarlas con seguridad al terminar."
        EquipmentCategory.PESO_CORPORAL ->
            "Verifica que tengas espacio y superficie estable; usa colchoneta si el ejercicio es en el piso."
        EquipmentCategory.BANDA ->
            "Elige una resistencia que te permita completar el rango de repeticiones con buena técnica; ancla firme antes de tensar."
        EquipmentCategory.CARDIO ->
            "Ajusta inclinación/resistencia según tu nivel y calienta 2-3 minutos antes de la intensidad objetivo."
    }

    /**
     * Actualiza en Firestore los campos de prescripción de ejercicios del catálogo que ya
     * estaban sembrados de una versión anterior de este archivo y por eso nunca los recibieron
     * — `seedIfEmpty` solo agrega los que faltan por nombre, nunca toca los que ya existen.
     * No pisa ningún campo que el documento ya tenga (podría ser un ajuste manual futuro).
     */
    suspend fun enrichPrescriptionIfNeeded(repository: ExerciseCatalogRepository): Result<Unit> {
        return try {
            val reference = buildCatalog().associateBy { it.name }
            val existing = repository.getAllExercises()
            val needsUpdate = existing.filter { current ->
                val target = reference[current.name] ?: return@filter false
                (current.repMin == null && target.repMin != null) ||
                    (current.restSeconds == null && target.restSeconds != null) ||
                    (current.targetRir == null && target.targetRir != null) ||
                    (current.setupNote.isEmpty() && target.setupNote.isNotEmpty())
            }
            if (needsUpdate.isEmpty()) {
                Log.d(TAG, "La prescripción del catálogo ya está al día.")
                return Result.success(Unit)
            }
            Log.d(TAG, "Enriqueciendo prescripción de ${needsUpdate.size} ejercicios...")
            needsUpdate.forEach { current ->
                val target = reference.getValue(current.name)
                repository.updatePrescription(
                    exerciseId = current.id,
                    repMin = current.repMin ?: target.repMin,
                    repMax = current.repMax ?: target.repMax,
                    restSeconds = current.restSeconds ?: target.restSeconds,
                    targetRir = current.targetRir ?: target.targetRir,
                    setupNote = current.setupNote.ifEmpty { target.setupNote }
                )
            }
            repository.invalidateCache()
            Log.d(TAG, "Prescripción del catálogo actualizada.")
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Error al enriquecer la prescripción: ${e.message}", e)
            Result.failure(e)
        }
    }
}
