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

    /** @return Pair(repMin, repMax), ambos null si `notes` no tiene un patrón reconocible. */
    fun parseRepRange(notes: String): Pair<Int?, Int?> {
        val match = REP_RANGE_REGEX.find(notes) ?: return null to null
        val min = match.groupValues[1].toIntOrNull() ?: return null to null
        val max = match.groupValues.getOrNull(2)?.toIntOrNull() ?: min
        return min to max
    }
}
