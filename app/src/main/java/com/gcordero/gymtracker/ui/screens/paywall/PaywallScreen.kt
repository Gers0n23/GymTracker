package com.gcordero.gymtracker.ui.screens.paywall

import android.app.Activity
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gcordero.gymtracker.domain.model.PromoRedemption
import com.gcordero.gymtracker.ui.components.GlassCard
import com.gcordero.gymtracker.ui.theme.Background
import com.gcordero.gymtracker.ui.theme.Error
import com.gcordero.gymtracker.ui.theme.GlassBorder
import com.gcordero.gymtracker.ui.theme.GreenAccent
import com.gcordero.gymtracker.ui.theme.Primary
import com.gcordero.gymtracker.ui.theme.PrimaryDim
import com.gcordero.gymtracker.ui.theme.PrimaryLight
import com.gcordero.gymtracker.ui.theme.SpaceGrotesk
import com.gcordero.gymtracker.ui.theme.SurfaceModal
import com.gcordero.gymtracker.ui.theme.TextMuted
import com.gcordero.gymtracker.ui.theme.TextPrimary
import com.gcordero.gymtracker.ui.theme.TextSecondary
import com.revenuecat.purchases.Package
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * Pantalla de paywall (roadmap §2, Fase C). Dos caminos posibles según [PaywallUiState]:
 * - [PaywallUiState.Loaded]: RevenueCat ya tiene una oferta real — flujo de compra real.
 * - [PaywallUiState.Mock]: todavía no hay cuenta de Play Console — maqueta con precio de
 *   referencia y canje de código de acceso beta en vez de una compra real. El copy y las
 *   reglas duras (mismo peso visual "Ahora no"/CTA, fecha de cobro visible) son las mismas en
 *   ambos casos a propósito, para no tener que rediseñar nada cuando exista una oferta real.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaywallScreen(
    onDismiss: () -> Unit,
    onPurchased: () -> Unit,
    viewModel: PaywallViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val isProcessing by viewModel.isProcessing.collectAsState()
    val purchaseEvent by viewModel.purchaseEvent.collectAsState()
    val showConfirmDialog by viewModel.showConfirmDialog.collectAsState()
    val showRedeemSheet by viewModel.showRedeemSheet.collectAsState()
    val redeemState by viewModel.redeemState.collectAsState()
    val context = LocalContext.current
    var showComparisonSheet by remember { mutableStateOf(false) }
    val onComparisonClick = {
        viewModel.logComparisonViewed()
        showComparisonSheet = true
    }

    LaunchedEffect(purchaseEvent) {
        if (purchaseEvent is PurchaseUiEvent.Success) {
            viewModel.consumePurchaseEvent()
            onPurchased()
        }
    }

    if (showConfirmDialog) {
        ConfirmTrialDialog(
            onConfirm = { viewModel.confirmTrialIntent() },
            onDismiss = { viewModel.dismissConfirmDialog() }
        )
    }

    if (showComparisonSheet) {
        ComparisonSheet(onDismiss = { showComparisonSheet = false })
    }

    if (showRedeemSheet) {
        RedeemCodeSheet(
            redeemState = redeemState,
            onSubmit = { viewModel.redeemCode(it) },
            onDismiss = { viewModel.dismissRedeemSheet() }
        )
    }

    Scaffold(
        containerColor = Background,
        topBar = {
            TopAppBar(
                title = { Text("GymTracker Pro", color = TextPrimary, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Cerrar", tint = TextPrimary)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
        },
        // CTA fijo abajo (patrón estándar de paywall de un solo plan — Duolingo/Headspace/Strava):
        // con el CTA dentro del scroll había estados donde el botón de compra no estaba en
        // pantalla. Solo se muestra cuando hay algo que ofrecer (no en Loading/Error/ya-Pro).
        bottomBar = {
            when (val state = uiState) {
                is PaywallUiState.Loaded -> PaywallBottomBar(
                    ctaLabel = "Empezar gratis",
                    ctaEnabled = state.packages.isNotEmpty() && !isProcessing,
                    isProcessing = isProcessing,
                    onDismiss = { viewModel.logDismiss(); onDismiss() },
                    onCta = {
                        (context as? Activity)?.let { activity ->
                            state.packages.firstOrNull()?.let { viewModel.purchase(activity, it) }
                        }
                    }
                )
                is PaywallUiState.Mock -> if (state.activeRedemption == null) {
                    PaywallBottomBar(
                        ctaLabel = "Empezar gratis",
                        ctaEnabled = true,
                        isProcessing = false,
                        onDismiss = { viewModel.logDismiss(); onDismiss() },
                        onCta = { viewModel.onMockCtaTapped() }
                    )
                }
                else -> {}
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            ProHeroCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    "GYMTRACKER PRO",
                    color = PrimaryLight,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.5.sp
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "Basta de hacer tú las cuentas",
                    color = TextPrimary,
                    fontFamily = SpaceGrotesk,
                    fontSize = 22.sp,
                    lineHeight = 27.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(16.dp))
                ProFeatureRow("Fotografía tu comida y listo — sin tope mensual")
                ProFeatureRow("Cruza entreno, macros y medidas en un clic")
                ProFeatureRow("Audita tu propia rutina, no una genérica")
            }

            when (val state = uiState) {
                is PaywallUiState.Loading -> Box(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 40.dp),
                    contentAlignment = Alignment.Center
                ) { CircularProgressIndicator(color = Primary) }

                is PaywallUiState.Error -> GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(state.message, color = TextSecondary)
                }

                is PaywallUiState.Loaded -> {
                    state.packages.forEach { pkg -> PlanCard(pkg, onComparisonClick) }

                    val failedEvent = purchaseEvent as? PurchaseUiEvent.Failed
                    if (failedEvent != null) {
                        Text(
                            failedEvent.message,
                            color = Error,
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.Center
                        )
                    }

                    TrustBlock(
                        onRestore = { viewModel.restorePurchases() },
                        restoreEnabled = !isProcessing
                    )
                }

                is PaywallUiState.Mock -> {
                    val activeRedemption = state.activeRedemption
                    if (activeRedemption != null) {
                        ActiveMockProCard(activeRedemption)
                    } else {
                        MockPlanCard(onComparisonClick)
                        TrustBlock()
                    }
                }
            }

            Spacer(Modifier.height(4.dp))
        }
    }
}

