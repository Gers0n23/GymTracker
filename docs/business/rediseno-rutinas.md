# Rediseño de la sección Rutinas — consenso de 3 expertos

> Consulta original (2026-07-30): el dueño identifica rutinas/ejercicios como la parte más floja de la app, compara con Lyfta (entrenadores, rutinas prediseñadas, ejercicios por grupo muscular), y quiere sumar opciones para novatos/avanzados/pros **sin perder la personalización como eje central**. Hipótesis de monetización propuesta: que Pro pueda modificar una rutina prediseñada.
>
> Revisado por `personal-trainer-expert`, `product-design-expert` y `marketing-expert` sobre el código real. Este documento recoge el consenso, las tensiones entre roles y el plan resultante. Complementa [roadmap.md](./roadmap.md) — no lo reemplaza.

---

## 0. Veredicto sobre la hipótesis original

**"Que Pro pueda modificar una rutina prediseñada" queda descartado por unanimidad, y por evidencia, no por opinión.**

- **Marketing** verificó 8 competidores (Hevy, Strong, Fitbod, Lyfta, Boostcamp, JEFIT, Alpha Progression, Juggernaut): **0 de 8 cobran por editar una prediseñada**. Boostcamp documenta el "fork + editar" como gratis explícitamente. Y **Lyfta —la app que motivó la idea— pone "Save and create workout plans" y "Expert-designed workout programs" en su propia columna gratis**. Cobrar lo que la referencia regala es la peor posición posible.
- **Entrenador**: además de indefendible comercialmente, es contraproducente pedagógicamente — dejar editar sin criterio a un novato es la forma más rápida de que borre las dominadas y agregue tres ejercicios de bíceps.

El veredicto se sostiene por sí solo con la evidencia competitiva: no depende de ninguna restricción heredada.

### Corrección: la palanca de cap de cantidad NO está quemada

> **Corregido 2026-07-30.** Marketing analizó asumiendo que había usuarios y que rutinas ilimitadas ya estaban entregadas. **Es falso: la app está en desarrollo, sin usuarios ni publicación.** Ver [roadmap.md §0.0](./roadmap.md). Lo que sigue reemplaza su conclusión original.

La palanca #1 de monetización de esta sección en toda la categoría es el **cap de cantidad** (Strong 3 rutinas, Hevy 4, Boostcamp N custom), y **está disponible** — nadie tiene rutinas ilimitadas porque nadie tiene nada. La palanca #4 (subconjunto exclusivo de programas de coach sobre un catálogo base grande) sigue siendo inviable para un dev solo: con 6-9 programas, si 3 son de pago el catálogo gratis no alcanza masa crítica y el de pago no alcanza a valer.

**Decisión: no usar el cap de rutinas propias, aunque ahora se pueda.** Tres razones, y la tercera es la que cierra el caso:

1. **Grava la tesis del producto.** Strong y Hevy pueden capear porque su promesa es "el mejor logger" y el constructor de rutinas es un medio. Aquí el constructor **es** el producto: capear la cantidad cobra exactamente por la conducta que diferencia a GymTracker.
2. **Contradice el principio que hace coherente a toda la sección** ("el paywall bloquea el análisis, nunca el contenido", §9 de este documento). Un cap de cantidad es un cap de contenido.
3. **No cierra por aritmética.** Un split de 5 días necesita 5 rutinas — el propio `DataPopulator` carga 5. Un cap que no rompa el caso de uso central tendría que ser de ~8-10, y a ese número no convierte a nadie. Y el cap de 3 es el límite más criticado en las reseñas de Strong.

**Consecuencia práctica, que no cambia:** las superficies de cobro viables en esta sección siguen siendo el motor de progresión y la analítica sobre datos propios — la lista del entrenador. No por falta de alternativas heredadas, sino porque las alternativas disponibles cuestan más de lo que rinden.

### La reformulación del muro (consenso de los tres)

> No cobras por **poder tocar** la rutina. Cobras por que el sistema **sepa qué estímulo debía provocar tu rutina y te diga si lo está provocando**.

Esto es lo que un cliente le paga a un entrenador real, y **refuerza el eje de personalización en vez de pelear contra él**: el que arma su propia rutina es precisamente quien más necesita saber si le quedó bien armada.

Principio de diseño equivalente (`product-design-expert`):

> En Rutinas el paywall **nunca bloquea contenido; bloquea el análisis sobre el contenido que el usuario ya ve**.

Eso hace el bait-and-switch estructuralmente imposible: nunca hubo contenido detrás del muro que quitar.

---

## 1. Tres bloqueantes antes de construir nada nuevo

### 1.1 Bug: toda rutina creada dentro de la app nace sin día de la semana

`RoutinesViewModel.addRoutine()` (líneas 90-107) construye el `Routine` **sin `daysOfWeek`**, y ni `AddRoutineDialog` ni `EditRoutineDialog` tienen selector de días. Verificado por grep: los únicos lugares que escriben ese campo son `DataPopulator`, las plantillas de `OnboardingViewModel` y el parser de importación.

Consecuencias en cadena:

| Ubicación | Efecto |
|---|---|
| `DashboardViewModel.kt:157` | `routines.firstOrNull { it.daysOfWeek.contains(routineDow) }` nunca la elige como rutina de hoy |
| `RoutinesScreen.kt:632-636` | Nunca le pinta la etiqueta del día, ni el badge "· HOY", ni el borde destacado |
| `RoutinesScreen.kt:74` | La ordena con clave `99`, o sea al fondo de la lista |

**El usuario que arma su rutina a mano —el usuario del eje del producto— es precisamente el único que queda fuera del loop del Dashboard.** Todo lo que se construya encima descansa sobre un loop roto. ~Medio día de trabajo.

### 1.2 La prescripción no es dato, es texto

En `DataPopulator.kt` cada ejercicio se ve así:

```kotlin
notes = "4 × 10–12\n\n• Retrae las escápulas antes de jalar.\n• ..."
targetSets = 4
```

El rango de repeticiones —**la mitad de la prescripción**— vive dentro de un blob de texto libre junto a los cues de técnica. Nada del sistema puede leerlo. Y `RoutineDetailScreen.kt:477` renderiza literalmente `"${exercise.targetSets}×"`: el usuario ve **"4×"** y ahí termina. Cuatro por qué.

Conclusión del entrenador: **hoy la app no tiene rutinas, tiene listas de ejercicios con un párrafo adjunto.** Una rutina prediseñada construida sobre este modelo sería igual de inútil que las cinco actuales para cualquiera que no sea el dueño del producto (a él le sirven porque el PDF era suyo).

Es además el bloqueo estructural de las dos features Pro más valiosas: sin `repRangeMin`/`repRangeMax` como campos no hay sobre qué progresionar ni qué auditar.

### 1.3 `analyzeWeeklyPlan` y la auditoría son dos productos, no uno

`RoutinesViewModel.analyzeWeeklyPlan` (línea 150) ya existe, llama a `gemini-2.5-flash-lite` y hoy corre sin restricción — es una de las 4 llamadas a Gemini que el roadmap §3 identificó.

> **Corregido 2026-07-30.** La versión original de esta sección decía que "ya es gratis" y que por eso no podía moverse tras el muro. **No hay usuarios: nunca se le entregó a nadie y es una decisión abierta** ([roadmap.md §0.0](./roadmap.md)). Lo que hay en el código es un default de desarrollo, no una promesa.

La distinción entre los dos productos sigue siendo necesaria, pero por una razón distinta y mejor: **son cosas diferentes con economías diferentes**, no una concesión a un compromiso heredado.

