# Dirección de las fibras, por grupo muscular

**Esta frase va SIEMPRE en el prompt de encendido.** Sin ella el modelo se inventa la
dirección, y cuando se equivoca la ilustración desinforma: el glúteo con las fibras
invertidas (`valid_fem_glutes_v1`) se veía caído, y el PO lo detectó al primer vistazo.

Con cuádriceps e isquiotibiales salió bien por casualidad — sus fibras son longitudinales,
que es lo que el modelo dibuja por defecto. El riesgo está en los grupos con fibra en
abanico, en diagonal o penniforme.

## La clave NO es `bodyMapId`

`Muscle.kt` colapsa `LUMBAR → "back"` y `ABDUCTORS → "glutes"` porque comparten región en el
mapa de recuperación del Dashboard. Para la ilustración eso no sirve: son músculos distintos
con fibras en direcciones distintas. Son 8 ejercicios que recibirían la frase de un músculo
que no entrenaron.

Esta tabla usa una clave propia, `fiberKey`, que se resuelve desde datos que el catálogo
**ya tiene** — no hay que anotar nada a mano:

| Condición sobre `CatalogExercise` | `fiberKey` |
|---|---|
| `muscleGroup = "Espalda"` y `movementPattern = TRACCION_VERTICAL` | `back_lats` |
| `muscleGroup = "Espalda"` y `movementPattern = TRACCION_HORIZONTAL` | `back_upper` |
| `muscleGroup = "Espalda"` y `AISLAMIENTO` (Encogimientos, Dead Hang) | `back_upper` |
| `muscleGroup = "Lumbar"` | `back_lumbar` |
| `muscleGroup = "Abductores"` | `hip_abductors` |
| `muscleGroup = "Core"` y nombre en {Plancha Lateral, Pallof Press en Polea, Russian Twist con Mancuerna, Suitcase Carry (Paseo Maleta)} | `core_oblique` |
| `muscleGroup = "Cardio"` | ninguna (ver abajo) |
| resto | igual que su `bodyMapId` |

## Tabla

| `fiberKey` | Grupo del catálogo | Ejs. | Vista | Frase para el prompt |
|---|---|---|---|---|
| `core` | Core (recto abdominal) | 10 | frontal | `its fibres run vertically in two columns either side of a central line, crossed by three horizontal tendinous bands between the ribs and the navel` |
| `core_oblique` | Core (oblicuos / antirrotación) | 4 | frontal | `its fibres run diagonally down and forward across the flank, from the lower ribs toward the front of the hip bone, like hands sliding into pockets` |
| `back_lats` | Espalda, tracción vertical | 4 | dorsal | `its fibres sweep up and inward from the lower spine and the top of the hip bone, narrowing into a point under each armpit — wide at the waist, narrow at the armpit` |
| `back_upper` | Espalda, tracción horizontal + encogimientos | 8 | dorsal | `its fibres run inward toward the spine between the shoulder blades — the upper part angling down from the neck to the collarbone, the lower part angling up from the mid-spine — forming a diamond` |
| `back_lumbar` | Lumbar | 3 | dorsal | `its fibres run straight up and down in two thick columns either side of the spine, from the back of the pelvis to the lower ribs, with a groove between them` |
| `chest` | Pecho | 10 | frontal | `its fibres fan out from the breastbone and collarbone and converge into a narrow point at the front of the armpit — the upper fibres angle down, the lower fibres angle up` |
| `shoulders` | Hombros | 10 | ambas | `its fibres wrap over the shoulder from the collarbone, the tip of the shoulder and the shoulder blade, and converge downward into a single point on the outer upper arm` |
| `quads` | Cuádriceps | 10 | frontal | `its fibres run lengthwise down the thigh and angle inward to meet just above the kneecap, with a teardrop-shaped bulge low on the inner side` |
| `glutes` | Glúteos | 10 | dorsal | `its fibres fan out diagonally downward and outward at about 45 degrees, from the back rim of the hip bone and the base of the spine toward the outer side of each thigh — never converging at the centre` |
| `hamstrings` | Isquiotibiales | 8 | dorsal | `its fibres run lengthwise down the back of the thigh from a single point at the sit bone, splitting above the knee toward both sides and leaving a hollow behind the knee itself` |
| `biceps` | Bíceps | 7 | frontal | `its fibres run lengthwise along the front of the upper arm, two heads merging into one rounded belly that narrows into a tendon above the elbow crease` |
| `triceps` | Tríceps | 7 | dorsal | `its fibres run lengthwise down the back of the upper arm — an outer head sweeping high toward the shoulder, an inner head running lower — converging into a broad flat horseshoe just above the point of the elbow` |
| `hip_abductors` | Abductores | 5 | dorsal | `its fibres fan downward from the rim of the hip bone and converge into a point on the bony bump at the side of the hip — a small triangle on the side of the hip, above and in front of the buttock, not on the buttock itself` |
| `calves` | Gemelos | 4 | dorsal | `its two teardrop-shaped heads sit high on the back of the lower leg, split by a central seam, their fibres angling inward into that seam and narrowing into the Achilles tendon` |

