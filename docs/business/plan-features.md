# Plan de features para el éxito de GymTracker

> Derivado directamente de [investigacion-mercado.md](./investigacion-mercado.md). Cada feature está anclada a un hallazgo concreto, no a intuición. Este documento es el insumo base que revisan los 6 agentes expertos antes de producir el [roadmap](./roadmap.md).

## Cómo leer este plan

- **Tier**: `Gratis` / `Pro` / `Ambos` (varía según uso) — criterio: paga lo que cuesta dinero real (llamadas IA), no lo que ya es barato en Firestore.
- **Prioridad**: `P0` (bloqueante para monetizar bien) / `P1` (fuerte diferenciador) / `P2` (mejora, no bloqueante).
- **Por qué**: el hallazgo de la investigación que justifica la feature.

---

## P0 — Bloqueantes antes de cobrar un peso

| Feature | Tier | Por qué |
|---|---|---|
| Límite de uso mensual en nutrición IA (escaneo/consulta Gemini) con contador visible | Gratis (con tope) | Es lo único con costo marginal real hoy — el resto (rutinas, sesiones, medidas) es casi gratis en Firestore. Sección 01, "Qué poner detrás de paywall". |
| Flujo de cancelación en 1-2 toques dentro de la app | Ambos | 76% de apps de suscripción usan al menos un patrón oscuro; dificultar la cancelación es el más común (81%). Sección 02. |
| Recordatorio automático antes de cobrar (push/email, con días de anticipación) | Ambos | Mismo hallazgo FTC + la demanda colectiva contra Whoop por renovación opaca. Sección 01/02. |
| Ningún plan preseleccionado engañoso en el paywall | Ambos | Mismo estudio FTC — preselección de plan caro apareció en 22.5-38.3% de los casos analizados. |
| Prueba gratuita de 7-14 días con checkpoints activos (día 1 / 3 / 7) en vez de countdown genérico | Ambos | La estructura de la prueba predice conversión mejor que la duración (U. Washington + Recurly). Sección 02. |

## P1 — El diferenciador real

| Feature | Tier | Por qué |
|---|---|---|
| **Dashboard de correlación**: cruce visual entre volumen de entrenamiento, macros consumidos y cambio en medidas corporales a lo largo del tiempo | Pro | Es el núcleo del posicionamiento "todo en uno" — nadie más lo tiene resuelto todavía (Vora/Fitia/MacroFactor recién están armando el combo). Sección 01. |
| Mejora de reconocimiento de comida chilena/latinoamericana en el prompt de Gemini (nombres regionales: completo, palta, poroto, chaucha, etc.) | Gratis | Hueco medido y verificado — MyFitnessPal solo acierta 8/20 platos regionales, competidores peor. Es el ángulo más defendible para LatAm. Sección 03. |
| Onboarding que pregunta meta + "por qué" (salud, estética, rendimiento, disciplina) + etapa de disposición al cambio | — (flujo, no premium) | Self-Determination Theory + Modelo Transteórico — mensajes de reenganche deben usar el "por qué" declarado, no notificaciones genéricas. Sección 02. |
| Racha con protección/gracia (1 día libre por semana o pausa por descanso planificado), nunca punitiva | Gratis | Lally et al.: saltarse un día no arruina el hábito real; rachas con "freeze" retienen 48% más días que las punitivas. Sección 02. |
| Autonomía en el plan generado por IA: poder editar/ajustar la rutina y el menú sugerido, no solo aceptarlo | Ambos | SDT — autonomía es predictor empírico de adherencia (Stancu et al. 2022). Sección 02. |
| Feedback de progreso con datos concretos + mensaje de ánimo (no solo número frío) | Ambos | SDT — competencia percibida, mismo estudio. |
| Solicitud de reseña disparada solo tras un "momento de logro" (primera semana completa, PR, etc.), nunca al azar | — | Prueba social bien ejecutada sube conversión hasta 166%; pedir en el momento correcto es lo que la hace funcionar. Sección 02. |

## P2 — Mejoras que refuerzan la posición

