package com.gcordero.gymtracker.data.repository

import android.util.Log
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Datos del límite, no copy de UI — el mensaje se construye en cada pantalla según el contexto
 * (qué se intentó hacer), no en el repositorio. Ver [AiQuotaExceededException].
 */
data class AiQuotaInfo(
    val used: Int,
    val limit: Int,
    val resetDateMillis: Long
) {
    val resetDateLabel: String
        get() = SimpleDateFormat("d 'de' MMMM", Locale("es", "CL")).format(Date(resetDateMillis))

    val resetInDays: Int
        get() {
            val days = ((resetDateMillis - System.currentTimeMillis()) / (24 * 3600 * 1000L)).toInt()
            return days.coerceAtLeast(1)
        }
}

/** Se agotó la cuota mensual de análisis con IA. [quotaInfo] trae los datos para que cada pantalla arme su propio mensaje contextual. */
class AiQuotaExceededException(val quotaInfo: AiQuotaInfo) : Exception("Cuota de IA mensual agotada")

/**
 * Contador mensual de uso de IA (roadmap §3) — cubre las 5 llamadas reales a Gemini del
 * proyecto (nutrición foto/texto, mejora de programa, insight de progreso, consistencia de
 * macros), no solo nutrición: un límite que cubriera una sola pantalla se evade usando las
 * otras. Mismo patrón "incrementar antes de conceder" que [PromoCodeRepository.redeem] — el
 * conteo se gasta antes de llamar a Gemini, así que un crash a mitad de la llamada no regala
 * uso extra.
 */
class AiUsageRepository(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {

    /**
     * Consume una unidad de la cuota mensual del usuario dentro de una transacción atómica.
     * Lanza [AiQuotaExceededException] si ya no quedan. Devuelve el número de análisis
     * restantes tras este consumo.
     *
     * Regla no negociable del roadmap: un usuario sin `aiUsageCount`/`aiUsageMonthKey` todavía
     * (campo `null`, ej. cualquier cuenta creada antes de este cambio) se trata como "aún no ha
     * usado nada este mes", nunca como bloqueado — es exactamente el error de MyFitnessPal
     * (paywallear algo que ya era gratis) cometido por un campo mal inicializado en vez de por
     * decisión de producto.
     */
    suspend fun consumeQuota(userId: String): Result<Int> {
        val monthKey = currentMonthKey()
        return try {
            val remaining = firestore.runTransaction { txn ->
                val userRef = firestore.collection(USERS_COLLECTION).document(userId)
                val snap = txn.get(userRef)
                val currentCount = currentCountFor(snap.getString("aiUsageMonthKey"), snap.getLong("aiUsageCount"), monthKey)

                if (currentCount >= MONTHLY_FREE_LIMIT) {
                    throw AiQuotaExceededException(
                        AiQuotaInfo(used = currentCount, limit = MONTHLY_FREE_LIMIT, resetDateMillis = nextMonthStartMillis())
                    )
                }

                val newCount = currentCount + 1
                txn.set(
                    userRef,
                    mapOf("aiUsageCount" to newCount, "aiUsageMonthKey" to monthKey),
                    SetOptions.merge()
                )
                MONTHLY_FREE_LIMIT - newCount
            }.await()
            Result.success(remaining)
        } catch (e: AiQuotaExceededException) {
            Result.failure(e)
        } catch (e: Exception) {
            Log.e(TAG, "consumeQuota failed", e)
            Result.failure(Exception("No pudimos verificar tu cuota de IA. Intenta de nuevo."))
        }
    }

    /** Lectura sin consumir — para mostrar "te quedan N análisis este mes" en la UI. */
    suspend fun remainingQuota(userId: String): Int {
        return try {
            val snap = firestore.collection(USERS_COLLECTION).document(userId).get().await()
            val currentCount = currentCountFor(snap.getString("aiUsageMonthKey"), snap.getLong("aiUsageCount"), currentMonthKey())
            (MONTHLY_FREE_LIMIT - currentCount).coerceAtLeast(0)
        } catch (e: Exception) {
            Log.e(TAG, "remainingQuota failed", e)
            MONTHLY_FREE_LIMIT
        }
    }

    /** El conteo guardado solo cuenta si es del mes actual — de lo contrario el mes rotó y el cupo se renueva. */
    private fun currentCountFor(storedMonthKey: String?, storedCount: Long?, monthKey: String): Int =
        if (storedMonthKey == monthKey) (storedCount ?: 0L).toInt() else 0

    // Instancia nueva en cada llamada: SimpleDateFormat no es thread-safe y runTransaction
    // puede reintentarse en un hilo de fondo distinto al de la lectura de remainingQuota.
    private fun currentMonthKey(): String = SimpleDateFormat("yyyyMM", Locale.US).format(Date())

    /** Medianoche del día 1 del mes siguiente — cuándo vuelve a quedar en 0 el conteo. */
    private fun nextMonthStartMillis(): Long {
        val cal = Calendar.getInstance()
        cal.set(Calendar.DAY_OF_MONTH, 1)
        cal.add(Calendar.MONTH, 1)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    companion object {
        private const val TAG = "AiUsageRepository"
        private const val USERS_COLLECTION = "users"

        /** Roadmap §2: precio ancla pensado para 5 análisis/mes gratis, ilimitados en Pro. */
        const val MONTHLY_FREE_LIMIT = 5
    }
}
