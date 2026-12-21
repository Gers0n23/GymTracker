# Guía de estilo visual — "Anatomía Luminosa"

Biblia de arte de todo recurso gráfico generado con IA para GymTracker: ilustraciones de
ejercicio, mapas de grupos musculares, miniaturas, heroes de onboarding/paywall y estados
vacíos. **Nada generado entra a la app sin pasar el flujo de aprobación del §9.**

Decisiones del PO tomadas el 05-Ago-2026: estilo "anatomía luminosa" con músculo trabajado
en ámbar/naranjo (no índigo/cyan), distribución híbrida (§6), y el rediseño incluye tinte de
fondo por sección además del arte (§8).

---

## 1. La seña visual: la brasa

**El músculo que trabajas se enciende desde adentro.**

El cuerpo es una escultura de vidrio ahumado frío e inerte. El músculo que un ejercicio
carga irradia luz desde debajo de la superficie, como una brasa. No es color aplicado
encima: es luz que sale de adentro.

**El color de esa luz depende del cuerpo** (decisión del PO, 05-Ago-2026): ámbar de brasa
para el cuerpo masculino, turquesa para el femenino. Los hex exactos están en
[`assets/anclas/README.md`](../assets/anclas/README.md). El turquesa ganó una encuesta breve
frente a magenta y violeta, que se lavaban a blanco en el núcleo.

Esa metáfora única resuelve tres problemas distintos con el mismo lenguaje:

| Necesidad de producto | Cómo se expresa |
|---|---|
| "Este ejercicio trabaja X" | El músculo X está encendido, el resto frío |
| "Estos son tus grupos musculares" | Cada grupo tiene su lámina con esa región encendida |
| "Este músculo está fatigado / recuperado" | Calor acumulado: apagado = recuperado, caliente = fatigado (§7) |

### Por qué nos diferencia

- **Strong / Hevy**: prácticamente sin ilustración, iconos genéricos. Compiten por datos, no por lo visual.
- **Fitbod**: mapa corporal plano rojo/gris. Funcional pero visualmente pobre — es exactamente donde estamos hoy con `BodyMap.kt`.
- **Freeletics / Centr**: fotografía de atletas reales. Caro, imposible de escalar a 106 ejercicios con coherencia, y obliga al usuario a compararse con un cuerpo modelo.
- **Nosotros**: figura escultórica, no fotográfica. El usuario no se compara con un modelo real — se identifica con la anatomía. Y como es **un sistema de luz, no un elenco de personajes**, escala a cientos de piezas sin perder coherencia. Es la ventaja estructural del enfoque.

> **Corrección 05-Ago-2026.** Esta guía decía antes "figura anónima, sin rostro ni género".
> Las anclas aprobadas **sí tienen género** (hay un cuerpo masculino y uno femenino, y la app
> elige según el usuario logueado) y **sí tienen facciones**, tratadas como volumen escultórico
> y no como retrato. El femenino además lleva silueta de coleta, porque la cabeza calva leía
> demasiado masculina. Lo que se mantiene es que **no son personas identificables**.

### Coherencia con la marca

El logo (`branding/gymtracker-logo.svg`) ya es neón brillando sobre negro. La técnica —
**luz que emerge de la oscuridad** — es el ADN compartido. El logo se queda con la familia
fría (cyan/magenta) como identidad; el ámbar es exclusivo del **contenido** (qué músculo
trabajas). Son complementarios en el círculo cromático, así que se refuerzan en vez de
competir. El cuerpo grafito-azulado hereda la familia fría del logo y hace que el ámbar
resalte al máximo.

---

## 2. Modelos y herramientas

| Uso | Modelo | Vía |
|---|---|---|
| Anclas, ejercicios y mapas corporales | **Nano Banana Pro** (`gemini-3-pro-image`) | `herramientas/generar_imagen.py --modelo pro` |
| Exploración barata, miniaturas, estados vacíos | **Gemini 3.1 Flash Image** (`gemini-3.1-flash-image`) a 1K | `herramientas/generar_imagen.py --modelo flash --tamano 1K` |
| Redimensionar y exportar a WebP | Pillow | `herramientas/optimizar_asset.py` |