| Producto | Naturaleza | Tier |
|---|---|---|
| **Análisis IA del plan semanal** (ya existe) | Cualitativo, texto libre, **cuesta tokens en cada uso** | **Bajo la cuota mensual de IA** del roadmap §3, como las otras 3 llamadas a Gemini. Deja de ser la excepción gratuita |
| **Auditoría estructural** (nueva) | Determinista, local, **sin IA y sin costo marginal**, verificable: series directas por grupo, ratio empuje:tracción, frecuencia semanal por músculo, etiqueta de la rutina vs. contenido real | **Pro**, ilimitada (no consume cuota — no cuesta nada servirla) |

Que la auditoría no cueste tokens es justamente lo que la hace buen producto Pro: se puede ofrecer ilimitada sin que el margen se erosione con el uso, al revés que todo lo que pasa por Gemini.

Sin esta distinción por escrito, alguien va a "mejorar" `analyzeWeeklyPlan` metiéndole la auditoría adentro y va a terminar pagando tokens por un cálculo determinista.

---

## 2. Mapa de tiers

### Gratis desde el lanzamiento, y congelado a partir de ahí

Esta es una **decisión que se toma ahora**, no una herencia. Nada está comprometido todavía, pero lo que salga en v1.0 queda fijo para siempre (ver [roadmap.md §0.0](./roadmap.md)).

- Catálogo completo de programas curados (6-9): **verlo, iniciarlo, terminarlo**.
- **Editar tu copia**: cambiar, borrar, reordenar y sustituir ejercicios a mano.
- Biblioteca completa de ejercicios por grupo muscular, con filtro por equipamiento.
- Rutinas propias hasta **20** — techo anti-abuso, no palanca de conversión: no se comunica como "sube a Pro por más rutinas". El número evita chocar con la agrupación por `plan` (2 planes × 5 días = 10 ya tocaría un cap de 10). Ilimitadas en Pro.
- Programas del catálogo: **2 activos simultáneamente** (ilimitados en Pro). Acota el costo de escritura real — copiar un programa escribe ~45 documentos de una vez.
- Registro e historial completo — **el dato crudo nunca se borra ni se oculta**. Lo que se acota en el tier gratis es la **ventana de análisis** (gráficos de 12 meses; histórico completo en Pro). Decir siempre "análisis de 12 meses", nunca "historial de 12 meses".
- Importar/exportar rutina.
- **El conteo de series por grupo muscular** — es una suma, cuesta $0 de Firestore, y es la demo del Pro.

**Fuera de la lista gratis, a diferencia de la versión inicial de este documento:** el análisis IA del plan semanal (`analyzeWeeklyPlan`) pasa a la cuota mensual de IA del §3, como las otras 3 llamadas a Gemini (ver §1.3).

### Pro, ordenado por vendibilidad (criterio de marketing) y visibilidad (criterio de producto)

| # | Feature | ¿Demostrable antes de pagar? | Notas |
|---|---|---|---|
| **1** | **Auditoría estructural de tu propia rutina** | **Sí, si se parte en dos capas**: capa 1 gratis (el primer hallazgo, nunca borroso), capa 2 Pro ("2 hallazgos más") | **El héroe del paywall.** Único item que habla de los datos del propio usuario, cero costo marginal, cero contenido que producir. Ninguna de las 8 apps lo vende con este framing |
| **2** | **Volumen semanal por grupo + detección de grupo rezagado** | **Sí, mucho.** El conteo va gratis; lo Pro es el rezago y el histórico de 8 semanas | *Table stakes*, no diferenciador: Boostcamp, Strong, JEFIT y Lyfta los cuatro lo cobran. Va en Pro porque su ausencia haría ver el Pro incompleto. Reutiliza `MuscleProgressSection.kt` |
| **3** | **Motor de progresión RIR** | **Parcialmente** — invisible hasta 3 sesiones del mismo ejercicio | Hevy lanzó su "Trainer" con auto-progresión en Pro el 18-feb-2026; Alpha Progression cobra por lo mismo hace años. Validación de mercado fresca. **No poner CTA de RIR en Rutinas** — su momento es `ActiveSession`. Es razón de no cancelar en el mes 3, no gancho de día 1 |
| **4** | **Sustitución inteligente por equipamiento** | **Sí — el más demostrable.** Botón visible "Cambiar por otro", **1 gratis por rutina** con contador visible | Véndelo **solo como equipamiento**. La variante lesión entra como filtro declarado en onboarding con lenguaje de "evitar carga en X", nunca como recomendación clínica (§9 del roadmap) |
| **5** | **Constructor multi-semana guardable como plantilla** | Sí | Media-baja para vender, alta para retención. Suena a trabajo, no a beneficio. **Fuera del paywall hero.** El campo `Routine.plan` ya existe y es el gancho natural para mesociclos |
| **6** | **Periodización asistida con deloads** | **No** — requiere 6+ semanas de historial | **No es un item de paywall: es comportamiento del #3.** "Deload" no lo entiende el mercado chileno objetivo. "Llevas 6 semanas sin bajar carga, esta semana entrena más liviano" sí. La palabra "periodización" en una pantalla de pago resta |

### ¿Tercer nivel? No. Un solo Pro

1. Toda la categoría es de un solo tier pago. JEFIT tiene dos, pero por duración de plan, no por features. No hay precedente de que el mercado tolere tiers de features aquí.
2. La investigación (§02) ya advierte que el efecto señuelo de 3 niveles se debilita fuera del laboratorio (réplica 2014 de Ariely).
3. Cada tier extra multiplica la matriz de estados de suscripción, soporte, copy y pruebas de Play Console. El roadmap ya estima 1.5-2.5 semanas solo para billing de **un** tier.

Un segundo tier se justificaría únicamente si algún día hay **costo humano marginal** (revisión de rutina por un entrenador real). Nunca por features de software.

### Precio: no cambia

Mantener **US$25-35/año equivalente**. Agregar prediseñadas no habilita subir el precio porque es contenido que la categoría regala. Referencias 2026 verificadas: Hevy US$23.99, Strong US$29.99, Boostcamp US$59.99, Alpha ~US$64, JEFIT US$69.99, Fitbod US$95.99.

- **Anual: $24.990 CLP** (≈US$26), mostrado siempre como **"$68 al día"** (Gourville: 52% vs. 30% de aceptación con el mismo monto).
- **Mensual: $3.490 CLP**, existe pero hace obvio el anual. No preseleccionado (regla FTC, §2 del roadmap).
- **Lifetime: NO.** Hevy/Strong/Lyfta lo ofrecen porque son loggers con costo marginal ~0. GymTracker tiene llamadas a Gemini con costo real por uso: un lifetime es una obligación de servicio con costo variable creciente contra un pago único. Si hace falta caja inicial, "founding member" con anual descontado garantizado por 2 años, no perpetuo.
- **Verificar** el precio actual de Hevy en Play Chile antes de fijar (fuentes 2026 discrepan entre US$23.99 y US$39.99/año).

---

## 3. Arquitectura de información

### El bottom bar NO se toca

5 destinos es el límite de Material. Un sexto degrada el objetivo táctil de los otros cinco y, peor, le daría a "Explorar" peso permanente de nivel superior, contradiciendo el eje del producto.

Único cambio cosmético recomendado: el ícono de Rutinas es `Icons.Outlined.Star`, que semánticamente dice "favoritos". Debería ser `FitnessCenter`.

### Estructura: segmented control dentro de Rutinas

