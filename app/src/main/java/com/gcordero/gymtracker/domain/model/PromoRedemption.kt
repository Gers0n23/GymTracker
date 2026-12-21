package com.gcordero.gymtracker.domain.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.Exclude
import java.util.Date

/**
 * Acceso Pro otorgado por un código de beta (maqueta de paywall, ver [[roadmap-ejecucion]] —
 * "Fase C, maqueta de pago sin Play Console"). Es un camino de entitlement separado de
 * RevenueCat a propósito: cuando exista una oferta real, `PaywallViewModel` prioriza
 * RevenueCat y este canal queda como lo que de verdad es incluso en producción — códigos de
 * cortesía para beta testers/prensa/soporte, sin tocar el código cuando eso pase.
 */
data class PromoRedemption(
    val code: String = "",
    val userId: String = "",
    val redeemedAt: Timestamp = Timestamp.now(),
    val expiresAt: Timestamp = Timestamp.now()
) {
    @get:Exclude
    val isActive: Boolean get() = expiresAt.toDate().after(Date())
}
