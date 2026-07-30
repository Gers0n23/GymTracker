package com.gcordero.gymtracker.data.widget

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.glance.appwidget.updateAll
import com.gcordero.gymtracker.data.repository.NutritionRepository
import com.gcordero.gymtracker.ui.screens.metrics.ActivityLevel
import com.gcordero.gymtracker.ui.screens.metrics.BodyMetricsViewModel
import com.gcordero.gymtracker.ui.screens.metrics.MacroRecommendation
import com.gcordero.gymtracker.ui.widget.NutritionWidget
import com.google.firebase.auth.FirebaseAuth
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

/**
 * Único escritor de [NutritionWidgetRepository]. Nunca lee Firestore desde el widget
 * directamente: este worker resume el día y dispara el refresco del widget.
 */
class NutritionWidgetSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val userId = FirebaseAuth.getInstance().currentUser?.uid ?: return Result.success()
        val dateKey = SimpleDateFormat("yyyyMMdd", Locale.getDefault()).format(Date())

        return try {
            val logs = NutritionRepository().getLogsForPeriod(userId, dateKey, dateKey)

            val prefs = applicationContext.getSharedPreferences("body_prefs_$userId", Context.MODE_PRIVATE)
            // Mismas macros vigentes que ve el usuario en la app: si editó un objetivo manual
            // (ej. plan de un nutricionista), el widget debe reflejar ese valor, no recalcularlo.
            val goals = if (prefs.getBoolean("macros_is_manual", false)) {
                MacroRecommendation(
                    proteinG = prefs.getInt("macros_override_protein", 0),
                    carbsG   = prefs.getInt("macros_override_carbs", 0),
                    fatG     = prefs.getInt("macros_override_fat", 0),
                    calories = prefs.getInt("macros_override_calories", 0)
                )
            } else {
                val leanMassKg = prefs.getFloat("latest_lean_mass_kg", -1f).toDouble().takeIf { it > 0 }
                val activityMultiplier = ActivityLevel.entries
                    .firstOrNull { it.name == prefs.getString("activity_level", null) }
                    ?.multiplier ?: ActivityLevel.MODERATE.multiplier
                BodyMetricsViewModel.calculateMacros(
                    weightKg = prefs.getFloat("latest_weight_kg", 75f).toDouble(),
                    heightCm = prefs.getInt("height_cm", 175),
                    age      = prefs.getInt("age", 25),
                    isMale   = prefs.getBoolean("is_male", true),
                    goal     = prefs.getString("goal", "muscle") ?: "muscle",
                    leanMassKg = leanMassKg,
                    activityMultiplier = activityMultiplier
                )
            }

            // Misma fórmula que NutritionViewModel.recalcGoals(): ~14g de fibra por
            // cada 1000 kcal de meta, acotado a un rango sano de 25-38g.
            val fiberGoal = (goals.calories / 1000.0 * 14).roundToInt().coerceIn(25, 38)

            val snapshot = NutritionWidgetSnapshot(
                caloriesConsumed = logs.sumOf { it.calories },
                caloriesGoal     = goals.calories,
                proteinG         = logs.sumOf { it.proteinG }.roundToInt(),
                proteinGoal      = goals.proteinG,
                carbsG           = logs.sumOf { it.carbsG }.roundToInt(),
                carbsGoal        = goals.carbsG,
                fatG             = logs.sumOf { it.fatG }.roundToInt(),
                fatGoal          = goals.fatG,
                fiberG           = logs.sumOf { it.fiberG }.roundToInt(),
                fiberGoal        = fiberGoal
            )
            NutritionWidgetRepository.update(applicationContext, snapshot)
            NutritionWidget().updateAll(applicationContext)
            Result.success()
        } catch (e: Exception) {
            Result.retry()
        }
    }

    companion object {
        const val PERIODIC_WORK_NAME = "nutrition_widget_sync_periodic"
        const val ONESHOT_WORK_NAME = "nutrition_widget_sync_oneshot"
    }
}

/** Puntos de entrada para programar/disparar la sincronización del widget. */
object NutritionWidgetSync {

    private val networkConstraints = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build()

    /** Refresco periódico en segundo plano mientras el widget esté en la pantalla principal. */
    fun schedulePeriodic(context: Context) {
        val request = PeriodicWorkRequestBuilder<NutritionWidgetSyncWorker>(45, TimeUnit.MINUTES)
            .setConstraints(networkConstraints)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            NutritionWidgetSyncWorker.PERIODIC_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    fun cancelPeriodic(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(NutritionWidgetSyncWorker.PERIODIC_WORK_NAME)
    }

    /** Refresco inmediato: se llama justo después de registrar/editar/borrar una comida. */
    fun requestImmediate(context: Context) {
        val request = OneTimeWorkRequestBuilder<NutritionWidgetSyncWorker>()
            .setConstraints(networkConstraints)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            NutritionWidgetSyncWorker.ONESHOT_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request
        )
    }
}
