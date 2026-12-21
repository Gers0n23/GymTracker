package com.gcordero.gymtracker.ui.screens.paywall

import android.app.Activity
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.gcordero.gymtracker.GymTrackerApp
import com.gcordero.gymtracker.data.repository.BillingRepository
import com.gcordero.gymtracker.data.repository.PaywallAnalyticsRepository
import com.gcordero.gymtracker.data.repository.PromoCodeRepository
import com.gcordero.gymtracker.domain.model.PromoRedemption
import com.google.firebase.auth.FirebaseAuth
import com.revenuecat.purchases.Package
import com.revenuecat.purchases.models.Period
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Currency

/** Estado de la pantalla — mismo patrón sellado que [com.gcordero.gymtracker.ui.screens.metrics.ScanState] (§15: "la práctica correcta"). */
sealed interface PaywallUiState {
    data object Loading : PaywallUiState
    /** Camino real: RevenueCat ya tiene una oferta configurada. */
    data class Loaded(val packages: List<Package>) : PaywallUiState
    /**
     * Maqueta de pago (roadmap: "Fase C, sin cuenta de Play Console todavía"): no hay oferta
     * real de RevenueCat, así que se muestra un plan de referencia con precio de mentira y el
     * único camino de "compra" real es canjear un código de acceso beta.
     */
    data class Mock(val activeRedemption: PromoRedemption?) : PaywallUiState
    data class Error(val message: String) : PaywallUiState
}

sealed interface PurchaseUiEvent {
    data object Success : PurchaseUiEvent
    data class Failed(val message: String) : PurchaseUiEvent
}

sealed interface RedeemState {
    data object Idle : RedeemState
    data object Loading : RedeemState
    data class Error(val message: String) : RedeemState
    data class Success(val redemption: PromoRedemption) : RedeemState
}

class PaywallViewModel(application: Application) : AndroidViewModel(application) {

    private val billingRepository: BillingRepository =
        getApplication<GymTrackerApp>().billingRepository
    private val promoCodeRepository: PromoCodeRepository =
        getApplication<GymTrackerApp>().promoCodeRepository
    private val analyticsRepository: PaywallAnalyticsRepository =
        getApplication<GymTrackerApp>().paywallAnalyticsRepository

    private val userId: String
        get() = FirebaseAuth.getInstance().currentUser?.uid ?: "test_user"

    private val _uiState = MutableStateFlow<PaywallUiState>(PaywallUiState.Loading)
    val uiState: StateFlow<PaywallUiState> = _uiState.asStateFlow()

    private val _purchaseEvent = MutableStateFlow<PurchaseUiEvent?>(null)
    val purchaseEvent: StateFlow<PurchaseUiEvent?> = _purchaseEvent.asStateFlow()

    private val _isProcessing = MutableStateFlow(false)
    val isProcessing: StateFlow<Boolean> = _isProcessing.asStateFlow()

    // ── Maqueta: confirmación de "compra" + hoja de canje de código ───────────────
    private val _showConfirmDialog = MutableStateFlow(false)
    val showConfirmDialog: StateFlow<Boolean> = _showConfirmDialog.asStateFlow()

    private val _showRedeemSheet = MutableStateFlow(false)
    val showRedeemSheet: StateFlow<Boolean> = _showRedeemSheet.asStateFlow()

    private val _redeemState = MutableStateFlow<RedeemState>(RedeemState.Idle)
    val redeemState: StateFlow<RedeemState> = _redeemState.asStateFlow()

    init {
        logEvent("paywall_viewed")
        load()
    }

    fun load() {
        viewModelScope.launch {
            _uiState.value = PaywallUiState.Loading
            val offering = billingRepository.getCurrentOffering()
            _uiState.value = when {
                offering != null && offering.availablePackages.isNotEmpty() ->
                    PaywallUiState.Loaded(offering.availablePackages)
                else ->
                    PaywallUiState.Mock(promoCodeRepository.getActiveRedemption(userId))
            }
        }
    }

    fun purchase(activity: Activity, packageToBuy: Package) {
        viewModelScope.launch {
            _isProcessing.value = true
            billingRepository.purchase(activity, packageToBuy)
                .onSuccess { _purchaseEvent.value = PurchaseUiEvent.Success }
                .onFailure { _purchaseEvent.value = PurchaseUiEvent.Failed(it.message ?: "No se pudo completar la compra.") }
            _isProcessing.value = false
        }
    }