// Franja fija anclada abajo del Scaffold (patrón §2: mismo peso visual "Ahora no"/CTA, siempre
// visible sin depender del scroll). Solo lleva la promesa de cobro — la letra chica de marca y
// "Restaurar compra" viven en el scroll ([TrustBlock]): antes se apilaban aquí cuatro bloques de
// texto debajo de los botones, lo que empujaba la letra chica contra la barra de navegación del
// sistema y dejaba el aviso legal *después* del CTA en vez de antes.
@Composable
private fun PaywallBottomBar(
    ctaLabel: String,
    ctaEnabled: Boolean,
    isProcessing: Boolean,
    onDismiss: () -> Unit,
    onCta: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(20.dp)
                .background(Brush.verticalGradient(listOf(Color.Transparent, Background)))
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Background)
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                "14 días gratis. Cancela en 2 toques, sin sorpresas.",
                color = TextSecondary,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(12.dp))
            CtaRow(
                ctaLabel = ctaLabel,
                ctaEnabled = ctaEnabled,
                isProcessing = isProcessing,
                onDismiss = onDismiss,
                onCta = onCta
            )
        }
    }
}

// Letra chica de confianza + restaurar compra, al final del contenido scrolleable.
@Composable
private fun TrustBlock(onRestore: (() -> Unit)? = null, restoreEnabled: Boolean = true) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Outlined.Lock,
                contentDescription = null,
                tint = TextMuted,
                modifier = Modifier.size(13.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text("Sin anuncios, sin vender tus datos", color = TextMuted, fontSize = 12.sp)
        }
        if (onRestore != null) {
            TextButton(onClick = onRestore, enabled = restoreEnabled) {
                Text("Restaurar compra", color = TextSecondary, fontSize = 13.sp)
            }
        }
    }
}

