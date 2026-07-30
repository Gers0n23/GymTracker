# Roadmap ejecutable — GymTracker

> Sintetizado a partir de la revisión de 6 agentes expertos persistentes (`.claude/agents/`) sobre [investigacion-mercado.md](./investigacion-mercado.md) y [plan-features.md](./plan-features.md): `product-design-expert`, `marketing-expert`, `personal-trainer-expert`, `research-scientist`, `nutritionist-expert`, `android-developer-expert`. Este documento **corrige y prioriza** el plan de features original con lo que encontraron al revisar el código real, no solo la investigación de mercado.

---

## 0.0 Premisa de estado del producto — leer antes que cualquier otra sección (2026-07-30)

**GymTracker está en desarrollo. No hay usuarios, no hay nada publicado, no hay ninguna línea gratis/Pro comprometida con nadie.**

Esto no es un detalle de contexto: varias conclusiones de este documento se escribieron asumiendo lo contrario, y hay que releerlas con esta premisa.

### Qué NO es cierto (y se asumió que sí en secciones anteriores)

| Suposición previa | Corrección |
|---|---|
| "Rutinas ilimitadas ya son gratis, no se pueden capear" | **Falso.** Nadie las tiene. El cap de cantidad —la palanca #1 de monetización de la categoría (Strong 3, Hevy 4, Boostcamp N)— **está disponible**, no quemada |
| "`analyzeWeeklyPlan` ya es gratis, no se puede mover tras el muro" | **Falso.** Nunca se le entregó a nadie. Puede ser Pro, con cuota, o gratis — es una decisión abierta |
| "Historial completo ilimitado ya es gratis" | **Falso.** Hevy capea el historial gratis a 3 meses. Es una opción disponible, no una promesa hecha |
| "Bloquear X repetiría el error de MyFitnessPal" | **Solo aplica después del lanzamiento.** Hoy no hay nada que quitarle a nadie |

**Lo que hay en el código hoy es un default de desarrollo, no una promesa.** Todo lo que actualmente funciona sin restricción está así porque nunca se construyó el muro, no porque se haya decidido regalarlo.

### Cuándo se activa la regla anti-MyFitnessPal

La regla sigue siendo correcta y no negociable — pero su punto de partida es **v1.0, no el estado actual del repositorio**:

> La línea gratis/Pro que se publique en el lanzamiento es la que queda congelada. A partir de ahí, nada que estuviera del lado gratis puede moverse al lado Pro. Nunca.

Las reglas de default seguro (§3 punto 5, §9) siguen vigentes tal cual: aplican a usuarios reales una vez que existan.

### La consecuencia operativa: esta ventana se cierra sola

**Ahora es el único momento en que la matriz completa de gratis/Pro se puede decidir libremente.** El día del lanzamiento deja de serlo, de forma permanente e irreversible.

Por lo tanto: **la matriz gratis/Pro de toda la app —no solo de la sección que se esté construyendo— debe quedar definida y escrita antes de publicar la primera versión**, aunque las features Pro se implementen después. Es más barato dejar un feature "listo pero apagado tras el muro" que sacarlo del lado gratis seis meses más tarde.

### Recomendación sobre las palancas que ahora sí están disponibles

**Decisiones tomadas (2026-07-30) — el detalle y los números finales están en §16.2:**

- **Cap de rutinas propias: 20, como techo anti-abuso.** No como palanca de conversión y no comunicado como tal. Un cap que sí convirtiera tendría que morder en 5-8, y a ese número grava exactamente la conducta que diferencia al producto: Strong y Hevy pueden capear porque su tesis es "el mejor logger" y el constructor de rutinas es un medio; aquí el constructor **es** la tesis. Tampoco cierra por aritmética — un split de 5 días necesita 5 rutinas, el propio `DataPopulator` carga 5, y la agrupación por `plan` (Casa/Gym) duplica ese número. El cap de 3 es además el límite más criticado en las reseñas de Strong.
- **`analyzeWeeklyPlan` (análisis IA del plan semanal): pasa a la cuota mensual de IA de §3**, como cualquier otra de las 4 llamadas a Gemini. Deja de ser la excepción gratuita. Ver [rediseno-rutinas.md](./rediseno-rutinas.md) §1.3 para la separación entre este producto y la auditoría estructural determinista.
- **Historial: nunca se borra ni se oculta; el límite de tier es la ventana de análisis** (gráficos de 12 meses gratis, histórico completo en Pro). Conserva íntegro el argumento anti-MyFitnessPal de §2 —que es sobre no quitar datos ya registrados— y ataca el costo donde de verdad está: las lecturas, no el almacenamiento (los números en §16.3).
- **Cap de programas del catálogo activos: 2**, ilimitados en Pro. Es la palanca menos dañina porque grava contenido de la app y no el trabajo del usuario, y acota un costo de escritura real (copiar un programa escribe ~45 documentos de una vez).

---

## 0. Hallazgos que cambian el plan antes de construir nada

Estos 5 hallazgos no estaban en `plan-features.md` y afectan el orden de trabajo:

| # | Hallazgo | Quién lo encontró | Por qué importa |
|---|---|---|---|
| 1 | La rutina del martes está etiquetada "Cuádriceps + Glúteos" pero **no tiene ningún ejercicio de glúteo** en `DataPopulator.kt` | Personal trainer | Si se construye analítica por grupo muscular sobre esto, va a reportar estímulo de glúteo donde no existe. Corregir antes de tocar el dashboard. |
| 2 | El cálculo de `targetCal` en `BodyMetricsViewModel.calculateMacros` **no tiene piso mínimo de seguridad** — puede sugerir objetivos calóricos peligrosos para usuarios de peso bajo | Nutricionista | Riesgo de seguridad real, no hipotético. Fix de una línea (`coerceAtLeast`). |
| 3 | Un estudio 2025 (Fridolfsson et al.) midió que **Gemini tiene 65-70% de error** en estimación de calorías/macros desde fotos — peor que ChatGPT y Claude en la misma comparación, y el error empeora en platos mixtos/étnicos | Científico | El motor de nutrición IA es la feature insignia del negocio. No se puede marketear con cifras de precisión, y el resultado debe presentarse siempre como estimación editable. |
| 4 | El proyecto **no tiene ninguna infraestructura de pagos, ni backend propio, ni Cloud Functions**. Gemini se llama desde 4 puntos distintos del cliente (nutrición, análisis de rutina, insight de progreso), no solo 1 | Desarrollador | `plan-features.md` asumía "limitar la IA de nutrición" como un solo punto de control — en realidad hay que cubrir 4 llamadas o el límite se evade usando las otras 3. |
| 5 | Las rutinas actuales entrenan cada grupo muscular grande **1x/semana** — es un split válido para principiantes, pero la evidencia (Schoenfeld, Pelland et al. 2025) es consistente en que 2x/semana produce mejor resultado a igual volumen, y es lo que esperaría alguien que "ya entrena en serio" | Personal trainer + Científico | Si el negocio quiere monetizar al segmento que paga por Fitbod/Strong, el split actual no los va a retener. |

---

## 1. Correcciones inmediatas (antes de cualquier feature nueva)

Baratas, sin riesgo de romper nada, deberían ir primero:

- [ ] Corregir el nombre/etiquetado de la rutina del martes en `DataPopulator.kt` (agregar un ejercicio de glúteo real o renombrar a "Piernas — Cuádriceps").
- [ ] Agregar `coerceAtLeast(1500)` (hombres) / `coerceAtLeast(1200)` (mujeres) a `targetCal` en `BodyMetricsViewModel.calculateMacros`, con aviso in-app cuando se aplique el piso.
- [ ] Agregar trabajo de deltoides posterior (face pull o pájaro) al día de jueves — hoy no hay ningún ejercicio de rear delt pese a tener un día "Core Postural".
- [ ] Auditoría interna de precisión de Gemini con los 20 platos chilenos/latinos ya usados en `investigacion-mercado.md`, midiendo reconocimiento del plato **y** estimación de macros por separado (son dos fallas distintas según el estudio de Sídney citado por el científico).

---

## 2. Muro de pagos — diseño, comunicación e implementación

### Dónde aparece (diseño de producto)

Nunca en el primer contacto, nunca bloqueando algo que ya era gratis. Secuencia:

1. **Onboarding** — se menciona que existe Pro, no se cobra ni se bloquea nada.
2. **Primer uso real de nutrición IA** — gratis, con contador visible ("2 de 5 análisis gratis este mes").
3. **Momento del paywall real** — al 4º análisis (aviso previo) o al agotar el contador, mostrando el propio historial de análisis que el usuario ya hizo gratis como prueba social de sí mismo, no una lista abstracta de features.
4. **Segundo punto de entrada, menor presión** — banner discreto en Dashboard ofreciendo el dashboard de correlación como Pro, solo tras 2+ semanas de datos reales (antes de eso estaría vacío y sería una promesa hueca).

Reglas duras: botón "Ahora no" con el mismo peso visual que el CTA de compra (evita el patrón "confirmshaming" que castiga el estudio de la FTC); ningún plan preseleccionado sin que sea objetivamente el que más conviene; fecha exacta del primer cobro visible, no solo "prueba gratis".

### Copy (marketing + framing científico)

Aplicar el hallazgo de Gourville (Harvard): framear en "$/día" sube aceptación de 30% a 52% frente al mismo monto mostrado como total anual.

> **Tus datos son tuyos, para siempre.**
> Tu registro de entrenamiento, tus medidas y tu historial completo no se borran, no se archivan y no vencen. Nunca vamos a bloquear algo que ya tenías.
>
> **GymTracker Pro** desbloquea el análisis con IA de tu nutrición sin el límite mensual, el cruce entre tu entrenamiento, tus macros y tus medidas, y la auditoría de tus propias rutinas.