    fun restorePurchases() {
        viewModelScope.launch {
            _isProcessing.value = true
            billingRepository.restorePurchases()
                .onSuccess { info ->
                    val isPro = info.entitlements[BillingRepository.ENTITLEMENT_PRO]?.isActive == true
                    _purchaseEvent.value = if (isPro) PurchaseUiEvent.Success
                        else PurchaseUiEvent.Failed("No encontramos ninguna compra activa para restaurar.")
                }
                .onFailure { _purchaseEvent.value = PurchaseUiEvent.Failed(it.message ?: "No se pudo restaurar la compra.") }
            _isProcessing.value = false
        }
    }

    fun consumePurchaseEvent() {
        _purchaseEvent.value = null
    }

    // ── Maqueta ─────────────────────────────────────────────────────────────────

    /** El tap real que se quiere medir: interés genuino, no solo haber visto la pantalla. */
    fun onMockCtaTapped() {
        logEvent("paywall_cta_tapped")
        _showConfirmDialog.value = true
    }

    fun dismissConfirmDialog() {
        _showConfirmDialog.value = false
    }

    fun confirmTrialIntent() {
        logEvent("paywall_trial_confirmed")
        _showConfirmDialog.value = false
        _redeemState.value = RedeemState.Idle
        _showRedeemSheet.value = true
    }

    fun dismissRedeemSheet() {
        _showRedeemSheet.value = false
        _redeemState.value = RedeemState.Idle
    }

    fun redeemCode(code: String) {
        viewModelScope.launch {
            _redeemState.value = RedeemState.Loading
            promoCodeRepository.redeem(code, userId)
                .onSuccess { redemption ->
                    logEvent("promo_code_redeemed")
                    _redeemState.value = RedeemState.Success(redemption)
                    _uiState.value = PaywallUiState.Mock(redemption)
                }
                .onFailure { e ->
                    _redeemState.value = RedeemState.Error(e.message ?: "No se pudo canjear el código.")
                }
        }
    }

    fun logDismiss() {
        logEvent("paywall_dismissed")
    }

    /** Abrir el desglose de "reemplaza 3 suscripciones" es señal de que el precio se está evaluando. */
    fun logComparisonViewed() {
        logEvent("paywall_comparison_viewed")
    }

    private fun logEvent(name: String) {
        viewModelScope.launch { analyticsRepository.logEvent(userId, name) }
    }
}

/**
 * Sufijo de período ("/ año", "/ mes") que se muestra en chico al lado del monto. Va aparte del
 * precio para que el número grande no tenga que compartir línea con la unidad y se corte.
 * Devuelve null si el producto no trae período configurado.
 */
fun periodSuffixLabel(pkg: Package): String? {
    val period = pkg.product.period ?: return null
    val value = period.value
    val unit = when (period.unit) {
        Period.Unit.DAY -> if (value == 1) "día" else "$value días"
        Period.Unit.WEEK -> if (value == 1) "semana" else "$value semanas"
        Period.Unit.MONTH -> if (value == 1) "mes" else "$value meses"
        Period.Unit.YEAR -> if (value == 1) "año" else "$value años"
        else -> return null
    }
    return "/ $unit"
}

/**
 * Framing "$/día" (roadmap §2, Gourville/Harvard: sube aceptación de 30% a 52% frente al mismo
 * monto mostrado como total anual). Devuelve null si el producto no trae período (p. ej. no
 * configurado todavía), en cuyo caso la UI solo muestra el precio total.
 */
fun dailyPriceLabel(pkg: Package): String? {
    val period = pkg.product.period ?: return null
    val days = when (period.unit) {
        Period.Unit.DAY -> period.value
        Period.Unit.WEEK -> period.value * 7
        Period.Unit.MONTH -> period.value * 30
        Period.Unit.YEAR -> period.value * 365
        else -> null
    } ?: return null
    if (days <= 0) return null

    val price = pkg.product.price
    val perDayMajorUnits = (price.amountMicros / 1_000_000.0) / days
    return try {
        val formatter = NumberFormat.getCurrencyInstance().apply {
            currency = Currency.getInstance(price.currencyCode)
            maximumFractionDigits = 0
        }
        formatter.format(perDayMajorUnits)
    } catch (e: IllegalArgumentException) {
        null
    }
}
