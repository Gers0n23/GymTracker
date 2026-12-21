# Plan de recursos gráficos — "Anatomía Luminosa"

Plan de ejecución para reemplazar los recursos gráficos actuales de GymTracker por
ilustraciones generadas con IA en un estilo propio. La biblia de arte vive en
`docs/guia-estilo-visual.md`; este documento es el **qué, en qué orden y cuánto cuesta**.

Fecha: 05-Ago-2026. Decisiones del PO tomadas en la sesión de arranque.

---

## 0. Diagnóstico

Lo que hay hoy:

- `app/src/main/res/drawable/` contiene **un solo archivo**: `ic_launcher_background.xml`.
  La app no tiene ilustración propia en absoluto.
- El mapa corporal (`ui/screens/dashboard/BodyMap.kt`) son polígonos copiados de
  `react-body-highlighter` (MIT). Funcionan, pero se ven pobres — es el síntoma que motivó
  esta sesión.
- La paleta es 100 % oscura (`Background = #0D0D0D`) sin variación entre secciones, lo que
  produce el cansancio visual que reportó el PO.
- Ya existe lo necesario para consumir imágenes: **Coil** está en las dependencias
  (`libs.coil.compose`) y `Exercise.mediaUrl` ya existe en el modelo, vacío.
- El logo ya es "neón sobre negro", así que el estilo elegido es continuidad de marca, no
  un giro.

## 0.1 Bloqueador activo

**La generación está bloqueada: el saldo de prepago del proyecto está agotado.**

Historial del diagnóstico (05-Ago-2026, tres estados sucesivos):

1. **Key inicial**: `403 PERMISSION_DENIED — "Your project has been denied access"`.
   Proyecto suspendido por Google. Descartada.
2. **Key actual en free tier** (formato `AQ.Ab…`, 53 caracteres): autentica bien y lista los
   58 modelos, pero toda generación devolvía `429` con `quotaId: …-FreeTier` y **`limit: 0`**
   — Google no da ninguna generación de imagen gratis, en ningún modelo (verificado en
   `gemini-3-pro-image`, `gemini-3.1-flash-image`, `gemini-3.1-flash-lite-image` y
   `gemini-2.5-flash-image`). Se descartó que fuera autenticación: `?key=`, header
   `x-goog-api-key` y `Authorization: Bearer` dan lo mismo.
3. **Estado actual, tras activar facturación**: el proyecto ya salió de free tier y está en
   modo **prepago**, pero devuelve
   `429 — "Your prepayment credits are depleted."` El saldo está en cero.

Nota: el prefijo `AQ.Ab…` de la key es normal. Google está migrando el formato desde
`AIza…`; no indica ningún problema de cuenta.

