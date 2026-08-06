# Anclas oficiales — "Anatomía Luminosa"

Aprobadas por el PO el 2026-08-05. **Todo el catálogo de 106 ejercicios y 12 grupos
musculares se genera desde estos cuatro archivos.** No se regeneran ni se sustituyen sin
decisión explícita del PO.

## Los dos cuerpos

Cuatro bases apagadas, dos por cuerpo. Todas 864×1152.

| Archivo | Vista | Físico |
|---|---|---|
| `cuerpo_masculino_frontal.png` | Frontal | Culturista, lámina anatómica con fibras visibles en todo el cuerpo |
| `cuerpo_masculino_dorsal.png` | Dorsal | Ídem |
| `cuerpo_femenino_frontal.png` | Frontal | Fitness (no culturista), cintura estrecha, caderas anchas, glúteo tonificado, escultura lisa con coleta |
| `cuerpo_femenino_dorsal.png` | Dorsal | Ídem |

La vista frontal cubre pecho, hombros, bíceps, core, cuádriceps y gemelos; la dorsal cubre
espalda, glúteos, isquiotibiales, tríceps, hombros y gemelos.

La app elige uno u otro según el usuario logueado. Los dos estilos **son distintos a
propósito** (decisión del PO): el usuario nunca ve ambos cuerpos a la vez dentro de la app.
Ojo al preparar capturas de tienda, onboarding o marketing, que sí pueden mostrarlos juntos.

Las bases están verificadas apagadas: **0,000 % de píxeles con dominante cálida** en ambas.
Partir de un cuerpo ya encendido arrastra el brillo viejo y desplaza el punto caliente.

## Las dos paletas

El color es parte de la identidad de cada cuerpo. No se mezclan.

| | Hombre — brasa ámbar | Mujer — turquesa |
|---|---|---|
| Núcleo | `#FEBD40` | `#28F7FB` |
| Cuerpo del brillo | `#F17825` | `#00D7DE` |
| Medio | `#AE4722` | `#0E7490` |
| Borde | `#510801` | `#134E4A` |
| Muestra | `muestra_encendido_masculino.png` | `muestra_encendido_femenino.png` |

Las dos muestras son el mismo músculo (cuádriceps) y sirven de vara de medir: cualquier
pieza nueva se compara contra la muestra de su cuerpo.

Las cuatro anclas están validadas encendiendo un músculo real, con **0,000 % de blanco** en
las cuatro: cuádriceps en las frontales, isquiotibiales en el dorsal masculino y glúteos en
el dorsal femenino.

El turquesa ganó una encuesta breve entre magenta, violeta y turquesa; el ámbar quedó
segundo. Magenta y violeta se lavaban a blanco en el núcleo (0,68 % y 1,10 % de píxeles
casi blancos) — el defecto de "parece lámpara" que ya se había rechazado. El turquesa mide
0,00 %.

## Calibración

`calibracion.json` guarda las referencias en píxeles de cada cuerpo. Es lo que permite
proyectar los polígonos de `BodyMap.kt` sobre el render.

No se puede segmentar el cuerpo por umbral: el degradado del fondo llega a ser **más claro**
que el interior del cuerpo. Por eso se miden a ojo, una sola vez por cuerpo, con
`mascara_inpaint.py --overlay`. Es gratis, no gasta API.

Tres parámetros que no son obvios y que costaron un rato entender:

- **`escala_x` y `separacion` son independientes a propósito.** `escala_x` controla el ancho
  de la región; `separacion`, cuánto se aparta del eje. Con un solo parámetro centrado en el
  eje, ensanchar también aleja — y en un cuerpo con las piernas más juntas que el mapa, la
  máscara se sale por fuera del muslo antes de llegar a cubrirlo por dentro. Es exactamente lo
  que pasó con el dorsal femenino.
- **`por_musculo` sobrescribe lo anterior por grupo.** Un solo `escala_x` no sirve para todo
  el cuerpo: lo que calza en el muslo desborda la espalda hacia el fondo. El dorsal femenino
  es el caso extremo (cintura estrecha, muslo ancho) y necesita overrides para `back`,
  `shoulders` y `triceps`.
