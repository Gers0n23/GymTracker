# Rediseño Brasa + Instrumento

Decidido el 31 dic 2026. La base es **Brasa** (negro, blanco, un solo acento naranja, cifras
grandes en condensada, controles grandes) con lo mejor de **Instrumento** (cifras
monoespaciadas, tablas que comparan con la vez anterior, grilla de datos).

## Por qué

La app ya tenía un tema bien pensado en `ui/theme`, pero las pantallas casi no lo usaban:
766 `fontSize =` escritos a mano contra 16 usos de la escala, 23 tamaños de letra, más de 20
radios y siete familias de color con significados cruzados. El rediseño corrige eso primero
y cambia el estilo en el mismo paso.

## Dónde está

| Qué | Archivo |
|---|---|
| Colores | `ui/design/BrasaColors.kt` |
| Tipografía | `ui/design/BrasaType.kt` |
| Radios, tamaños táctiles y tema | `ui/design/BrasaTheme.kt` |
| Componentes | `ui/design/components/` |
| Catálogo visual (vista previa de Android Studio) | `ui/design/components/BrasaGalleryPreview.kt` |
| Revisión automática | `herramientas/revisar_estilos.py` + `herramientas/estilos_migrados.txt` |

El espaciado sigue saliendo de `ui/theme/Spacing.kt`, que ya estaba bien.

## Reglas

1. **Un solo acento.** El naranja significa "lo que está encendido": la serie en curso, el
   botón que avanza, el músculo fatigado. Hecho es blanco; pendiente o secundario es gris.
   Rojo solo para errores y borrar.
2. **Tres familias, tres trabajos.** Barlow Condensed para lo que se lee de lejos (nombre del
   ejercicio, peso, título de pantalla). JetBrains Mono para lo que se compara (tablas,
   "vez anterior", cronómetro). Roboto del sistema para lo que se lee de corrido.
3. **Tablas solo donde se compara.** Si no hay dos números que comparar, no es una tabla.
4. **Nada bajo 13 sp. Nada que se toque bajo 48 dp.** Los −/+ y el RIR de la sesión miden 56 dp.
5. **Cada número dice contra qué se compara**: la vez anterior, la meta de 10 a 20 series,
   los últimos 30 días.
6. **Sin degradados ni brillos de fondo.** La brasa del cuerpo es la única luz.
7. **Botones en frase normal.** "Serie hecha", no "SERIE HECHA".

## Componentes

| Componente | Para qué |
|---|---|
| `BrasaBlock` | Contenedor de una sección. Nunca uno dentro de otro. |
| `BrasaSectionHeader` | Título de bloque con dato o acción corta a la derecha. |
| `BrasaPrimaryButton`, `BrasaStartButton` | Un botón principal por pantalla, 56 dp. |
| `BrasaStepper` | Peso y reps, con −/+ de 56 dp. |
| `BrasaSegmentedChoice` | RIR y pestañas dentro de una pantalla. |
| `BrasaStatGrid`, `BrasaStatCell` | Grilla de 2 columnas con cifras y su referencia. |
| `BrasaDataTable` | Tabla compacta: series de hoy contra la vez anterior. |
| `BrasaGoalBar` | Barra contra una franja de meta (series semanales). |
| `BrasaListRow`, `BrasaDivider` | Filas navegables de 56 dp. |
| `BrasaEmptyState` | Qué falta, por qué importa y la acción. |

## Cómo migrar una pantalla

1. Envolver su contenido en `BrasaTheme { … }`.
2. Reemplazar textos, colores y radios a mano por `BrasaType`, `BrasaColors` y `BrasaShapes`,
   y las piezas repetidas por los componentes.
3. Agregar la ruta del archivo a `herramientas/estilos_migrados.txt`.
4. Correr `python3 herramientas/revisar_estilos.py`: debe decir que no hay estilos a mano.
   `--progreso` muestra cuánto falta en cada archivo.

Orden acordado: sesión activa, Perfil dividido en "Tú" y Ajustes, Inicio, y luego el resto.
Mientras dure la migración, las pantallas sin migrar siguen con `GymTrackerTheme`.

## Fuentes

Barlow Condensed y JetBrains Mono, licencia SIL Open Font License 1.1. Los textos de la
licencia van en `app/src/main/assets/licencias/`.