**Nota de consistencia (2026-07-30):** la versión anterior de este copy prometía que "rutinas... no tienen límite", lo que hoy contradice los caps decididos en §16.2 (20 rutinas propias, 2 programas del catálogo). La redacción de arriba ya está corregida: la promesa es sobre **no quitar datos ya registrados**, no sobre ausencia de límites en todo. Esa es además la promesa que de verdad diferencia frente a MyFitnessPal — un techo de 20 rutinas no le duele a nadie, perder tu historial sí.

Consecuencia relacionada: los gráficos y tendencias del tier gratis cubren los últimos 12 meses (histórico completo en Pro), pero **el dato crudo nunca desaparece ni se vuelve inaccesible**. Si se comunica esta diferencia, debe decirse como "análisis de 12 meses", nunca como "historial de 12 meses" — son cosas distintas y confundirlas destruye exactamente el argumento de arriba.
>
> **$X.XXX/año — equivale a $XX/día.** Menos que un café a la semana.
>
> Empieza con 14 días gratis. Te avisamos 3 días antes de que termine — sin cobros sorpresa. Cancela cuando quieras en 2 toques, directo desde la app.
>
> *¿Por qué cobramos esto?* El reconocimiento de comida por IA tiene un costo real cada vez que lo usas. No escondemos publicidad ni vendemos tus datos — así nos financiamos.

Precio ancla sugerido para Chile/LatAm: **US$25-35/año equivalente** (no los US$70-90 de MacroFactor, que cobra en dólares a mercado US) — consistente con el patrón de mercado de 1.2-1.4× una app de una sola función, ajustado a poder adquisitivo local. Cifra final requiere validación, pero el diseño de pantalla debe mostrar siempre total + "$/día" sin importar el número exacto.

### Implementación técnica (desarrollador)

- **Cliente**: `com.android.billingclient:billing-ktx` (no está en `build.gradle.kts` hoy) + `BillingRepository` nuevo siguiendo el mismo patrón que los repositorios existentes + pantalla de paywall en Compose + botón "Restaurar compra".
- **Cancelación**: se resuelve casi gratis — Google obliga a que la cancelación de suscripciones Play pase por su propio flujo, así que es un deep link a `play.google.com/store/account/subscriptions`, no una feature que hay que diseñar desde cero.
- **Verificación server-side (el punto que el plan original no cubría):** el estado de suscripción NO puede confiarse solo al cliente (`queryPurchasesAsync()` es falsificable). Dos caminos viables dado que el proyecto no tiene backend propio hoy:
  - **Firebase Extension "Run Payments with Play Billing"** — sin servidor propio que mantener, Google lo mantiene.
  - **RevenueCat** — mismo resultado, mejor dashboard/analytics de conversión, maneja grace period/account hold ya resueltos, capa gratuita hasta ~10k usuarios con transacción mensual. **Recomendado** sobre la extensión de Firebase para no tener que pensar en billing y volver a construir producto.
  - Regla clave: el campo `subscriptionStatus` en Firestore debe ser **de solo lectura para el cliente** — si el cliente puede escribirlo, el paywall entero es cosmético.
- **Estimación realista**: 1.5–2.5 semanas de un dev solo (la mayor parte del tiempo no es Kotlin, es fricción de Play Console: crear productos, activar internal testing, agregar testers, esperar propagación).

---

## 3. Límite de uso de IA — el paywall real

El desarrollador encontró que Gemini se llama desde **4 puntos**, no 1: `NutritionViewModel` (foto y texto), `RoutinesViewModel` (análisis de plan semanal), `ProgressInsightViewModel` (insight de progreso). Un límite que solo cubra nutrición se evade usando los otros tres.

**Diseño recomendado:**
1. Contador mensual en Firestore (`users/{uid}.aiUsageCount` + `aiUsageMonthKey`, mismo patrón `dateKey` que ya usa `NutritionRepository`), incrementado con `runTransaction` **antes** de llamar a Gemini (así un crash a mitad de llamada no regala uso extra).
2. Reglas de Firestore que solo permitan al dueño incrementar en +1 o resetear cuando cambia el mes — nunca decrementar ni saltar a un valor arbitrario.
3. **Firebase App Check con Play Integrity** para Firebase AI Logic — corta que alguien use la config de Firebase extraída del APK para pegarle a la cuota desde fuera de la app. Medio día a un día de esfuerzo.
4. Riesgo residual aceptado conscientemente: un APK decompilado con la misma API key puede evadir el contador. No justifica construir un backend completo (Cloud Function proxy) sin evidencia previa de abuso real — documentarlo como decisión consciente, migrar solo si se detecta abuso.
5. **Regla no negociable de despliegue**: cualquier usuario existente sin el campo `aiUsageCount` debe tratarse como "aún no ha usado nada este mes" (`null` → no bloqueado), nunca como bloqueado por default — es exactamente el error de MyFitnessPal (paywallear algo que ya era gratis) y aquí es fácil cometerlo por accidente vía un campo mal inicializado, no por decisión de producto.

**Esfuerzo:** contador + reglas + UI de "te quedan N análisis este mes" cubriendo las 4 llamadas: 3-4 días + 0.5-1 día de App Check.

---

## 4. Onboarding — flujo completo

`OnboardingScreen.kt`/`OnboardingViewModel.kt` **ya existen** (2 pasos: perfil biométrico → selección de plan). No se parte de cero — se extiende, conservando el design system actual (`SelectableCard`/`PlanCard`).

### Flujo propuesto (8 pantallas)

| # | Pantalla | Pregunta/contenido | Por qué (rol que lo pidió) |
|---|---|---|---|
| 1 | Meta | "¿Qué buscas lograr?" (ganar músculo / bajar grasa / fuerza / salud general / solo llevar registro) | Producto |
| 2 | El "por qué" | "¿Por qué te importa esto ahora?" — se guarda y se usa en copy de reenganche futuro | Producto (SDT — Stancu et al. 2022) |
| 3 | Disposición al cambio | "¿Dónde estás hoy con tu entrenamiento?" — determina qué plan se preselecciona | Producto (Modelo Transteórico) |
| 4 | Experiencia + equipamiento | Nivel (principiante/intermedio/avanzado), equipamiento disponible (gym completo / casa+mancuernas / básico), días/semana reales | **Entrenador** — crítico: las rutinas actuales son ~100% máquinas de gimnasio completo y asumen 5 días; sin esto, la rutina es inutilizable para buena parte de los usuarios |
| 5 | Lesiones/limitaciones | Rodilla, hombro, lumbar como mínimo | **Entrenador** — varios ejercicios actuales cargan rodilla (prensa, extensión) y lumbar (hip thrust) directamente |
| 6 | Perfil biométrico + actividad (ya existe, extender) | Sexo, edad, altura (ya existe) + **nivel de actividad real** (hoy fijo en 1.55 para todos) + restricciones alimentarias + checkbox de exclusión de seguridad (embarazo/lactancia/condición médica/historial de TCA) | **Nutricionista** — el nivel de actividad fijo es la variable de mayor error en el cálculo de TDEE hoy |
| 7 | Selección de plan (ya existe) | Preseleccionado según pantalla 3 y 4, con microcopy "basado en lo que nos contaste" | Producto |
| 8 | Demo real de nutrición IA (nueva, crítica) | Escaneo real de una foto (o ejemplo) con resultado de Gemini en &lt;5s, mostrado como **estimación editable**, idealmente con un plato chileno | Producto + Científico (nunca presentar como dato final, dado el 65-70% de error medido) |

Cierre: pantalla de resumen que menciona Pro sin cobrar ("aquí tienes 5 análisis IA gratis al mes; si más adelante quieres más, ahí está Pro") → Dashboard.

**Nota de tono (nutricionista + investigación):** el feedback "dinámico"/motivacional gustó menos en Alemania que en España en el estudio de Stancu et al. — no asumir que el tono "motivacional americano" funciona igual en Chile; validar copy con usuarios reales antes de fijarlo.

---

## 5. Dashboard de correlación (P1) — rediseño necesario

`plan-features.md` lo describía como "cruce visual entre volumen, macros y medidas". Tres roles coinciden en que, tal como estaba descrito, sería un gráfico bonito sin rigor:

- **Entrenador**: agrupar por **grupo muscular específico**, no volumen total (sets de bíceps+espalda vs. cm de brazo; sets de cuádriceps+glúteo vs. cm de muslo) — el volumen total esconde que un grupo no se movió en meses. Nunca mostrar un coeficiente de correlación numérico (r=0.73): con los pocos puntos de datos que genera un usuario real, sería estadísticamente una fantasía. Mostrar tendencias paralelas, no números de precisión falsa.
- **Nutricionista**: usar **promedio móvil de 7 días**, no comparación día a día (el peso fluctúa 1-2kg por agua/glucógeno/sodio) — comparar "calorías de hoy vs. peso de hoy" sin promediar muestra correlaciones falsas. El salto de valor real está en usar los datos ya capturados para **recalcular el TDEE real del usuario** (como hace MacroFactor) en vez de mantener la fórmula Mifflin-St Jeor fija — eso es lo que justificaría cobrar por esta feature, no el gráfico en sí. Si se cruza con calorías quemadas estimadas por entrenamiento, mostrar nota de incertidumbre explícita (esas estimaciones tienen error alto). Agregar % de días con registro completo como eje de interpretación — sin eso, dos usuarios con "la misma tendencia" pueden tener calidad de dato muy distinta.
- **Producto**: diseñar el estado vacío explícitamente ("construyendo tu dashboard — te faltan X días de datos" con progreso visible) — sin esto, un usuario nuevo ve una pantalla en blanco y el mensaje que recibe es "esta app no tiene nada".
- **Científico** (refuerzo, evidencia 2025): agregar indicador de "volumen semanal directo por grupo muscular" respaldado en Pelland et al. 2025 (*Sports Medicine*) — series directas predicen hipertrofia/fuerza con rendimientos decrecientes; el método de conteo "fraccional" (series directas vs. indirectas por músculo) es más preciso que contar series en bruto.

---

## 6. Motor de progresión por RIR — nueva feature ancla (propuesta del entrenador)