| Feature | Tier | Por qué |
|---|---|---|
| Exportación de datos / backup en la nube | Pro | Estándar de la categoría (MyFitnessPal, Cronometer lo ofrecen); barato de construir sobre Firestore ya existente. |
| Función social ligera, pero **opt-in y apagable por defecto** | Pro (opcional) | SDT dice que "relatedness" ayuda a la adherencia, pero la investigación de dolores muestra que el feed de Hevy genera rechazo en un segmento real. No copiar el feed agresivo — ofrecerlo solo a quien lo pida. |
| Widget de progreso ampliado (ya existe el de nutrición) con datos de entrenamiento y medidas | Gratis | Reduce fricción de apertura de app — alineado con Fogg Behavior Model (bajar fricción = más acción). |
| Logging de sets en dos toques (auto-relleno del peso/reps anterior) | Gratis | Benchmark positivo citado repetidamente sobre Strong; fricción al registrar es queja documentada. Sección 03. |
| Página de "por qué cobramos esto" transparente en el paywall, explicando que la IA tiene costo real | Ambos | Refuerza el mensaje "lo que era gratis, sigue siendo gratis" y previene la reacción tipo MyFitnessPal. Sección 03. |

---

## Qué NO hacer (aprendido de los fracasos ajenos)

- **No paywallear una función que ya era gratis** una vez lanzada (caso MyFitnessPal, sección 03) — si algo empieza gratis, se queda gratis; los nuevos paywalls van solo sobre funciones nuevas.
  - **Aclaración (2026-07-30):** "empieza gratis" significa **gratis en v1.0**, no "funciona sin restricción en el repo hoy". La app está en desarrollo y sin usuarios: la matriz gratis/Pro está completamente abierta hasta el lanzamiento, momento en que se congela. Ver [roadmap.md §0.0](./roadmap.md).
- **No lanzar gamificación sin sostener el desarrollo detrás** (caso Fitocracy, sección 01) — si se agregan rachas/niveles, hay que mantener integraciones (Health Connect ya existe) y no dejar que se estanquen.
- **No copiar el feed social de Hevy tal cual** — una porción real de usuarios lo rechaza; si se construye, debe ser opcional.
- **No diseñar renovación automática con letra chica** (caso Whoop, sección 01) — términos claros y visibles, siempre.
- **No competir en gasto de ads** contra apps con presupuestos de decenas de millones (Lifesum) — la vía es loop orgánico (comunidad, referidos, credibilidad), no paid UA.

---

## Ideas nuevas del usuario (2026-07-30)

### Compartir sesión en redes sociales — P1, Gratis, CONFIRMADA

Al terminar una sesión (tras guardado exitoso en `SessionSummaryScreen`), ofrecer generar una tarjeta tipo historia (9:16) con foto del usuario (o plantilla sin foto) + stats de la sesión superpuestos (duración, racha, PRs, volumen con toggle de privacidad) + el texto/caption que agregue el usuario. Compartir vía Android Share Sheet nativo — nunca publicación directa ni credenciales de redes.

**Por qué:** ahorra un paso molesto que ya hacen los usuarios manualmente. Es el mecanismo de boca a boca que la sección 8 del roadmap identificaba como necesario dado que GymTracker no tiene feed social propio.

**Gratis, sin restricción** — no tiene costo marginal de IA.

**Diseño y factibilidad — detalle completo en `roadmap.md` sección 12.** Resumen: `rememberGraphicsLayer()` de Compose (ya disponible en el BOM del proyecto, sin librerías nuevas) captura la tarjeta a imagen; cámara/galería reutiliza el patrón ya existente en `NutritionScreen.kt`; requiere agregar `FileProvider` (no existe hoy) para el share; procesamiento 100% on-device, nunca sube la foto a Firestore/Storage, despoja metadatos EXIF. **Depende de construir detección de PR** (`SetRecord.isPersonalBest` existe en el modelo pero hoy nunca se escribe — hay que implementarla, y se comparte con la feature de recompensas). **Esfuerzo: 4-6 días** (3.5-5 si se lanza sin badge de PR en la tarjeta).

### Sistema de recompensas por hitos — P1, mixto (mayormente Gratis), CONFIRMADA CON GUARDARRAÍLES

Al alcanzar hitos de consistencia real (no solo "días de racha"), la app otorga una recompensa fija y anunciada de antemano — nunca aleatoria.

