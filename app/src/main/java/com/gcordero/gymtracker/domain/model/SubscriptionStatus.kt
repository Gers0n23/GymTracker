package com.gcordero.gymtracker.domain.model

/**
 * Estado de suscripción Pro derivado de RevenueCat (roadmap §2, Fase C).
 * [Unknown] es el estado inicial antes de la primera respuesta del SDK — nunca debe
 * tratarse como [Free] para efectos de gating, porque eso bloquearía a un usuario Pro
 * real mientras el SDK todavía está resolviendo su [com.revenuecat.purchases.CustomerInfo].
 */
sealed interface SubscriptionStatus {
    data object Unknown : SubscriptionStatus
    data object Free : SubscriptionStatus
    data class Pro(val willRenew: Boolean, val expirationDateMillis: Long?) : SubscriptionStatus

    val isPro: Boolean get() = this is Pro
}
