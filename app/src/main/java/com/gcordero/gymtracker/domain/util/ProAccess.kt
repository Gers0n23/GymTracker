package com.gcordero.gymtracker.domain.util

import com.gcordero.gymtracker.GymTrackerApp

/**
 * "¿Es Pro ahora mismo?" combinando las dos fuentes que un usuario puede tener hoy: la
 * suscripción real de RevenueCat (roadmap §2, Fase C) y el canje de código promo de la maqueta
 * de pago sin Play Console (ver memoria roadmap-ejecucion). Ningún ViewModel combinaba ambas
 * todavía — `BodyMetricsViewModel.loadProStatus` solo miraba el canje.
 *
 * Se lee el `StateFlow` de billing tal cual está (sin refrescar por red): ya se puebla al
 * iniciar sesión (`NavGraph` llama `identify()`), y esta función se usa en el camino crítico de
 * cada llamada a Gemini — agregarle una llamada de red aquí penalizaría la latencia de IA por
 * un caso (RevenueCat real) que hoy ni siquiera tiene cuenta configurada.
 */
suspend fun GymTrackerApp.isCurrentUserPro(userId: String): Boolean {
    if (billingRepository.subscriptionStatus.value.isPro) return true
    return promoCodeRepository.getActiveRedemption(userId)?.isActive == true
}
