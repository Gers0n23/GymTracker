package com.gcordero.gymtracker.ui.screens.metrics

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.gcordero.gymtracker.ui.theme.GymTrackerTheme

/**
 * Required by Health Connect — Google mandates an Activity that explains
 * why the app needs health permissions (shown via ACTION_SHOW_PERMISSIONS_RATIONALE).
 */
class HealthConnectRationaleActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            GymTrackerTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    Column(modifier = Modifier.padding(24.dp)) {
                        Text(
                            text = "¿Por qué necesitamos acceso a Health Connect?",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Spacer(Modifier.height(16.dp))
                        Text(
                            text = "GymTracker lee los siguientes datos de Health Connect para enriquecer " +
                                "tu análisis de progreso:\n\n" +
                                "• Pasos diarios — para estimar tu actividad fuera del gym.\n" +
                                "• Calorías activas quemadas — para ajustar tus recomendaciones calóricas.\n" +
                                "• Distancia caminada/corrida — complementa tu actividad cardio.\n" +
                                "• Sueño — el descanso es clave para la recuperación y el progreso.\n\n" +
                                "Estos datos solo se leen localmente y nunca se comparten con terceros.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Spacer(Modifier.height(24.dp))
                        Button(onClick = { finish() }) {
                            Text("Entendido")
                        }
                    }
                }
            }
        }
    }
}
