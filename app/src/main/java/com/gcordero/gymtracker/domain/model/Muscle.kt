package com.gcordero.gymtracker.domain.model

import java.text.Normalizer

/**
 * Única fuente de verdad de los grupos musculares válidos de la app.
 *
 * [label] es el valor canónico que se persiste en Firestore (campos
 * `Exercise.muscleGroup`, `SetRecord.muscleGroup`, `CatalogExercise.muscleGroup`).
 * [bodyMapId] es el identificador que usa el mapa corporal, tanto el de recuperación
 * del Dashboard como el selector de ejercicios de Explorar. Cardio no tiene región
 * dibujable: se alcanza por el corazón del pecho, que es un acceso aparte.
 *
 * Lumbar y Abductores tuvieron región propia desde que el mapa dejó de mezclarlos con
 * Espalda y Glúteos. Compartir región hacía que entrenar erectores encendiera el dorsal
 * y que un día de abductores se leyera como día de glúteo, que es justo lo contrario de
 * lo que el mapa debería enseñar.
 */
enum class Muscle(val label: String, val bodyMapId: String?) {
    CHEST("Pecho", "chest"),
    BACK("Espalda", "back"),
    LUMBAR("Lumbar", "lumbar"),
    SHOULDERS("Hombros", "shoulders"),
    BICEPS("Bíceps", "biceps"),
    TRICEPS("Tríceps", "triceps"),
    CORE("Core", "core"),
    QUADS("Cuádriceps", "quads"),
    HAMSTRINGS("Isquiotibiales", "hamstrings"),
    GLUTES("Glúteos", "glutes"),
    ABDUCTORS("Abductores", "abductors"),
    CALVES("Gemelos", "calves"),
    CARDIO("Cardio", null)
}

object MuscleGroups {

    /** Opciones ofrecidas al usuario, en el orden en que se muestran. */
    val ALL: List<Muscle> = Muscle.entries

    /** Etiquetas canónicas válidas. */
    val LABELS: List<String> = ALL.map { it.label }

    /**
     * Sinónimos tolerados al leer datos existentes o importar rutinas.
     * Las claves se comparan ya normalizadas (minúsculas, sin tildes), así que
     * aquí solo hace falta listar variantes de palabra, no de acentuación.
     *
     * Términos ambiguos como "piernas" o "tren inferior" se dejan fuera a
     * propósito: no se puede saber si son cuádriceps, isquios o gemelos, y
     * adivinar produciría un mapa de recuperación incorrecto en silencio.
     */
    private val ALIASES: Map<String, Muscle> = mapOf(
        // Pecho
        "pectoral" to Muscle.CHEST, "pectorales" to Muscle.CHEST, "pecs" to Muscle.CHEST,
        "chest" to Muscle.CHEST,
        // Espalda
        "dorsal" to Muscle.BACK, "dorsales" to Muscle.BACK, "dorsal ancho" to Muscle.BACK,
        "lats" to Muscle.BACK, "trapecio" to Muscle.BACK, "trapecios" to Muscle.BACK,
        "espalda alta" to Muscle.BACK, "back" to Muscle.BACK,
        // Lumbar
        "lumbares" to Muscle.LUMBAR, "zona lumbar" to Muscle.LUMBAR,
        "espalda baja" to Muscle.LUMBAR, "erectores" to Muscle.LUMBAR,
        // Hombros
        "hombro" to Muscle.SHOULDERS, "deltoides" to Muscle.SHOULDERS,
        "deltoide" to Muscle.SHOULDERS, "shoulders" to Muscle.SHOULDERS,
        // Brazos
        "bicep" to Muscle.BICEPS, "biceps braquial" to Muscle.BICEPS,
        "tricep" to Muscle.TRICEPS,
        // Core
        "abdomen" to Muscle.CORE, "abdominales" to Muscle.CORE, "abdominal" to Muscle.CORE,
        "abs" to Muscle.CORE, "oblicuos" to Muscle.CORE, "cintura" to Muscle.CORE,
        // Cuádriceps
        "cuadricep" to Muscle.QUADS, "cuadriceps" to Muscle.QUADS, "quads" to Muscle.QUADS,
        // Isquiotibiales
        "isquios" to Muscle.HAMSTRINGS, "isquiotibial" to Muscle.HAMSTRINGS,
        "femoral" to Muscle.HAMSTRINGS, "femorales" to Muscle.HAMSTRINGS,
        "hamstrings" to Muscle.HAMSTRINGS,
        // Glúteos
        "gluteo" to Muscle.GLUTES, "gluteos" to Muscle.GLUTES, "glute" to Muscle.GLUTES,
        "glutes" to Muscle.GLUTES,
        // Abductores.
        // "aductores" / "aductor" NO van aquí: son la cara interna del muslo, el
        // antagonista de los abductores. Mapearlos aquí encendía la cadera lateral y los
        // glúteos cuando el usuario había trabajado el aductor. No hay grupo propio para
        // ellos todavía, y por la misma razón que "piernas" o "tren inferior", es mejor
        // que resuelvan a null que a su opuesto.
        "abductor" to Muscle.ABDUCTORS,
        // Gemelos
        "pantorrilla" to Muscle.CALVES, "pantorrillas" to Muscle.CALVES,
        "gemelo" to Muscle.CALVES, "soleo" to Muscle.CALVES, "calves" to Muscle.CALVES,
        // Cardio
        "cinta" to Muscle.CARDIO, "trotadora" to Muscle.CARDIO,
        "eliptica" to Muscle.CARDIO, "bicicleta" to Muscle.CARDIO
    )

    /** Índice completo: etiquetas canónicas + sinónimos, todo ya normalizado. */
    private val INDEX: Map<String, Muscle> =
        ALL.associateBy { key(it.label) } + ALIASES.mapKeys { key(it.key) }

    private fun key(raw: String): String =
        Normalizer.normalize(raw.trim().lowercase(), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")

    /**
     * Resuelve un texto arbitrario al grupo canónico, o `null` si no corresponde
     * a ninguno. Tolera mayúsculas, tildes y sinónimos comunes, de modo que los
     * ejercicios ya guardados con valores libres ("Pantorrillas", "femoral")
     * siguen contando en el mapa de recuperación sin migrar la base de datos.
     */
    fun normalize(raw: String?): Muscle? =
        raw?.takeIf { it.isNotBlank() }?.let { INDEX[key(it)] }

    /** Etiqueta canónica equivalente, o `null` si el texto no es reconocible. */
    fun canonicalLabel(raw: String?): String? = normalize(raw)?.label

    /** ID de región del mapa corporal, o `null` si no se dibuja (Cardio o desconocido). */
    fun bodyMapId(raw: String?): String? = normalize(raw)?.bodyMapId

    /**
     * ¿Dos textos apuntan al mismo grupo muscular? Comparar como texto crudo deja fuera
     * todo lo que se guardó con un sinónimo: un ejercicio con `muscleGroup = "Pantorrillas"`
     * no aparecía al filtrar por "Gemelos" aunque el mapa de recuperación sí lo contara.
     * Si alguno de los dos no es reconocible se cae a la comparación literal, que es lo
     * mejor que se puede hacer con un valor libre.
     */
    fun sameGroup(a: String?, b: String?): Boolean {
        val ma = normalize(a)
        val mb = normalize(b)
        return if (ma != null && mb != null) ma == mb else a.equals(b, ignoreCase = true)
    }

    fun isValid(raw: String?): Boolean = normalize(raw) != null
}
