package com.gcordero.gymtracker.data.util

import com.gcordero.gymtracker.domain.model.Exercise
import com.gcordero.gymtracker.domain.model.MuscleGroups
import com.gcordero.gymtracker.domain.model.Routine
import org.json.JSONArray
import org.json.JSONObject

object RoutineExportUtil {

    private const val TAG_START = "[GYMTRACKER_ROUTINE]"
    private const val TAG_END = "[/GYMTRACKER_ROUTINE]"

    /**
     * Serializes a routine + exercises into a shareable text string with embedded JSON.
     */
    fun serialize(routine: Routine, exercises: List<Exercise>): String {
        val json = buildJson(routine, exercises)
        return buildString {
            appendLine("📋 Rutina GymTracker: ${routine.name}")
            if (routine.description.isNotEmpty()) appendLine(routine.description)
            appendLine()
            appendLine(TAG_START)
            appendLine(json)
            appendLine(TAG_END)
        }
    }

    /**
     * Returns a compact JSON string suitable for sending to Gemini for analysis.
     */
    fun toAnalysisJson(routine: Routine, exercises: List<Exercise>): String =
        buildJson(routine, exercises)

    private fun buildJson(routine: Routine, exercises: List<Exercise>): String {
        val obj = JSONObject().apply {
            put("name", routine.name)
            put("description", routine.description)
            put("plan", routine.plan)
            put("muscleGroups", JSONArray(routine.muscleGroups))
            put("daysOfWeek", JSONArray(routine.daysOfWeek))
            put("exercises", JSONArray(exercises.map { ex ->
                JSONObject().apply {
                    put("name", ex.name)
                    put("muscleGroup", ex.muscleGroup)
                    put("secondaryMuscles", JSONArray(ex.secondaryMuscles))
                    put("equipment", ex.equipment)
                    put("exerciseType", ex.exerciseType)
                    put("targetSets", ex.targetSets)
                    put("initialWeight", ex.initialWeight)
                    put("notes", ex.notes)
                    put("order", ex.order)
                }
            }))
        }
        return obj.toString()
    }

    /**
     * Returns a JSON array string with all routines, suitable for weekly plan analysis.
     */
    fun toWeeklyPlanAnalysisJson(plans: List<Pair<Routine, List<Exercise>>>): String {
        val arr = JSONArray()
        plans.forEach { (routine, exercises) ->
            arr.put(JSONObject(toAnalysisJson(routine, exercises)))
        }
        return arr.toString()
    }

    /**
     * Serializes all routines into a single shareable text block.
     */
    fun serializeAll(plans: List<Pair<Routine, List<Exercise>>>): String = buildString {
        appendLine("📋 Plan Semanal GymTracker")
        appendLine()
        plans.sortedBy { (routine, _) -> routine.daysOfWeek.firstOrNull() ?: 99 }.forEach { (routine, exercises) ->
            append(serialize(routine, exercises))
            appendLine()
        }
    }

    data class ParsedRoutine(val routine: Routine, val exercises: List<Exercise>)

    /**
     * Parses a string that contains [GYMTRACKER_ROUTINE]...[/GYMTRACKER_ROUTINE] tags.
     * Returns null if parsing fails or tags are not found.
     */
    fun parse(text: String): ParsedRoutine? {
        val start = text.indexOf(TAG_START).takeIf { it >= 0 } ?: return null
        val end = text.indexOf(TAG_END).takeIf { it > start } ?: return null
        val json = text.substring(start + TAG_START.length, end).trim()
        return parseSingle(json)
    }

    /**
     * Parses every [GYMTRACKER_ROUTINE]...[/GYMTRACKER_ROUTINE] block found in the text, in
     * the order they appear. Used for program-level proposals (one block per routine) where
     * blocks are matched back to routines by position, not by content.
     */
    fun parseAll(text: String): List<ParsedRoutine> {
        val results = mutableListOf<ParsedRoutine>()
        var searchFrom = 0
        while (true) {
            val start = text.indexOf(TAG_START, searchFrom).takeIf { it >= 0 } ?: break
            val end = text.indexOf(TAG_END, start).takeIf { it > start } ?: break
            val json = text.substring(start + TAG_START.length, end).trim()
            parseSingle(json)?.let { results.add(it) }
            searchFrom = end + TAG_END.length
        }
        return results
    }

    private fun parseSingle(json: String): ParsedRoutine? {
        return try {
            val obj = JSONObject(json)
            val muscleGroups = obj.optJSONArray("muscleGroups")?.let { arr ->
                (0 until arr.length()).map { arr.getString(it) }
            } ?: emptyList()
            val daysOfWeek = obj.optJSONArray("daysOfWeek")?.let { arr ->
                (0 until arr.length()).map { arr.getInt(it) }
            } ?: emptyList()
            val routine = Routine(
                name = obj.optString("name", "Rutina importada"),
                description = obj.optString("description", ""),
                plan = obj.optString("plan", ""),
                muscleGroups = muscleGroups,
                daysOfWeek = daysOfWeek
            )
            val exercisesArr = obj.optJSONArray("exercises")
            val exercises = (0 until (exercisesArr?.length() ?: 0)).map { i ->
                val ex = exercisesArr!!.getJSONObject(i)
                val rawMuscle = ex.optString("muscleGroup", "")
                Exercise(
                    name = ex.optString("name", ""),
                    // Una rutina compartida puede venir de una versión antigua con
                    // grupos escritos a mano: se canoniza al importar.
                    muscleGroup = MuscleGroups.canonicalLabel(rawMuscle) ?: rawMuscle,
                    secondaryMuscles = ex.optJSONArray("secondaryMuscles")
                        ?.let { arr -> (0 until arr.length()).mapNotNull { MuscleGroups.canonicalLabel(arr.getString(it)) } }
                        ?: emptyList(),
                    equipment = ex.optString("equipment", ""),
                    exerciseType = ex.optString("exerciseType", "STRENGTH"),
                    targetSets = ex.optInt("targetSets", 3),
                    initialWeight = ex.optDouble("initialWeight", 0.0),
                    notes = ex.optString("notes", ""),
                    order = ex.optInt("order", i)
                )
            }
            ParsedRoutine(routine, exercises)
        } catch (e: Exception) {
            null
        }
    }
}
