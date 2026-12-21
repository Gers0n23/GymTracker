# Ficha — 10 miniaturas de "zoom" por grupo muscular

Pedido del PO, sesión del 05-Ago-2026 (integración de arte, item 2). Reemplazan el ícono de
Material en `ActiveExerciseFocusCard`, `ExerciseCatalogItem` y `ExercisePickerBottomSheet` —
son genéricas por `bodyMapId`, no por ejercicio, así que no compiten con las ~106
ilustraciones de ejercicio de Firebase Storage (Fase 5 del plan, todavía sin generar).

## Alcance

Un asset por cada `bodyMapId` único de `Muscle.kt`: `chest`, `back`, `shoulders`, `biceps`,
`triceps`, `core`, `quads`, `hamstrings`, `glutes`, `calves`. Lumbar reusa `back`, Abductores
reusa `glutes` (mismo `bodyMapId`, ver Muscle.kt), Cardio no lleva ilustración (sin músculo
objetivo, ver `direccion_fibras.md`).

## Decisión propia: un solo cuerpo (masculino/ámbar), no dos por grupo

La consigna original decía "acercamiento propio" sin especificar cuerpo. Estos 10 assets se
usan en contextos genéricos del catálogo (biblioteca, selector, tarjeta de foco) que hoy no
tienen ningún estado de "cuerpo del usuario" — a diferencia del mapa del Dashboard, que sí lee
`is_male` de las preferencias. Generar 20 piezas (10 × 2 cuerpos) sin que exista todavía dónde
elegir cuál mostrar habría sido trabajo sin consumidor. Se generan las 10 sobre el cuerpo
**masculino / ámbar**, como el resto de miniaturas de catálogo — **pendiente de validación del
PO**; si más adelante estos contextos personalizan por género, se genera el set femenino con
el mismo prompt base.

## Pipeline (dos pasos, no uno)

1. **Encendido correcto**, exactamente el procedimiento cerrado de la biblia §3.2: máscara real
   desde los polígonos de `BodyMap.kt` + `fal-gpt2` + prompt base `encendido_masculino.txt` con
   `{MUSCULO}` y `{FIBRAS}` (fibra + frase de corte) de `direccion_fibras.md`, usando `fiberKey`
   (no `bodyMapId` — importa para `back`, que usa `back_lats`). Esto es igual a como se
   encendería cualquier pieza fija del catálogo.
2. **Recorte + realce** con la herramienta nueva `herramientas/recortar_zoom.py`: recorta un
   cuadrado centrado en el músculo (85% de margen extra) y suma una capa de bloom adicional
   para que se sienta más vivo/dinámico que la brasa calma del cuerpo completo del Dashboard.
   **No es una segunda generación**: la anatomía que sale es la misma que entra, la
   herramienta solo decide encuadre y brillo — así el riesgo de que una recomposición libre
   invente una fibra o un corte queda descartado (ver docstring de la herramienta).

## Tabla

| bodyMapId | fiberKey | Vista | Ancla |
|---|---|---|---|
| chest | chest | frontal | cuerpo_masculino_frontal |
| back | back_lats | dorsal | cuerpo_masculino_dorsal |
| shoulders | shoulders | frontal | cuerpo_masculino_frontal |
| biceps | biceps | frontal | cuerpo_masculino_frontal |
| triceps | triceps | dorsal | cuerpo_masculino_dorsal |
| core | core | frontal | cuerpo_masculino_frontal |
| quads | quads | frontal | cuerpo_masculino_frontal |
| hamstrings | hamstrings | dorsal | cuerpo_masculino_dorsal |
| glutes | glutes | dorsal | cuerpo_masculino_dorsal |
| calves | calves | dorsal | cuerpo_masculino_dorsal |

`back` usa `back_lats` (no `back_upper`) porque es la forma más icónica y reconocible de
"espalda" para una miniatura genérica — el dorsal ancho en V. `shoulders` no separa las tres
cabezas del deltoides (esa distinción es por ejercicio, no aplica a un ícono genérico de
grupo), así que lleva la frase combinada "front and outer faces" de las tres.

## Preset y destino

`chip` (1:1, 288×288, ≤25 KB) — es el preset más chico definido en la biblia y calza con los
tres usos: 48dp en la tarjeta de foco, avatar de fila en listas, y el picker. Van dentro del
APK (`res/drawable-nodpi/`), nombradas `mus_<bodymapid>.webp` según la nomenclatura del §5.

## Verificación

Cada pieza se revisa contra el checklist §10 de la biblia en el paso 1 (el cuerpo completo,
donde se ve la anatomía entera y es más fácil detectar un error de fibra o de corte) y de
nuevo tras el recorte (que no haya quedado descentrada, que el recorte no corte el músculo por
la mitad).
