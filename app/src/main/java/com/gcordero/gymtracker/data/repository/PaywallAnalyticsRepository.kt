package com.gcordero.gymtracker.data.repository

import android.util.Log
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

/**
 * Funnel de la maqueta de pago (roadmap "Fase C, maqueta de pago sin Play Console") — escritura
 * mínima, de solo escritura desde el cliente (ver firestore.rules), para poder contar en la
 * consola de Firestore cuántos testers llegan a cada paso sin esperar el procesamiento de
 * Firebase Analytics (horas) ni configurar DebugView para un puñado de testers.
 */
class PaywallAnalyticsRepository(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    suspend fun logEvent(userId: String, event: String) {
        try {
            firestore.collection("paywall_events").add(
                mapOf(
                    "userId" to userId,
                    "event" to event,
                    "timestamp" to Timestamp.now()
                )
            ).await()
        } catch (e: Exception) {
            Log.e("PaywallAnalyticsRepo", "logEvent($event) failed", e)
        }
    }
}
