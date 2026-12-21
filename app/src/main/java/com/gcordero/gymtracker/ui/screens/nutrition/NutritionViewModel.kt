package com.gcordero.gymtracker.ui.screens.nutrition

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.gcordero.gymtracker.GymTrackerApp
import com.gcordero.gymtracker.data.remote.OpenFoodFactsApi
import com.gcordero.gymtracker.data.repository.AiQuotaExceededException
import com.gcordero.gymtracker.data.repository.AiUsageRepository
import com.gcordero.gymtracker.data.repository.NutritionRepository
import com.gcordero.gymtracker.data.repository.WorkoutRepository
import com.gcordero.gymtracker.data.widget.NutritionWidgetSync
import com.gcordero.gymtracker.domain.model.MealType
import com.gcordero.gymtracker.domain.model.NutritionLog
import com.gcordero.gymtracker.domain.util.isCurrentUserPro
import com.gcordero.gymtracker.ui.screens.metrics.ActivityLevel
import com.gcordero.gymtracker.ui.screens.metrics.BodyMetricsViewModel
import com.gcordero.gymtracker.ui.screens.metrics.MacroRecommendation
import com.gcordero.gymtracker.ui.screens.metrics.ScannedMacros
import com.gcordero.gymtracker.ui.screens.metrics.ScanState
import com.gcordero.gymtracker.ui.screens.metrics.MacroSource
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

class NutritionViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = NutritionRepository()
    private val workoutRepo = WorkoutRepository()
    private val aiUsageRepo = AiUsageRepository()
    private val auth = FirebaseAuth.getInstance()
    private val userId get() = auth.currentUser?.uid ?: "test_user"

    private val prefs get() = getApplication<Application>()
        .getSharedPreferences("body_prefs_$userId", Context.MODE_PRIVATE)

    private val dateFormatter = SimpleDateFormat("yyyyMMdd", Locale.getDefault())

    private val _selectedDate = MutableStateFlow(dateFormatter.format(Date()))
    val selectedDate: StateFlow<String> = _selectedDate.asStateFlow()

    private val _logs = MutableStateFlow<List<NutritionLog>>(emptyList())
    val logs: StateFlow<List<NutritionLog>> = _logs.asStateFlow()

    private val _goals = MutableStateFlow(MacroRecommendation(160, 220, 70, 2100))
    val goals: StateFlow<MacroRecommendation> = _goals.asStateFlow()

    // Objetivo de fibra: ~14 g por cada 1000 kcal (Dietary Guidelines). Rango sano 25–38 g.
    private val _fiberGoal = MutableStateFlow(30)
    val fiberGoal: StateFlow<Int> = _fiberGoal.asStateFlow()

    private val _scanState = MutableStateFlow<ScanState>(ScanState.Idle)
    val scanState: StateFlow<ScanState> = _scanState.asStateFlow()

    // Roadmap §3: null mientras no se sabe/usuario Pro (sin límite) — la UI solo muestra el
    // contador cuando hay un número real que mostrar.
    private val _aiQuotaRemaining = MutableStateFlow<Int?>(null)
    val aiQuotaRemaining: StateFlow<Int?> = _aiQuotaRemaining.asStateFlow()

    private val _caloriesBurnedToday = MutableStateFlow(0)
    val caloriesBurnedToday: StateFlow<Int> = _caloriesBurnedToday.asStateFlow()

    private val _pendingMealType = MutableStateFlow(MealType.SNACK)
    val pendingMealType: StateFlow<MealType> = _pendingMealType.asStateFlow()

    // Calorías totales por día de los últimos 7 días, para el gráfico "Últimos 7 días".
    // Índice 0 = hace 6 días … índice 6 = hoy.
    private val _weeklyCalories = MutableStateFlow(List(7) { 0 })
    val weeklyCalories: StateFlow<List<Int>> = _weeklyCalories.asStateFlow()

    // Promedios de macros de los últimos 7 días. Salen de la MISMA consulta que ya
    // alimentaba el gráfico — antes se traían todos los logs y se descartaban los
    // macros al sumar solo calorías, así que la tendencia semanal no cuesta nada extra.
    private val _weeklySummary = MutableStateFlow(WeeklyMacroAverages())
    val weeklySummary: StateFlow<WeeklyMacroAverages> = _weeklySummary.asStateFlow()

    // Avisos descartados hoy (ids de regla). Se persisten por fecha para que un "×" no
    // se deshaga al cambiar de pestaña ni al reabrir la app.
    // Constancia de registro (racha, semana) y la recompensa del último registro.
    private val _consistency = MutableStateFlow(LoggingConsistency())
    val consistency: StateFlow<LoggingConsistency> = _consistency.asStateFlow()

    private val _reward = MutableStateFlow<NutritionReward?>(null)
    val reward: StateFlow<NutritionReward?> = _reward.asStateFlow()

    fun consumeReward() { _reward.value = null }

    private val _dismissedInsights = MutableStateFlow<Set<String>>(emptySet())
    val dismissedInsights: StateFlow<Set<String>> = _dismissedInsights.asStateFlow()

    companion object {
        private const val TAG = "NutritionViewModel"

        // Visión: gemini-3.5-flash soporta imagen y da buena estimación de porción a bajo
        // coste. "gemini-3-flash" (usado antes) no es un ID de modelo válido — Firebase AI
        // Logic lo rechaza, que era la causa de que el escaneo de fotos dejara de funcionar.
        private const val VISION_MODEL = "gemini-3.5-flash"
        // Texto: estimar macros de una descripción es sencillo → el tier más barato basta.
        private const val TEXT_MODEL = "gemini-3.5-flash-lite"

        // temperature=0 → salida determinista. Es la causa principal de que la MISMA foto
        // diera números distintos en cada intento. responseMimeType fuerza JSON válido.
        private val deterministicJson = generationConfig {
            temperature = 0f
            responseMimeType = "application/json"
        }

        private val MACRO_RELEVANT_PREF_KEYS = setOf(
            "goal", "height_cm", "age", "is_male", "latest_weight_kg", "latest_lean_mass_kg",
            "activity_level", "macros_is_manual", "macros_override_protein",
            "macros_override_carbs", "macros_override_fat", "macros_override_calories"
        )

        // Roadmap §7.4 / §1: MyFitnessPal, FatSecret y Yazio fallan sistemáticamente con platos
        // chilenos/latinos (investigacion-mercado.md, prueba de 20 platos). Estas referencias no
        // reemplazan el razonamiento del modelo por gramaje visible — son un ancla de calibración
        // para que no parta de cero ni confunda porción US con porción real chilena/latina.
        private const val REGIONAL_CONTEXT = """
                    CONTEXTO REGIONAL (Chile/Latinoamérica) — usa esto como referencia de calibración,
                    ajustando siempre según la porción real que veas/lea, nunca como valor fijo:
                    - Composición aproximada por porción individual estándar (ancla, no verdad absoluta):
                      completo italiano (1 unidad, pan+vienesa+palta+tomate+mayonesa) ≈ 550-650 kcal;
                      empanada de pino horneada (1 unidad) ≈ 300-380 kcal; pastel de choclo (1 porción
                      individual) ≈ 450-550 kcal; taco al pastor (1 unidad, tortilla chica) ≈ 150-200 kcal;
                      ceviche (1 porción ≈200g) ≈ 180-250 kcal; arepa sencilla (1 unidad ≈100g, sin relleno)
                      ≈ 200-250 kcal; pupusa (1 unidad) ≈ 200-250 kcal; lomo saltado con arroz (1 porción)
                      ≈ 650-750 kcal.
                    - Sinónimos regionales de español — trátalos como el mismo alimento, nunca como
                      desconocidos: palta = aguacate; poroto = frijol; chaucha = ejote/vainita;
                      choclo = elote/maíz tierno; zapallo = calabaza/auyama; betarraga = remolacha.
                    - Heurística de porción casera: "una taza" de arroz/legumbres cocidos en contexto
                      chileno/latino ≈ 180-200g de producto cocido, NO la taza medidora estadounidense
                      de 240ml — no la sobreestimes por asumir el estándar US.
"""
    }

    private val visionModel by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI())
            .generativeModel(VISION_MODEL, generationConfig = deterministicJson)
    }

    private val textModel by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI())
            .generativeModel(TEXT_MODEL, generationConfig = deterministicJson)
    }

    // El bottom nav navega con saveState/restoreState (ver AppBottomBar), así que este
    // ViewModel sobrevive al cambiar de pestaña — sin este listener, cambiar el objetivo o
    // editar macros en Composición Corporal no se reflejaba aquí hasta recrear la pantalla.
    private val prefsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key in MACRO_RELEVANT_PREF_KEYS) recalcGoals()
    }

    init {
        prefs.registerOnSharedPreferenceChangeListener(prefsListener)
        loadLogs()
        recalcGoals()
        refreshActivityLevel()
        loadCaloriesBurned()
        loadWeeklySummary()
        loadConsistency()
        loadDismissedInsights()
        refreshAiQuota()
        // Pre-warm both models to avoid cold start on first use
        viewModelScope.launch { runCatching { textModel } }
        viewModelScope.launch { runCatching { visionModel } }
    }

    /**
     * El nivel de actividad entra en la meta calórica. Si cambió, escribirlo en prefs dispara
     * `prefsListener` → `recalcGoals()`, así la meta queda bien sin tener que abrir Perfil.
     */
    private fun refreshActivityLevel() {
        viewModelScope.launch {
            runCatching { workoutRepo.getSessions(userId).first() }
                .onSuccess { sessions ->
                    val level = ActivityLevel.fromRecentSessions(sessions.map { it.startTime.seconds })
                    if (prefs.getString("activity_level", null) != level.name) {
                        prefs.edit().putString("activity_level", level.name).apply()
                    }
                }
        }
    }

    /** Refresca "te quedan N análisis IA este mes" — null si es Pro (sin límite) o si falla la lectura. */
    private fun refreshAiQuota() {
        viewModelScope.launch {
            runCatching {
                val app = getApplication<GymTrackerApp>()
                if (app.isCurrentUserPro(userId)) null else aiUsageRepo.remainingQuota(userId)
            }.onSuccess { _aiQuotaRemaining.value = it }
        }
    }

    override fun onCleared() {
        super.onCleared()
        prefs.unregisterOnSharedPreferenceChangeListener(prefsListener)
    }

    private fun loadCaloriesBurned() {
        viewModelScope.launch {
            runCatching { _caloriesBurnedToday.value = workoutRepo.getTodayCaloriesBurned(userId) }
        }
    }

    /**
     * Una sola consulta de 7 días alimenta el gráfico de calorías Y los promedios de macros
     * de la tendencia semanal.
     *
     * Solo cuentan como "día válido" los días con ≥2 registros: un día con un único log no
     * representa lo que la persona comió, y promediarlo ensuciaría el patrón.
     */
    private fun loadWeeklySummary() {
        viewModelScope.launch {
            runCatching {
                val today = java.util.Calendar.getInstance()
                val keys = (6 downTo 0).map { daysAgo ->
                    val c = today.clone() as java.util.Calendar
                    c.add(java.util.Calendar.DAY_OF_YEAR, -daysAgo)
                    dateFormatter.format(c.time)
                }
                val logsByDate = repo.getLogsForPeriod(userId, keys.first(), keys.last())
                    .groupBy { it.dateKey }

                val calories = keys.map { key -> logsByDate[key]?.sumOf { it.calories } ?: 0 }

                val validDays = logsByDate.values.filter { it.size >= 2 }
                val summary = if (validDays.isEmpty()) {
                    WeeklyMacroAverages()
                } else {
                    val n = validDays.size
                    WeeklyMacroAverages(
                        validDays  = n,
                        avgCalories = validDays.sumOf { day -> day.sumOf { it.calories } } / n,
                        avgProtein  = validDays.sumOf { day -> day.sumOf { it.proteinG } } / n,
                        avgCarbs    = validDays.sumOf { day -> day.sumOf { it.carbsG } } / n,
                        avgFat      = validDays.sumOf { day -> day.sumOf { it.fatG } } / n,
                        avgFiber    = validDays.sumOf { day -> day.sumOf { it.fiberG } } / n
                    )
                }
                calories to summary
            }.onSuccess { (calories, summary) ->
                _weeklyCalories.value = calories
                _weeklySummary.value = summary
            }
        }
    }

    /** 400 días: alcanza para la mejor racha de un año sin otra consulta. */
    private fun loadConsistency() {
        viewModelScope.launch {
            runCatching {
                val end = java.util.Calendar.getInstance()
                val start = (end.clone() as java.util.Calendar).apply { add(java.util.Calendar.DAY_OF_YEAR, -400) }
                repo.getLogsForPeriod(userId, dateFormatter.format(start.time), dateFormatter.format(end.time))
            }.onSuccess { logs ->
                _consistency.value = NutritionConsistency.compute(logs)
            }
        }
    }

    // ── Descarte de avisos ─────────────────────────────────────────────────────

    private val coachPrefs get() = getApplication<Application>()
        .getSharedPreferences("nutrition_coach_$userId", Context.MODE_PRIVATE)

    private fun dismissKey() = "dismissed_${_selectedDate.value}"

    private fun loadDismissedInsights() {
        // copia defensiva: getStringSet devuelve la instancia interna de SharedPreferences.
        _dismissedInsights.value = coachPrefs.getStringSet(dismissKey(), emptySet())?.toSet() ?: emptySet()
    }

    /** "No me sirve" del usuario: esa regla no vuelve a aparecer hoy. */
    fun dismissInsight(ruleId: String) {
        val updated = _dismissedInsights.value + ruleId
        coachPrefs.edit().putStringSet(dismissKey(), updated).apply()
        _dismissedInsights.value = updated
    }

    /**
     * true cuando advertir por "exceso" empujaría en la dirección equivocada: el objetivo
     * tuvo que subirse al piso de seguridad calórica, o la semana viene claramente por
     * debajo de la meta. En ese estado solo quedan los avisos de proteína y los positivos.
     */
    fun shouldSuppressExcessWarnings(): Boolean {
        if (_goals.value.isSafetyFloorApplied) return true
        val week = _weeklySummary.value
        val target = _goals.value.calories
        return week.validDays >= 3 && target > 0 && week.avgCalories < target * 0.85
    }

    /** Comida asumida al pulsar "Agregar" — la hora decide, el usuario puede cambiarla. */
    fun setPendingMealTypeFromClock() {
        val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
        _pendingMealType.value = mealTypeForHour(hour)
    }

    private fun loadLogs() {
        viewModelScope.launch {
            repo.getTodayLogs(userId, _selectedDate.value).collect {
                _logs.value = it
            }
        }
    }

    private fun recalcGoals() {
        // Si el usuario editó sus macros a mano (ej. plan de un nutricionista), esas son las
        // que rigen los objetivos diarios de esta pantalla — deben ir siempre unidas al cálculo
        // que se ve en Composición Corporal, nunca desincronizadas.
        val macros = if (prefs.getBoolean("macros_is_manual", false)) {
            MacroRecommendation(
                proteinG = prefs.getInt("macros_override_protein", 0),
                carbsG   = prefs.getInt("macros_override_carbs", 0),
                fatG     = prefs.getInt("macros_override_fat", 0),
                calories = prefs.getInt("macros_override_calories", 0)
            )
        } else {
            val weightKg = prefs.getFloat("latest_weight_kg", 75f).toDouble()
            val heightCm = prefs.getInt("height_cm", 175)
            val age = prefs.getInt("age", 25)
            val isMale = prefs.getBoolean("is_male", true)
            val goal = prefs.getString("goal", "muscle") ?: "muscle"
            val leanMassKg = prefs.getFloat("latest_lean_mass_kg", -1f).toDouble().takeIf { it > 0 }
            val activityMultiplier = ActivityLevel.entries
                .firstOrNull { it.name == prefs.getString("activity_level", null) }
                ?.multiplier ?: ActivityLevel.MODERATE.multiplier
            BodyMetricsViewModel.calculateMacros(weightKg, heightCm, age, isMale, goal, leanMassKg, activityMultiplier)
        }
        _goals.value = macros
        _fiberGoal.value = (macros.calories / 1000.0 * 14).roundToInt().coerceIn(25, 38)
    }

    fun setPendingMealType(type: MealType) {
        _pendingMealType.value = type
    }

    /**
     * [chargeQuota] = false solo para la demo del onboarding (roadmap §4 pantalla 8): no debe
     * gastar uno de los análisis gratis del mes antes de que el usuario haya empezado a usar la
     * app de verdad.
     */
    fun scanFood(bitmap: Bitmap, chargeQuota: Boolean = true) {
        _scanState.value = ScanState.Loading
        viewModelScope.launch {
            runCatching {
                if (chargeQuota && !getApplication<GymTrackerApp>().isCurrentUserPro(userId)) {
                    aiUsageRepo.consumeQuota(userId).getOrThrow()
                }
                val mealCtx = _pendingMealType.value.label
                val prompt = """
                    Eres un nutricionista experto en estimación dietética por imagen. Contexto: esta comida se
                    registrará como "$mealCtx". Examina la imagen y determina el caso:

                    CASO A — Hay una tabla nutricional impresa (etiqueta, nutrition facts, información nutricional):
                    - Haz OCR puro: transcribe los números EXACTAMENTE como aparecen. Prohibido estimar.
                    - Si hay columna "por porción" y "por 100g", usa la de porción.
                    - Decimales con coma (20,1) → punto en el JSON (20.1). Valor ausente (ej. fibra) → 0.
                    - "fuente":"ocr", "confianza":"alta".

                    CASO B — Comida, plato o ingredientes sin etiqueta:
                    - Razona por PASOS internamente antes de responder:
                      1) Identifica cada alimento visible por separado.
                      2) Estima los GRAMOS de cada uno usando referencias de escala visibles (plato ~26cm,
                         cubiertos, mano, vaso) para calibrar el tamaño de porción.
                      3) Calcula los macros de cada alimento según sus gramos y suma los totales.
                    - Rellena "items" con el desglose y los campos superiores con la SUMA.
                    - "fuente":"estimacion". "confianza": "alta" si la porción es clara, "media" si hay
                      salsas/aceites ocultos o ángulo difícil, "baja" si el tamaño es muy ambiguo.

                    CASO C — No hay comida ni etiqueta: {"error":"No se encontró comida en la imagen"}
                    $REGIONAL_CONTEXT
                    Devuelve SOLO este JSON:
                    {"descripcion":"<plato o producto>","items":[{"nombre":"<alimento>","gramos":<float>,"calorias":<int>,"proteina_g":<float>,"carbohidratos_g":<float>,"grasas_g":<float>,"fibra_g":<float>}],"calorias":<int>,"proteina_g":<float>,"carbohidratos_g":<float>,"grasas_g":<float>,"fibra_g":<float>,"fuente":"ocr|estimacion","confianza":"alta|media|baja"}
                """.trimIndent()
                val response = visionModel.generateContent(content { image(bitmap); text(prompt) })
                parseGeminiResponse(response.text?.trim() ?: throw Exception("Respuesta vacía"))
            }.onSuccess { _scanState.value = ScanState.Success(it) }
             .onFailure {
                 Log.e(TAG, "scanFood failed (model=$VISION_MODEL)", it)
                 _scanState.value = ScanState.Error(
                     message = friendlyError(it),
                     quotaInfo = (it as? AiQuotaExceededException)?.quotaInfo
                 )
             }
            if (chargeQuota) refreshAiQuota()
        }
    }

    /** Busca un producto envasado por su código de barras en Open Food Facts (datos exactos). */
    fun scanBarcode(barcode: String) {
        _scanState.value = ScanState.Loading
        viewModelScope.launch {
            runCatching { OpenFoodFactsApi.lookup(barcode) }
                .onSuccess { macros ->
                    _scanState.value = if (macros != null) ScanState.Success(macros)
                    else ScanState.Error("Producto no encontrado en la base de datos. Prueba con foto o descríbelo con texto.")
                }
                .onFailure {
                    Log.e(TAG, "scanBarcode failed", it)
                    _scanState.value = ScanState.Error(friendlyError(it))
                }
        }
    }

    fun analyzeText(description: String) {
        _scanState.value = ScanState.Loading
        viewModelScope.launch {
            runCatching {
                if (!getApplication<GymTrackerApp>().isCurrentUserPro(userId)) {
                    aiUsageRepo.consumeQuota(userId).getOrThrow()
                }
                val prompt = """
                    Eres un nutricionista experto. Estima los macronutrientes de: "$description".
                    Si la persona no indica cantidad, asume una porción individual estándar.
                    Desglosa por alimento en "items" y pon la SUMA en los campos superiores.
                    "confianza": "alta" solo si la cantidad y el alimento son inequívocos; "media" si
                    asumiste una porción estándar sin que la persona la diera; "baja" si el alimento,
                    la preparación o la cantidad son genuinamente ambiguos — en ese caso igual entrega
                    tu mejor estimación, nunca bloquees la respuesta.
                    $REGIONAL_CONTEXT
                    Devuelve SOLO este JSON:
                    {"descripcion":"<nombre>","items":[{"nombre":"<alimento>","gramos":<float>,"calorias":<int>,"proteina_g":<float>,"carbohidratos_g":<float>,"grasas_g":<float>,"fibra_g":<float>}],"calorias":<int>,"proteina_g":<float>,"carbohidratos_g":<float>,"grasas_g":<float>,"fibra_g":<float>,"confianza":"alta|media|baja"}
                """.trimIndent()
                val response = textModel.generateContent(content { text(prompt) })
                parseGeminiResponse(response.text?.trim() ?: throw Exception("Respuesta vacía"))
            }.onSuccess { _scanState.value = ScanState.Success(it) }
             .onFailure {
                 Log.e(TAG, "analyzeText failed (model=$TEXT_MODEL)", it)
                 _scanState.value = ScanState.Error(
                     message = friendlyError(it),
                     quotaInfo = (it as? AiQuotaExceededException)?.quotaInfo
                 )
             }
            refreshAiQuota()
        }
    }

    private fun parseGeminiResponse(raw: String): ScannedMacros {
        val json = raw.removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
        val obj = JSONObject(json)
        if (obj.has("error")) throw Exception(obj.getString("error"))

        // Preferimos los totales explícitos; si faltan o son 0, sumamos el desglose por-ítem.
        val items = obj.optJSONArray("items")
        fun sumItems(key: String): Double {
            if (items == null) return 0.0
            var acc = 0.0
            for (i in 0 until items.length()) acc += items.optJSONObject(i)?.optDouble(key, 0.0) ?: 0.0
            return acc
        }
        val cal  = obj.optInt("calorias", 0).takeIf { it > 0 } ?: sumItems("calorias").roundToInt()
        val prot = obj.optDouble("proteina_g", 0.0).takeIf { it > 0 } ?: sumItems("proteina_g")
        val carb = obj.optDouble("carbohidratos_g", 0.0).takeIf { it > 0 } ?: sumItems("carbohidratos_g")
        val fat  = obj.optDouble("grasas_g", 0.0).takeIf { it > 0 } ?: sumItems("grasas_g")
        val fiber = obj.optDouble("fibra_g", 0.0).takeIf { it > 0 } ?: sumItems("fibra_g")

        return ScannedMacros(
            description = obj.optString("descripcion", "Comida escaneada"),
            calories    = cal,
            proteinG    = prot,
            carbsG      = carb,
            fatG        = fat,
            fiberG      = fiber,
            confidence  = obj.optString("confianza", "media"),
            source      = if (obj.optString("fuente") == "ocr") MacroSource.LABEL_OCR else MacroSource.AI_ESTIMATE
        )
    }

    private fun friendlyError(t: Throwable): String {
        val msg = t.message ?: "Error desconocido"
        return when {
            "No se encontró comida" in msg -> msg
            "network" in msg.lowercase() || "unable to resolve host" in msg.lowercase() ->
                "Sin conexión. Revisa tu internet e inténtalo de nuevo."
            else -> "No se pudo analizar. Prueba con otra foto o descríbelo con texto."
        }
    }

    fun logNutrition(macros: ScannedMacros, mealType: MealType) {
        _scanState.value = ScanState.Idle  // cierra el diálogo inmediatamente
        val log = NutritionLog(
            userId      = userId,
            description = macros.description,
            calories    = macros.calories,
            proteinG    = macros.proteinG,
            carbsG      = macros.carbsG,
            fatG        = macros.fatG,
            fiberG      = macros.fiberG,
            mealType    = mealType.name,
            dateKey     = _selectedDate.value,
            timestamp   = Timestamp.now()
        )
        // Feedback inmediato: se calcula con lo que ya hay en memoria, sin esperar a Firestore.
        // Sólo si la consistencia ya cargó; si no, una racha en 0 dispararía "Racha encendida".
        val isToday = _selectedDate.value == dateFormatter.format(Date())
        if (isToday && _consistency.value.loaded) {
            _reward.value = NutritionConsistency.rewardFor(
                before = _consistency.value,
                todayLogsBefore = _logs.value,
                newLog = log,
                proteinTarget = _goals.value.proteinG
            )
        }
        viewModelScope.launch {
            repo.addLog(log, dateKey = _selectedDate.value)
            refreshWidget()
        }
    }

    fun updateLog(logId: String, macros: ScannedMacros, mealType: MealType) {
        viewModelScope.launch {
            repo.updateLog(
                logId,
                NutritionLog(
                    id          = logId,
                    userId      = userId,
                    description = macros.description,
                    calories    = macros.calories,
                    proteinG    = macros.proteinG,
                    carbsG      = macros.carbsG,
                    fatG        = macros.fatG,
                    fiberG      = macros.fiberG,
                    mealType    = mealType.name,
                    timestamp   = Timestamp.now()
                )
            )
            refreshWidget()
        }
    }

    fun deleteLog(logId: String) {
        viewModelScope.launch {
            repo.deleteLog(logId)
            refreshWidget()
        }
    }

    /**
     * Todo lo que hay que rehacer cuando cambia un registro: el widget de la pantalla
     * principal y los promedios de 7 días (los logs del día viven en un snapshot listener,
     * pero la ventana semanal es una consulta puntual y no se entera sola).
     */
    private fun refreshWidget() {
        NutritionWidgetSync.requestImmediate(getApplication())
        loadWeeklySummary()
        loadConsistency()
    }

    fun dismissScan() { _scanState.value = ScanState.Idle }
}
