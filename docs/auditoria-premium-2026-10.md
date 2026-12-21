# Auditoría visual "premium" — octubre 2026

Recorrido completo en emulador (Pixel, 1080×2400, cuenta nueva con 1-2 sesiones) revisado junto al agente
`product-design-expert` con la vara de Apple Fitness+, Whoop, Oura, MacroFactor y Hevy. Prioriza Nutrición,
Ejercicios (rutinas → sesión → resumen) y los resúmenes del usuario (Dashboard, Historial, Perfil).

Estado: ✅ hecho en esta ronda · ⏳ pendiente.

## Bugs de datos encontrados
- ✅ **Meta calórica de Nutrición desfasada**: la pantalla abría con 2892 kcal / 393 g carbos y, tras pasar por
  Perfil, cambiaba a 2304 / 282. El nivel de actividad (que multiplica el TDEE) sólo se recalculaba en Perfil.
  Ahora `ActivityLevel.fromRecentSessions` es compartido y Nutrición lo refresca al abrir.

## Hallazgos por pantalla

### Explorar (Rutinas → Explorar) — lo más amateur
- ✅ Cuerpo a ancho completo ≈ 2,5 pantallas, cabeza cortada, todo naranja, un corazón tipo emoji en el pecho
  y dos botones "Ver espalda". → Frente y espalda juntos en una tarjeta de 250 dp + grilla de chips con conteo
  de ejercicios (incluye Cardio, que no es un músculo dibujable). En reposo es brasa tenue; el músculo se
  enciende al tocarlo.
- ✅ FAB "+" flotando sobre el mapa → oculto en Explorar.
- ✅ Tarjetas de programa truncadas ("para …") que repetían "3 días" → sin subtítulo en el carrusel, 250 dp.
- ✅ Copy "te sugerimos dos" cuando el asistente devuelve uno.

### Resumen post-sesión — el momento de mayor valor emocional
- ✅ "0 MIN" y "~4 kcal" a tamaño héroe: nunca destacar un cero; sesión < 5 min no muestra duración ni kcal.
- ✅ "¡Gran rendimiento! 💪" con una sola serie: elogio vacío, daña credibilidad → nota derivada de datos.
- ✅ Sin celebración → count-up de los números, confeti nativo (Canvas) y háptica al entrar.
- ✅ "80 KG" ambiguo → "KG LEVANTADOS" (volumen total).
- ✅ Dos pasos (Resumen → Detalle → Guardar) → una sola pantalla con un botón "Guardar entrenamiento"
  (se mantiene explícito porque guarda el RPE/sueño/energía que el usuario acaba de marcar).

### Sesión activa y descanso
- ✅ Descanso: textura de rayas diagonales y contenido fantasma detrás → fondo sólido con resplandor radial.
- ✅ "¡Extraordinario! 💥" en cápsula con borde que parece botón → texto plano.
- ✅ Fila de acciones con 5 colores distintos → iconos monocromos.
- ✅ "Finalizar" verde sólido competía con el CTA principal → tonal (verde al 14%).
- ✅ Descanso: tarjeta "SIGUIENTE · Serie 2 · 16 kg × 8"; mensajes sin emojis; "Saltar descanso" sin subrayado.
- ⏳ ~450 dp vacíos entre RIR y CTA; las reps no se precargan con la serie anterior (el peso sí).

### Nutrición
- ✅ Macros en texto plano y barra casi invisible → tres anillos animados (proteína, carbos, grasa).
- ✅ "kcal libres" con count-up.
- ✅ FAB "Agregar comida" tapaba el gráfico de 7 días → padding inferior.
- ✅ Hoja "Agregar comida": insignia "Premium" en 3 opciones mientras decía "te quedan 5 de 5". Código de barras
  no usa IA → "Gratis"; foto/texto → "N gratis", y "Premium" sólo con la cuota agotada.

### Dashboard
- ✅ Logo "GymTracker" en degradado ocupaba ~90 dp sin aportar.
- ✅ Gráfico de volumen: 6 días vacíos y una barra índigo apagada → barras fantasma, barra activa con
  degradado, crecimiento animado escalonado.
- ✅ "Progreso por grupo muscular": 4 de 6 tarjetas idénticas "Sin datos" → una fila "Sin entrenar".
- ⏳ Dos lenguajes anatómicos (semáforo en Dashboard, brasa en Explorar).
- ✅ "Bíceps 0.5" sin unidad → "Bíceps · 0,5 de 10" y nota que explica la referencia y las series indirectas.

### Historial
- ✅ Etiquetas que se parten en dos líneas ("Sesiones / mes").
- ✅ Volumen con separador de miles (2.318 kg); barras con pista fantasma y crecimiento animado.
- ⏳ 70% de pantalla vacía con poca data: PRs del mes / próxima sesión.

### Perfil
- ✅ Estado vacío descentrado (imagen y botón corridos a la izquierda).
- ✅ Pestaña "Peso" vacía = una línea de texto sobre negro → estado vacío con ilustración y acción.
- ⏳ La pestaña se llama "Perfil" pero no hay identidad (avatar, nombre, plan, cuenta).

### Detalle de rutina
- ✅ Punto verde en todos los ejercicios + chips "⏱ Tiempo"/"🏃 Cardio" con emoji ("Cardio · Cardio") → una
  línea monocroma con icono: "Core · por tiempo".