```
[Rutinas] (tab del bottom bar)
   ├── Mis rutinas   ← SIEMPRE el sub-tab por defecto, sin excepción
   └── Explorar
         ├── Bloque 1: "Encuentra tu programa"
         │     ├── Tarjeta CTA → program_wizard
         │     ├── Carrusel de 6-9 programas
         │     └── link "Ver todos" → program_catalog
         └── Bloque 2: "Ejercicios"
               └── Grilla de 13 grupos musculares → exercise_library
```

Un sub-tab dice *"explorar es una herramienta dentro de tus rutinas"*, no *"tus rutinas son una de las cosas que hay"*. La diferencia es exactamente la tesis del producto.

### Rutas nuevas (`Screen.kt`)

| Ruta | Qué es |
|---|---|
| `program_wizard` | Flujo modal full-screen de 4 preguntas |
| `program_catalog` | Lista completa de programas — destino del "ver todos", **no** el destino primario |
| `program_detail/{programId}` | Ficha: para quién / para quién NO, semanas, días, equipamiento, y **la lista completa de días con sus ejercicios visible antes de comprometerse**. CTA "Usar este programa" |
| `exercise_library` | Biblioteca navegable por grupo muscular (reutiliza `ExerciseCatalogRepository`) |
| `exercise_detail/{catalogExerciseId}` | Ficha del ejercicio + botón "Agregar a una rutina" |

### El `ExercisePickerBottomSheet` se queda donde está

No unificar la hoja con la biblioteca: son dos trabajos distintos. La hoja es *"estoy armando esta rutina, dame el ejercicio rápido"* (tarea, contexto cargado, quiero salir pronto). La biblioteca es *"quiero ver qué hay"* (exploración, sin contexto, quiero quedarme). Comparten el componente de item, no la pantalla.

Pero `exercise_detail` con su botón "Agregar a una rutina" convierte el catálogo de selector pasivo en **punto de entrada de creación** — el mecanismo que le da a un novato una forma de armar su rutina sin enfrentar un formulario vacío.

**Hoy la biblioteca de 64 ejercicios curados solo es alcanzable como `ModalBottomSheet` dentro de `RoutineDetailScreen`: no puedes ver "qué ejercicios de espalda hay" sin antes haber creado una rutina.** Es exactamente lo que Lyfta hace bien y aquí ya está construido — solo está en el lugar equivocado.

---

## 4. Los tres niveles sin partir la app en dos

**Principio: el nivel no es un modo ni una pantalla de configuración. Es un default de contenido y un orden de revelado.** La app es una sola; cambia qué se muestra primero y qué se explica.

Se deriva de la pregunta de experiencia (wizard u onboarding), se guarda en `users/{uid}.trainingLevel`, y es editable en Perfil en una línea sin drama.

| | Novato (0-3 meses) | Intermedio (3-12) | Pro (12+) |
|---|---|---|---|
| Estado vacío | Wizard como tarjeta primaria, "Prefiero armarla yo" como secundaria **visible** | Lista normal | Lista normal |
| RIR en `ActiveSession` | **Oculto** | Habilitado, con 1 pantalla de explicación la primera vez | Habilitado |
| Series por grupo en `RoutineDetail` | Oculto (ruido sin criterio) | Visible, gratis | Visible, gratis |
| Sugerencia proactiva de programas | Sí, en vacío | No | **Nunca** |

**Por qué el novato no ve RIR** (entrenador, regla dura): los principiantes estiman consistentemente mal su proximidad al fallo — creen tener 0 en reserva cuando tienen 4-5. Pedirle RIR a alguien en su primera semana genera **dato basura que después envenena el propio motor de progresión**. `targetRir` se diseña nullable y queda en `null` para todo programa de nivel principiante. Se habilita a los 2-3 meses, y ahí sí es el diferenciador.

### Los 4 mecanismos que protegen el eje de personalización

1. **"Mis rutinas" es siempre el sub-tab por defecto, incluso vacío, incluso para el novato — y el estado del segmented control NO se persiste entre sesiones.** Es la decisión más importante del rediseño completo: la app abre en lo tuyo, siempre. Explorar se busca, no se recibe.
2. **Todo programa se copia, nunca se referencia.** "Usar este programa" crea rutinas propias en `routines/` con `sourceTemplateId` solo para analítica. Cero candados, cero "rutina oficial no editable", cero badge de "plantilla". Copy del confirm, literal:
   > Se agregarán 4 rutinas a **Mis rutinas**.
   > Puedes cambiar ejercicios, series y días cuando quieras — son tuyas.
3. **La primera edición se celebra.** Cuando el usuario cambia el primer ejercicio de una rutina que vino de plantilla, snackbar único: **"Ahora es tu rutina."** Es Self-Determination Theory aplicada literalmente: la autonomía se refuerza en el instante en que se ejerce, no en un texto de marketing.
4. **Ningún programa aparece nunca en el Dashboard.** El Dashboard sigue mostrando *tu* rutina de hoy y nada más.

---

## 5. El wizard de 4 preguntas

Nombre en UI: **"Arma mi plan"**. Ni "recomendador" ni "IA".

**No debe llamar a Gemini.** Es matching determinista sobre 6-9 plantillas: gratis, instantáneo, explicable, no consume la cuota de IA del §3, y es la función más fácil de testear del proyecto.

Barra "1 de 4". Botón X arriba-izquierda que sale sin guardar, **sin diálogo de confirmación**.

**P1 — Días reales** (primera porque es la que más restringe el set de plantillas y la más fácil de responder)
> ### ¿Cuántos días a la semana puedes entrenar de verdad?
> Sé realista. Un plan de 3 días que cumples vale más que uno de 6 que abandonas.
>
> `2` `3` `4` `5` `6`

**P2 — Equipamiento**
> ### ¿Dónde vas a entrenar?
> [Gimnasio completo] [Gimnasio básico — mancuernas, barra, poleas] [Casa con mancuernas] [Solo mi peso corporal]
>
> *(bajo la última)* También sirve. Hay programas para eso.

Crítico: las rutinas actuales son ~100% máquinas de gimnasio completo (§4 del roadmap). Un wizard que devuelva eso a alguien que entrena en casa es **peor que no tener wizard** — genera una expectativa y la rompe en la primera sesión.

**P3 — Experiencia** (fija `trainingLevel` y por tanto si RIR se habilita)
> ### ¿Cuánto llevas entrenando con pesas?
> [Estoy empezando] [Algunos meses] [Más de un año] [Varios años, sé lo que hago]
>
> No hay respuesta mejor. Solo cambia por dónde te conviene partir.

La línea de sub-copy no es adorno: sin ella la gente sobredeclara su nivel por vergüenza y el gate de RIR se rompe solo.

**P4 — Objetivo**
> ### ¿Qué quieres lograr en los próximos 3 meses?
> [Ganar músculo] [Bajar grasa manteniendo músculo] [Ser más fuerte] [Estar sano y activo]

Horizonte explícito de 3 meses, no "tu objetivo" abstracto: acota expectativas y es la vacuna de copy contra el "transforma tu cuerpo en 30 días" vetado en §9.

**Resultado — exactamente 2 recomendaciones**

Cada tarjeta: nombre · 1 línea de para-quién · `4 días · 6 semanas · gimnasio completo` · los días con sus nombres visibles · y, no negociable, **"Por qué este"** con una razón concreta:

> Entrena cada grupo 2 veces por semana, que es lo que más rinde cuando puedes ir 4 días.