No estaba en `plan-features.md`. El entrenador argumenta que **esta**, no el dashboard de correlación en su forma original, es la feature que de verdad pagaría alguien que entrena en serio: sugerencias de carga basadas en el RIR que la app ya captura (`SetRecord.rir` ya existe en el modelo) — "en tus últimas 3 sesiones de press registraste RIR 0-1, sube 2.5kg" o "llevas 6 semanas sin deload, considera una semana de descarga".

Por qué importa para el negocio: la queja #1 documentada contra Fitbod es "sugerencias de peso poco confiables" (investigación de mercado, sección 01). La respuesta no es "más IA" — es una regla simple, transparente y explicable (doble progresión + autorregulación por RIR) que el usuario entiende, a diferencia de la caja negra de Fitbod. Ningún competidor citado en la investigación (Strong, Hevy, Fitbod) expone el RIR de forma visible — es terreno libre.

---

## 7. Precisión y honestidad del escaneo de comida IA

Dado el hallazgo científico (Gemini con 65-70% de error, peor en platos mixtos/étnicos):

1. **Nunca comunicar una cifra de precisión** en marketing ("98% de precisión" tipo) — bloqueado explícitamente por el rol científico.
2. El resultado del escaneo por foto se presenta **siempre como estimación editable**, nunca como dato final.
3. **Diferenciar visualmente barcode vs. foto**: el escaneo de código de barras (lookup de Open Food Facts) es categóricamente más confiable que la estimación visual — comunicar esa diferencia de confianza en la UI (ícono/disclaimer solo en el flujo de foto).
4. Inyectar en los prompts de `scanFood`/`analyzeText` (nutricionista): composición de referencia para los 7 platos ya medidos en la investigación (completo, empanadas, pastel de choclo, tacos al pastor, ceviche, arepas, pupusas, lomo saltado) + lista de sinónimos regionales de español (palta/aguacate, poroto/frijol, chaucha/ejote, choclo/elote, zapallo/calabaza, betarraga/remolacha) + heurísticas de porción casera chilena (una taza de arroz ≈180-200g, no la taza medidora US de 240ml).
5. Cuando la porción sea genuinamente ambigua, el modelo debe devolver confianza "baja" explícitamente y sugerir ajuste manual — el campo `confidence` ya existe en el JSON de salida, solo falta usarlo de forma más agresiva en el modo texto.
6. **Validar reconocimiento del plato y estimación de macros por separado** antes de invertir más en el prompt — son dos fallas distintas (el modelo puede reconocer "completo" y aun así estimar mal las calorías).

---

## 8. Campaña de lanzamiento y crecimiento (sin presupuesto de ads)

Premisa: un dev solo, sin presupuesto, mercado inicial Chile. Replicar los loops orgánicos que ya funcionaron para indies de este tamaño (Hevy/comunidad, Fitbod/referidos, MacroFactor/credibilidad), más el hueco verificado de comida chilena como gancho de PR — explotarlo primero en un solo país, no diluirlo lanzando "para toda LatAm" de entrada.

### Fase 0 — Pre-lanzamiento (4 semanas antes)
- Reclutar 15-25 beta testers reales (conocidos, grupos de Facebook de gimnasios en Chile).
- Recolectar 5-8 testimonios/capturas de uso real.
- Identificar 3-5 nutricionistas/personal trainers chilenos en redes que se quejen de MyFitnessPal → ofrecer cuenta Pro gratis de por vida a cambio de feedback honesto (sin exigir posteo).
- "Construyendo en público" 1-2×/semana en X/LinkedIn, con avances concretos (ej. "hoy arreglé que el entrenamiento sobreviva un crash").

### Fase 1 — Semana de lanzamiento
- Post transparente en r/chile: tono de dev local, no de vendedor, mencionando la base de datos de comida chilena real.
- Post en r/androiddev con ángulo técnico (persistencia de sesión anti-crash).
- Compartir en grupos de Facebook de fitness/nutrición Chile.
- Activar a los nutricionistas/trainers seed para que compartan en sus palabras, sin guion impuesto.
- Ficha de Play Store optimizada (ver abajo).

### Fase 2 — Crecimiento temprano (mes 1-3)
- **Referido simple**: código compartido da 1 mes de Pro gratis a ambos cuando el referido completa el trial — implementado dentro de Play Billing (ofertas de suscripción/promo codes), no como "hack" externo (riesgo de suspensión de la app si se hace fuera del sistema de facturación).
- **Reseñas en el momento correcto**: outreach manual a beta testers en el lanzamiento + disparo automático in-app tras un "momento de logro" (ya en `plan-features.md` como P1).
- **Contenido evergreen de comparación**: "completo chileno en MyFitnessPal vs. GymTracker" con capturas reales.
- **Expansión geográfica secuencial**: validar en Chile 2-3 meses antes de replicar en un segundo país, ajustando el prompt de reconocimiento de comida por país antes de escalar el mensaje.

### Ficha de Play Store (copy)
- **Título** (≤30 car.): `GymTracker: Gym + Nutrición`
- **Subtítulo** (≤80 car.): `Entrena, come y mide tu progreso en una sola app. Sin anuncios entre series.`
- **Primeras 3 capturas** (las únicas que casi nadie deja de ver): (1) registro de serie en dos toques, (2) plato chileno reconocido con sus macros, (3) el dashboard de correlación rediseñado (sección 5).

### Gaps que marketing identificó y no estaban cubiertos
- Sin outreach manual de reseñas, la ficha lanza sin prueba social — anula el +90% de conversión que documenta la propia investigación sobre prueba social en la primera captura.
- Falta definir métricas de éxito desde el día 1: instalaciones por fuente, trial→pago (comparar contra el 39.9% mediano de RevenueCat), retención D1/D3/D7.
- Riesgo de cumplimiento SERNAC: si un nutricionista/trainer recibe cuenta Pro gratis a cambio de recomendar la app, debe declararlo como contenido patrocinado aunque no reciba dinero.
- Play Store Console trae "Store listing experiments" gratis — no usarlo es dejar la única herramienta de A/B testing sin costo sobre la mesa.

---

## 9. Riesgos de credibilidad, ética y cumplimiento

**Nunca decir (entrenador):**
- "Transforma tu cuerpo en 30 días" — fisiológicamente falso, cualquier usuario con experiencia real lo detecta.
- Vender el split fijo como "rutina personalizada por IA" si no lo es — mismo error de posicionamiento que ya le critican a Fitbod.
- "Tu volumen predice X cm de crecimiento" — promesa de precisión que los datos de un solo usuario no pueden sostener.
- "Coach de IA" o "entrenador personal" sin matices — riesgo legal real si la app recomienda ejercicios de carga axial sin haber preguntado lesiones previas (sección 4, pantalla 5).
- Cifras de "científicamente probado" sin fuente verificable.

**Cumplimiento (marketing + desarrollador):**
- Programa de referidos debe vivir dentro de Play Billing, no como mecanismo externo.
- Contenido patrocinado (nutricionistas/trainers con cuenta gratis) debe declararse por norma SERNAC.
- Cualquier campo nuevo de cuota/suscripción debe tener default "no bloqueado" — el error más caro documentado en todo el sector (MyFitnessPal) es exactamente esto, y aquí es fácil cometerlo por un campo mal inicializado, no por decisión consciente.

**Ya cubierto correctamente en `plan-features.md` (reafirmado por los 6 roles):** cero patrones oscuros de cancelación/renovación, racha con protección/gracia, capa social opcional y apagable por defecto.

---

## 10. Secuencia de trabajo por fases

| Fase | Contenido | Esfuerzo estimado | Depende de |
|---|---|---|---|
| **Fase A — Correcciones + quick wins** | Sección 1 completa (bug de rutina, piso de calorías, rear delt, prompt de comida chilena/regional) | 2-4 días | Nada — puede empezar ya |
| **Fase B — Onboarding extendido** | Las 8 pantallas de la sección 4 sobre `OnboardingScreen.kt`/`OnboardingViewModel.kt` existentes | 1-1.5 semanas | Fase A (datos de rutina correctos antes de preseleccionar plan) |
| **Fase C — Infraestructura de pagos** | Billing Library + RevenueCat/Extensión + reglas de Firestore + pantalla de paywall | 1.5-2.5 semanas | Ninguna, pero conviene después de B para no vender antes de tener onboarding pulido |
| **Fase D — Límite de uso de IA** | Contador Firestore + App Check + UI de contador, cubriendo las 4 llamadas a Gemini | 3-4 días + 0.5-1 día | Fase C (necesita saber si el usuario es Pro para eximir del límite) |
| **Fase E — Prueba gratuita con hitos** | 3 `WorkManager` workers (día 1/3/7) reutilizando el patrón de `RestTimerReceiver` | 3-4 días | Fase C (necesita `trialStart` verificado) |
| **Fase F — Dashboard de correlación rediseñado** | Agrupación por grupo muscular + promedio móvil 7 días + TDEE adaptativo + estado vacío | 1-1.5 semanas | Fase A (datos de rutina correctos) |
| **Fase G — Motor de progresión RIR** | Lógica de doble progresión + detección de estancamiento/deload | No estimado por el desarrollador — pendiente de estimar | Ninguna, puede correr en paralelo a C-E |
| **Fase H — Lanzamiento** | Fase 0-2 de la campaña (sección 8) | Continuo, empieza 4 semanas antes del día 0 | B, C mínimo viable (no requiere F/G completas) |
| **Fase I — Compartir sesión** | Tarjeta compartible + detección de PR (sección 12) | 4-6 días | Fase A (datos de rutina correctos si se muestra grupo muscular); independiente de C/D — puede ir antes del billing |
| **Fase J — Recompensas por hitos** | Sistema de hitos + crédito bonus de IA (sección 13) | 5-7 días sobre D ya construida (9-12 combinados desde cero) | **Dependencia dura de Fase D** (no paralela) — la detección de PR se comparte con Fase I, conviene hacerlas juntas o I primero |

