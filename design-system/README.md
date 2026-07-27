# GymTracker — Design System

Fuente de verdad visual del proyecto, extraída del theme real de la app
(`app/src/main/java/com/gcordero/gymtracker/ui/theme/{Color,Theme,Type}.kt`)
y de los mockups en [`/mockups`](../mockups). Pensado para sincronizarse con
un proyecto de **Claude Design** vía la skill `/design-sync`.

## Estética

"Premium Dark Mode" con glassmorphism: fondo casi negro, tarjetas en gris
muy oscuro con bordes translúcidos, acentos indigo/cian, esquinas
redondeadas grandes (12–20px), blur en headers/nav/modales.

> Nota: los mockups en `/mockups/styles.css` usan una paleta antigua
> (morado `#bb86fc` / teal `#03dac6`). Este design system usa la paleta
> **actual** de `Color.kt` (indigo `#6366F1` / cian `#22D3EE`), que es la
> que corre en la app hoy.

## Estructura

```
design-system/
├── foundations/
│   ├── colors.html       Paleta completa (marca, superficies, texto, semántico, glass)
│   ├── typography.html   Escala tipográfica Material3 + fuente Outfit
│   └── spacing.html      Espaciado, radios de borde y elevación/glass
├── components/
│   ├── buttons.html       Primary / Secondary / Ghost / Icon / FAB, estados disabled
│   ├── cards.html          Card base, elevada, glass, stat card
│   ├── chips.html          RIR chips, filter chips, plan chips
│   ├── badges.html         PR badge, badges de estado de recuperación muscular
│   ├── inputs.html         Text field, textarea, slider, stepper de peso/reps
│   ├── navigation.html     Top app bar, bottom nav
│   └── progress.html       Anillos de progreso (macros), heatmap muscular, racha semanal
└── explorations/
    └── home-redesign-icon-exploration.html   Exploración de rediseño (Home,
        íconos de app, Mis Rutinas) creada en el canvas de Claude Design —
        traída de vuelta con /design-sync el 2026-07-27.
```

Cada archivo de `components/` y `foundations/` es una página HTML
autocontenida (sin dependencias externas) que muestra el componente con
sus variantes/estados, con un marcador `<!-- @dsCard group="..." --->`
en la primera línea para que `/design-sync` la indexe en el panel de
Design System de Claude.

## Cómo sincronizar

Una vez que el contenido esté listo:

```
/design-sync
```

Esto sube incrementalmente esta carpeta al proyecto de Claude Design que
elijas (o crea uno nuevo). No es un reemplazo total — cada corrida
compara y sube solo lo que cambió.

## Mantenimiento

Si cambian los tokens en `Color.kt` / `Type.kt`, actualiza primero
`foundations/colors.html` y `foundations/typography.html` y luego
resincroniza. Los componentes deberían derivar sus estilos de esos
mismos valores (copiados inline, ya que cada preview es autocontenido).