// Hero "Anatomía Luminosa" del paywall (assets/prompts/, hero_paywall_v1): el cuerpo con
// pecho, hombros, bíceps, core y cuádriceps encendidos a la vez, para representar "todo el
// sistema" en vez de un ejercicio puntual — es la única pantalla donde varios grupos brillan
// juntos.
//
// No se tocó `GradientHeroCard` (components/GlassComponents.kt): ese componente lo comparten
// el hero del dashboard, el resumen de historial y las tarjetas de nutrición/composición
// corporal, y esta pieza es específica del paywall. En vez de generalizarlo con un parámetro
// de imagen que solo un caller usaría, se arma aquí una tarjeta propia con la misma esquina y
// borde, imagen de fondo recortada arriba y un scrim degradado hacia abajo para que el texto
// siga siendo el foco.
@Composable
private fun ProHeroCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Box(
        modifier = modifier
            .heightIn(min = 250.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(Color(0xFF141230))
            .border(1.dp, Color(0x1FFFFFFF), RoundedCornerShape(20.dp))
    ) {
        Image(
            painter = painterResource(com.gcordero.gymtracker.R.drawable.hero_paywall),
            contentDescription = null,
            modifier = Modifier.matchParentSize(),
            contentScale = ContentScale.Crop,
            alignment = Alignment.TopCenter
        )
        // Scrim: casi transparente arriba (donde está el cuerpo encendido), oscuro abajo
        // (donde va el texto) — nunca al revés, o el título quedaría ilegible sobre la brasa.
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color(0x00100F22),
                        0.45f to Color(0xB3100F22),
                        1f to Color(0xF2100F22)
                    )
                )
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(20.dp),
            content = content
        )
    }
}

// Ícono alineado arriba (no centrado): con el texto en dos líneas —lo normal en pantallas
// angostas o con fuente grande del sistema— un check centrado queda flotando a media altura.
@Composable
private fun ProFeatureRow(text: String) {
    Row(
        verticalAlignment = Alignment.Top,
        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp)
    ) {
        Icon(
            Icons.Default.CheckCircle,
            contentDescription = null,
            tint = GreenAccent,
            modifier = Modifier.padding(top = 1.dp).size(17.dp)
        )
        Text(
            text,
            color = TextPrimary,
            fontSize = 14.sp,
            lineHeight = 19.sp,
            modifier = Modifier.padding(start = 10.dp)
        )
    }
}

// Mismo peso visual para ambos botones (§2: nunca "confirmshaming") en los dos caminos
// (real y maqueta) — el CTA se deshabilita solo si de verdad no hay nada que ofrecer.
@Composable
private fun CtaRow(
    ctaLabel: String,
    ctaEnabled: Boolean,
    isProcessing: Boolean,
    onDismiss: () -> Unit,
    onCta: () -> Unit
) {
    // contentPadding reducido + maxLines/fontSize fijos: con el ancho partido en dos y la fuente
    // grande del sistema, las etiquetas se cortaban dentro del botón.
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        OutlinedButton(
            onClick = onDismiss,
            modifier = Modifier.weight(1f).height(52.dp),
            contentPadding = PaddingValues(horizontal = 8.dp),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = TextPrimary)
        ) {
            Text("Ahora no", fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1)
        }

        Button(
            onClick = onCta,
            enabled = ctaEnabled && !isProcessing,
            modifier = Modifier.weight(1f).height(52.dp),
            contentPadding = PaddingValues(horizontal = 8.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Primary)
        ) {
            if (isProcessing) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White)
            } else {
                Text(
                    ctaLabel,
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
        }
    }
}