- ⏳ Cada fila con chip + chevron + ⋮ (ruido): mover el menú a long-press.
- ⏳ Mis rutinas: botón de iniciar en la tarjeta (los metadatos ya existían; tardan ~1 s en cargar).

### Perfil (config)
- ✅ "Mante-nimiento" partido con guion → "Mantener peso".

## Animaciones: ¿por qué no JavaScript?
La app es nativa (Jetpack Compose), así que una animación en JS exigiría un WebView: arranque lento, otro
motor de render, sin acceso a hápticos y sin poder mezclarse con la UI. Las dos vías profesionales son:

1. **Animaciones nativas de Compose** (`animate*AsState`, `Animatable`, `Canvas`): las usadas en esta ronda
   (count-up, anillos, barras, confeti). Cero dependencias, 60/120 fps, responden a datos reales.
2. **Lottie** (`com.airbnb.android:lottie-compose`): reproduce animaciones JSON exportadas de After Effects
   o descargadas de LottieFiles. Es "la animación hecha por un diseñador" que se buscaba con JS. Candidatas:
   trofeo de PR, estados vacíos, onboarding, checkmark de "sesión guardada".

Orden de impacto: celebración post-sesión › "Serie hecha" › anillos de macros › barras de gráficos ›
anillo de descanso (latido últimos 3 s) › glow del músculo tocado › shimmer de carga › toast de PR.

## Segunda ronda (2026-10-06)

### Detalle de sesión (Historial → sesión) — rediseño completo
- ✅ Era un formulario: cada serie, tres campos de texto. Ahora se **lee** primero y se edita con el lápiz.
- ✅ Encabezado: "DÍA 1" como sobretítulo, nombre grande, "Martes 6 de octubre · 00:32 – 00:43".
- ✅ Volumen con count-up + comparación en barras contra la sesión anterior de la misma rutina (fecha incluida).
- ✅ Duración, series, reps y descanso medio (si las marcas de tiempo son confiables).
- ✅ Esfuerzo: RPE en medidor segmentado animado con palabra ("exigente"); sueño y energía en puntos.
- ✅ Músculos trabajados: frente/espalda en brasa (mismo lenguaje que Explorar) + barras de series (secundario = ½).
- ✅ Ritmo de la sesión: línea de tiempo por serie, coloreada por ejercicio (sólo con timestamps reales).
- ✅ Por ejercicio: mejor serie, 1RM estimado (Epley, 1–12 reps), volumen, variación de 1RM vs. la vez anterior,
  y cada serie con barra relativa y "antes 100 × 10" de la serie equivalente previa. PR marcado.
- ✅ Bug: la comparativa usaba una query con índice compuesto (fallaba en silencio) y, abriendo una sesión vieja,
  comparaba contra una POSTERIOR. Ahora se filtra en cliente la anterior de la misma rutina.

### Nutrición — constancia y recompensas
- ✅ Racha de registro (días seguidos con ≥1 comida; viva hasta ayer si hoy aún no registras) con llama animada
  en Canvas: chip en la barra superior (reemplaza el ícono de calendario que no hacía nada) y tarjeta de
  constancia con la semana (anillo por día = comidas principales) y la próxima medalla ("faltan 2 días para 7").
- ✅ Feedback inmediato al registrar, una recompensa por registro, por prioridad:
  hito de racha (3/7/14/21/30…) › día completo (desayuno+almuerzo+cena) › meta de proteína › racha encendida › comida anotada.
  Las grandes: medalla en Canvas con brillo giratorio + confeti + háptica. Las chicas: aviso que baja desde arriba.
- ✅ "Comidas de hoy" muestra 0/3 → "Día completo"; el ícono de la comida "salta" al registrarla.
- ✅ Últimos 7 días: barras fantasma para días sin registro, promedio sólo de días registrados, crecimiento animado.
- ✅ Bug: el "Catálogo de alimentos" (ofrecido como Gratis) era una maqueta con Toast "disponible pronto" que no
  guardaba nada. Ahora registra la porción elegida.
- Lógica en `NutritionConsistency.kt` (con tests), visuales en `NutritionRewards.kt`.

### Programas, rutinas y ejercicios
- ✅ Tarjeta de rutina: miniatura anatómica en brasa (frente o espalda según lo que trabaja), "DÍA 1" como
  sobretítulo, músculos "3 +N", botón ▶ que empieza la sesión sin pasar por el detalle.
- ✅ Tarjeta de programa: "retrato" con el color del objetivo (músculo=índigo, fuerza=ámbar, grasa=cian,
  salud=verde), anillos tenues y el cuerpo con los músculos que más series reciben; semana tipo L–D.
- ✅ Ficha de programa: hero a sangre, cifras clave (días/sem, semanas, min/sesión), semana tipo, "es / no es
  para ti" con íconos, gráfico de volumen semanal por músculo contra la franja 10–20, días plegables con
  ejercicios numerados, series×reps en pastilla y descanso; nota del entrenador como cita.
- ✅ Detalle de ejercicio: hero anatómico (principal en brasa, secundarios tibios), título grande con nivel en
  barras, técnica en pasos numerados, músculos con barras, ficha. El "video" con rayas diagonales sin video real
  pasó a ser una fila "Ver demostración en YouTube"; con ID real se muestra la miniatura.

### Pendientes
- ⏳ Biblioteca de ejercicios por músculo: la etiqueta "Fuerza" se repite en cada fila (ruido).
- ⏳ Lottie para trofeo de PR y estados vacíos (las animaciones de esta ronda son Canvas nativo).