| **Fase K — Fotos de progreso** | Captura guiada + análisis IA (sección 14) | 7-11 días (v1 sin pose detection) | Fase D + campo de exclusión de TCA de Fase B; la parte (a) es independiente de billing |
| **Fase L — Rediseño de Rutinas** | Sección 16 completa, en 3 bloques | 5-7 semanas | Bloque 1 (pasos 0-2b) sin dependencias; paso 4 tras Fase B; pasos 5 y 7 tras Fase C |

**Orden recomendado:** A → **L bloque 1** → B → I (comparte detección de PR, no depende de billing, es puro loop de crecimiento) → (C y F en paralelo) → **L bloques 2-3** → D → J → E → H, con G corriendo en paralelo desde que haya capacidad, porque es la feature de mayor diferenciación frente a Fitbod y no depende de billing.

**Por qué el bloque 1 de la Fase L sube tan arriba:** son ~1.5-2 semanas sin dependencias que (a) arreglan un bug que deja al usuario que arma su rutina a mano fuera del loop del Dashboard y (b) convierten la prescripción de texto a dato. **La Fase G (motor RIR) no puede construirse antes** — sin `repMin`/`repMax`/`targetRir` no hay sobre qué progresionar. Lo mismo aplica a la Fase F: el conteo de volumen por grupo muscular necesita `isWarmup` e `isUnilateral` (paso 1b) o va a contar mal de forma silenciosa, que es el hallazgo #1 de la sección 0 repetido en versión invisible.

---

## 11. Top recomendaciones consolidadas (las de mayor impacto, cross-rol)

1. **Auditar y corregir las rutinas actuales** (bug del martes, rear delt faltante, sin periodización) antes de construir cualquier analítica encima — barato, evita que el dashboard reporte datos falsos.
2. **Agregar piso de calorías mínimas** con aviso visible — una línea de código, cierra un riesgo de seguridad real.
3. **Mejorar el prompt de Gemini con comida chilena/latina y sinónimos regionales** — el ítem de mayor retorno por menor esfuerzo de todo el roadmap.
4. **Nunca comunicar precisión del escaneo de comida por IA en marketing; presentar siempre como estimación editable** — dado el 65-70% de error medido en Gemini específicamente.
5. **Construir el onboarding extendido de 8 pantallas** (experiencia, equipamiento, lesiones, actividad real, "por qué", demo de IA) antes de cualquier paywall — sin esto, las rutinas asignadas no sirven para buena parte de los usuarios reales.
6. **No verificar el estado de suscripción solo en el cliente** — usar RevenueCat o la Firebase Extension de Play Billing; el campo de suscripción debe ser de solo lectura para el cliente.
7. **Cubrir las 4 llamadas a Gemini en el límite de uso**, no solo nutrición, y con default "no bloqueado" para usuarios sin el campo aún.
8. **Rediseñar el dashboard de correlación con agrupación por grupo muscular, promedio móvil de 7 días y TDEE adaptativo** — sin esto es un gráfico bonito sin rigor, y el TDEE adaptativo es lo único que lo diferenciaría de Cronometer gratis.
9. **Construir el motor de progresión por RIR como feature ancla premium** — es lo que un entrenador real pagaría, resuelve la queja #1 contra Fitbod, y ningún competidor lo expone hoy.
10. **Outreach manual de reseñas + programa de referidos dentro de Play Billing en el lanzamiento** — sin prueba social desde el día 0, el resto de la campaña pierde eficacia.
11. **Mover la prescripción de entrenamiento de texto libre a datos** (`repMin`/`repMax`/`restSeconds`/`targetRir`) — 2-3 días que vuelven utilizables las 5 rutinas que ya existen sin escribir un programa nuevo, y sin los cuales las Fases F y G no se pueden construir. Añadido en la sección 16.
12. **Fijar y escribir la matriz gratis/Pro completa de toda la app antes de publicar v1.0** — la ventana se cierra sola el día del lanzamiento y es irreversible (sección 0.0). Es más barato dejar un feature "listo pero apagado tras el muro" que sacarlo del lado gratis seis meses después.

---

## 12. Compartir sesión en redes sociales (feature nueva, 2026-07-30)

Idea del usuario: al terminar una sesión, generar contenido listo para compartir (tipo historia de Instagram/WhatsApp) con foto del usuario + resumen automático de stats, ahorrando el paso manual de capturar pantalla y editar. Confirmada como P1 gratis — sin controversia, revisada por product-design-expert y android-developer-expert.

### Dónde se dispara y qué se muestra

Inmediatamente después de que `saveFinal()` confirma el guardado exitoso en `SessionSummaryScreen` (nunca antes de guardar, nunca condicionando el guardado a compartir). Dos botones del mismo peso visual: **"Compartir"** / **"Listo"** — la opción de no compartir nunca se penaliza visualmente, mismo principio ya aplicado al paywall (sección 2).

**Datos en la tarjeta (formato 9:16):**
- Por defecto visibles: nombre de rutina, duración, racha actual, fecha, marca de agua pequeña de GymTracker (motor del loop de crecimiento orgánico).
- Opcionales con toggle (apagados por defecto salvo racha/duración): volumen total en kg, calorías, RIR/PR — el peso levantado es un dato que una parte real de usuarios no quiere frente a su audiencia social, no se fuerza.
- Foto: cámara, galería, o plantilla sin foto (gradiente de marca) como opción de primera clase, no un fallback de segunda — importante para no excluir a usuarios con inseguridad de imagen corporal.
- Vista previa editable antes de exportar — nunca se genera y comparte en un solo paso.

### Privacidad

Procesamiento 100% on-device (la foto nunca se sube a Firestore/Storage), metadatos EXIF (GPS, timestamp) despojados antes de exportar, salida siempre vía Android Share Sheet nativo (`Intent.ACTION_SEND`) — GymTracker nunca publica directo ni pide credenciales de redes sociales.

### Factibilidad técnica

- `rememberGraphicsLayer()` de Compose (ya disponible en el BOM del proyecto — `compose-bom 2024.09.00` incluye la API moderna, no hace falta librería de terceros) captura la tarjeta compuesta a `ImageBitmap`/PNG.
- Cámara/galería: reutilizar el patrón ya existente en `NutritionScreen.kt` (líneas 151-168, 289-299) — cero trabajo nuevo de permisos. Nota: `TakePicturePreview()` da un thumbnail reducido; para calidad de historia completa conviene `ACTION_IMAGE_CAPTURE` con `EXTRA_OUTPUT` a una URI de `FileProvider`.
- **Falta agregar `FileProvider`** al proyecto (no existe hoy) — entrada en el manifest + `res/xml/file_paths.xml`, necesario tanto para guardar la imagen en `cacheDir` como para el `Intent.ACTION_SEND` con `FLAG_GRANT_READ_URI_PERMISSION`.
- **Depende de construir detección de PR**: `SetRecord.isPersonalBest` existe en el modelo (`WorkoutSession.kt` línea 40) pero grep sobre todo el proyecto confirma que nunca se escribe — el Dashboard ya *lee* este campo (`prsThisWeek`) pero hoy siempre da 0. Hay que implementar la comparación contra el máximo histórico por ejercicio una sola vez, y reutilizarla en esta feature, en el sistema de hitos (sección 13) y en el futuro motor de progresión RIR (sección 6).
- Alcance asumido: share sheet genérico (usuario elige destino). Un botón directo a "Instagram Stories" en un toque es una integración no oficial más frágil — fuera de alcance salvo que se pida explícitamente.

**Esfuerzo: 4-6 días** (3.5-5 si se lanza sin badge de PR en la tarjeta, es decir, antes de tener la detección de PR resuelta).

---

## 13. Sistema de recompensas por hitos (feature nueva, 2026-07-30 — analizada por 5 roles antes de confirmar)

El usuario propuso esta idea marcándola explícitamente como potencialmente "polémica" y pidiendo analizar con cuidado qué metas y premios tienen sentido por nivel. Se consultó a personal-trainer-expert, product-design-expert, research-scientist, marketing-expert y android-developer-expert.

### El veredicto: por qué "polémica" tenía razón parcial

El científico (con evidencia real, no solo intuición) distingue dos mecanismos que suelen confundirse bajo "gamificación":

- **Refuerzo variable/aleatorio (loot-box):** correlación fuerte y bien documentada con conductas de tipo ludopatía cuando combina aleatoriedad + dinero/moneda virtual (Bélgica y Países Bajos ya lo regulan como apuesta). **Esto es lo que había que evitar, y la propuesta original no lo tenía.**
- **Hito determinista → recompensa fija, anunciada de antemano:** estructuralmente distinto — es el patrón conocido como "reverse trial" (dar a probar una porción de premium por comportamiento, no por tiempo), con buen precedente de conversión (RevenueCat: 2-3× mejor que freemium puro) y sin bandera ética en la literatura revisada.
- Riesgo real y sí documentado (Barasch & Silverman, *Journal of Consumer Research* 49(6), 2023): **cualquier racha**, con o sin premio, puede volverse un objetivo desconectado del entrenamiento real (la gente entrena solo por no romper el registro, o abandona del todo cuando la racha se rompe). GymTracker ya mitiga esto parcialmente con la racha con protección/gracia decidida en `plan-features.md` — el sistema de hitos debe construirse sobre esa misma base, nunca sobre racha diaria cruda.

**Conclusión: construirla, con las guardarraíles del consenso de los 5 roles** (ver tabla completa y reglas en `plan-features.md`, sección "Sistema de recompensas por hitos").

### Por qué la cuota de IA gratis NO es el premio por defecto

Marketing y el científico llegan a la misma conclusión por caminos distintos: el usuario que alcanza rachas largas es, según los propios datos ya citados en `investigacion-mercado.md` (JMIR mHealth 2026: motivación autónoma predice retención), exactamente el segmento con mayor probabilidad de convertir a Pro. Regalarle unidades de la cuota que existe específicamente para convertirlo es cannibalización, no crecimiento — especialmente porque el contador de cuota es, según la sección 2 de este roadmap, el único gatillo real del paywall. Por eso la cuota de IA como premio queda reservada solo al tramo **intermedio** de compromiso (cuando el usuario recién está decidiendo si el hábito le sirve, el punto de mayor apalancamiento del mecanismo de "reverse trial"), nunca al avanzado.

