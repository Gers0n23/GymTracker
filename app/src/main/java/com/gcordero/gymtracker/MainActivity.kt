package com.gcordero.gymtracker

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import androidx.navigation.compose.rememberNavController
import com.gcordero.gymtracker.ui.navigation.NavGraph
import com.gcordero.gymtracker.ui.theme.GymTrackerTheme

class MainActivity : ComponentActivity() {

    // Señal para el deep link del widget de Nutrición: se lee del Intent (extra que
    // Glance agrega automáticamente vía OpenNutritionAddParam) tanto en un arranque
    // en frío como si la Activity ya estaba viva (onNewIntent).
    private val openNutritionAddSignal = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        openNutritionAddSignal.value = intent?.getBooleanExtra(EXTRA_OPEN_NUTRITION_ADD, false) ?: false
        setContent {
            GymTrackerTheme {
                val navController = rememberNavController()
                NavGraph(navController = navController, openNutritionAddSignal = openNutritionAddSignal)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(EXTRA_OPEN_NUTRITION_ADD, false)) {
            openNutritionAddSignal.value = true
        }
    }

    companion object {
        const val EXTRA_OPEN_NUTRITION_ADD = "open_nutrition_add"
    }
}