**Costo por imagen** (tarifas verificadas 05-Ago-2026): Pro cuesta **$0,134 tanto en 1K como
en 2K** — por eso con Pro se genera *siempre* a 2K, bajar la resolución no ahorra nada.
Flash cuesta $0,067 en 1K y $0,101 en 2K.

La consecuencia práctica es que Flash **no** es el "modelo de producción barato" que uno
esperaría: a 2K es solo ~25 % más barato que Pro, y además cobra el doble de tokens por cada
imagen ancla de entrada (1120 vs 560), así que en un flujo con 2-3 anclas la diferencia casi
desaparece. **Usa Pro para todo lo que se ve grande** (ejercicios, mapas corporales, heroes);
Flash a 1K solo para miniaturas, estados vacíos y para explorar variantes antes de
comprometerse.

### Dónde va la key

En el archivo **`.env` de la raíz del repo** (está en `.gitignore`, nunca se sube). Copia
`.env.example` como `.env` y reemplaza el placeholder:

```bash
cp .env.example .env    # luego edita .env y pega tu key
```

También se acepta la variable de entorno `GEMINI_API_KEY`, que tiene precedencia sobre el
`.env` por si necesitas sobrescribirla puntualmente.

**No uses `local.properties`**: Android Studio lo regenera y borraría la key.

Ojo con el saldo: el prepago del Gemini API **no se comparte entre proyectos**. La key debe
emitirse dentro del proyecto que tiene saldo. Ver `docs/plan-recursos-graficos.md` §0.1.

La salida cruda va a `assets/generadas/` (staging, ignorado por git); lo aprobado se optimiza
y se copia a su destino final.

```bash
# generar
python herramientas/generar_imagen.py \
    --prompt-file assets/prompts/<ficha>.txt \
    --salida assets/generadas/<nombre>_v1.png \
    --ancla assets/anclas/estilo_maestro.png \
    --aspecto 3:4 --tamano 2K --modelo pro

# aprobar → asset final
python herramientas/optimizar_asset.py assets/generadas/<nombre>_v1.png \
    --preset ejercicio --salida app/src/main/res/drawable-nodpi/ej_<slug>.webp
```

---

## 3. Anclas obligatorias

**Nunca se genera a ciegas.** Salvo las anclas maestras mismas, toda generación adjunta al
menos un ancla ya aprobada, para que el estilo se herede en vez de reinventarse.

Las anclas viven en `assets/anclas/` y están documentadas en detalle en su propio
[README](../assets/anclas/README.md), que es la fuente de verdad de rutas, paletas y
calibración. Aquí solo el resumen.

### Aprobadas por el PO el 05-Ago-2026

| Ancla | Archivo | Para qué |
|---|---|---|
| Cuerpo masculino frontal | `assets/anclas/cuerpo_masculino_frontal.png` | Base **apagada**. Pecho, hombros, bíceps, core, cuádriceps, gemelos. |
| Cuerpo masculino dorsal | `assets/anclas/cuerpo_masculino_dorsal.png` | Base **apagada**. Espalda, glúteos, isquios, tríceps. |
| Cuerpo femenino frontal | `assets/anclas/cuerpo_femenino_frontal.png` | Base **apagada**. Ídem frontal, cuerpo femenino. |
| Cuerpo femenino dorsal | `assets/anclas/cuerpo_femenino_dorsal.png` | Base **apagada**. Ídem dorsal, cuerpo femenino. |
| Muestra encendida hombre | `assets/anclas/muestra_encendido_masculino.png` | Vara de medir de la paleta ámbar |
| Muestra encendida mujer | `assets/anclas/muestra_encendido_femenino.png` | Vara de medir de la paleta turquesa |