**Veredicto de los 5 agentes consultados (entrenador, diseño de producto, científico, marketing, desarrollador):** la instinto del usuario de que podía ser "polémica" tenía fundamento parcial, pero no por dar una recompensa — por el riesgo de replicar mecánicas de racha punitiva o de refuerzo aleatorio (loot-box). El científico distingue con evidencia (Barasch & Silverman, *Journal of Consumer Research* 2023) entre una racha que se vuelve un objetivo desconectado del entrenamiento real, y un sistema de hitos deterministas que en realidad es el patrón bien precedentado de "reverse trial" (probar una porción de Pro por comportamiento, no por tiempo) — sin bandera ética en la literatura, a diferencia de la recompensa aleatoria (esa sí, con evidencia real de daño y ya regulada como apuesta en algunos países).

**Reglas no negociables (consenso de los 5 roles):**

1. **Recompensa siempre determinista y visible de antemano** — el usuario ve el próximo hito y qué gana exactamente. Cero animación de cofre/ruleta, cero "sorpresa".
2. **Framing de ganancia, nunca de pérdida** ("desbloqueaste X", nunca "no pierdas tu racha o perderás X").
3. **Ningún hito premia racha diaria sin margen de descanso** — se mide consistencia en ventana (ej. "3 de las últimas 4 semanas"), nunca cadena cruda de días sin fallar. Esto es consistente con la racha con protección/gracia ya decidida en este mismo documento (Lally et al.).
4. **Ningún hito recompensa volumen/intensidad sin techo, ni RIR al fallo sostenido** — evita incentivar sobreentrenamiento.
5. **La cuota de IA gratis como premio NO es la recompensa por defecto.** Marketing y el científico coinciden, con datos distintos, en que regalarla al segmento más comprometido (rachas largas) es economía al revés: es exactamente el usuario con más probabilidad de pagar Pro. Concentrar el premio de "cuota IA extra" en el tramo **intermedio** (cuando el usuario recién decide si el hábito le sirve), no en avanzado.
6. **Para usuarios que ya son Pro, el mismo hito da un reconocimiento no monetario** (insignia/reporte), nunca "análisis extra" que ya tienen ilimitado.

**Tabla de hitos y premios por nivel** (síntesis del entrenador + guardarraíles del científico y marketing):

| Nivel | Hito | Por qué es señal real (no solo enganche) | Premio |
|---|---|---|---|
| Principiante | 3 de las últimas 4 semanas con ≥2 sesiones | Adherencia real (Lally), tolera vida real sin romperse | Insignia + mensaje de refuerzo — **no IA** (diluiría el mensaje "lo gratis sigue gratis" en la etapa donde el usuario aún no vivió suficiente valor) |
| Principiante | Respetar un día de descanso planificado 3 semanas seguidas | Refuerza que descansar es parte del plan, no una falla | Mensaje de refuerzo (el reconocimiento es el premio en sí) |
| Intermedio | Volumen objetivo alcanzado en 2+ grupos musculares durante 3 semanas seguidas | Señal de programación real (Pelland et al. 2025), reutiliza dato del dashboard de correlación | **1 análisis IA extra** (único punto donde se recomienda usar la cuota como premio — máximo apalancamiento de conversión) |
| Intermedio | PR con RIR ≥1 reportado (progreso con reserva, no al fallo) | Progreso sostenible, filtra contra empujar al fallo | Insignia + reporte exportable del PR |
| Avanzado | Ciclo de programa completo (4-6 semanas) incluyendo el deload programado | Periodización respetada, lo que un entrenador real celebra | Acceso anticipado a una feature Pro real (dashboard de correlación o motor RIR) — **no IA extra** |
| Avanzado | Aceptar una recomendación de deload tras 6+ semanas sin descarga | Recompensa la autorregulación correcta, contraincentivo directo al sobreentrenamiento | Insignia "entrenamiento inteligente" + reporte de mesociclo |

**Implementación técnica — detalle completo en `roadmap.md` sección 13.** Resumen: campo `bonusAiCredits` separado del contador mensual `aiUsageCount` (nunca mezclados), otorgado vía documento `create`-only e idempotente (`milestone_grants/{uid}_{milestoneKey}`) para evitar pagar el mismo hito dos veces, consumido dentro de la **misma transacción atómica** que ya gobierna la cuota mensual (sección 3 del roadmap) — nunca como chequeo separado, o se reabre la ventana de carrera que esa sección ya cerró. **Depende de la Fase D (contador de cuota) ya construida.** Esfuerzo: 5-7 días sobre D ya hecha (9-12 días combinados si se cuenta desde cero).