### Implementación técnica — sin romper el diseño anti-fraude de la sección 3

El desarrollador encontró dos riesgos técnicos concretos si esto se construye de forma ingenua:

1. **No existe todavía nada de lo que esta feature necesita como base**: ni el contador de cuota (`aiUsageCount`, sección 3) ni la detección de PR están implementados hoy. Esta feature tiene una **dependencia dura, no paralela**, de la Fase D del roadmap.
2. **Otorgar un crédito es más fácil de falsear que consumir uno.** Verificar "el usuario realmente entrenó 7 días seguidos" de forma inatacable requeriría validación server-side (Cloud Function), y la sección 3 ya estableció conscientemente no construir un backend propio sin evidencia previa de abuso. Se extiende ese mismo criterio aquí, no se inventa un estándar de seguridad más alto para esta feature del que ya se aceptó para la cuota base.

**Diseño recomendado:**
- Campo **separado** `bonusAiCredits` en `users/{uid}` — nunca mezclado con `aiUsageCount`, para no romper la comunicación de cuota ya diseñada ("2 de 5 análisis gratis este mes").
- Cada hito se otorga vía un documento `create`-only e idempotente (`milestone_grants/{uid}_{milestoneKey}`) — evita pagar el mismo hito dos veces (reinstalación, reintento tras error de red, doble dispositivo).
- Regla de Firestore: la escritura de `bonusAiCredits` debe ser exactamente `+N` fijo (N conocido de antemano por hito, no un número arbitrario enviado por el cliente) y atada a la creación de ese documento específico, en el mismo batch.
- **El consumo del bono debe vivir dentro de la misma `runTransaction` que ya gobierna `aiUsageCount`** (sección 3) — nunca como un chequeo separado antes/después, o se reabre exactamente la ventana de carrera (TOCTOU) que esa transacción atómica existe para prevenir. Orden de consumo: bonus primero, cuota mensual después (mismo riesgo de fraude en cualquier orden, pero consumir el bono primero hace que el usuario perciba que su premio se usó — si no, el loop de gamificación pierde sentido).
- **Cubrir los mismos 4 puntos de llamada a Gemini** que la sección 3 ya identificó (nutrición foto/texto, análisis de rutina, insight de progreso) — un bono que solo aplique a nutrición se evade usando los otros tres.
- Default seguro: `bonusAiCredits` ausente = 0, nunca error ni bloqueo — misma regla no negociable que rige `aiUsageCount`.
- Detección de racha: reutilizar `DashboardViewModel.computeStreak()` (líneas 246-268), que ya implementa la lógica correcta (racha puede empezar hoy o ayer); si se quieren hitos de más de 28 días hay que ampliar la ventana de consulta en ese punto.
- Detección de PR y de volumen por grupo muscular: requiere el documento agregado por usuario mencionado en la sección 12 (no recalcular sobre todo el historial en cada carga — insuficiente para otorgar una recompensa una sola vez de forma confiable).

**Esfuerzo: 5-7 días sobre la Fase D ya construida (9-12 días combinados si se cuenta desde cero, incluyendo D).**

### Riesgo explícito a no ignorar

Implementar el crédito bonus como un `increment(1)` suelto desde el cliente, verificado en un `if` aparte antes o después de la lógica de cuota mensual (en vez de dentro de la misma transacción), reabre la misma clase de hueco que el hallazgo #4 de la sección 0 ya encontró para los 4 puntos de llamada a Gemini — aquí aplicado a "cuota mensual" vs. "crédito bonus" en lugar de "nutrición" vs. "las otras 3 llamadas".

---

## 14. Fotos de progreso físico con captura guiada + análisis IA (feature nueva, 2026-07-30 — analizada por 5 roles)

Idea del usuario: el clásico "antes/después" de progreso físico, pero con captura **guiada** mediante un overlay de contorno (como las apps de verificación de identidad al tomar selfie) para mantener pose/ángulo/distancia consistentes, y un análisis de progreso por IA sobre esas fotos. Propuesta originalmente como feature de pago íntegra, vendida como diferenciador de IA. Ver síntesis y reglas no negociables en `plan-features.md`, sección "Fotos de progreso físico con captura guiada + análisis IA".

### Por qué "polémica" también tenía razón aquí, y en qué se parece y difiere del caso de las recompensas (sección 13)

Igual que con el sistema de hitos, el veredicto no es "no construir" sino "construir distinto de lo propuesto". La diferencia: en recompensas el riesgo era de mecánica de refuerzo (loot-box vs. hito determinista); aquí el riesgo es de **contenido** — la naturaleza de lo que se le pide al usuario (fotografiar su propio cuerpo con frecuencia y comparar el resultado) tiene precedente clínico directo. El personal-trainer-expert lo nombra explícitamente: pedirle a un cliente real que **deje** de tomarse fotos tan seguido es una intervención común en coaching cuando la conducta se vuelve compulsiva — construir un flujo de producto pulido que institucionaliza exactamente esa conducta va en la dirección contraria a la práctica real.

### Validez científica de lo que la IA puede afirmar

El research-scientist encontró evidencia más matizada de lo esperado: sí existe un estudio serio (npj Digital Medicine 2025, 1.273 adultos, CCC≥0.96 vs. DEXA) de visión por computadora estimando % de grasa corporal desde fotos 2D con buena precisión — pero bajo protocolo clínico rígido (posicionamiento estandarizado, transversal en un solo punto del tiempo) y con un sistema de visión dedicado, no un LLM multimodal genérico. No existe (ni por analogía razonable, dado el 65-70% de error ya medido en Gemini con fotos de comida) ninguna base para asumir que Gemini pueda replicar esa precisión con fotos caseras variables, y menos aún para *detectar cambio* entre dos fotos en semanas — que es una pregunta distinta a "estimar % de grasa en un instante", y no está validada en ningún estudio encontrado.

Confusores fisiológicos reales que pueden simular o esconder progreso en una comparación fotográfica: retención de agua premenstrual (hasta 1-2kg), recarga de glucógeno (~3g de agua por gramo de glucógeno almacenado), pump muscular post-entreno (vasodilatación/hiperemia), bronceado (técnica deliberada en fisicoculturismo de competencia para exagerar definición), y dirección de la luz (luz lateral dura exagera separación muscular, luz frontal plana la aplana). Ninguno de estos se resuelve solo estandarizando pose/ángulo con el overlay — controla geometría, no fisiología del momento.

### Riesgo psicológico — evidencia y su límite

El Body Checking Questionnaire (Reas, Whisenhunt, Netemeyer & Williamson, 2002; validado 2006 en población con trastorno por atracón) es la medida clínica estándar de conductas de auto-chequeo corporal, e incluye explícitamente "tomar fotos de progreso y sobreanalizarlas" como ítem de riesgo. Un meta-análisis 2024-2025 (83 estudios, 55.440 participantes) encuentra correlación entre comparación de apariencia e insatisfacción corporal (r=.454, IC95% 0.409–0.498) y síntomas de trastorno alimentario (r=.36, IC95% 0.28–0.43) — sobre comparación social en general, no autocomparación fotográfica personal específicamente, pero el mecanismo psicológico (comparación repetida de apariencia propia) es el mismo tipo de proceso.

**Límite honesto que el científico marcó explícitamente:** no existe un RCT que compare directamente "comparar cada semana" vs. "cada 2-4 semanas" vs. "cada mes" como variable manipulada midiendo imagen corporal como desenlace. La recomendación de 2-4 semanas del entrenador se sostiene por inferencia razonada de dos líneas de evidencia independientes (ruido fisiológico que tarda 1-2 semanas en resolverse + literatura de body-checking que trata la *alta frecuencia* como marcador de riesgo, no un umbral exacto), no por una cita directa. Dado eso, el diseño correcto no es solo recomendarlo en copy sino **imponerlo estructuralmente** (deshabilitar la opción de comparar antes de que pase el intervalo mínimo) — más defendible que confiar en la autorregulación del usuario, exactamente el patrón que la literatura de body-checking documenta que falla.

### Diseño de producto y privacidad

El product-design-expert coincide con el split de monetización (foto gratis, análisis IA Pro) y agrega detalle de implementación:

- **Overlay neutro, no una silueta idealizada** — solo marco de posición de pies/coronilla, sin forma corporal sugerida (evita que el propio overlay sea ya un comparador de cuerpo antes de la primera foto).
- **Ghost overlay de la foto anterior** superpuesto semitransparente sobre el visor en vivo desde la 2ª captura en adelante — reduce la carga de "recordar cómo me paré la vez pasada" a un problema de encaje visual.
- **3 poses**: frontal, un perfil (no ambos), espalda — no más, cada pose adicional es fricción y una foto sensible más que gestionar.
- **Privacidad en 3 capas de consentimiento separadas**: (1) activar captura/almacenamiento local, (2) respaldo en nube si se ofrece a futuro (opt-in explícito, nunca agrupado en términos generales), (3) enviar a Gemini para análisis — este tercero es no negociable e independiente de los otros dos, con pantalla propia explicando qué pasa con la foto.
- **Fotos solo en almacenamiento local cifrado de la app** (no en galería del sistema, para que no aparezcan en backups automáticos de terceros) — más estricto que el estándar ya fijado para "compartir sesión" (sección 12), justificado porque ahí la foto es algo que el usuario **elige exponer**; aquí es privada por diseño.
- **Bloqueo del checkbox de TCA debe cubrir la pantalla completa** (no solo el análisis), con reversión solo vía soporte humano — un toggle de auto-reversión en configuración sería decorativo, no real.
- **Nunca en onboarding.** Primera mención discreta en `BodyMetricsScreen` tras la primera medida numérica registrada; primera captura ofrecida en la 2ª visita; paywall del análisis solo cuando existen 2 fotos con 4+ semanas reales de diferencia.

