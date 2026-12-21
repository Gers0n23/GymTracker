package com.gcordero.gymtracker.domain.model

/**
 * Roadmap §16.4 paso 1: hasta ahora el rango de reps solo vivía como texto libre al inicio
 * de `Exercise.notes` (ej. "4 × 10–12\n\n• tip..."). Este parser deriva repMin/repMax desde
 * ese texto cuando el ejercicio todavía no tiene los campos estructurados, sin tocar ni
 * destruir `notes` — así las rutinas ya existentes (`DataPopulator`) quedan utilizables sin
 * necesidad de una migración de Firestore.
 */
object PrescriptionParser {
    // Captura el/los número(s) justo después de un "×" (ej. "4 × 10–12" -> 10, 12).
    // Solo tiene sentido para STRENGTH: en TIMED/CARDIO ese mismo patrón describe segundos
    // o minutos ("2 × 40 seg"), no un rango de reps.
    private val REP_RANGE_REGEX = Regex("""×\s*(\d+)\s*(?:[–\-—]\s*(\d+))?""")

    // "2 × 40 seg" o "3 × 30–45 seg" -> segundos por serie (TIMED).
    private val DURATION_SECONDS_REGEX = Regex("""×\s*(\d+)\s*(?:[–\-—]\s*(\d+))?\s*seg""")

    // "15–20 minutos" -> duración total del bloque (CARDIO), sin "×" delante.
    private val DURATION_MINUTES_REGEX = Regex("""(\d+)\s*(?:[–\-—]\s*(\d+))?\s*min""")

    /** @return Pair(repMin, repMax), ambos null si `notes` no tiene un patrón reconocible. */
    fun parseRepRange(notes: String): Pair<Int?, Int?> {
        val match = REP_RANGE_REGEX.find(notes) ?: return null to null
        val min = match.groupValues[1].toIntOrNull() ?: return null to null
        val max = match.groupValues.getOrNull(2)?.toIntOrNull() ?: min
        return min to max
    }

    /**
     * Duración en segundos derivada de `notes` para TIMED ("2 × 40 seg") o CARDIO
     * ("15–20 minutos"). Se promedia el rango cuando existe. Null si no hay patrón reconocible.
     */
    fun parseDurationSeconds(notes: String): Int? {
        DURATION_SECONDS_REGEX.find(notes)?.let { match ->
            val min = match.groupValues[1].toIntOrNull()
            if (min != null) {
                val max = match.groupValues.getOrNull(2)?.toIntOrNull() ?: min
                return (min + max) / 2
            }
        }
        DURATION_MINUTES_REGEX.find(notes)?.let { match ->
            val min = match.groupValues[1].toIntOrNull()
            if (min != null) {
                val max = match.groupValues.getOrNull(2)?.toIntOrNull() ?: min
                return (min + max) / 2 * 60
            }
        }
        return null
    }
}