Suman 100 ejercicios. Los 6 de Cardio no llevan frase de fibra (ver abajo), y con eso se
cierran los 106 del catálogo.

## Sub-región del deltoides (eje aparte, no es dirección de fibra)

Las tres cabezas del deltoides comparten una sola inserción y una dirección de fibra
equivalente, así que **no conviene partir `shoulders` en tres `fiberKey`**. Lo que cambia
entre ellas es qué parte del casquete se enciende. Va como segunda frase:

| Ejercicios | Frase adicional |
|---|---|
| Elevaciones Frontales | `the light sits on the front face of the shoulder cap` |
| Elevaciones Laterales (máquina, mancuernas, banda), Pike Push-up | `the light sits on the outer face of the shoulder cap` |
| Pájaros / Vuelos Posteriores, Vuelos Posteriores con Banda | `the light sits on the rear face of the shoulder cap` |
| Los 3 press (máquina, barra, mancuernas) | `the light covers the front and outer faces of the shoulder cap` |

## Dónde se detiene el brillo

El modelo llena el segmento completo de la extremidad porque no sabe dónde termina el vientre
muscular y empieza el tendón. Comprobado con el glúteo: la frase de corte bajó el área
encendida un 39 % y movió el borde del brillo de 8 px a 28 px sobre el pliegue.

| `fiberKey` | Frase de corte |
|---|---|
| `glutes` | `The mass stays high, compact and rounded, and the dark crease at the bottom of each gluteal muscle keeps exactly the shape and position it has in this image: the light ends above that crease.` |
| `calves` | `The lit mass stops around mid-calf; the narrow tendon between there and the heel stays dark.` |
| `quads` | `The lit mass stops a hand's width above the kneecap; the knee itself stays dark.` |
| `shoulders` | `The lit mass stops on the outer upper arm, about a third of the way down to the elbow; the rest of the arm stays dark.` |
| `chest` | `The lit mass stops at the front of the armpit; it does not run up onto the collarbone or the neck, and it does not run out onto the shoulder cap.` |
| `back_lats` | `The lit mass stops at the waist; it does not run down over the buttocks.` |
| `core` / `core_oblique` | `The lit mass stops at the hip bones; it does not run down into the groin.` |
| `biceps` | `The lit mass stops above the elbow crease; the crease itself stays dark.` |
| `hamstrings` | `The lit mass stops above the back of the knee; the hollow behind the knee stays dark.` |
| `triceps` | `The lit mass stops at the point of the elbow; the forearm stays dark.` |

Los tres más urgentes son gemelo, cuádriceps y hombro: sin corte, el gemelo se ilumina hasta
el talón y se lee como hinchazón, el cuádriceps enciende la rótula y parece rodilla inflamada,
y el deltoides se derrama por todo el brazo hasta volverse indistinguible de bíceps y tríceps.

## Cardio

Los 6 ejercicios de Cardio (`bodyMapId = null`) no tienen músculo objetivo y **no deben
recibir frase de fibra ni estriaciones**. Encender un grupo concreto para "Trotadora" sería
inventar información. Tratamiento: resplandor difuso sin fibras visibles, en tren inferior y
torso, con la intensidad más baja del set — el usuario tiene que distinguir de un vistazo que
esto no es un ejercicio de un músculo.

## Estado de validación

Revisada por el agente `personal-trainer-expert` (2026-08-05) contra origen, inserción y
dirección de fibra reales, y contra el catálogo completo.

Errores que encontró en la versión anterior, además del reparto por `bodyMapId`:

- **`chest`** decía `fan out horizontally ... toward each shoulder`. El pectoral se inserta en
  el frente de la axila, no en el hombro, y converge en vez de mantenerse horizontal. Tal como
  estaba, pecho y deltoides anterior se fundían en las 10 piezas.
- **`shoulders`** decía `fan downward and outward`. Es el mismo error de signo del glúteo: las
  tres cabezas **convergen** hacia adentro y abajo, a un único punto del húmero.
- **`back`** decía `fan upward and outward`. El dorsal es ancho en la cintura y angosto en la
  axila: converge hacia arriba y adentro.
- **`calves`** decía `run lengthwise`. El gastrocnemio es penniforme — fibras oblicuas hacia
  una costura central. Dibujado como rayas verticales, un gemelo parece una canilla.

Conteos verificados contra `ExerciseCatalogSeeder.kt` (106 ejercicios, no 107).