CTA por tarjeta: **"Ver el plan completo"** → `program_detail`. **No "Empezar" directo** — el usuario tiene que ver los ejercicios antes de comprometerse. Abajo, dos links del mismo tamaño: *"Ver todos los programas"* · *"Prefiero armar la mía desde cero"*.

2 opciones y no 1 es lo que hace que el resultado se sienta elegido y no impuesto (autonomía, SDT). 3+ reintroduce la parálisis que se quiere evitar.

### Conexión con el onboarding de 8 pantallas — no se duplica nada

- **El onboarding es la fuente.** Guarda `goal`, `trainingLevel`, `equipment`, `daysPerWeek` en `users/{uid}`.
- **La pantalla 7 del onboarding se reemplaza por el resultado del wizard.** Los cards hardcodeados actuales (`DAYS_5` / `PPL` / `FULL_BODY` en `OnboardingViewModel.kt`) pasan a ser 3 de las 6-9 plantillas del catálogo. Se conserva la 4ª opción (hoy `OnboardingPlan.NONE`) como *"Prefiero armar la mía"* con el mismo peso visual.
- **El wizard solo se muestra completo a quien no tenga esos campos.** Si ya los tiene, "Arma mi plan" abre directo el resultado con encabezado editable:
  > Basado en: 4 días · Gimnasio completo · Más de un año · Ganar músculo — **[Cambiar]**

Nunca se le pregunta dos veces lo mismo al mismo usuario. Ese es todo el criterio.

---

## 6. Modelo de datos

### 6.1 Plantilla global ≠ instancia del usuario

No meter las prediseñadas en `routines/` con un `userId`. Se necesita versionar, corregir errores en producción y que el usuario edite su copia sin romper la plantilla.

**Nueva colección `program_templates/`** (global, sin userId, mismo patrón que `exercise_catalog` + `ExerciseCatalogSeeder`):

```
ProgramTemplate:
  id, slug, name, subtitle, version: Int
  level: TrainingLevel          // BEGINNER | INTERMEDIATE | ADVANCED
  goal: TrainingGoal            // HYPERTROPHY | STRENGTH | FAT_LOSS | GENERAL_HEALTH | POSTURE
  splitType: SplitType          // FULL_BODY | UPPER_LOWER | PPL | TORSO_PIERNA | HYBRID
  daysPerWeek: Int
  durationWeeks: Int            // 0 = perpetuo
  estimatedSessionMinutes: Int
  equipmentProfile: EquipmentProfile   // FULL_GYM | MACHINES_ONLY | HOME_DUMBBELL | MINIMAL
  weeklySetsPerMuscle: Map<String, Int>  // PRECALCULADO Y AUDITADO, no derivado en runtime
  minExperienceMonths: Int
  contraindicatedFor: List<String>       // "lumbar", "hombro", "rodilla"
  deloadEveryWeeks: Int?
  authorNote: String
  isPublished: Boolean, publishedAt: Long
```

`weeklySetsPerMuscle` va guardado y revisado a mano, no calculado. Es la red de seguridad contra el hallazgo #1 del roadmap (martes etiquetado "Glúteos" con cero ejercicios de glúteo): **si el número declarado no cuadra con la suma real de los ejercicios, la plantilla no se publica.** Es un test unitario de 20 líneas que evita repetir el mismo bug en 9 programas nuevos.

**Subcolección `days/`:**

```
ProgramDay:
  dayIndex: Int                 // 1..daysPerWeek — NO día de semana fijo
  name, focus: String
  muscleGroups: List<String>
  sessionType: SessionType      // STRENGTH | CARDIO | MOBILITY | REST
  isOptional: Boolean
```

Hoy `Routine.daysOfWeek` amarra la rutina a lunes-viernes. Un programa de 3 días no debe decir "lunes, miércoles, viernes" — debe decir "Día 1, 2, 3" y que el usuario los ancle a su semana al iniciarlo. Es la diferencia entre *"no pude entrenar el lunes, ya perdí"* y *"el día 1 lo hago cuando pueda"*.

### 6.2 El cambio central: la prescripción como dato

```
ProgramExercise:
  order: Int
  catalogExerciseId: String, nameSnapshot: String
  role: ExerciseRole            // PRIMARY | SECONDARY | ACCESSORY | CORE | FINISHER
  targetSets: Int
  repMin: Int, repMax: Int      // ← reemplaza el "10–12" del texto libre
  targetRir: Int?               // ← nullable; null para BEGINNER
  restSeconds: Int              // ← no existe hoy
  tempo: String                 // "3010", "" = libre
  isUnilateral: Boolean         // ← "8 por lado" ≠ 8 reps. Hoy se cuenta mal
  durationSecondsMin/Max: Int?  // TIMED
  cardioMinutes: Int?, cardioIntensity: CardioIntensity?
  progressionRule: ProgressionRule  // DOUBLE_PROGRESSION | LINEAR_LOAD | RIR_AUTOREG | HOLD | NONE
  loadIncrementKg: Double       // absoluto, NUNCA porcentual
  substituteCatalogIds: List<String>
  supersetGroup: String
  weekOverrides: List<WeekOverride>

WeekOverride:
  weekIndex: Int, setsDelta: Int, targetRir: Int?, loadPercent: Double?, isDeload: Boolean
```

`role` no es decorativo: define automáticamente el descanso (PRIMARY 150-180s, ACCESSORY 60-90s) y la regla de progresión (PRIMARY progresa carga, ACCESSORY progresa reps primero). Ahorra prescribir 40 campos a mano.

**`loadIncrementKg` absoluto y no porcentual es deliberado:** en Chile los gimnasios de barrio tienen discos de 2.5 y 5 kg, y las mancuernas saltan de 10 a 12 a 14. Un "+2.5%" produce números imposibles de cargar. Ese es literalmente el mecanismo por el cual Fitbod se gana la queja #1 documentada de "sugerencias de peso poco confiables".

### 6.3 Cambios en modelos existentes

**`Routine`**: `+ templateId: String, templateVersion: Int` (`""` = rutina propia) · `+ level, goal, splitType, equipmentProfile` · `+ currentWeek: Int, startedAt: Long` · `+ isCustomized: Boolean` (el usuario tocó algo → no auto-actualizar desde plantilla) · `+ dayIndex: Int` · **`daysOfWeek` editable desde la UI (bug 1.1)**.

**`Exercise`**: los mismos campos prescriptivos (`repMin`, `repMax`, `targetRir`, `restSeconds`, `isUnilateral`, `progressionRule`, `loadIncrementKg`, `substituteCatalogIds`) + `sourceProgramExerciseId`. Sin esto, al copiar la plantilla a la rutina del usuario se pierde toda la prescripción y volvemos al punto de partida.

**Migración de `notes`**: parsear una vez con regex `\d+\s*[-–]\s*\d+` y **dejar `notes` intacto** — no destruir el texto del usuario.

**`SetRecord`** (en `WorkoutSession.kt`), dos campos que faltan y valen mucho:

```
+ isWarmup: Boolean = false
+ targetRepMin/targetRepMax/targetRir: Int?   // snapshot de lo prescrito ESE día
```

`isWarmup` no es un detalle. Hoy toda serie registrada cuenta como volumen efectivo. Cuando se construya el dashboard de volumen por grupo muscular (§5 del roadmap), las series de calentamiento van a inflar el conteo de forma **invisible y silenciosa** — el mismo tipo de error que el hallazgo #1, pero sin un nombre de rutina que lo delate. Y el motor RIR va a tratar un calentamiento con RIR 5 como serie efectiva fallida.