**Qué falta**: recargar el saldo de prepago **del proyecto dueño de esta key** en
[ai.studio/projects](https://ai.studio/projects), o cambiar ese proyecto a pay-as-you-go.

Cuidado con la confusión más común: el saldo de prepago del Gemini API **no se comparte
entre proyectos**, y no se financia con una suscripción Google AI Pro/Ultra (esa es solo
para la app Gemini) ni con los créditos de prueba de Google Cloud. Si el saldo está en otro
proyecto, lo más rápido es emitir una key nueva dentro de ese proyecto.

Se recomienda **pay-as-you-go antes que prepago**: quedarse sin saldo a mitad de un lote de
106 imágenes obliga a rehacer el seguimiento de qué se generó y qué no.

Alternativa descartada: usar Vertex AI vía `gcloud`. La cuenta autenticada
(`alojamiento.oasis.pa@gmail.com`) pertenece a otro producto (Oasis) y no tiene acceso al
proyecto Firebase de GymTracker (`gymtracker-ef2c1`), así que el gasto quedaría mal imputado.

### Alternativa evaluada: FLUX.2 en vez de Google

Ante la fricción repetida con la facturación de Google, se comparó el mercado
(05-Ago-2026). **FLUX.2 [pro] vía fal.ai cuesta $0,03 por imagen frente a los $0,134 de Nano
Banana Pro** — 4,5x más barato — acepta **hasta 9 imágenes de referencia** (más de las que
Nano Banana Pro maneja bien: en Hermanos Estelares ya se documentó que con 3 anclas duplica
personajes), y la consistencia multi-referencia es su función estrella, que es exactamente el
problema de este proyecto. La facturación es cargar crédito y listo, sin proyectos de Cloud.

Con FLUX.2 el rollout completo baja de ~$27 a **~$6**.

Advertencia honesta: no se ha probado ningún proveedor con este estilo. FLUX tiene fama de
fotorrealismo y Nano Banana Pro de obediencia al prompt, que es lo que un prompt tan
restrictivo como el nuestro necesita. Lo sensato es **probar los dos proveedores con el
prompt del ancla maestra** (cuesta menos de $0,50) y decidir con imágenes reales.

`herramientas/generar_imagen.py` ya soporta ambos vía `--proveedor {gemini,fal}`, así que
comparar es cambiar una palabra:

```bash
python herramientas/generar_imagen.py --prompt-file assets/prompts/ancla_maestra_estilo.txt \
    --salida assets/generadas/ancla_fal_v1.png --aspecto 3:4 --proveedor fal
```

En fal el tamaño sale del aspecto (~1 MP, la tarifa base), porque los assets finales no
pasan de 1080 px. Las anclas se mandan al endpoint `/edit`, que acepta hasta 9 referencias.

fal.ai entrega **créditos gratis al registrarse y no pide tarjeta**, así que la comparación
inicial puede salir a costo cero.

Todo lo demás del plan (pipeline, biblia, agente, integración en la UI) ya está listo y no
depende de esto.

---

## 1. Decisiones tomadas

| Decisión | Elegido |
|---|---|
| Estilo | Anatomía luminosa — cuerpo grafito frío, músculo trabajado en brasa ámbar/naranjo |
| Distribución | Híbrida: mapas/heroes/miniaturas en el APK, ejercicios en Firebase Storage |
| Alcance visual | Imágenes **+ tinte de fondo por sección** (no solo imágenes) |
| Primer lote | Anclas de estilo (2-3 piezas) antes que cualquier producción |

---

## 2. Fases

### Fase 0 — Cimientos ✅ hecha en esta sesión

- [x] `docs/guia-estilo-visual.md` — biblia de arte
- [x] `.claude/agents/ilustrador-visual.md` — el agente ilustrador
- [x] `herramientas/generar_imagen.py` — generación vía API REST de Gemini
- [x] `herramientas/optimizar_asset.py` — resize + WebP + control de presupuesto
- [x] `assets/prompts/ancla_maestra_estilo.txt` — prompt de la primera ancla
- [x] Estructura `assets/anclas/` (versionada) y `assets/generadas/` (staging, ignorada)
- [ ] **Desbloquear la API** (§0.1) — pendiente, bloquea todo lo demás

### Fase 1 — Anclas de estilo (3 piezas)

El paso más importante del plan: define el estilo del que heredan las ~130 piezas
siguientes. Se itera hasta que el PO apruebe; **no se avanza con un ancla mediocre**.

| # | Ancla | Aspecto | Qué fija |
|---|---|---|---|
| 1 | `estilo_maestro.png` — cuerpo frontal, cuádriceps y glúteos encendidos | 3:4 | Material, luz, brasa, fondo. Va en todo prompt posterior. |
| 2 | `accion_referencia.png` — sentadilla búlgara (el caso de prueba del PO) | 4:3 | Cómo se ve una pose dinámica y cómo se dibuja el equipamiento mínimo |
| 3 | `chip_referencia.png` — torso dorsal, espalda encendida | 1:1 | Legibilidad del estilo en formato pequeño |

Criterio de salida: las tres se ven de la misma mano, la anatomía es correcta, y a tamaño
de tarjeta en el teléfono se distingue qué está encendido.

Costo estimado: ~15 generaciones contando iteración ≈ **$2 USD**.

### Fase 2 — Mapa corporal

Reemplaza el aspecto pobre de `BodyMap.kt` conservando su interactividad.

1. Rasterizar la silueta actual de `BodyMap.kt` (viewBox 100 × 200) a PNG.
2. Generar cuerpo frontal y dorsal **apagados**, usando esa silueta como ancla con la
   instrucción de no mover ningún miembro (para que la superposición calce).
3. En Compose: la imagen es el fondo, y los polígonos existentes se dibujan encima como capa
   de brasa (degradado radial ámbar + blur), con la intensidad que ya calcula el ViewModel.
4. Si el calce no funciona tras 2-3 intentos, respaldo: generar una imagen por región
   encendida (~16 piezas, ~1,8 MB en vez de ~220 KB).

Costo: ~10 generaciones ≈ **$1,4 USD**. Esfuerzo Compose: medio (una capa de dibujo nueva).

### Fase 3 — Unificar la escala de calor (decisión pendiente del PO)

El mapa de recuperación usa hoy verde / ámbar / rojo. Bajo la metáfora de la brasa pasaría a
ser una sola escala de calor: apagado = recuperado, tibio = recuperándose, encendido =
fatigado (§7 de la biblia).

Unifica todo el lenguaje visual y elimina que el ámbar signifique dos cosas distintas en
pantallas distintas. **Requiere aprobación explícita** porque se pierde el verde como señal
de "listo para entrenar" y hay que verificar que "apagado" no se lea como "sin datos" — ese
es el riesgo real de la propuesta.

### Fase 4 — Tinte de fondo por sección

Ataca directamente el "los fondos negros cansan". Un lavado de color muy tenue en la parte
superior de cada pantalla, disolviéndose hacia `#0D0D0D` (§8 de la biblia: naranjo en sesión
activa, índigo en rutinas, cyan en progreso, ninguno pasa del 8 %).

Es puro Compose, no necesita generar nada, y se puede hacer **en paralelo a las fases de
arte** — de hecho es la fase con mejor relación impacto/esfuerzo de todo el plan y la que
más rápido se nota. Un `Modifier` reutilizable aplicado en el contenedor de cada pantalla.

### Fase 5 — Ilustraciones de ejercicio (~106 piezas)

El grueso del volumen. Se produce **por grupo muscular**, no en un solo lote gigante: cada
grupo es un lote con el mismo prompt base, y se revisa completo antes de pasar al siguiente.
Orden sugerido por impacto: Pecho, Espalda, Cuádriceps, Glúteos, Hombros, Core, y el resto.

Requiere además:
- Subir a Firebase Storage y poblar `Exercise.mediaUrl` (y `CatalogExercise`).
- Placeholder (silueta apagada) y fallback sin red en la carga con Coil.
- Regla de las reglas de Storage: lectura pública, escritura solo desde consola.

Costo: 106 imágenes × $0,134, con ~1,5x de regeneración ≈ **$21 USD**.

### Fase 6 — Miniaturas, heroes y estados vacíos

- 12 miniaturas de grupo muscular (`chip`, Flash 1K) ≈ $0,80
- ~8 heroes de onboarding y paywall (`hero`, Pro 2K) ≈ $1,10
- ~6 estados vacíos (`vacio`, Flash 1K) ≈ $0,40

---

## 3. Costo total estimado

| Fase | Imágenes (con iteración) | Costo |
|---|---|---|
| 1 — Anclas | ~15 | $2,00 |
| 2 — Mapa corporal | ~10 | $1,40 |
| 5 — Ejercicios | ~160 | $21,00 |
| 6 — Miniaturas/heroes/vacíos | ~30 | $2,30 |
| **Total** | | **≈ $27 USD** |

Tarifas verificadas el 05-Ago-2026: Nano Banana Pro $0,134 por imagen (1K y 2K cuestan
igual), Gemini 3.1 Flash Image $0,067 en 1K. El costo total es bajo comparado con el impacto;
**el recurso escaso aquí es la revisión visual, no el dinero.**

---

## 4. Riesgos

| Riesgo | Mitigación |
|---|---|
| **API bloqueada** (§0.1) | Bloquea todo. Resolver antes de la Fase 1. |
| Coherencia entre 106 piezas | Anclas obligatorias + producción por lote con prompt base único + revisión del lote completo, no pieza a pieza |
| **Anatomía incorrecta** en una ilustración | Es el peor error posible: desinforma. La anatomía se lee del catálogo, nunca de memoria; en caso de duda, consultar a `personal-trainer-expert` |
| El mapa corporal generado no calza con los polígonos | Ancla de silueta + respaldo de imágenes por región ya definido (Fase 2.4) |
| Peso del APK | Presupuestos por preset verificados automáticamente por `optimizar_asset.py` |
| Carga remota sin red | Placeholder + fallback obligatorios en toda carga con Coil |

---

## 5. Qué hacer a continuación

1. **Desbloquear la API** (§0.1) — es lo único que impide arrancar.
2. Lanzar el agente `ilustrador-visual` para la Fase 1 (las 3 anclas) e iterar hasta que el
   PO apruebe.
3. En paralelo y sin esperar nada: **Fase 4** (tinte por sección), que no necesita imágenes
   y es la que más rápido se nota.