### Fotos de progreso físico con captura guiada + análisis IA — P2, mixto (Gratis+Pro), CONFIRMADA CON GUARDARRAÍLES ESTRICTOS

Idea del usuario: al estilo "antes/después" de toda la vida, pero con captura GUIADA (overlay de contorno, como las apps de verificación de identidad al tomar selfie) para que las fotos sean comparables en el tiempo, y un análisis de progreso por IA sobre esas fotos. Propuesta originalmente como feature de pago íntegra.

**Veredicto de los 5 agentes consultados (entrenador, producto, científico, marketing, desarrollador):** se construye, pero no como fue propuesta. Entrenador y científico coinciden, con evidencia independiente cada uno, en que esta feature tiene un riesgo real y de una categoría distinta a todo lo evaluado hasta ahora en este proyecto: institucionalizar la comparación fotográfica frecuente del propio cuerpo es la definición clínica de **"body checking"** (Body Checking Questionnaire, Reas et al. 2002/2006), conducta que los protocolos de tratamiento de TCA buscan *reducir*, no automatizar en un producto. El científico refuerza esto con evidencia de confusores fisiológicos reales (agua, glucógeno, pump muscular, ciclo hormonal, bronceado) que pueden hacer que una IA "vea" progreso donde no lo hay, y con un meta-análisis 2024-2025 (83 estudios, 55.440 participantes) que liga la comparación repetida de apariencia con insatisfacción corporal (r=.454) y síntomas de trastorno alimentario (r=.36). No hay un RCT que pruebe un umbral exacto de frecuencia seguro, pero la inferencia razonada de ambos roles es sólida.

**Reglas no negociables (consenso de los 5 roles):**

1. **Split de monetización**: captura guiada + almacenamiento del historial de fotos es **Gratis** (commodity barato de construir, ya resuelto gratis por casi toda la competencia directa — Strong/Hevy/Fitbod ni lo intentan bien, y paywallearlo repetiría el error de MyFitnessPal con una sensibilidad mayor). Solo el **análisis cualitativo por IA es Pro** (único costo marginal real), integrado al mismo contador de uso de IA y al Dashboard de correlación (sección 5 del roadmap) — no un paywall nuevo y aislado.
2. **La IA nunca da cifra, score o % de grasa corporal.** No existe validación de que un modelo multimodal genérico (Gemini) estime composición corporal de forma confiable — mismo patrón que el 65-70% de error ya medido en fotos de comida (Fridolfsson et al.), y los estudios que sí muestran buena precisión (npj Digital Medicine 2025, CCC≥0.96 vs. DEXA) usan visión dedicada bajo protocolo clínico, no fotos caseras con un LLM de propósito general. Refinamiento del análisis de marketing, adoptado como diseño final: el comentario de la IA describe **tendencias objetivas de entrenamiento/nutrición/medidas ya registradas** (volumen por grupo muscular, adherencia, promedio móvil de peso), usando la foto solo como ancla visual cronológica — nunca interpretación libre del cuerpo en la imagen. Esto reduce a la vez el riesgo de marca y el riesgo de que un modelo con error ya documentado diga algo torpe sobre el cuerpo de alguien.
3. **Poses relajadas únicamente** (frontal, un perfil, espalda — 3 en total, nunca flexionadas/posadas): el pump y el posado de competencia son técnicas conocidas para maquillar visualmente el físico, lo opuesto de un tracking honesto.
4. **Bloqueo estructural de frecuencia, no solo sugerido en copy**: el botón de analizar/comparar se deshabilita antes de 2-4 semanas desde el último análisis (gate técnico vía `lastAnalysisAt`, mismo patrón de `runTransaction` que ya gobierna la cuota de IA). La captura de fotos en sí no tiene límite — el límite aplica solo a pedir la comparación/análisis.
5. **Overlay de contorno neutro**, nunca una silueta con proporciones idealizadas — sería un comparador de cuerpo antes de que exista ninguna foto.
6. **Privacidad reforzada por sobre el estándar ya fijado para "compartir sesión"** (sección 12): fotos guardadas **solo localmente**, cifradas en almacenamiento interno de la app (no en galería del sistema), nunca en Firestore/Storage por defecto. Consentimiento en 3 capas separadas (activar la feature; respaldo en nube si se ofrece a futuro; enviar a Gemini para análisis) — el tercero es innegociable e independiente de los otros dos.
7. **El checkbox de exclusión de historial de TCA ya planeado en onboarding** (sección 4, pantalla 6 del roadmap) debe bloquear la **pantalla completa** de esta feature (no solo el análisis IA), de forma no auto-reversible por el usuario vía un simple toggle — solo por canal de soporte humano. Nunca mostrar el motivo del bloqueo en pantalla (estigmatiza y expone información sensible a quien mire por encima del hombro).
8. **Cero conexión con la feature de compartir sesión en redes** (sección 12), ni siquiera como opción apagada por defecto — son categorías de privacidad distintas.
9. **Marketing sin "antes/después" ni "transformación"** (ya vetados en `roadmap.md` sección 9 por motivo fisiológico; aquí también por salud mental). **Nombre: "Foto Ancla"** (evaluado por marketing tras descartar "Diario visual de progreso" por falta de gancho comercial; ver ranking completo de 7 opciones en `roadmap.md` sección 14) — "ancla" comunica el mecanismo mismo (punto de referencia fijo en el tiempo, nunca objeto de juicio) sin necesitar una línea de copy adicional, y es ownable frente a competidores dedicados (GainFrame, Namatan AI) que usan lenguaje de "score"/"AI body scan"/"transformation".
10. **Feature completa opt-in por defecto**, nunca sugerida de forma insistente tras un primer "no, gracias" (máximo una oferta cada 4 semanas) — el propio guardarraíl de frecuencia aplica tanto a la UX de venta como al diseño clínico.