**`CatalogExercise`**: `+ equipmentCategory: EquipmentCategory` · `+ movementPattern: MovementPattern` · `+ isUnilateral, isCompound: Boolean` · `+ defaultRepMin/Max, defaultRestSeconds` · `+ skillLevel: SkillLevel` · `+ axialLoad: Boolean` · `+ contraindicatedFor: List<String>` · `+ substituteIds: List<String>` · `+ setupNote: String`.

`axialLoad` + `contraindicatedFor` es lo que hace **ejecutable** la pantalla 5 del onboarding (lesiones). Sin estos campos, preguntar por lesiones es teatro: recolectas el dato y no puedes actuar sobre él.

---

## 7. Catálogo de programas: 6-9, no 30

La queja documentada contra JEFIT (§03 de la investigación) es "catálogo tan grande que abruma". Boostcamp tiene 11.000 programas. **6-9 curados no es una limitación a esconder: es la postura.**

### Novato (0-6 meses)

| Programa | Split | Días | Objetivo | Semanas | Por qué |
|---|---|---|---|---|---|
| **Base Full Body** | Full body | 3 | Hipertrofia / salud | 8 | Frecuencia 3x por grupo con solo 3 días. Ataca directo el hallazgo #5 del roadmap (las rutinas actuales son 1x/semana). 6-7 ejercicios, 45-55 min, reps 8-12, RIR null, descanso 90-120s, doble progresión |
| **Primera vez en el gym (Máquinas)** | Full body | 3 | Salud general | 8 | Mismo esqueleto, `MACHINES_ONLY`. Es el perfil real de las 5 rutinas actuales, y es el correcto para quien llega solo a un gimnasio chileno de barrio y no se atreve al rack. La máquina no es "peor": es el andamio que permite entrenar sin que nadie corrija la técnica |
| **Mínimo Viable** | Full body | 2 | Salud general | Perpetuo | Para quien dice "no tengo tiempo". Dos días bien hechos ganan a cinco abandonados en la semana 3 |

Los tres en variante **`HOME_DUMBBELL`**. "Base Full Body" además en **`MINIMAL`** (peso corporal + banda) — el único perfil que funciona para quien entrena en la plaza o el departamento.

### Intermedio-avanzado (6 meses - 2 años)

| Programa | Split | Días | Objetivo | Semanas |
|---|---|---|---|---|
| **Torso/Pierna 4 días** | Upper/Lower | 4 | Hipertrofia | 12 (3 bloques + deload) |
| **Empuje/Tirón/Pierna** | PPL | 5-6 | Hipertrofia | 12 |
| **Fuerza en los Básicos** | Full body fuerza | 3 | Fuerza | 12 |
| **Recomposición + Z2** | Upper/Lower | 4 + 2 cardio | Pérdida de grasa | 12 |

**Torso/Pierna 4 días** es el que más falta le hace a la app hoy: 12-16 series semanales por grupo grande con frecuencia 2x, el estándar que espera cualquiera que ya entrena en serio y que las rutinas actuales no entregan.

**Recomposición + Z2** merece existir por una razón de producto, no solo de entrenamiento: es el único programa que justifica el cruce entrenamiento↔macros del módulo de nutrición. En déficit la prescripción cambia de verdad (mantener carga, recortar ~20% del volumen accesorio, cardio Z2 en sesión separada, RIR más conservador). Sin ese ajuste, "programa de pérdida de grasa" es el mismo programa con otro nombre — y eso sí es marketing vacío.

### Pro

| Programa | Split | Días | Objetivo | Semanas |
|---|---|---|---|---|
| **Torso/Pierna Periodizado** | Upper/Lower | 4-5 | Hipertrofia | 12 (acumulación RIR 3→1, deload semana 5 y 10) |
| **PPL con Especialización** | PPL | 6 | Hipertrofia dirigida | 8 (1 grupo rezagado: +6 series, −4 en otro) |

Peaking de fuerza para powerlifting queda **fuera del MVP**: segmento chico y exige que el modelo soporte %1RM y tests de máximo — otro proyecto.

**Total v1: 9 programas × variantes de equipamiento ≈ 18-20 objetos que auditar.** Con 30 no alcanzas a revisar ninguno.

### Riesgo legal — se subestima siempre

**No publicar programas de terceros con su nombre**: nSuns, GZCLP, PHUL, **5/3/1 (marca registrada activa)**. Boostcamp tiene acuerdos de licencia con coaches; GymTracker no. Usar nomenclatura descriptiva propia y metodología genérica de dominio público (full body 3 días, upper/lower 4 días, empuje/tracción/pierna 6 días). Es gratis hacerlo bien y caro hacerlo mal.

---

## 8. Biblioteca de ejercicios

Estado actual: `ExerciseCatalogSeeder.kt` tiene **64 ejercicios** — Espalda 7, Pecho 7, Hombros 7, Core 9, Bíceps 6, Tríceps 5, Cuádriceps 5, Glúteos 5, Isquios 4, Cardio 4, Abductores 2, Gemelos 2, Lumbar 1. Base decente con dos problemas estructurales.

### Taxonomía: tres ejes, no uno

**Eje 1 — Grupo muscular**, con correcciones:
- **Separar "Deltoides posterior" de "Hombros".** Sin eso nunca se podrá detectar automáticamente el gap que el roadmap ya marcó a mano (ningún rear delt el jueves): con "Hombros" como bolsa única, 7 series de laterales tapan 0 de posterior.
- Agregar **"Trapecio"** y **"Antebrazo/Agarre"**.
- Dividir **Core** en subgrupos (anti-extensión / anti-rotación / anti-flexión lateral / flexión), o los 9 ejercicios de core van a producir programas con tres planchas y cero anti-rotación.

**Eje 2 — Patrón de movimiento** (no existe hoy, el más valioso):
`EMPUJE_HORIZONTAL, EMPUJE_VERTICAL, TRACCION_HORIZONTAL, TRACCION_VERTICAL, DOMINANTE_RODILLA, DOMINANTE_CADERA, UNILATERAL_PIERNA, ANTI_EXTENSION, ANTI_ROTACION, ANTI_FLEXION_LATERAL, AISLAMIENTO, LOCOMOCION`

Habilita (a) sustitución inteligente de verdad — cambiar hip thrust por peso muerto rumano es correcto, cambiarlo por patada de glúteo en polea no es equivalente — y (b) auditoría de balance del programa (ratio empuje:tracción ≈ 1:1, que es la mitad de por qué a la gente le duele el hombro).

**Eje 3 — Categoría de equipamiento.** El campo `equipment` actual es string libre con ~24 valores distintos: "Polea", "Poleas", "Polea alta", "Polea baja", "Máquina lateral", "Predicador"... Es una etiqueta bonita, **no es filtrable**. No se puede responder *"¿qué puedo hacer si solo tengo mancuernas?"*, y por lo tanto **no se puede generar la variante "casa" de ningún programa**.

Agregar `equipmentCategory` como enum de 7 valores: `PESO_CORPORAL, MANCUERNAS, BARRA, MAQUINA, POLEA, BANDA, CARDIO`. Mantener `equipment` como texto para mostrar.

### Mínimos por grupo (v1: ~115-130 ejercicios, no 800)