### Marketing y posicionamiento

El marketing-expert verificó el panorama competitivo 2026 (no cubierto en `investigacion-mercado.md`): Strong/Hevy/Fitbod/MacroFactor tratan las fotos de progreso como adjunto secundario sin overlay ni IA — commodity de bajo esfuerzo, no vale cobrarlo. Pero existen apps dedicadas (GainFrame, Namatan AI, Silhou AI) que sí dan overlay guiado **y** un "% de grasa corporal" o "puntaje de físico" inventado — precisión falsa vendida como feature, el mismo error ya vetado para el escáner de comida. La restricción ética de este proyecto (nunca cifra) no es una desventaja frente a esas apps — es el ángulo de venta explícito ("no te damos un score inventado").

**Recomendaciones de marketing adoptadas como diseño final:**

- **Nombre: "Foto Ancla"** — nunca "antes/después" ni "transformación" (coherente con el veto ya existente en la sección 9). Copy de ficha: *"Tu foto marca el momento. Tus entrenamientos y tu peso cuentan la historia."* Elegido tras una segunda ronda de naming (la propuesta inicial, "Diario visual de progreso", se descartó por falta de gancho comercial) sobre 7 opciones evaluadas: Foto Ancla, Testigo de Progreso, Punto Fijo, Cronofoto, Sin Filtro, Encuadre Constante, Bitácora Corporal. "Foto Ancla" gana porque es simultáneamente nombre y explicación del mecanismo (el ancla es un punto de referencia fijo, no un veredicto), y es ownable en ASO frente a competidores que usan lenguaje de "score"/"AI body scan". Respaldo si testing con usuarios lo encuentra demasiado abstracto: "Testigo de Progreso" (más calidez emocional, menos riesgo de no entenderse a la primera lectura).
- El comentario de la IA debe anclarse a **datos objetivos ya registrados** (volumen por grupo muscular, adherencia, tendencia de peso con promedio móvil) usando la foto solo como ancla cronológica — nunca interpretación visual libre del cuerpo. Esto reduce riesgo de marca y el riesgo de que un modelo con error ya documentado (Fridolfsson et al.) diga algo torpe sobre el cuerpo de alguien.
- **No incluir en las 3 capturas hero de Play Store** (serie en dos toques / plato chileno / dashboard de correlación) — alta sensibilidad, bajo poder de conversión genérico en una ficha pública.
- **Prioridad P2**, no P0/P1 — no ataca ninguno de los dolores verificados que sostienen la campaña actual. Nueva **Fase K**, después de Fase D (cuota) y preferiblemente Fase F (dashboard de correlación, si se reutiliza su infraestructura de tendencias), lanzada primero en beta cerrada con el mismo pool de testers de la Fase 0 para validar tono del comentario IA con usuarios reales chilenos antes de abrir — nunca como bloqueante ni parte del lanzamiento inicial.

### Factibilidad técnica

El android-developer-expert confirmó por grep que el proyecto **no tiene CameraX** hoy — el flujo actual (`NutritionScreen.kt` líneas 151-168, 289-299) usa `TakePicturePreview()`, un intent al sistema sin preview en vivo embebido. Introducir CameraX es la mayor pieza de esfuerzo real de esta feature, no una extensión menor del patrón existente.

- **Overlay estático recomendado sobre ML Kit Pose Detection en tiempo real para la v1** — mismo resultado práctico (el usuario se alinea a ojo, como hacen la mayoría de apps KYC en su versión simple), muchísimo menor esfuerzo y superficie de bugs. Pose detection en tiempo real (33 landmarks, tolerancias, fallback en mala luz) solo se justifica si el overlay estático demuestra ser insuficiente en producción — no antes.
- **Prerequisito compartido con la sección 12**: `FileProvider` no existe en el manifest — conviene construirlo una sola vez y que ambas features lo reutilicen.
- **Compresión de imagen antes de enviar a Gemini** — el pipeline actual de nutrición no la necesita (el thumbnail de `TakePicturePreview()` ya es chico); fotos corporales de calidad suficiente para comparación visual son mucho más pesadas y sin compresión el costo/payload por llamada se dispara.
- **Contador de cuota separado** (`progressPhotoAnalysisCount` + `lastAnalysisAt`) del resto de las 4 llamadas a Gemini ya identificadas en la sección 3 — mezclarlo rompería la comunicación de cuota ya diseñada, y el patrón de uso (gate de 2-4 semanas) es distinto al mensual. El gate de frecuencia se implementa con el mismo patrón de `runTransaction` que ya gobierna `aiUsageCount`: el cliente puede leer `lastAnalysisAt` pero no escribirlo directamente. Riesgo residual aceptado (mismo criterio que sección 3): un APK decompilado podría evadir el gate; no justifica backend propio sin evidencia de abuso real.
- **Privacidad de datos ante terceros**: enviar fotos corporales a Gemini es cualitativamente distinto a una foto de comida — requiere aviso específico y explícito la primera vez que se usa el análisis, verificando la política real de retención de la API antes de prometer que las fotos "no se almacenan".

**Estimación de esfuerzo:**

| Ítem | Esfuerzo |
|---|---|
| (a) Captura guiada con overlay estático + almacenamiento local + `FileProvider` | 4-6 días |
| (b) ML Kit Pose Detection en tiempo real (solo si (a) resulta insuficiente) | +5-8 días adicionales sobre (a) |
| (c) Pipeline de análisis IA con gate de frecuencia + contador separado + consentimiento | 3-5 días |
| **Total v1 recomendada (a + c, sin pose detection)** | **7-11 días** |
| **Total con pose detection en tiempo real** | 16-25 días |

**Orden recomendado dentro de la feature:** construir (a) primero — no depende de nada del roadmap de monetización, tiene valor standalone incluso gratis — y (c) solo una vez que exista el patrón de cuota de la Fase D **y** el campo de exclusión de TCA del onboarding (sección 4, pantalla 6) esté implementado y legible, no solo planeado.

### Dependencias en la secuencia de fases (sección 10)

Esta feature (Fase K, nueva) depende de:
- **Fase D (contador de cuota)** — dependencia dura para el análisis IA, igual que la Fase J (recompensas).
- **El campo de exclusión de TCA del onboarding** (Fase B) debe existir y ser legible antes de habilitar el análisis IA — sin esto no hay forma de excluir al segmento que el entrenador y el científico marcaron como de mayor riesgo.
- Preferiblemente **Fase F (dashboard de correlación)**, si se adopta la recomendación de anclar el comentario de la IA a tendencias de entrenamiento/nutrición ya calculadas ahí, en vez de análisis visual directo del cuerpo.
- La captura guiada (parte a) **no depende de billing** y puede construirse en paralelo a C/D como quick win visible, igual que ya se hace con la Fase I (compartir sesión).

---

## 15. Auditoría técnica de UI, funcionalidades y arquitectura (2026-07-30)

A petición del usuario, el android-developer-expert hizo una auditoría completa del código real del proyecto (no un análisis genérico) sobre tres ejes: UI/Compose, gaps de funcionalidad frente al estándar de la categoría, y arquitectura. Metodología: revisión de `data/repository/` (7 repos), `ui/screens/nutrition/`, `ActiveSessionViewModel.kt`, `NavGraph.kt` + `SessionHolder`, los 12 ViewModels del proyecto, `ui/components/`, manifest, `build.gradle.kts`, `libs.versions.toml`, y las carpetas `test`/`androidTest`.

### UI/UX (Compose)

**Importante:**
- **Objetivo táctil por debajo del mínimo de accesibilidad**: el botón de cerrar sesión en `DashboardScreen.kt:105-120` es un `Box` de 34dp con ícono de 17dp dentro de un `clickable` — el mínimo de Material es 48dp. Un `IconButton` estándar lo resuelve gratis sin tocar el diseño visual. *Esfuerzo: 1-2h.*
- **~65% de íconos sin `contentDescription` significativa para TalkBack**: de 74 usos de `contentDescription =` en `ui/screens/`, 48 son `null` explícito, sin criterio documentado de cuándo es correcto. *Esfuerzo: 0.5-1 día de pasada real con TalkBack.*
- **Cinco patrones distintos de estado de UI, sin uno consistente**: `AuthUiState`, `ImportState`, `RoutineAnalysisState`, `ScanState`, `HealthUiState`, `InsightState` son sealed interfaces bien hechas, pero `DashboardViewModel`, `RoutinesViewModel`, `RoutineDetailViewModel`, `WorkoutHistoryViewModel` y `BodyMetricsViewModel` usan solo un `_isLoading: StateFlow<Boolean>` suelto **sin campo de error** — si el `Flow` de Firestore emite un error, el spinner queda pegado indefinidamente sin nada que mostrar (mismo hallazgo que 3.2 de arquitectura, visto desde el otro ángulo). *Esfuerzo: crear `sealed interface UiState<T> { Loading, Success, Error }` reutilizable y migrar las 5 pantallas — 1.5-2 días.*

**Mejora:**
- `LazyColumn`/`LazyRow` sin `key` en `ExercisePickerBottomSheet.kt:200`, `RoutineDetailScreen.kt:235`, `BodyMetricsScreen.kt:956`, `SessionSummaryScreen.kt:285` (en contraste, `RoutinesScreen.kt`/`WorkoutHistoryScreen.kt` sí lo hacen bien) — riesgo de que el ítem equivocado anime/recomponga al borrar/reordenar. *Esfuerzo: 2-3h.*
- Sin `WindowSizeClass` para tablets/pantallas grandes — baja prioridad para una app de gimnasio, pero Google Play ya penaliza la ausencia total de tratamiento adaptativo. **No recomendado para ahora**, solo queda en el radar.
- `NutritionScreen.kt` (1322 líneas) y `ActiveSessionScreen.kt` (1111 líneas) son "god composables" — dificultan auditar recomposición selectiva aunque no hay evidencia de recomposición desbocada hoy. *Esfuerzo: 1-2 días por pantalla si se aborda, riesgo medio sin tests de UI.*

