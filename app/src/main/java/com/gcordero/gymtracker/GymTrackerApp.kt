package com.gcordero.gymtracker

import android.app.Application
import com.gcordero.gymtracker.data.repository.BillingRepository
import com.gcordero.gymtracker.data.repository.PaywallAnalyticsRepository
import com.gcordero.gymtracker.data.repository.PromoCodeRepository
import com.google.firebase.FirebaseApp

class GymTrackerApp : Application() {

    // Instancia única para toda la app (roadmap §2, Fase C): mantiene un solo listener de
    // RevenueCat registrado y un solo StateFlow de estado de suscripción, en vez de que cada
    // pantalla que necesite saber si el usuario es Pro cree su propio wrapper del SDK.
    val billingRepository by lazy { BillingRepository() }

    // Maqueta de pago mientras no hay cuenta de Play Console (ver memoria roadmap-ejecucion):
    // canje de códigos de acceso Pro + funnel de la pantalla de paywall.
    val promoCodeRepository by lazy { PromoCodeRepository() }
    val paywallAnalyticsRepository by lazy { PaywallAnalyticsRepository() }

    override fun onCreate() {
        super.onCreate()
        FirebaseApp.initializeApp(this)

        // Habilitar persistencia offline para Firestore
        val settings = com.google.firebase.firestore.FirebaseFirestoreSettings.Builder()
            .setPersistenceEnabled(true)
            .build()
        com.google.firebase.firestore.FirebaseFirestore.getInstance().firestoreSettings = settings

        // Placeholder: sin API key real todavía (ver TODO en BillingRepository), así que esto
        // configura el SDK en modo "sin cuenta" — getCurrentOffering() devolverá null hasta que
        // exista un proyecto RevenueCat real. No falla ni bloquea el resto de la app.
        billingRepository.configure(this, debugLogs = BuildConfig.DEBUG)
    }
}
