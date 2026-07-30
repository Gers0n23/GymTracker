package com.gcordero.gymtracker.data.widget

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

val Context.nutritionWidgetDataStore: DataStore<Preferences> by preferencesDataStore(name = "nutrition_widget")

/**
 * Totales de nutrición del día, tal como el widget los necesita. Nunca se llena
 * desde Firestore directamente: [NutritionWidgetSyncWorker] es el único escritor.
 */
data class NutritionWidgetSnapshot(
    val caloriesConsumed: Int = 0,
    val caloriesGoal: Int = 2100,
    val proteinG: Int = 0,
    val proteinGoal: Int = 160,
    val carbsG: Int = 0,
    val carbsGoal: Int = 220,
    val fatG: Int = 0,
    val fatGoal: Int = 70,
    val fiberG: Int = 0,
    val fiberGoal: Int = 30,
    val updatedAtEpochMs: Long = 0L
) {
    val caloriesRemaining: Int get() = (caloriesGoal - caloriesConsumed).coerceAtLeast(0)
    val caloriesProgress: Float get() =
        if (caloriesGoal <= 0) 0f else (caloriesConsumed.toFloat() / caloriesGoal).coerceIn(0f, 1f)
    val goalReached: Boolean get() = caloriesGoal > 0 && caloriesConsumed >= caloriesGoal
}

private object WidgetKeys {
    val CALORIES = intPreferencesKey("calories_consumed")
    val CALORIES_GOAL = intPreferencesKey("calories_goal")
    val PROTEIN = intPreferencesKey("protein_g")
    val PROTEIN_GOAL = intPreferencesKey("protein_goal")
    val CARBS = intPreferencesKey("carbs_g")
    val CARBS_GOAL = intPreferencesKey("carbs_goal")
    val FAT = intPreferencesKey("fat_g")
    val FAT_GOAL = intPreferencesKey("fat_goal")
    val FIBER = intPreferencesKey("fiber_g")
    val FIBER_GOAL = intPreferencesKey("fiber_goal")
    val UPDATED_AT = longPreferencesKey("updated_at")
}

object NutritionWidgetRepository {

    fun observe(context: Context): Flow<NutritionWidgetSnapshot> =
        context.nutritionWidgetDataStore.data.map { prefs ->
            NutritionWidgetSnapshot(
                caloriesConsumed = prefs[WidgetKeys.CALORIES] ?: 0,
                caloriesGoal     = prefs[WidgetKeys.CALORIES_GOAL] ?: 2100,
                proteinG         = prefs[WidgetKeys.PROTEIN] ?: 0,
                proteinGoal      = prefs[WidgetKeys.PROTEIN_GOAL] ?: 160,
                carbsG           = prefs[WidgetKeys.CARBS] ?: 0,
                carbsGoal        = prefs[WidgetKeys.CARBS_GOAL] ?: 220,
                fatG             = prefs[WidgetKeys.FAT] ?: 0,
                fatGoal          = prefs[WidgetKeys.FAT_GOAL] ?: 70,
                fiberG           = prefs[WidgetKeys.FIBER] ?: 0,
                fiberGoal        = prefs[WidgetKeys.FIBER_GOAL] ?: 30,
                updatedAtEpochMs = prefs[WidgetKeys.UPDATED_AT] ?: 0L
            )
        }

    suspend fun update(context: Context, snapshot: NutritionWidgetSnapshot) {
        context.nutritionWidgetDataStore.edit { prefs ->
            prefs[WidgetKeys.CALORIES] = snapshot.caloriesConsumed
            prefs[WidgetKeys.CALORIES_GOAL] = snapshot.caloriesGoal
            prefs[WidgetKeys.PROTEIN] = snapshot.proteinG
            prefs[WidgetKeys.PROTEIN_GOAL] = snapshot.proteinGoal
            prefs[WidgetKeys.CARBS] = snapshot.carbsG
            prefs[WidgetKeys.CARBS_GOAL] = snapshot.carbsGoal
            prefs[WidgetKeys.FAT] = snapshot.fatG
            prefs[WidgetKeys.FAT_GOAL] = snapshot.fatGoal
            prefs[WidgetKeys.FIBER] = snapshot.fiberG
            prefs[WidgetKeys.FIBER_GOAL] = snapshot.fiberGoal
            prefs[WidgetKeys.UPDATED_AT] = System.currentTimeMillis()
        }
    }
}