| Grupo | Mín. | Nota |
|---|---|---|
| Espalda (dorsal) | 10 | mín. 3 tracción vertical, 4 horizontal |
| Deltoides posterior + Trapecio | 6 | hoy prácticamente inexistente |
| Pecho | 10 | plano/inclinado × barra/mancuerna/máquina/polea |
| Hombros (ant/lateral) | 8 | |
| Bíceps | 6 | ya casi cubierto |
| Tríceps | 7 | mín. 2 con brazo sobre la cabeza (cabeza larga) |
| Cuádriceps | 10 | mín. 2 unilaterales |
| Isquiotibiales | 8 | mín. 3 dominante de cadera, no solo curl |
| Glúteos | 10 | |
| Aductores/Abductores | 5 | |
| Gemelos | 4 | de pie y sentado (sóleo) son distintos |
| Erectores/Lumbar | 5 | hoy hay 1 |
| Core (4 subgrupos) | 14 | |
| Cardio | 6 | |
| Antebrazo/agarre | 3 | |

**Regla dura de publicación:** cada grupo debe tener al menos un ejercicio en `PESO_CORPORAL` y uno en `MANCUERNAS`, o la variante "casa" de cualquier programa que lo incluya no se puede construir. Hoy Gemelos solo existe en máquina y prensa — la variante casa de cualquier programa de piernas ya nace rota.

**Orden dentro de cada grupo:** compuestos primero, con etiqueta de una palabra por ejercicio — `Básico` / `Accesorio`. Es dato, no opinión, y evita que un novato arme un día de pecho con 4 ejercicios de aislamiento.

`skillLevel` es lo que evita el problema de JEFIT sin recortar el catálogo: el novato ve 6 opciones filtradas por defecto con un toggle "ver todos", no 800.

### Dos problemas de credibilidad a resolver

**1. `mediaUrl` apunta a una búsqueda de YouTube**, no a un video:

```kotlin
mediaUrl = "https://www.youtube.com/results?search_query=jalon+al+pecho+tecnica+correcta+maquina"
```

Aceptable para uso personal. **Para un producto de pago con rutinas prescritas no lo es**: el primer resultado cambia con el tiempo y puede ser cualquier cosa, incluida técnica derechamente peligrosa. Si un novato se lesiona siguiendo un video que la app le "mostró", el matiz de que era un link de búsqueda no salva a nadie.

**2. No hacer biblioteca de video.** Es el ítem donde el costo es más alto y la ventaja más imposible (Lyfta tiene 5.000 ejercicios con video HD). Ilustración estática o animación simple es suficiente — Strong ganó con ~200 ejercicios preset. **v1 sin video, con notas de técnica escritas de verdad en `CatalogExercise.notes`** (hoy subutilizadas), y **no vender "biblioteca con video" hasta tenerlo**.

---

## 9. Dónde va el paywall, físicamente

**Dos puntos, ninguno más:**

1. **Pie de `RoutineDetailScreen`**, bajo la lista de ejercicios: bloque **"Cómo se ve tu semana"** con el conteo real por grupo (gratis) + una fila con candado. Aparece **solo cuando la rutina tiene ≥4 ejercicios** — con menos, el bloque estaría casi vacío y sería una promesa hueca.
2. **Segundo toque** del botón "Cambiar por otro" dentro de la misma rutina (el primero es gratis, con contador visible antes de usarlo; el botón nunca desaparece).

**Regla dura: cero paywall en la primera visita a `RoutineDetail`, cero durante el flujo "Usar este programa", cero en el resultado del wizard.** Los tres son momentos de valor; un candado ahí es exactamente lo que convierte una demo en un bait.

**Capa gratis de la auditoría:** el primer hallazgo **nunca va borroso**. "2 hallazgos más" con candado. Es el patrón de "prueba social de sí mismo" del roadmap §2 aplicado a datos de entrenamiento.

---

## 10. Estados vacíos y transición

Hoy hay **un** estado vacío (dos líneas centradas sin CTA, `RoutinesScreen.kt:147-155`) para tres poblaciones distintas. Hacen falta tres.

**A. Usuario nuevo sin rutinas**
> ### Todavía no tienes rutinas
> Puedes armarla tú, ejercicio por ejercicio, o partir de un plan hecho y cambiarlo a tu gusto.
>
> **[ Crear mi rutina ]**   **[ Ver planes ]**
>
> *Responder 4 preguntas y que te sugiera dos*

"Crear mi rutina" va primero y a la izquierda porque es el eje del producto y la lectura en F pone el peso arriba-izquierda. "Ver planes" está al lado con el mismo tamaño, pero **no gana el default**.

**B. Usuario nuevo que sí eligió plan en onboarding** — nunca ve estado vacío. Ve sus 3-5 rutinas y, arriba de la lista, **una sola vez**, tarjeta descartable:
> **Estas rutinas ya son tuyas.**
> Cambia ejercicios, series o días cuando quieras — nada está fijo.
>
> [ Entendido ]  [ Ver cómo ]

Probablemente la pieza de copy más importante del rediseño: impide que el usuario perciba las rutinas del onboarding como "de la app" en vez de "mías".

**C. Rutina vacía** (`RoutineDetail` sin ejercicios) — hoy es un callejón sin salida (`RoutineDetailScreen.kt:213-223`). Reemplazar por:
> ### Esta rutina está vacía
> Agrega ejercicios del catálogo o mira qué hay por grupo muscular.
>
> **[ Agregar ejercicio ]**  **[ Explorar por músculo ]**
>
> *(si la rutina tiene `muscleGroups`)* → **Ver ejercicios de Pecho**

Ese tercer atajo usa el dato que el usuario ya dio en vez de pedírselo otra vez. Es la diferencia entre un formulario y un asistente.

### Transición para el que ya tiene rutinas propias

**Regla de oro: para él, nada cambia de lugar. Solo aparece una cosa nueva, y está apagada.**

1. Primera apertura tras el update: "Mis rutinas" seleccionado, lista idéntica, chips de plan intactos. Lo único nuevo es el segmented control arriba — **sin badge, sin punto rojo, sin animación, sin tooltip**.
2. **Cero coach marks, cero modal de "¡Novedades!"**. Un usuario con 5 rutinas propias no necesita que le vendan un catálogo de prediseñadas. Ese modal solo comunica *"creemos que lo estabas haciendo mal"*.
3. **La única mención proactiva, una vez:** la primera vez que entra a `RoutineDetail` de una rutina existente, aparece al pie el bloque "Cómo se ve tu semana" con su conteo real. Es un regalo, no una venta: le muestra algo verdadero sobre lo que *él* construyó. Si le falta un grupo lo ve solo, y el camino natural desde ahí es la biblioteca. **La entrada a Explorar la construye el propio dato del usuario, no un banner.**
4. **Los usuarios existentes no se re-clasifican por nivel.** Sin `trainingLevel`, se asume intermedio (RIR habilitado, sin sugerencias). Nunca preguntarle "¿eres principiante?" a alguien con 40 sesiones registradas.
5. **`plan` (string libre) se conserva tal cual y sigue funcionando.** Migrar sus carpetas sin pedírselo es tocar su trabajo, y eso sí se siente como degradación.

**Trade-off explícito y asumido:** la adopción de "Explorar" entre usuarios existentes va a ser baja, probablemente <15%. **Está bien y es intencional.** Explorar es para el usuario nuevo que hoy se cae en el estado vacío. Medir adopción sobre la cohorte de instalaciones nuevas, **no sobre la base total**, o la métrica va a declarar fracaso mientras la feature funciona en el segmento correcto.

---

## 11. Posicionamiento y copy

**El ángulo: el enemigo nunca fue la plantilla. Era la página en blanco.**

Hoy la app confunde "personalización total" con "empieza de cero", y son cosas distintas: obligar a partir de cero no es autonomía, es abandono. La evidencia lo respalda desde el propio doc de investigación (§02, Stancu et al. 2022): lo que predice adherencia es **poder editar el plan generado**, no tener que generarlo tú. Se está agregando el 90% que faltaba de la promesa de autonomía, no diluyéndola.