- El mapeo vertical es **lineal por tramos** entre las cuatro referencias, no una sola escala:
  el torso, el muslo y la pierna baja tienen proporciones distintas a las del mapa. Con una
  escala única, la máscara del muslo aterriza sobre la rodilla.

## Cómo se genera una pieza nueva

```bash
# 1) Máscara desde los polígonos reales de BodyMap.kt — gratis
#    En las anclas dorsales hay que pasar --vista dorsal.
python herramientas/mascara_inpaint.py assets/anclas/cuerpo_masculino_frontal.png <bodyMapId> \
    --salida assets/generadas/inpaint_<musculo>.png \
    --overlay assets/generadas/inpaint_<musculo>_overlay.png

# 2) Mirar el overlay. Si no aterriza, ajustar calibracion.json y repetir. Sigue siendo gratis.

# 3) Encender (~$0,06). El prompt sale de assets/prompts/encendido_<sexo>.txt,
#    sustituyendo {MUSCULO} por el nombre anatómico en inglés.
python herramientas/generar_imagen.py --proveedor fal-gpt2 --calidad medium \
    --ancla assets/anclas/cuerpo_masculino_frontal.png \
    --mascara assets/generadas/inpaint_<musculo>.png \
    --salida assets/generadas/<nombre>_v1.png \
    --prompt "..."
```

**Solo `fal-gpt2` respeta la máscara.** FLUX.2 la ignora y enciende la pierna entera o la
rodilla; FLUX Fill preserva el resto píxel a píxel pero apenas pinta nada dentro. Se pelearon
~20 intentos antes de dar con esto.

GPT Image 2 regenera la imagen completa: la máscara es guía, no garantía (medido, ~12 % de
los píxeles cambian fuera de ella). La coherencia del lote viene de reusar **la misma ancla y
el mismo prompt**, no de que los píxeles queden intactos.

## La dirección de las fibras se especifica siempre

El prompt lleva un hueco `{FIBRAS}` que **no se omite**. Sin él el modelo se inventa la
dirección de la fibra, y cuando se equivoca la pieza desinforma: el primer glúteo femenino
salió con las fibras invertidas y se veía caído. Las frases por grupo están en
[`../prompts/direccion_fibras.md`](../prompts/direccion_fibras.md).

Con cuádriceps e isquiotibiales el problema no aparece — su fibra es longitudinal, que es lo
que el modelo dibuja por defecto. Salta en los grupos con fibra en abanico o diagonal:
glúteo, pectoral, dorsal ancho, deltoides.

Ese documento está **validado por el agente `personal-trainer-expert`** y trae dos cosas más
que hay que respetar:

- **La clave de la tabla es `fiberKey`, no `bodyMapId`.** `Muscle.kt` colapsa `LUMBAR → back`
  y `ABDUCTORS → glutes` (comparten región en el mapa de recuperación), pero son músculos con
  fibras distintas. Son 8 ejercicios que recibirían la instrucción equivocada. `fiberKey` se
  deriva de `movementPattern`, que el catálogo ya tiene.
- **Cada grupo lleva además su frase de corte**, que dice dónde se detiene el brillo. Sin
  ella el modelo llena la extremidad entera: el gemelo se ilumina hasta el talón y el
  cuádriceps enciende la rótula.

## Verificación obligatoria

Además de mirarla, se mide: pico de calor a media altura del músculo, articulaciones oscuras,
y **cero píxeles casi blancos** dentro del músculo. El blanco es lo que convierte la brasa en
lámpara.

## Filtro de contenido

El cuerpo femenino desnudo dispara el filtro de OpenAI con vocabulario corriente de partes del
cuerpo ("thighs", "hips") y con nombres de color cercanos al tono de piel ("coral peach",
"rose red", "orchid") — el mismo texto pasa sin problema con el masculino. La salida es
redactar en términos anatómicos: *"anatomical illustration of a dark sculpted mannequin"*,
*"the quadriceps femoris muscle group"*. Por eso el prompt femenino de `assets/prompts/` está
escrito así.