**Lo que está bien:** el design system (`GlassComponents.kt`, `SectionHeader.kt`, `AppBottomBar.kt`) se reutiliza consistentemente, con disciplina explícita de "alias de tokens locales sobre el theme central" (comentada en `DashboardScreen.kt:58-74`) para evitar que las paletas diverjan.

### Funcionalidades (gaps de categoría)

**Crítico:**
- **Cero tests automatizados reales**: `ExampleUnitTest.kt`/`ExampleInstrumentedTest.kt` son los templates por defecto de Android Studio sin modificar, a pesar de que la arquitectura ya permite testear (inyección por constructor). Mayor riesgo de regresión silenciosa del proyecto — hay lógica no trivial sin cubrir (cálculo de calorías MET, parseo de JSON de Gemini, cálculo de racha/streak). *Esfuerzo: 2-3 días para 10-15 tests unitarios de lógica pura (mayor retorno por hora de todo el informe), +3-4 días para tests de ViewModel completos.*
- **Sin crash reporting en producción**: `libs.versions.toml` solo trae `firebase-analytics-ktx`, no `firebase-crashlytics`. Si `finishSession()` o `loadDashboardData()` fallan en producción, nadie se entera. *Esfuerzo: 2-3h — la mejora de mayor relación impacto/esfuerzo de todo el informe.*

**Importante:**
- **Riesgo real (no solo teórico) de crash al finalizar sesión**: `ActiveSessionViewModel.kt:482-488`, `finishSession()` llama `workoutRepository.saveWorkoutSession()` sin `try/catch` ni `runCatching`, y `WorkoutRepository` tampoco captura. Firestore offline absorbe la mayoría de fallos de red, pero un `PERMISSION_DENIED` u otro error no relacionado a red se propaga sin manejar — justo en el momento de guardar el entrenamiento completo. El borrador en SharedPreferences no se pierde (porque `clearDraft` nunca corre si falla), pero el usuario ve un crash sin explicación. *Esfuerzo: 3-4h.*
- **Mismo patrón replicado en `RoutinesViewModel`**: `addRoutine`/`updateRoutine`/`deleteRoutine` (líneas 104-119) sin `runCatching`, mientras que `importRoutine` y `analyzeWeeklyPlan` **en el mismo archivo** sí lo usan correctamente — el patrón ya existe en el proyecto, solo falta aplicarlo consistentemente. *Esfuerzo: 2-3h.*
- **Consulta de nutrición semanal descarga todo el historial del usuario**: `NutritionRepository.getLogsForPeriod` (líneas 65-80) trae todos los documentos y filtra por `dateKey` **en memoria** en vez de usar `.whereGreaterThanOrEqualTo`/`.whereLessThanOrEqualTo` en el query (el campo ya es un string ordenable `yyyyMMdd`). A los 6-12 meses de uso esto se nota en lecturas de Firestore y latencia. *Esfuerzo: 1-2h + crear índice compuesto (`userId`+`dateKey`) antes de desplegar.*
- **`RoutinesViewModel.exerciseCounts` abre un listener en tiempo real por rutina solo para contar** (líneas 61-73) — con 5-10 rutinas son 5-10 listeners activos simultáneos cuando ya existe en el mismo archivo una variante de lectura única (`getExercisesByRoutineOnce`) que resolvería lo mismo con mucho menos costo/batería. *Esfuerzo: 2-3h.*
- **Sin ofuscación/shrinking en release**: `isMinifyEnabled = false`, `proguard-rules.pro` vacío, sin `signingConfig` en Gradle (firma manual, imposible de automatizar en CI/CD). *Esfuerzo: 0.5-1 día + ronda de pruebas manuales completas (R8 puede romper `toObject()` de Firestore si no se excluyen los modelos de dominio).*

**Mejora:**
- `google-services.json` commiteado (normal en Android, no es secreto criptográfico) — combinado con la ausencia de Firebase App Check (ya identificada como pendiente en la sección 3 de este roadmap), la config queda expuesta a quien decompile el APK sin ese control activo. Confirma desde el lado técnico por qué no conviene postergar App Check.
- Sin retry/backoff visible para el usuario en llamadas de red — `NutritionViewModel` ya tiene mensajes de error amigables (`friendlyError`) pero sin botón "Reintentar". *Esfuerzo: 0.5 día por pantalla.*

**Lo que está bien:** el patrón de `NutritionViewModel` (`runCatching` + `ScanState` sealed + `friendlyError()` en español) es la práctica correcta y debería ser el molde para el resto de la app.

### Arquitectura

**Importante:**
- **`SessionHolder` (singleton mutable global) es frágil, más allá de la muerte de proceso ya mitigada**: `NavGraph.kt:62-65` usa un `object` con `var selectedSession: WorkoutSession?` para pasar datos a `SessionSummaryScreen`/`SessionDetailScreen`. Riesgo de condición de carrera si el usuario navega rápido entre dos sesiones del historial (doble tap) — `selectedSession` puede pisarse y mostrar la sesión equivocada sin ningún error visible. **Alternativa recomendada, más simple que "arreglarlo bien":** pasar solo `sessionId` por argumento de navegación (mismo patrón ya usado con `routineId`) y que cada pantalla cargue sus datos vía `getSessionById`/`getSetsBySession` (esta última ya existe) — sin objeto global, sin condición de carrera, sin `Parcelable` custom. *Esfuerzo: 1-1.5 días, riesgo medio-bajo (toca dos pantallas de uso frecuente).*
- **Manejo de errores inconsistente en toda la app** (mismo hallazgo de UI 1.3, visto desde arquitectura): coexisten tres estrategias sin convención documentada — repos que tragan el error y devuelven vacío/null (`DashboardRepository`), repos que no capturan nada y dejan subir la excepción sin control (`RoutineRepository`, `WorkoutRepository`), y ViewModels que sí capturan con `runCatching` + estado de error tipado (`NutritionViewModel`, partes de `RoutinesViewModel`, `OnboardingViewModel` — el patrón correcto, aplicado a la carta). *Esfuerzo: 0.5 día para documentar la convención ("los repos lanzan, los ViewModels capturan con `runCatching` y publican error tipado") + 2-3 días para aplicarla de forma pareja.*
- **Testabilidad parcial**: los ViewModels ya reciben repos por constructor (inyección manual, correcta para el tamaño actual), pero los repos son clases concretas sin interfaz de por medio, acopladas directo a `FirebaseFirestore` — testear un ViewModel hoy requeriría el Firestore Emulator Suite (no configurado) o mockear clases finales de Kotlin (MockK/Mockito no están en el proyecto). Es la razón real detrás del hallazgo de "cero tests": falta la infraestructura mínima antes que los tests en sí. *Esfuerzo: 0.5 día de setup (`kotlinx-coroutines-test` + MockK) antes de que los tests de la sección de funcionalidades tengan sentido.*

**Mejora / decisiones correctas a no tocar todavía:**
- **Sin Hilt/Koin** — la inyección manual por constructor ya es válida y correcta para ~12 ViewModels/7 repos; introducir Hilt ahora sería sobre-ingeniería. Reconsiderar solo si el proyecto duplica su tamaño de pantallas/ViewModels o necesita estado compartido real entre ellos.
- **Modularización** — un solo módulo `app` con paquetes por capa es lo correcto a este tamaño (~30-40 archivos Kotlin relevantes); no traería beneficio real hoy.
- **Modelos de dominio duplican el rol de DTO de Firestore** (sin capa de mapeo intermedia) — trade-off consciente y aceptable mientras el esquema de Firestore no cambie seguido; reconsiderar solo si empiezan las migraciones de esquema frecuentes.
- **Versiones de dependencias potencialmente desalineadas**: AGP 9.0.1 (muy reciente) junto a Compose BOM 2024.09.00 (~1 año de antigüedad relativa). Sin incompatibilidad documentada, pero vale una pasada de actualización antes de la próxima feature grande. *Esfuerzo: 2-3h + smoke test manual.*

### Tabla priorizada (para ejecutar)

| # | Hallazgo | Esfuerzo | Dependencia |
|---|---|---|---|
| 1 | Agregar Firebase Crashlytics | 2-3h | Ninguna |
| 2 | `runCatching` en `finishSession()` y en `RoutinesViewModel` (add/update/delete) | 1 día | Ninguna |
| 3 | Filtro server-side en `getLogsForPeriod` + índice compuesto Firestore | 1-2h + índice | Ninguna |
| 4 | Objetivo táctil del botón de cerrar sesión (34dp → 48dp, usar `IconButton`) | 1-2h | Ninguna |
| 5 | `key` en las 4 `LazyColumn`/`LazyRow` que faltan | 2-3h | Ninguna |
| 6 | `exerciseCounts` con listener por rutina → usar `getExercisesByRoutineOnce` ya existente | 2-3h | Ninguna |
| 7 | Activar `isMinifyEnabled` + reglas ProGuard para release | 0.5-1 día | Ninguna, pero requiere ronda de pruebas manuales completas |
| 8 | `sealed interface UiState<T>` genérico + migrar las 5 pantallas con solo `isLoading` | 1.5-2 días | Ninguna |
| 9 | Reemplazar `SessionHolder` por navegación con `sessionId` | 1-1.5 días | Ninguna |
| 10 | Setup MockK/coroutines-test + primeros 10-15 tests unitarios de lógica pura | 3-4 días | Ninguna |
| 11 | Documentar convención de manejo de errores (repos lanzan, ViewModels capturan) | 0.5 día | Ninguna |
| 12 | Pasada real de accesibilidad con TalkBack | 0.5-1 día | Ninguna |

**No recomendado para ahora** (sería sobre-construcción para el tamaño/etapa actual): modularización, soporte de tablets, Hilt/Koin, separación DTO/dominio.