**Dos cuerpos, dos paletas.** La app elige el cuerpo según el usuario logueado, y el color va
atado al cuerpo: **ámbar de brasa para el masculino, turquesa para el femenino**. No se
mezclan. Los físicos también difieren a propósito (culturista / fitness), decisión del PO
tomada sabiendo que ambos nunca aparecen juntos dentro de la app.

Las bases **tienen que estar apagadas**, verificado en números (0,000 % de píxeles con
dominante cálida). Partir de un cuerpo ya encendido arrastra el brillo viejo y devuelve el
punto caliente a la rodilla — pasó y costó varias generaciones.

### Pendientes

| Ancla | Estado |
|---|---|
| Acción (`accion_referencia`) | Prompt escrito, pero en el estilo largo/negativo ya obsoleto |
| Chip (`chip_referencia`) | Ídem |

**Regla de lote**: un lote se genera con el **mismo prompt base**, cambiando solo el sujeto
(qué ejercicio, qué músculo). Si un prompt base necesita cambiar, se regenera el lote
completo — no se mezclan generaciones de prompts base distintos en la misma pantalla. Los
prompts base viven en `assets/prompts/encendido_masculino.txt` y `encendido_femenino.txt`,
con `{MUSCULO}` como único hueco.

---

## 3.1 Cómo escribir el prompt (aprendido a la mala, 05-Ago-2026)

