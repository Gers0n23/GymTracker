package com.gcordero.gymtracker.data.repository

import android.app.Activity
import android.content.Context
import android.util.Log
import com.gcordero.gymtracker.domain.model.SubscriptionStatus
import com.revenuecat.purchases.CustomerInfo
import com.revenuecat.purchases.LogLevel
import com.revenuecat.purchases.Offering
import com.revenuecat.purchases.Package
import com.revenuecat.purchases.PurchaseParams
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.PurchasesConfiguration
import com.revenuecat.purchases.awaitCustomerInfo
import com.revenuecat.purchases.awaitLogIn
import com.revenuecat.purchases.awaitLogOut
import com.revenuecat.purchases.awaitOfferings
import com.revenuecat.purchases.awaitPurchase
import com.revenuecat.purchases.awaitRestore
import com.revenuecat.purchases.interfaces.UpdatedCustomerInfoListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Envoltorio sobre el SDK de RevenueCat (roadmap §2, Fase C). Se eligió RevenueCat en vez de
 * `billing-ktx` crudo porque resuelve gratis lo que el roadmap marcó como no negociable —
 * verificación server-side de la suscripción, grace period y account hold — sin construir un
 * backend propio, consistente con el mismo criterio ya aplicado a la cuota de IA (§3 punto 4).
 *
 * TODO antes de que esto sea funcional (requiere cuentas que no existen todavía, ver roadmap §2):
 * - Reemplazar [REVENUECAT_API_KEY_PLACEHOLDER] por la API key pública de Android del proyecto
 *   RevenueCat real (Project settings → API keys → Google Play).
 * - Crear el entitlement "pro" en el dashboard de RevenueCat y asociarlo al producto de
 *   suscripción creado en Play Console.
 * - Activar la integración nativa "Firebase" de RevenueCat (sin código) para que el estado de
 *   entitlement se refleje solo-lectura en Firestore y la Fase D pueda leerlo dentro de su misma
 *   `runTransaction` sin una llamada de red adicional al SDK.
 */
class BillingRepository {

    private val _subscriptionStatus = MutableStateFlow<SubscriptionStatus>(SubscriptionStatus.Unknown)
    val subscriptionStatus: StateFlow<SubscriptionStatus> = _subscriptionStatus.asStateFlow()

    private val customerInfoListener = UpdatedCustomerInfoListener { info -> applyCustomerInfo(info) }

    fun configure(context: Context, apiKey: String = REVENUECAT_API_KEY_PLACEHOLDER, debugLogs: Boolean = false) {
        if (Purchases.isConfigured) return
        if (debugLogs) Purchases.logLevel = LogLevel.DEBUG
        Purchases.configure(PurchasesConfiguration.Builder(context, apiKey).build())
        Purchases.sharedInstance.updatedCustomerInfoListener = customerInfoListener
    }

    /** Alinea el appUserID de RevenueCat con el uid de Firebase — llamar tras un login exitoso. */
    suspend fun identify(userId: String) {
        if (!Purchases.isConfigured) return
        try {
            val result = Purchases.sharedInstance.awaitLogIn(userId)
            applyCustomerInfo(result.customerInfo)
        } catch (e: Exception) {
            Log.e(TAG, "identify failed", e)
        }
    }

    /** Vuelve a un appUserID anónimo — llamar en signOut, igual que se limpia el resto del estado local. */
    suspend fun reset() {
        if (!Purchases.isConfigured) return
        try {
            val info = Purchases.sharedInstance.awaitLogOut()
            applyCustomerInfo(info)
        } catch (e: Exception) {
            Log.e(TAG, "reset failed", e)
        }
    }

    suspend fun refreshStatus() {
        if (!Purchases.isConfigured) return
        try {
            applyCustomerInfo(Purchases.sharedInstance.awaitCustomerInfo())
        } catch (e: Exception) {
            Log.e(TAG, "refreshStatus failed", e)
        }
    }

    /** Devuelve la oferta configurada en RevenueCat, o null si no hay ninguna (dashboard sin configurar todavía). */
    suspend fun getCurrentOffering(): Offering? {
        if (!Purchases.isConfigured) return null
        return try {
            Purchases.sharedInstance.awaitOfferings().current
        } catch (e: Exception) {
            Log.e(TAG, "getCurrentOffering failed", e)
            null
        }
    }

    suspend fun purchase(activity: Activity, packageToBuy: Package): Result<CustomerInfo> {
        return try {
            val result = Purchases.sharedInstance.awaitPurchase(
                PurchaseParams.Builder(activity, packageToBuy).build()
            )
            applyCustomerInfo(result.customerInfo)
            Result.success(result.customerInfo)
        } catch (e: Exception) {
            Log.e(TAG, "purchase failed", e)
            Result.failure(e)
        }
    }

    suspend fun restorePurchases(): Result<CustomerInfo> {
        return try {
            val info = Purchases.sharedInstance.awaitRestore()
            applyCustomerInfo(info)
            Result.success(info)
        } catch (e: Exception) {
            Log.e(TAG, "restorePurchases failed", e)
            Result.failure(e)
        }
    }

    private fun applyCustomerInfo(info: CustomerInfo) {
        val entitlement = info.entitlements[ENTITLEMENT_PRO]
        _subscriptionStatus.value = if (entitlement?.isActive == true) {
            SubscriptionStatus.Pro(
                willRenew = entitlement.willRenew,
                expirationDateMillis = entitlement.expirationDate?.time
            )
        } else {
            SubscriptionStatus.Free
        }
    }

    companion object {
        private const val TAG = "BillingRepository"
        const val ENTITLEMENT_PRO = "pro"
        const val REVENUECAT_API_KEY_PLACEHOLDER = "goog_REPLACE_WITH_REAL_KEY"
    }
}