// Precio grande = el foco visual único de la pantalla (patrón de paywall de una sola opción:
// Duolingo/Headspace/Strava lo hacen así). Todo va apilado y cada elemento manda sobre el ancho
// completo de la tarjeta: la versión anterior anclaba la píldora "14 DÍAS GRATIS" como overlay y
// le reservaba 90dp al texto, así que en pantalla real el nombre del plan quedaba pegado a la
// píldora y el precio se cortaba a media palabra ("$29.990 CLP/"). El sufijo del período ("/año")
// se separa del monto para que el número nunca compita por ancho con la unidad.
@Composable
private fun ProPriceCard(
    planLabel: String,
    priceLabel: String,
    periodLabel: String?,
    dailyLabel: String?,
    onComparisonClick: () -> Unit
) {
    GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = Primary.copy(alpha = 0.35f)) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .background(PrimaryDim, RoundedCornerShape(100.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(
                    "14 DÍAS GRATIS",
                    color = PrimaryLight,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp,
                    maxLines = 1
                )
            }

            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    priceLabel,
                    color = TextPrimary,
                    fontFamily = SpaceGrotesk,
                    fontSize = 32.sp,
                    lineHeight = 36.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                if (periodLabel != null) {
                    Text(
                        periodLabel,
                        color = TextSecondary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        modifier = Modifier.padding(start = 5.dp, bottom = 4.dp)
                    )
                }
            }

            Spacer(Modifier.height(4.dp))
            Text(
                planLabel,
                color = TextSecondary,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            if (dailyLabel != null) {
                Spacer(Modifier.height(14.dp))
                HorizontalDivider(color = GlassBorder)
                Spacer(Modifier.height(12.dp))
                Text(
                    "$dailyLabel al día",
                    color = TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
                // "Reemplaza 3 suscripciones" es la afirmación que más peso carga en el precio,
                // así que se puede auditar: el ⓘ abre el desglose categoría por categoría.
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onComparisonClick)
                        .heightIn(min = 40.dp)
                        .padding(end = 4.dp)
                ) {
                    Text(
                        "Reemplaza 3 suscripciones",
                        color = TextSecondary,
                        fontSize = 12.sp,
                        lineHeight = 16.sp
                    )
                    Spacer(Modifier.width(5.dp))
                    Icon(
                        Icons.Outlined.Info,
                        contentDescription = "Ver qué suscripciones reemplaza",
                        tint = PrimaryLight,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun PlanCard(pkg: Package, onComparisonClick: () -> Unit) {
    ProPriceCard(
        planLabel = pkg.product.title,
        priceLabel = pkg.product.price.formatted,
        periodLabel = periodSuffixLabel(pkg),
        dailyLabel = dailyPriceLabel(pkg),
        onComparisonClick = onComparisonClick
    )
}

// ── Desglose "una sola app en vez de tres" ────────────────────────────────────
// Copy validado con el agente de marketing contra docs/business/investigacion-mercado.md §01.
// Dos decisiones deliberadas:
//  - No se nombra ninguna marca de la competencia (política de Play Store + publicidad
//    comparativa): se habla de categorías.
//  - No se promete "ahorras $X al año". Las cifras de la investigación están en USD y Play
//    tarifa por tramos locales, así que un número fijo en CLP dentro del binario envejece mal y
//    además presupone una compra que el usuario nunca hizo. Se usan pisos ("desde", "supera").
// El tercer bloque va sin cifra a propósito: no hay una fuente defendible de precios para apps
// de solo-medidas, y una cifra inventada es la primera que se cae si alguien pregunta.
private data class ReplacedCategory(
    val name: String,
    val priceHint: String,
    val whatWeDo: String
)

private val REPLACED_CATEGORIES = listOf(
    ReplacedCategory(
        name = "Registro de entrenamiento",
        priceHint = "desde \$22.000 al año",
        whatWeDo = "Series, reps, RIR y descanso. Si la app se cierra a mitad de la sesión, tus " +
            "series siguen ahí."
    ),
    ReplacedCategory(
        name = "Registro de comidas",
        priceHint = "desde \$37.000 al año",
        whatWeDo = "Fotografías el plato o escaneas el código de barras. Entiende palta, poroto " +
            "y completo."
    ),
    ReplacedCategory(
        name = "Medidas y progreso",
        priceHint = "suele ser una app aparte",
        whatWeDo = "Peso, medidas con huincha y composición, junto a tu volumen de entreno y tus " +
            "calorías."
    )
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ComparisonSheet(onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = SurfaceModal) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp)
        ) {
            Text(
                "Una sola app en vez de tres",
                color = TextPrimary,
                fontFamily = SpaceGrotesk,
                fontSize = 19.sp,
                lineHeight = 26.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "Para seguir entrenamiento, comida y medidas, lo normal es pagar tres apps " +
                    "distintas que no se hablan entre sí. Acá va todo junto.",
                color = TextSecondary,
                fontSize = 14.sp,
                lineHeight = 20.sp
            )
            Spacer(Modifier.height(20.dp))

            REPLACED_CATEGORIES.forEachIndexed { index, category ->
                if (index > 0) {
                    Spacer(Modifier.height(16.dp))
                    HorizontalDivider(color = GlassBorder)
                    Spacer(Modifier.height(16.dp))
                }
                ReplacedCategoryRow(category)
            }

            Spacer(Modifier.height(20.dp))
            Text(
                "Lo más barato de cada categoría, por separado, ya supera los \$55.000 al año.",
                color = TextPrimary,
                fontSize = 13.sp,
                lineHeight = 19.sp,
                fontWeight = FontWeight.Medium
            )
            Spacer(Modifier.height(20.dp))
            Button(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Primary)
            ) { Text("Entendido", color = Color.White, fontWeight = FontWeight.SemiBold) }
        }
    }
}