**Cómo encaja en la secuencia de fases (sección 10):** ítems 1-7 son quick wins sin dependencias — pueden absorberse dentro de la **Fase A** (correcciones, ya sin bloqueantes) o ejecutarse en paralelo a cualquier otra fase. Los ítems 8-9 (UI state genérico, `SessionHolder`) son refactors de riesgo medio-bajo, mejor antes de construir la Fase K (fotos de progreso, sección 14) dado que esa feature agrega más pantallas con estado de carga/error y navegación de fotos que se beneficiarían del patrón ya unificado. El ítem 10 (tests) es la única inversión de varios días — vale la pena adelantarla antes de que crezca más la superficie de código sin cobertura, especialmente antes de construir lógica nueva no trivial (Fase G, motor de progresión RIR).

---

## 16. Rediseño de la sección Rutinas — plan de ejecución (2026-07-30)

Síntesis ejecutable del consenso de `personal-trainer-expert`, `product-design-expert` y `marketing-expert`. **El detalle completo (modelo de datos campo por campo, catálogo de programas, taxonomía de ejercicios, copy, disclaimers, métricas) vive en [rediseno-rutinas.md](./rediseno-rutinas.md)** — esta sección es solo el plan de trabajo y las decisiones de tier ya cerradas.

### 16.1 El problema, en una frase

Hoy la app **no tiene rutinas: tiene listas de ejercicios con un párrafo adjunto.** El rango de reps ("4 × 10–12") vive dentro del texto libre de `Exercise.notes`, así que `RoutineDetailScreen.kt:477` solo puede renderizar `"${exercise.targetSets}×"` — el usuario ve **"4×"** y ahí termina. Cuatro por qué.

Y la pantalla no ofrece ningún camino para quien no sabe qué poner: `AddRoutineDialog` pide 4 campos de metadatos y **cero ejercicios**, exigiendo declarar "Grupos musculares, separados por coma" antes de haber elegido un solo ejercicio. La biblioteca de 64 ejercicios curados existe pero está enterrada como `ModalBottomSheet` dentro de una rutina ya creada.

### 16.2 Decisiones de tier cerradas para esta sección

Tomadas con la premisa de §0.0 (pre-lanzamiento, sin usuarios, matriz completamente abierta):

| Decisión | Resuelto |
|---|---|
| ¿Cobrar por editar una prediseñada? | **No.** 0 de 8 competidores lo cobran; Lyfta —la app de referencia— la regala |
| Cap de rutinas propias | **20, techo anti-abuso.** Ilimitadas en Pro. No es palanca de conversión y no se comunica como tal. El número evita chocar con la agrupación por `plan` (2 planes × 5 días = 10 ya tocaría un cap de 10) |
| Cap de programas del catálogo | **2 activos simultáneamente**, ilimitados en Pro. Acota el costo de escritura real: copiar un programa escribe ~45 documentos de una vez |
| `analyzeWeeklyPlan` | **Pasa a la cuota mensual de IA (§3)** como las otras 3 llamadas a Gemini. Deja de ser la excepción gratuita |
| Auditoría estructural | **Pro e ilimitada.** Es determinista y local: no cuesta tokens servirla, así que el margen no se erosiona con el uso |
| Historial | **Nunca se borra ni se oculta.** El límite de tier es la **ventana de análisis** (gráficos de 12 meses gratis / histórico completo en Pro), no el dato |

### 16.3 Costo de base de datos: dónde está realmente

Corrección a una intuición razonable pero equivocada: **capear rutinas no ahorra base de datos.** Una rutina es un documento de ~400 bytes; la diferencia entre 10 y 30 rutinas por usuario es ~8 KB.

Almacenar historial tampoco es el problema. Con 4 sesiones/semana durante 3 años: ~620 sesiones + ~13.000 `set_records` ≈ **10-15 MB por usuario con índices**. A $0,18/GiB/mes, **1000 usuarios con 3 años de historia cuestan menos de US$3/mes**.

**El costo está en las lecturas, y escala con el largo del historial.** Un usuario con 620 sesiones cuesta 620 lecturas por apertura si el Dashboard lee todo: 1000 usuarios × 5 aperturas/día ≈ US$54/mes. Los dos focos concretos, ambos ya identificados en §15:

- `RoutinesViewModel.exerciseCounts` abre **un listener en tiempo real por rutina solo para contar** — con 10 rutinas son 10 listeners activos. `getExercisesByRoutineOnce` ya existe en el mismo archivo. *2-3h, ahorra órdenes de magnitud más que cualquier cap.*
- `NutritionRepository.getLogsForPeriod` descarga todo el historial y filtra en memoria.

**Mitigación estructural: rollups mensuales.** Al cerrar cada mes, un documento agregado por usuario con volumen por grupo muscular, PRs y adherencia. Los gráficos leen 36 documentos en vez de 13.000, y el mismo agregado es el que necesitan la auditoría estructural (§16.4 paso 5), el dashboard de correlación (§5) y la detección de PR (§12).

### 16.4 Plan de ejecución

| # | Qué | Esfuerzo | Depende de |
|---|---|---|---|
| **0** | Bug `daysOfWeek`: `RoutinesViewModel.addRoutine` no lo escribe nunca y ningún diálogo tiene selector de días → toda rutina creada a mano queda fuera del Dashboard, sin badge "HOY" y al fondo de la lista | 0.5 día | Nada |
| **0b** | Quick wins de costo: `exerciseCounts` con `getExercisesByRoutineOnce` + `runCatching` en add/update/delete (§15 ítems 2 y 6) | 0.5 día | Nada |
| **1** | **Prescripción como dato**: `repMin`/`repMax`/`restSeconds`/`targetRir` (nullable) en `Exercise` y `CatalogExercise`, migración por regex desde `notes` sin destruirlo, y renderizado en `ActiveExerciseFocusCard` + `RoutineDetailScreen` ("Serie 2 de 4 · objetivo 10-12 reps · descansa 90 s"), con el timer de descanso tomando el valor prescrito | 2-3 días | Nada |
| **1b** | `isWarmup` en `SetRecord` + `isUnilateral` en `Exercise`/`CatalogExercise` | +0.5 día | Paso 1 |
| **2** | **Sub-tab "Explorar"** dentro de Rutinas (segmented control, **no** un 6º tab del bottom bar) + `exercise_library` navegable por grupo muscular + `exercise_detail` con "Agregar a una rutina" | 3-4 días | Nada |
| **2b** | Enriquecer `CatalogExercise` (`equipmentCategory`, `movementPattern`, `skillLevel`, `axialLoad`, `contraindicatedFor`, `substituteIds`) + subir de 64 a ~115 ejercicios + reemplazar los `mediaUrl` que hoy apuntan a **búsquedas** de YouTube | 3-5 días | Paso 2 |
| **3** | Colección global `program_templates/` + 6-9 programas curados + `program_detail` + "Usar este programa" (**copia**, nunca referencia) | 1-1.5 sem | Pasos 1 y 2b |
| **4** | Wizard "Arma mi plan" de 4 preguntas — **matching determinista, sin Gemini** — que devuelve exactamente 2 recomendaciones + reemplazo de la pantalla 7 del onboarding | 3-4 días | Paso 3 |
| **5** | Rollups mensuales + bloque "Cómo se ve tu semana" (conteo gratis) + auditoría estructural (1 hallazgo gratis, resto con candado) | 5-7 días | Pasos 1b, 3 y Fase C (billing) |
| **6** | Sustitución inteligente por equipamiento (1 gratis por rutina, contador visible) | 3-4 días | Paso 2b |
| **7** | Aplicar los caps de §16.2 + ventana de análisis de 12 meses | 2-3 días | Fase C (billing) |

**Total estimado: 5-7 semanas.** Los pasos 0 a 2b (≈1.5-2 semanas) **no dependen de billing** y entregan valor inmediato: el paso 1 por sí solo vuelve utilizables las 5 rutinas que ya existen, sin escribir un programa nuevo.

### 16.5 Qué cambia en la pantalla, concretamente

**Antes:** lista plana agrupada por `plan`, header con 4 acciones de cola larga (analizar, exportar, importar, "Nueva"), estado vacío de dos líneas sin CTA, y un diálogo de creación que pide taxonomía antes que contenido.

**Después:**
- Segmented control `Mis rutinas` / `Explorar`, con **"Mis rutinas" siempre por defecto y el estado NO persistido entre sesiones** — la app abre en lo tuyo, siempre.
- Cada rutina muestra su prescripción real, no `"4×"`.
- Estados vacíos diferenciados por población, con dos CTA del mismo peso: **[Crear mi rutina]** y **[Ver planes]** — el primero a la izquierda, porque es el eje del producto.
- Bloque "Cómo se ve tu semana" al pie de `RoutineDetail` con el conteo real por grupo muscular (solo si la rutina tiene ≥4 ejercicios).
- Biblioteca de ejercicios con pantalla propia, filtrable por equipamiento.

**Los 4 mecanismos que protegen el eje de personalización** (detalle en §4 del documento de rediseño): "Mis rutinas" siempre por defecto; los programas se copian, nunca se referencian; snackbar **"Ahora es tu rutina"** en la primera edición de una rutina que vino de plantilla; y ningún programa del catálogo aparece jamás en el Dashboard.

### 16.6 Encaje en la secuencia de fases (§10)

**Nueva Fase L**, después de la **Fase B** (onboarding extendido — el wizard del paso 4 reemplaza su pantalla 7) y **antes de la Fase G** (motor de progresión RIR: sin `repMin`/`repMax`/`targetRir` como datos no tiene sobre qué progresionar). Los pasos 0-2b pueden correr en paralelo a la Fase C; los pasos 5 y 7 dependen de billing.

---

## Contribuciones completas por rol

Las secciones anteriores son una síntesis. Los informes completos de cada agente (con más detalle, ejemplos de código y razonamiento extendido) quedan disponibles invocando de nuevo al agente correspondiente vía `.claude/agents/` — no se transcriben aquí en su totalidad para mantener este documento como referencia de acción, no como archivo de investigación.