Estas reglas salen de la [guía oficial de Black Forest Labs](https://docs.bfl.ml/guides/prompting_guide_flux2)
y de 12 iteraciones fallidas. **Respetarlas es la diferencia entre acertar al segundo intento
o al duodécimo.**

### FLUX.2 no soporta prompts negativos

Es la regla más importante y la menos intuitiva. Escribir *"NO flames"*, *"the knee must be
dark"* o *"NOT a thin stripe"* **no evita esas cosas: se las sugiere al modelo**. Comprobado:

| Lo que se escribió | Lo que salió |
|---|---|
| "NOT a flame shape" | Llamas y carbones encendidos en las piernas |
| "the knee is completely dark" | La rodilla fue lo más brillante de la imagen |
| "lower legs stay dark" | Se encendió la pierna entera hasta los tobillos |

**Se describe siempre en positivo, en términos del estado deseado.** En vez de "la rodilla no
brilla", se escribe "de medio muslo hacia abajo la pierna conserva la superficie de grafito
oscuro de la imagen 1". Lo que no se quiere, simplemente no se nombra.

### Prompts cortos

La guía recomienda **30-80 palabras** para la mayoría de los casos. Los prompts de ~500
palabras de los primeros intentos diluían las instrucciones importantes. Lo crítico va
**primero**: el modelo prioriza el contenido inicial.

### Asignar un rol a cada imagen de referencia

Se referencian como `image 1`, `image 2`... y se declara qué aporta cada una:

```
Keep image 1 exactly: same near-black figure, same pose, same dark background.
Image 3 is a guide map: illuminate precisely the area marked white in image 3...
matching the glow colour and contrast of image 2.
```

> Las tres reglas de arriba valen para generación libre (heroes, poses de acción, estados
> vacíos), donde el modelo decide la composición. **Para encender un músculo ya no aplican**:
> ese caso se resolvió con máscara y API, no con prompt. Ver §3.2.

---

## 3.2 Encender un músculo — el procedimiento cerrado (05-Ago-2026)

Se pelearon ~20 intentos hasta dar con esto. **No se improvisa.**

El modelo **no acierta a colocar el brillo por nombre anatómico**. Pedirle "ilumina los
cuádriceps" enciende la pierna entera, la rodilla o los bíceps. La solución no es un prompt
mejor: es no dejarle esa decisión. Se usa **inpainting con máscara**, donde la región la
garantiza la API.

```bash
# 1) La máscara, desde los polígonos reales de BodyMap.kt — gratis, no gasta API
python herramientas/mascara_inpaint.py assets/anclas/cuerpo_masculino_frontal.png quads \
    --salida assets/generadas/inpaint_quads.png \
    --overlay assets/generadas/inpaint_quads_overlay.png

# 2) Se mira el overlay (la máscara en rojo sobre el cuerpo). Si no aterriza, se ajusta
#    assets/anclas/calibracion.json y se repite. Sigue siendo gratis.

# 3) El encendido (~$0,06)
python herramientas/generar_imagen.py --proveedor fal-gpt2 --calidad medium \
    --ancla assets/anclas/cuerpo_masculino_frontal.png \
    --mascara assets/generadas/inpaint_quads.png \
    --salida assets/generadas/<nombre>_v1.png \
    --prompt "$(cat assets/prompts/encendido_masculino.txt)"   # con {MUSCULO} sustituido
```

### Qué modelo y por qué

| Proveedor | Resultado |
|---|---|
| `fal-gpt2` (GPT Image 2) | **El bueno.** Respeta la máscara y sigue instrucciones. |
| `fal` (FLUX.2) | Ignora la máscara: enciende la pierna entera o la rodilla |
| `fal-fill` (FLUX Fill) | Preserva el resto píxel a píxel, pero apenas pinta nada dentro |

Ojo con dos cosas. **La polaridad de la máscara se invierte según el modelo** — en FLUX Fill
el negro se preserva; en OpenAI lo transparente es lo que se repinta. La conversión la hace
`generar_imagen.py`, se le pasa siempre la misma máscara. Y **GPT Image 2 regenera la imagen
completa**: la máscara es guía, no garantía (medido, ~12 % de los píxeles cambian fuera de
ella). La coherencia del lote viene de reusar la misma ancla y el mismo prompt, no de que los
píxeles queden intactos.

### El filtro de contenido

El cuerpo femenino desnudo dispara el filtro de OpenAI con vocabulario corriente de partes del
cuerpo ("thighs", "hips") y con nombres de color cercanos al tono de piel ("coral peach",
"rose red", "orchid") — el mismo texto pasa sin problema con el masculino. La salida correcta
es redactar en términos anatómicos: *"anatomical illustration of a dark sculpted mannequin"*,
*"the quadriceps femoris muscle group"*. Por eso el prompt femenino está escrito así. Si aun
así rechaza, se dice y se para; no se buscan rodeos.

### El mapa de recuperación no se genera

Para el mapa en runtime (que varía por usuario y por intensidad) **no se genera nada**:
`herramientas/encender_musculo.py` compone el brillo por código sobre el cuerpo base, gratis y
al instante. Generar sirve para los assets fijos; compositar, para lo que cambia por usuario.

El compositor usa **blend screen, nunca suma**: sumar satura los tres canales y el núcleo se va
a blanco (el defecto de "parece lámpara"). El bloom va enmascarado por `(1 - calor)`, fuera del
núcleo, por la misma razón.

---

## 4. Especificación de estilo (va SIEMPRE en el prompt)

### La figura

- Adulto atlético de proporciones realistas. **No** culturista, **no** superhéroe.
- **Andrógina y anónima**: sin rasgos faciales (ni ojos, ni nariz, ni boca), sin pelo, sin
  ropa, sin textura de piel, sin pezones ni genitales. Cabeza y cuerpo lisos, tipo maniquí
  esculpido. **Es un diagrama anatómico, no una persona.**
- Esta regla es dura y tiene tres razones: evita el *uncanny valley*, evita que el usuario
  se compare con un cuerpo modelo, y evita tener que representar género/etnia en 106 piezas.

### El material del cuerpo

- Vidrio ahumado / grafito pulido translúcido, azul-gris frío entre `#1C2028` y `#2A2F3A`.
- Ligeramente translúcido: se lee como vidrio, no como piedra.
- Rim light frío y delgado (`#3A4250`, azul acero desaturado) recorriendo la silueta.
- Los músculos apagados se ven solo como relieve escultórico en ese material oscuro:
  la anatomía se percibe, pero está fría e inerte.

### El músculo encendido — el núcleo del estilo

Debe leerse como **calor irradiando desde adentro**, nunca como pintura encima:

| Zona | Color |
|---|---|
| Núcleo (centro del vientre muscular) | `#FFF3DE` — casi blanco cálido |
| Caída media | `#FDBA4A` — ámbar |
| Caída externa | `#F97316` — naranjo saturado |
| Borde, disolviéndose en el grafito | `#C2410C` — naranjo brasa profundo |

- El resplandor **sigue la forma anatómica real y la dirección de la fibra**.
- Borde siempre en degradado suave — nunca una forma plana ni un contorno duro tipo sticker.
- *Bloom* óptico real: la luz se derrama un poco sobre el cuerpo oscuro vecino y sobre el
  aire, y rebota tenuemente en las superficies cercanas.
- **Músculo secundario / sinergista**: mismo degradado al ~35 % de intensidad, sin núcleo
  blanco y sin bloom. Debe distinguirse de un vistazo del músculo principal.

### El fondo

- Vacío casi negro `#0D0D0D`, plano y limpio.
- Solo detrás de lo encendido, un halo radial cálido muy sutil, como si el cuerpo entibiara
  el aire.
- Sin piso, sin sombra proyectada, sin horizonte, sin grilla, sin partículas, sin escenario.

### Prohibiciones absolutas

- **Nunca texto**, ni números, ni etiquetas, ni flechas, ni logos, ni marcas de agua.
- **Nunca músculo desollado** ni fibra roja expuesta — no es una lámina médica; el cuerpo
  es siempre una superficie lisa y la anatomía se expresa con forma y luz.
- **Nunca fotorrealismo de piel**, nunca cartoon, nunca cómic.
- **Solo dos familias de color** en la imagen: el frío del cuerpo inerte y el cálido del
  músculo encendido. Prohibido verde, morado, cyan, rosado y rojo puro fuera del rango brasa.
- Sin equipamiento, salvo cuando el ejercicio lo exige de verdad (§4.1).

### 4.1 Equipamiento en ilustraciones de ejercicio

Cuando el ejercicio no se entiende sin el implemento (banco, barra, mancuerna, polea), se
dibuja **el mínimo indispensable**, en el mismo grafito frío del cuerpo, un tono más oscuro
(`#15181E`), sin marca ni detalle decorativo, y **nunca encendido** — el implemento jamás
compite con el músculo. Máquinas complejas se reducen a la superficie de contacto (el
respaldo, el asiento, el agarre), no se dibuja la máquina entera.

---

## 5. Formatos y presupuestos de peso

| Asset | Preset | Aspecto | Tamaño final | Presupuesto |
|---|---|---|---|---|
| Mapa corporal (frontal/dorsal) | `cuerpo` | 3:4 | 810 × 1080 | ≤ 110 KB |
| Ilustración de ejercicio | `ejercicio` | 4:3 | 1080 × 810 | ≤ 85 KB |
| Miniatura de grupo muscular | `chip` | 1:1 | 288 × 288 | ≤ 25 KB |
| Hero (onboarding / paywall) | `hero` | 3:4 | 1080 × 1440 | ≤ 160 KB |
| Estado vacío | `vacio` | 1:1 | 640 × 640 | ≤ 50 KB |

Se **genera siempre a 2K** y se baja al tamaño final con Lanczos (conserva el bloom, que es
justo lo que define este estilo). Formato final **WebP**; los presupuestos los verifica
`optimizar_asset.py` automáticamente.

Si una pieza no entra en su presupuesto, casi siempre es porque tiene demasiado detalle de
fondo: se regenera con fondo más limpio, **no** se le baja más la calidad.

### Nomenclatura

Minúsculas, sin acentos, sin `ñ`, separadas por `_`:

- Ejercicio: `ej_<slug>.webp` → `ej_sentadilla_bulgara.webp`
- Grupo muscular: `mus_<grupo>_<vista>.webp` → `mus_quads_frontal.webp`
- Miniatura: `chip_<grupo>.webp` → `chip_espalda.webp`
- Hero: `hero_<pantalla>.webp` → `hero_onboarding_objetivo.webp`
- Estado vacío: `vacio_<pantalla>.webp` → `vacio_historial.webp`

---

## 6. Dónde vive cada asset (distribución híbrida)

Decisión del PO, 05-Ago-2026:

| Va dentro del APK (`res/drawable-nodpi/`) | Va a Firebase Storage (Coil) |
|---|---|
| Mapas corporales (cuerpo base + regiones) | Las ~106 ilustraciones de ejercicio |
| Miniaturas de grupo muscular | |
| Heroes de onboarding y paywall | |
| Estados vacíos | |

Racional: lo que el usuario ve en el primer minuto y lo que se muestra siempre (dashboard,
onboarding) no puede depender de la red — en un gimnasio con mala señal una app vacía es
una pésima primera impresión. Las ilustraciones de ejercicio sí pueden cargarse bajo demanda
y cachearse, y así el APK crece ~1,5 MB en vez de ~8 MB, y se puede corregir o agregar arte
sin publicar una versión nueva.

Coil ya está en las dependencias y `Exercise.mediaUrl` ya existe en el modelo — no hace
falta infraestructura nueva, solo poblar el campo. Toda carga remota necesita
**placeholder** (la silueta de grafito sin encender) y **fallback** por si no hay red.

---

## 7. Convivencia con el mapa de recuperación

Hoy el mapa corporal del Dashboard usa verde (recuperado) / ámbar (recuperándose) / rojo
(fatigado), y `BodyMap.kt` dibuja polígonos vectoriales.

Bajo la metáfora de la brasa esos tres estados dejan de ser tres colores arbitrarios y pasan
a ser **una sola escala de calor**, que es más intuitiva y visualmente mucho más rica:

| Estado | Antes | Con anatomía luminosa |
|---|---|---|
| Recuperado | Verde | Apagado, grafito frío |
| Recuperándose | Ámbar | Brillo ámbar medio, sin núcleo blanco |
| Fatigado | Rojo | Encendido intenso, núcleo blanco y bloom |

Esto unifica todo el lenguaje visual de la app bajo una sola idea y elimina la colisión de
que ámbar signifique dos cosas distintas en pantallas distintas. **Requiere confirmación del
PO** porque cambia una semántica existente: se pierde el verde como señal explícita de
"listo para entrenar", y hay que verificar que "apagado" no se lea como "sin datos".
Ver la Fase 3 del plan.

### Implementación recomendada del mapa corporal

En vez de generar 10 imágenes (una por región encendida), se generan **solo 2** (cuerpo
frontal y dorsal apagados) y el encendido se dibuja en tiempo de ejecución reutilizando los
polígonos que `BodyMap.kt` ya tiene, con un degradado radial ámbar y blur encima.

Ventajas: pesa ~220 KB en vez de ~1,8 MB, el color de calor se calcula en runtime (así el
mapa de recuperación funciona con cualquier intensidad), y las zonas táctiles ya existen.

Para que la superposición calce, el cuerpo generado debe respetar exactamente las
proporciones de los polígonos (viewBox 100 × 200). Se consigue rasterizando la silueta
actual de `BodyMap.kt` a PNG y pasándola como ancla con la instrucción de no mover ningún
miembro. Si tras 2-3 intentos el calce no es aceptable, el respaldo es generar las imágenes
por región (más pesado pero sin riesgo de desalineación).

---

## 8. Tinte de fondo por sección

El arte por sí solo no resuelve del todo el cansancio del negro plano: entre imagen e
imagen el `#0D0D0D` sigue dominando. Cada sección lleva un lavado de color muy tenue en la
parte superior de la pantalla, que se disuelve hacia el fondo base.

| Sección | Tinte | Opacidad |
|---|---|---|
| Sesión activa / entrenamiento | `#F97316` naranjo | 6 % |
| Rutinas y catálogo | `#6366F1` índigo (marca) | 6 % |
| Progreso y métricas | `#22D3EE` cyan | 5 % |
| Nutrición | mantiene sus tokens actuales (`NutritionTokens.kt`) | — |
| Dashboard | índigo muy leve | 4 % |

Reglas: el tinte va **siempre detrás del contenido**, nunca sobre una tarjeta; las
ilustraciones se apoyan siempre sobre su propia superficie oscura para que el tinte no
altere sus colores; y ningún tinte pasa del 8 % — a partir de ahí empieza a competir con el
ámbar del arte.

---

## 9. Flujo de trabajo y aprobación

1. **Ficha en texto primero.** Qué asset es, qué músculos primarios y secundarios enciende,
   qué anclas usa, qué preset. Sin ficha no se genera.
2. **Generar a staging** en `assets/generadas/` con versión explícita (`_v1`, `_v2`).
   El prompt se guarda en `assets/prompts/` para poder reproducir el lote.
3. **Verificación visual obligatoria**: abrir la imagen y revisarla contra el checklist del
   §10. Una pieza nunca se da por buena sin mirarla.
4. **Aprobación del PO.**
5. **Optimizar** con `optimizar_asset.py` al preset correspondiente y copiar al destino final.
6. **Registrar** en el índice de assets (`docs/assets-indice.md`): nombre, ejercicio o grupo,
   fecha, versión aprobada.

Las anclas aprobadas se promueven de `assets/generadas/` a `assets/anclas/` y **sí** entran
a git (son la fuente de verdad del estilo). El resto del staging queda ignorado.

---

## 10. Checklist de verificación

Antes de aprobar cualquier pieza:

- [ ] **Anatomía correcta**: los músculos encendidos son exactamente los que el ejercicio
      trabaja, según el catálogo (`muscleGroup` + `secondaryMuscles`). Este es el error más
      caro: una ilustración bonita con la anatomía equivocada desinforma al usuario.
- [ ] Primario y secundario se distinguen (el secundario sin núcleo blanco ni bloom).
- [ ] **Cero blanco real en el núcleo**, medido — no a ojo (ver el cálculo justo debajo).
- [ ] Pico de calor a media altura del músculo (t≈0,5 entre sus dos extremos), articulaciones
      oscuras.
- [ ] Sin ropa, sin genitales. Las facciones y la coleta del cuerpo femenino **sí** van (§1).
- [ ] Sin texto, números, flechas, etiquetas ni logos.
- [ ] El color del brillo es el que corresponde al cuerpo: ámbar en el masculino, turquesa en
      el femenino. Nunca mezclados en la misma pieza.
- [ ] Sin músculo desollado ni fibra roja expuesta.
- [ ] Proporciones y pose coherentes con el ancla del lote.
- [ ] **Legible reducida**: mirar la imagen al tamaño real de la tarjeta en el teléfono,
      no al 100 %. Si a ese tamaño no se distingue qué está encendido, se rechaza.
- [ ] Peso dentro del presupuesto del §5.

### Cómo se mide el blanco

El blanco es lo que convierte la brasa en lámpara, y es el defecto que más veces se ha colado.
Medir el canal máximo **no sirve**: en ámbar el rojo es 254 siempre y da un falso positivo del
20-30 %. Blanco real es que el canal **más bajo** también esté alto.

```python
mn = np.asarray(img.convert("RGB")).astype(int).min(2)
print((mn > 225).mean() * 100, np.percentile(mn, 99.9))
```

| Pieza | % blanco real | p99,9 del canal mínimo |
|---|---|---|
| Anclas aprobadas (ámbar y turquesa) | **0,000 %** | 102 / 141 |
| `ancla_maestra_estilo_fal_v12` (rechazada por "parece lámpara") | 0,512 % | 247 |
