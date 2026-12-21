package com.gcordero.gymtracker.data.repository

import android.util.Log
import com.gcordero.gymtracker.domain.model.PromoCodeInfo
import com.gcordero.gymtracker.domain.model.PromoRedemption
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import java.util.Date
import java.util.concurrent.TimeUnit

/** Código inválido, vencido, agotado o ya usado por este usuario — mensaje ya listo para mostrar. */
class PromoCodeException(message: String) : Exception(message)

/**
 * Canje de códigos de acceso Pro — la maqueta de pago mientras no hay cuenta de Play Console
 * (ver memoria roadmap-ejecucion, "Fase C, maqueta de pago"). `createCode`/`listCodes`/
 * `setActive` son de administración — gateadas en la UI y en firestore.rules a `isDevUser()`
 * (la cuenta de Gerson, mismo criterio ya usado en `DevToolsSection`), no expuestas a usuarios
 * normales.
 */
class PromoCodeRepository(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {

    /** Crea un código nuevo. Falla si ya existe uno con el mismo nombre (no lo pisa). */
    suspend fun createCode(code: String, durationDays: Long, maxRedemptions: Long): Result<Unit> {
        val normalized = code.trim().uppercase()
        if (normalized.isBlank()) return Result.failure(PromoCodeException("Ingresa un código."))
        return try {
            val ref = firestore.collection(CODES_COLLECTION).document(normalized)
            if (ref.get().await().exists()) {
                return Result.failure(PromoCodeException("Ya existe un código \"$normalized\"."))
            }
            ref.set(
                mapOf(
                    "active" to true,
                    "durationDays" to durationDays,
                    "maxRedemptions" to maxRedemptions,
                    "redemptionCount" to 0L
                )
            ).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "createCode failed", e)
            Result.failure(PromoCodeException("No se pudo crear el código."))
        }
    }

    suspend fun setActive(code: String, active: Boolean): Result<Unit> {
        return try {
            firestore.collection(CODES_COLLECTION).document(code).update("active", active).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "setActive failed", e)
            Result.failure(PromoCodeException("No se pudo actualizar el código."))
        }
    }

    /** Colección pequeña (un puñado de códigos de beta) — traer todo de una vez es suficiente. */
    suspend fun listCodes(): List<PromoCodeInfo> {
        return try {
            firestore.collection(CODES_COLLECTION).get().await().documents.map { doc ->
                PromoCodeInfo(
                    code = doc.id,
                    active = doc.getBoolean("active") ?: false,
                    durationDays = doc.getLong("durationDays") ?: 0L,
                    maxRedemptions = doc.getLong("maxRedemptions") ?: 0L,
                    redemptionCount = doc.getLong("redemptionCount") ?: 0L
                )
            }.sortedByDescending { it.redemptionCount }
        } catch (e: Exception) {
            Log.e(TAG, "listCodes failed", e)
            emptyList()
        }
    }

    suspend fun getActiveRedemption(userId: String): PromoRedemption? {
        return try {
            val redemption = firestore.collection(REDEMPTIONS_COLLECTION)
                .document(userId)
                .get().await()
                .toObject(PromoRedemption::class.java)
            redemption?.takeIf { it.isActive }
        } catch (e: Exception) {
            Log.e(TAG, "getActiveRedemption failed", e)
            null
        }
    }

    /**
     * Transacción atómica (mismo patrón que la cuota de IA planeada en roadmap §3: incrementar
     * antes de conceder, nunca decrementar) — evita que dos canjes simultáneos del mismo código
     * agotado pasen ambos, y evita que un usuario con acceso activo lo pise por accidente.
     */
    suspend fun redeem(rawCode: String, userId: String): Result<PromoRedemption> {
        val code = rawCode.trim().uppercase()
        if (code.isBlank()) return Result.failure(PromoCodeException("Ingresa un código."))

        return try {
            val redemption = firestore.runTransaction { txn ->
                val codeRef = firestore.collection(CODES_COLLECTION).document(code)
                val codeSnap = txn.get(codeRef)
                if (!codeSnap.exists() || codeSnap.getBoolean("active") != true) {
                    throw PromoCodeException("Código inválido o vencido.")
                }

                val maxRedemptions = codeSnap.getLong("maxRedemptions") ?: 0L
                val redemptionCount = codeSnap.getLong("redemptionCount") ?: 0L
                if (maxRedemptions > 0 && redemptionCount >= maxRedemptions) {
                    throw PromoCodeException("Este código ya alcanzó su límite de usos.")
                }

                val redemptionRef = firestore.collection(REDEMPTIONS_COLLECTION).document(userId)
                val existing = txn.get(redemptionRef).toObject(PromoRedemption::class.java)
                if (existing != null && existing.isActive) {
                    throw PromoCodeException("Ya tienes acceso Pro activo.")
                }

                val durationDays = codeSnap.getLong("durationDays") ?: 30L
                val now = Timestamp.now()
                val expiresAt = Timestamp(Date(now.toDate().time + TimeUnit.DAYS.toMillis(durationDays)))
                val newRedemption = PromoRedemption(
                    code = code,
                    userId = userId,
                    redeemedAt = now,
                    expiresAt = expiresAt
                )

                txn.update(codeRef, "redemptionCount", redemptionCount + 1)
                txn.set(redemptionRef, newRedemption)
                newRedemption
            }.await()
            Result.success(redemption)
        } catch (e: PromoCodeException) {
            Result.failure(e)
        } catch (e: Exception) {
            Log.e(TAG, "redeem failed", e)
            Result.failure(PromoCodeException("No pudimos validar el código. Intenta de nuevo."))
        }
    }

    companion object {
        private const val TAG = "PromoCodeRepository"
        private const val CODES_COLLECTION = "promo_codes"
        private const val REDEMPTIONS_COLLECTION = "promo_redemptions"
    }
}