@Composable
private fun ReplacedCategoryRow(category: ReplacedCategory) {
    // Nombre y precio apilados, no en un Row a los costados: con la fuente grande del sistema
    // "Registro de entrenamiento" + "desde $22.000 al año" no caben en la misma línea.
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            category.name,
            color = TextPrimary,
            fontSize = 15.sp,
            lineHeight = 20.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .background(PrimaryDim, RoundedCornerShape(100.dp))
                .padding(horizontal = 9.dp, vertical = 4.dp)
        ) {
            Text(
                category.priceHint,
                color = PrimaryLight,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            category.whatWeDo,
            color = TextSecondary,
            fontSize = 13.sp,
            lineHeight = 19.sp
        )
    }
}

// ── Maqueta (sin cuenta de Play Console) ───────────────────────────────────────
// Precio de referencia, no conectado a ningún producto real todavía — mismo anclaje que
// recomienda el roadmap §2 (US$25-35/año equivalente, framing "$/día").

private const val MOCK_PRICE_LABEL = "\$29.990"
private const val MOCK_PERIOD_LABEL = "CLP / año"
private const val MOCK_DAILY_LABEL = "\$82"

@Composable
private fun MockPlanCard(onComparisonClick: () -> Unit) {
    ProPriceCard(
        planLabel = "Plan anual · un solo pago al año",
        priceLabel = MOCK_PRICE_LABEL,
        periodLabel = MOCK_PERIOD_LABEL,
        dailyLabel = MOCK_DAILY_LABEL,
        onComparisonClick = onComparisonClick
    )
}

@Composable
private fun ActiveMockProCard(redemption: PromoRedemption) {
    val formatter = remember { SimpleDateFormat("dd/MM/yyyy", Locale("es", "CL")) }
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.Top) {
            Icon(Icons.Default.WorkspacePremium, contentDescription = null, tint = Primary, modifier = Modifier.size(26.dp))
            Column(modifier = Modifier.padding(start = 12.dp)) {
                Text(
                    "Ya tienes acceso Pro",
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Activo hasta el ${formatter.format(redemption.expiresAt.toDate())}",
                    color = TextSecondary,
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                )
                Text(
                    "Código ${redemption.code}",
                    color = TextMuted,
                    fontSize = 12.sp,
                    lineHeight = 16.sp
                )
            }
        }
    }
}

@Composable
private fun ConfirmTrialDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceModal,
        title = { Text("Confirmar prueba gratuita", color = TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Text(
                "Vas a iniciar tu prueba gratuita de 14 días de GymTracker Pro. Sin cargo hoy.",
                color = TextSecondary
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = Primary)
            ) { Text("Confirmar", color = Color.White) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar", color = TextSecondary) }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RedeemCodeSheet(
    redeemState: RedeemState,
    onSubmit: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var code by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = SurfaceModal
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (val state = redeemState) {
                is RedeemState.Success -> {
                    val formatter = remember { SimpleDateFormat("dd/MM/yyyy", Locale("es", "CL")) }
                    Icon(
                        Icons.Default.WorkspacePremium,
                        contentDescription = null,
                        tint = GreenAccent,
                        modifier = Modifier.size(40.dp)
                    )
                    Text("¡Listo! Tu acceso Pro está activo", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Text(
                        "Válido hasta el ${formatter.format(state.redemption.expiresAt.toDate())}.",
                        color = TextSecondary
                    )
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Primary)
                    ) { Text("Listo", color = Color.White) }
                }

                else -> {
                    Text(
                        "Estamos en fase beta cerrada",
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp
                    )
                    Text(
                        "Todavía no conectamos el pago real. Activa tu acceso Pro con el código " +
                            "que te compartimos — dura lo mismo que la prueba gratuita.",
                        color = TextSecondary
                    )
                    OutlinedTextField(
                        value = code,
                        onValueChange = { code = it },
                        label = { Text("Código de acceso") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    val errorState = state as? RedeemState.Error
                    if (errorState != null) {
                        Text(errorState.message, color = Error, fontSize = 13.sp)
                    }
                    Button(
                        onClick = { onSubmit(code) },
                        enabled = code.isNotBlank() && state != RedeemState.Loading,
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Primary)
                    ) {
                        if (state == RedeemState.Loading) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White)
                        } else {
                            Text("Activar", color = Color.White)
                        }
                    }
                }
            }
        }
    }
}