**Copy candidato:**

1. *"Empieza de una plantilla o desde cero. En los dos casos, la rutina termina siendo tuya."* → pantalla de catálogo.
2. *"Nueve programas, no once mil. Elegidos, no acumulados."* → ficha/blog. Convierte la debilidad de escala en criterio.
3. *"Otras apps te dan la rutina y te dejan solo. Acá le cambias lo que quieras — y te decimos qué pasó cuando lo hiciste."* → puente exacto entre lo gratis y lo Pro, sin sonar a bloqueo.

**Táctica de tono:** publicar la decisión en voz alta (post de "construyendo en público", Fase 0 de la campaña): *"por qué agregué rutinas prediseñadas si el eje era personalización"*. Nombrar la tensión antes que la nombre un usuario en una reseña de 3 estrellas es la diferencia entre parecer coherente y parecer que copiaste a Lyfta.

**Prohibido en esta sección** (extensión de §9): no llamar "rutina personalizada por IA" a una plantilla curada filtrada por 4 respuestas del wizard. Es el error exacto que se le critica a Fitbod y el segmento que paga lo detecta al primer uso. Llamarlo lo que es: *"te recomendamos un punto de partida"*.

---

## 12. Riesgo competitivo y el foso real

**En cantidad de contenido la batalla está perdida y no hay que jugarla.** Boostcamp: 11.000 programas gratis. Lyfta: 5.000 ejercicios con video HD. Un dev solo no alcanza eso nunca, y el intento produce lo peor de ambos mundos: catálogo mediano, sin curaduría y sin escala.

**Advertencia:** hoy nadie compara GymTracker con Boostcamp en programas. Con 9 programas visibles, sí. Cada uno tiene que aguantar la mirada de alguien que entrena en serio — con la corrección del bug del martes (§0 del roadmap) hecha **antes**, no después.

**La versión defendible, en orden:**

1. **Curaduría explícita** — cada programa con "para quién es / **para quién NO es**". Nadie hace lo segundo, y es lo que un principiante realmente necesita.
2. **Localización — el único foso real.** La biblioteca debe hablar como habla el gimnasio chileno: *multipower/Smith*, *polea/crossover*, *peso muerto rumano*, *sentadilla búlgara*, *jalón al pecho*, *fondos*. Es exactamente el mismo activo que ya se está construyendo para la comida chilena: un buscador que entiende sinónimos regionales (el campo `aliases` de `CatalogExercise` ya existe). **Ninguna app grande hace esto en español; todas traducen del inglés.**
3. **Integración, no catálogo.** Ninguna de las 8 apps conecta el programa con nutrición y medidas. La frase defendible no es "tenemos programas", es *"tu programa sabe cuánto comiste"*.
4. **La auditoría como equalizador.** La ventaja no es tener más programas que Boostcamp: es ser la única que evalúa **el programa que el usuario ya tiene, venga de donde venga.**

### "Entrenadores con nombre y cara" estilo Lyfta

**Veredicto: no para v1. Sí una versión mínima para v2, y no es un marketplace.**

Contra: un coach con audiencia real en Chile no trabaja por visibilidad (el estándar es rev-share 20-30% o fee por programa); producir un programa serio son 10-20 horas de coach + tiempo de estructurarlo + soporte de dudas que llegan al dev, no al coach; **y no es costo de una vez** — el coach espera actualizaciones y promoción continua o se enfría. Riesgo reputacional asimétrico: si el coach se va, hay usuarios a mitad de un programa de 8 semanas; si tiene un escándalo (industria fitness, no es hipotético), la marca lo hereda.

A favor, con el matiz importante: **el precedente que funciona no es Lyfta, es MacroFactor.** Nuckols y Nippard no eran un catálogo de coaches — eran **la credibilidad del producto** y su canal de distribución.

**Versión mínima (v2, post-lanzamiento):**
- **Un solo colaborador**, no un catálogo: entrenador o kinesiólogo chileno con credenciales verificables, del pool de la Fase 0.
- Co-firma **2 de los 9 programas** ("revisado por X, kinesiólogo, Universidad Y"). La señal de credibilidad se obtiene con dos, no con veinte.
- **Contrato simple con licencia perpetua e irrevocable sobre el contenido producido** — si se va, el programa se queda y solo se retira su nombre. Elimina el 80% del riesgo reputacional y cuesta cero.
- Compensación: Pro vitalicio + crédito visible + derecho a promocionarlo. Si pide rev-share, la conversación es de otro tamaño.
- **Declaración SERNAC obligatoria** si recibe cualquier beneficio a cambio de recomendar la app.

---

## 13. Seguridad, credibilidad y disclaimers

### Qué NO prescribir sin conocer lesiones y experiencia

- **Carga axial** (sentadilla con barra, peso muerto, press militar de pie, remo inclinado, hip thrust cargado) a quien marcó **lumbar**. Sustituto por defecto: prensa, hip thrust en máquina, remo con pecho apoyado, press sentado con respaldo.
- **Press vertical, fondos, press tras nuca, aperturas en rango máximo** a quien marcó **hombro**. Fondos y press tras nuca fuera de todo programa BEGINNER por defecto, con o sin lesión declarada.
- **Sentadilla profunda y extensión de cuádriceps a rango completo con carga** a quien marcó **rodilla**.
- **Ningún peso inicial en kg sugerido para un ejercicio que el usuario nunca hizo.** Regla concreta: primera sesión, `initialWeight` vacío y la app dice *"empieza con un peso de tanteo: apunta a terminar la serie sintiendo que te quedaban 3-4 repeticiones"*. Sugerencia numérica solo con **≥2 sesiones registradas del mismo ejercicio**. Ser explícito sobre por qué no sugieres es más creíble que sugerir mal — y es exactamente la queja #1 documentada contra Fitbod.
- **Ningún programa de >4 días/semana** recomendado a quien declaró <6 meses de experiencia. Si lo pide igual, mostrarle el costo real (adherencia) y dejarlo elegir — pero no recomendárselo.
- **`isOptional` y los programas de 2-3 días existen para que fallar la semana no signifique abandonar.** El mayor riesgo para un novato no es la lesión: es el abandono.

### Disclaimers obligatorios y dónde van

1. **Al entrar a "Explorar/Programas"** (una vez, aceptación registrada): *"Estos programas son de carácter general y educativo. No sustituyen una evaluación médica ni kinesiológica. Si tienes una lesión, dolor persistente, estás embarazada o tienes una condición cardiovascular o metabólica, consulta con un profesional antes de comenzar."*
2. **Al iniciar un programa:** confirmación de que respondió lesiones y experiencia. Si no lo hizo, se le pregunta ahí — no se salta.
3. **En cada sustitución por lesión:** *"Sustitución general por patrón de movimiento. No es una indicación de rehabilitación."*
4. **Visible en sesión activa** (una línea, siempre): *"Dolor agudo, punzante o articular: detén la serie. Molestia muscular no es lo mismo que dolor."*
5. **En la ficha del programa:** describe estructura, nunca resultado. *"12 semanas · 4 días · torso/pierna · 14-16 series por grupo"* — nunca *"gana 5 kg de músculo en 12 semanas"*.

---

## 14. ASO y ficha de Play Store

**Hoy la ficha definida** (`GymTracker: Gym + Nutrición` / `Entrena, come y mide tu progreso en una sola app. Sin anuncios entre series.`) **no contiene la palabra "rutinas" en ninguna parte**, y "rutinas de gym" / "rutina gimnasio" / "ejercicios por músculo" son cabezas de búsqueda gruesas en español. Corrección de costo cero:

- **Título (≤30):** mantener `GymTracker: Gym + Nutrición` — "Gym" ya trabaja duro y el cambio arriesga canibalizar marca.
- **Descripción corta (≤80), propuesta:** `Rutinas, registro y nutrición en una sola app. Sin anuncios entre series.`
- **Descripción larga:** un párrafo con "rutinas prediseñadas", "ejercicios por grupo muscular", "biblioteca de ejercicios" + nombres locales de equipamiento. Google Play sí lo indexa.
- **Store Listing Experiments** (gratis, ya identificado como gap en §8) para probar esta descripción corta contra la actual. 14 días mínimo.

**Las 3 capturas hero NO cambian.** La razón es contraintuitiva: el catálogo de programas es **el punto donde eres más débil** frente a la competencia (9 vs. 11.000). Ponerlo en el hero invita exactamente la comparación que pierdes. La sección se gana **la captura #4**, con foco en la auditoría/volumen por músculo — que es donde sí ganas — no en la grilla de programas.

**Honestidad sobre el rol de esta sección:** su contribución principal es **retención D7-D30 y valor percibido del Pro**, no conversión de la ficha. Los tres dolores que sostienen la campaña (fragmentación, comida chilena, sobrevivir un crash) no son esta sección. No sobrevenderla internamente como palanca de lanzamiento.

---

## 15. Plan de trabajo

| # | Qué | Esfuerzo | Por qué en ese orden |
|---|---|---|---|
| **0** | Bug de `daysOfWeek` + selector de días en Add/Edit dialog | ~0.5 día | Bloqueante. Sin esto todo lo demás se construye sobre un loop roto |
| **1** | `repMin`/`repMax`/`restSeconds`/`targetRir` como campos + migración desde `notes` + mostrarlos en `ActiveExerciseFocusCard` y `RoutineDetailScreen` | 2-3 días | Bloqueante de todo lo Pro. **Vuelve utilizables las 5 rutinas actuales esta semana, sin escribir un programa nuevo** |
| **1b** | `isWarmup` en `SetRecord` + `isUnilateral` en `Exercise`/`CatalogExercise` | +0.5 día | Casi gratis junto al #1. Sin ellos el conteo de volumen queda inflado de forma silenciosa |
| **2** | Sub-tab "Explorar" + biblioteca de ejercicios por grupo + `exercise_detail` | 3-4 días | Menor esfuerzo, valor inmediato, **cero riesgo para el usuario existente**. El catálogo ya existe, solo está enterrado |
| **2b** | Enriquecer `CatalogExercise` (equipmentCategory, movementPattern, skillLevel, axialLoad…) + subir de 64 a ~115 ejercicios + arreglar `mediaUrl` | 3-5 días | Habilita filtro por equipamiento, sustitución y auditoría. Trabajo de curaduría, no de código |
| **3** | `program_templates/` + 6-9 plantillas + `program_detail` + "Usar este programa" (copia) | 1-1.5 sem | El contenido antes que el recomendador |
| **4** | Wizard determinista de 4 preguntas + reemplazo de la pantalla 7 del onboarding | 3-4 días | Requiere que existan plantillas que recomendar |
| **5** | Bloque "Cómo se ve tu semana" (conteo gratis) + auditoría estructural con 1 hallazgo gratis y el resto con candado | 4-6 días | Primer punto de paywall de la sección. **Depende de la Fase C del roadmap** (billing) |
| **6** | Sustitución inteligente por equipamiento, 1 gratis por rutina | 3-4 días | Segundo punto de paywall. Depende de #2b (movementPattern) |

**Encaje en el roadmap general:** después de la **Fase B** (onboarding extendido) y **antes de la Fase G** (motor RIR) — el motor RIR sin `repRange` ni `targetRir` como datos no tiene sobre qué progresionar. Los pasos 0, 1, 1b, 2 y 2b **no dependen de billing** y pueden correr en paralelo a la Fase C.

---

## 16. Qué medir

| Métrica | Umbral / interpretación |
|---|---|
| % de instalaciones nuevas con ≥1 rutina de ≥4 ejercicios a las 48 h | Objetivo directo del rediseño. Hoy debe estar muy bajo |
| % de usuarios nuevos que inician un programa en 48 h | >40%; si <20%, el wizard está mal calibrado, no el catálogo |
| % que completa el wizard una vez iniciado | Si <70%, sobran preguntas o alguna está mal escrita |
| **% de rutinas con `templateId` que reciben ≥1 edición en 14 días** | **LA métrica del eje del producto.** Si baja de 30%, la app se convirtió en un catálogo de prediseñadas y perdió su tesis |
| Sesiones iniciadas por rutina a 4 semanas, cortado por origen (creada vs. plantilla) | Responde si las plantillas **retienen** mejor o solo **convierten** mejor. No es lo mismo |
| Vistas del bloque de volumen / toques en la fila con candado | Salud del paywall de la sección. Si <8% toca, está mal ubicado o mal escrito — no es que la feature no sirva |
| % de sugerencias del motor RIR aceptadas (no descartadas) | <50% = el motor no es creíble; arreglarlo antes de promocionarlo |
| Menciones de "antes era gratis" en reseñas | **Debe ser 0.** Cualquier ocurrencia es falla de diseño del muro, no de comunicación |
| **Contra-métrica:** retención D7 y sesiones/semana del segmento con ≥3 rutinas preexistentes | Si baja, el rediseño le costó algo al usuario que ya estaba. **Única métrica con poder de veto** |

---

## 17. Resumen ejecutivo

1. **La hipótesis original queda descartada por evidencia**: 0 de 8 competidores cobran por editar una prediseñada, y Lyfta —la app de referencia— la regala.
2. **La app está en desarrollo, sin usuarios**: la matriz gratis/Pro completa está abierta y debe **decidirse y escribirse antes de publicar v1.0**, porque esa ventana se cierra sola y para siempre ([roadmap.md §0.0](./roadmap.md)). El cap de cantidad de rutinas está disponible pero se descarta por decisión: grava la tesis del producto y no cierra por aritmética. Motor de progresión + analítica sobre datos propios siguen siendo la superficie de cobro elegida.
3. **El héroe del paywall es la auditoría estructural de la rutina propia**, no el motor RIR ni la analítica de volumen. Separar por escrito "análisis IA cualitativo" (cuota mensual, cuesta tokens) de "auditoría estructural determinista" (Pro ilimitada, no cuesta nada servirla) **antes** de construir.
4. **Tres bloqueantes antes de cualquier feature nueva**: el bug de `daysOfWeek`, la prescripción como dato, y la separación de los dos productos de auditoría.
5. **No tercer tier. No lifetime. No cambiar las 3 capturas hero.** Sí cambiar la descripción corta de Play: "rutinas" no aparece en ninguna parte.
6. **Coaches con nombre y cara: uno solo, co-firmando 2 programas, con licencia perpetua sobre el contenido.** No un marketplace.
7. **El foso real de esta sección no es el catálogo**: es que la biblioteca hable como habla el gimnasio chileno — el mismo activo que ya se está construyendo para la comida.
8. **La feature que más valor entrega por menos esfuerzo es el paso #1**: mover la prescripción de texto a datos. Vuelve utilizables las 5 rutinas que ya existen, sin escribir un programa nuevo, y desbloquea el timer de descanso por ejercicio, la comparación objetivo-vs-real, el motor RIR y el conteo limpio de volumen.
