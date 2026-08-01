package com.gcordero.gymtracker.domain.model

/** Fila de administración para la lista de códigos en Herramientas de desarrollo — no es el
 * documento completo de Firestore, solo lo que la UI necesita mostrar. */
data class PromoCodeInfo(
    val code: String,
    val active: Boolean,
    val durationDays: Long,
    val maxRedemptions: Long,
    val redemptionCount: Long
) {
    val usageLabel: String
        get() = if (maxRedemptions > 0) "$redemptionCount/$maxRedemptions usados" else "$redemptionCount usados · ilimitado"
}