**Dónde aparece en el journey:** nunca en onboarding (dato demasiado sensible para el primer contacto). Primera mención discreta en `BodyMetricsScreen` tras la primera medida numérica registrada; primera captura ofrecida recién en la 2ª visita a esa pantalla; el paywall del análisis solo se activa cuando existen 2 fotos con 4+ semanas de diferencia real entre ellas (nunca vender una promesa hueca sin datos suficientes, mismo criterio ya aplicado al estado vacío del Dashboard de correlación).

**Implementación técnica — resumen del desarrollador:** el proyecto no tiene CameraX hoy (el flujo actual de cámara en `NutritionScreen.kt` usa `TakePicturePreview()`, un intent al sistema sin preview embebido) — introducirlo es la mayor pieza de esfuerzo real, no una extensión menor del patrón existente. **Overlay estático recomendado sobre ML Kit Pose Detection en tiempo real para la v1** (mismo resultado práctico, muchísimo menor esfuerzo y superficie de bugs; pose detection solo se justifica si el overlay estático demuestra ser insuficiente en producción). Comparte el prerequisito de `FileProvider` (no existe hoy) con la feature de compartir sesión (sección 12) — conviene construirlo una sola vez para ambas. Necesita contador de cuota **separado** del resto de las 4 llamadas a Gemini ya identificadas (patrón mensual no aplica igual que un gate de 2-4 semanas), y compresión de imagen antes de enviar a Gemini (el pipeline actual no la necesita porque el thumbnail de comida ya es chico; fotos corporales de calidad suficiente son mucho más pesadas).

**Esfuerzo: 7-11 días para v1** (overlay estático + almacenamiento local + análisis IA con gate de frecuencia), **+5-8 días adicionales** si más adelante se justifica agregar ML Kit Pose Detection en tiempo real. Dependencia dura de la Fase D (contador de cuota) para el análisis IA — la captura guiada en sí puede construirse antes, sin depender de billing.

**Detalle completo (los 5 informes) en `roadmap.md` sección 14.**

---

## Próximo paso

Este plan y la investigación completa fueron revisados por 6 agentes expertos (producto, marketing, personal trainer, ciencia, nutrición, desarrollo Android) para producir el **[roadmap ejecutable](./roadmap.md)**, que cubre el diseño del muro de pagos, el onboarding completo, y la campaña de lanzamiento y crecimiento.
