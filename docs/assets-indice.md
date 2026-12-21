# Índice de assets — "Anatomía Luminosa"

Registro de piezas generadas y colocadas, por §9 de `docs/guia-estilo-visual.md`. Todas las
piezas de esta tabla pasaron la verificación visual y numérica del agente ilustrador
(checklist §10: anatomía, cero blanco real, sin texto/ropa/genitales, peso dentro de
presupuesto). **Ninguna tiene todavía el visto bueno explícito del PO** — la sesión de
integración del 05-Ago-2026 fue ejecución directa por mandato, así que este índice deja
constancia de qué se generó y con qué, pero la aprobación final queda pendiente.

## Mapa corporal del Dashboard (integración, sin generación nueva)

| Asset | Origen | Aplicado en |
|---|---|---|
| `cuerpo_masculino_frontal.webp` / `_dorsal.webp` | Ancla ya aprobada (05-Ago-2026) | `BodyMap.kt` — fondo de `FrontBodyFigure`/`BackBodyFigure` |
| `cuerpo_femenino_frontal.webp` / `_dorsal.webp` | Ancla ya aprobada (05-Ago-2026) | Ídem, cuando `isMale = false` |

## Miniaturas de grupo muscular ("zoom", 10 piezas)

Ficha completa en `assets/prompts/zoom_grupos_musculares.md`. Cuerpo masculino/ámbar, preset
`chip`.

| Asset | bodyMapId | fiberKey | Vista |
|---|---|---|---|
| `mus_chest.webp` | chest | chest | frontal |
| `mus_back.webp` | back | back_lats | dorsal |
| `mus_shoulders.webp` | shoulders | shoulders | frontal |
| `mus_biceps.webp` | biceps | biceps | frontal |
| `mus_triceps.webp` | triceps | triceps | dorsal |
| `mus_core.webp` | core | core | frontal |
| `mus_quads.webp` | quads | quads | frontal |
| `mus_hamstrings.webp` | hamstrings | hamstrings | dorsal |
| `mus_glutes.webp` | glutes | glutes | dorsal |
| `mus_calves.webp` | calves | calves | dorsal |

Aplicadas en `ActiveExerciseFocusCard` (ActiveSessionScreen.kt), `ExerciseCatalogItem`
(ExercisePickerBottomSheet.kt, reutilizado por ExerciseLibraryScreen.kt) vía
`ui/components/MuscleGroupThumbnail.kt`.

## Heroes

| Asset | Ficha | Aplicado en |
|---|---|---|
| `hero_paywall.webp` | `assets/prompts/hero_paywall.txt` | `PaywallScreen.kt` — `ProHeroCard` |
| `hero_onboarding_objetivo.webp` | `assets/prompts/hero_onboarding_objetivo.txt` | `OnboardingScreen.kt` — `StepGoal` / `OnboardingGoalHero` |

## Estados vacíos y textura de marca

Ficha en `assets/prompts/estados_vacios_y_textura_compartir.md` (recorte + realce, sin
generación nueva).

| Asset | Aplicado en |
|---|---|
| `vacio_metricas.webp` | `BodyMetricsScreen.kt` — `EmptyStateCard` |
| `vacio_historial.webp` | `WorkoutHistoryScreen.kt` — estado vacío sin filtros |
| `textura_compartir.webp` | `ShareSessionSheet.kt` — fondo sin foto propia |

## Pendiente (fuera de alcance de esta sesión)

- Las ~106 ilustraciones de ejercicio individuales (Fase 5 del plan) — van a Firebase Storage,
  no al APK, y no se tocaron.
- Set femenino de las 10 miniaturas de "zoom" — hoy solo existe el masculino/ámbar (ver
  decisión propia en `zoom_grupos_musculares.md`); se generaría si estos contextos llegan a
  personalizarse por género.
