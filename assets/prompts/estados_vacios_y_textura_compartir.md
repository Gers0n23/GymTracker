# Ficha — estados vacíos y textura de la tarjeta compartible

Items 5 y 6 de la integración del 05-Ago-2026. A diferencia del resto del lote, estas tres
piezas **no pasaron por generación nueva**: son recortes + realce (Pillow) directos sobre el
ancla masculina apagada (`assets/anclas/cuerpo_masculino_frontal.png`). No hay máscara ni
`fal-gpt2` de por medio porque no hay ningún músculo que encender — son piezas de
"orientación"/branding, no de anatomía.

## `vacio_metricas.webp` — `BodyMetricsScreen.EmptyStateCard`

Recorte hombros-a-cintura del ancla apagada, realce de brillo ×1.35 y contraste ×1.15 (Pillow
`ImageEnhance`), 1400×1400 → preset `vacio` (640×640, ≤50 KB).

## `vacio_historial.webp` — `WorkoutHistoryScreen`, estado vacío sin filtros

Recorte de cuerpo completo (cabeza a pies) del mismo ancla, realce ×1.25 / ×1.12, mismo
proceso. Solo se muestra cuando **no hay filtros activos** — "sin resultados para tus filtros"
es una situación distinta (sí hay historial, solo está filtrado a cero) y ahí no corresponde
sugerir "todavía no entrenaste".

Reproducir: ver el bloque Python en el historial de la sesión de integración, o repetir con
`herramientas/recortar_zoom.py` pasando una máscara rectangular equivalente si se prefiere no
mantener el script aparte.

## `textura_compartir.webp` — `ShareSessionSheet`, fondo cuando no hay foto propia

Recorte vertical 9:16 del mismo ancla (cabeza a rodillas), con un halo radial ámbar **muy
tenue** (`+0.22 × color ámbar × campo radial²`, centrado a 42% de la altura) sumado por
código — no es un músculo encendido con la máscara real, es un ambiente de marca genérico. Se
compone en la app con `alpha(0.4f)` sobre el degradado existente, para que las cifras (PR,
duración) seguido siendo el foco.

Ninguna de las tres mide blanco real porque no pasaron por el pipeline de encendido — son el
cuerpo apagado tal cual, con como mucho un realce de brillo global.
