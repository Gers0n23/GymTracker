package com.gcordero.gymtracker.data.remote

import com.gcordero.gymtracker.ui.screens.metrics.MacroSource
import com.gcordero.gymtracker.ui.screens.metrics.ScannedMacros
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.roundToInt

/**
 * Cliente ligero para la base de datos abierta [Open Food Facts](https://world.openfoodfacts.org).
 *
 * Para productos ENVASADOS, un lookup por código de barras devuelve datos oficiales del fabricante:
 * es exacto, no una estimación visual. Cubre el hueco donde la IA por foto es menos fiable.
 *
 * No requiere API key. Se pide un User-Agent identificable, como recomienda su política de uso.
 */
object OpenFoodFactsApi {

    private const val UA = "GymTracker/1.0 (Android; nutrition tracking)"

    /** Devuelve los macros del producto, o `null` si el código no existe en la base. */
    suspend fun lookup(barcode: String): ScannedMacros? = withContext(Dispatchers.IO) {
        runCatching {
            val url = URL(
                "https://world.openfoodfacts.org/api/v2/product/$barcode.json" +
                    "?fields=product_name,product_name_es,brands,serving_quantity,nutriments"
            )
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                setRequestProperty("User-Agent", UA)
                connectTimeout = 8000
                readTimeout = 8000
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()

            val root = JSONObject(body)
            if (root.optInt("status", 0) != 1) return@runCatching null
            val product = root.optJSONObject("product") ?: return@runCatching null
            val n = product.optJSONObject("nutriments") ?: return@runCatching null

            val name = product.optString("product_name_es").ifBlank {
                product.optString("product_name").ifBlank { "Producto escaneado" }
            }
            val brand = product.optString("brands").substringBefore(",").trim()

            // Preferimos valores POR PORCIÓN; si no existen, caemos a por 100 g y lo indicamos.
            val hasServing = n.has("energy-kcal_serving") || n.has("proteins_serving")
            val suffix = if (hasServing) "" else " (100 g)"
            fun value(key: String): Double =
                if (hasServing) n.optDouble("${key}_serving", n.optDouble("${key}_100g", 0.0))
                else n.optDouble("${key}_100g", 0.0)

            val kcal = value("energy-kcal").roundToInt()
            if (kcal <= 0) return@runCatching null // sin datos energéticos útiles

            ScannedMacros(
                description = (if (brand.isNotBlank()) "$brand — $name" else name) + suffix,
                calories    = kcal,
                proteinG    = value("proteins"),
                carbsG      = value("carbohydrates"),
                fatG        = value("fat"),
                fiberG      = value("fiber"),
                confidence  = "alta",
                source      = MacroSource.BARCODE_DB
            )
        }.getOrNull()
    }
}
