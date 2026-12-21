package com.gcordero.gymtracker.ui.theme

import androidx.compose.ui.graphics.Color

// ══════════════════════════════════════════════════════════════════════════════
//  CAPA 1 — MARCA
//  Identidad. Nunca comunica estado. Si algo es "bueno" o "malo", no se pinta
//  con estos colores: se pinta con la capa semántica de más abajo.
// ══════════════════════════════════════════════════════════════════════════════
val Primary        = Color(0xFF6366F1)   // Indigo — acción principal
val PrimaryVariant = Color(0xFF4338CA)   // Indigo oscuro — presionado, gradientes
val PrimaryLight   = Color(0xFF818CF8)   // Indigo claro — texto sobre fondo oscuro
val PrimaryDim     = Color(0x266366F1)   // Indigo 15% — fondo de chips activos

val Secondary      = Color(0xFF22D3EE)   // Cyan — acento secundario de marca

// ══════════════════════════════════════════════════════════════════════════════
//  CAPA 2 — SUPERFICIES
//  Cuatro niveles de elevación. Una tarjeta dentro de otra sube un nivel; no se
//  inventan grises intermedios.
// ══════════════════════════════════════════════════════════════════════════════
val Background      = Color(0xFF0D0D0D)  // Nivel 0 — fondo de pantalla
val Surface         = Color(0xFF161616)  // Nivel 1 — tarjetas
val SurfaceElevated = Color(0xFF1E1E1E)  // Nivel 2 — tarjeta dentro de tarjeta
val SurfaceModal    = Color(0xFF1A1A1A)  // Modales y bottom sheets
val SurfaceSunken   = Color(0xFF0A0A0A)  // Campos de entrada, pistas de progreso

// ── Bordes y separadores ──────────────────────────────────────────────────────
val Glass       = Color(0x0DFFFFFF)      // Relleno translúcido
val GlassBorder = Color(0x12FFFFFF)      // Borde translúcido (1 dp)
val Divider     = Color(0x1AFFFFFF)      // Separador de listas
val Outline     = Color(0x24FFFFFF)      // Borde de control interactivo
val Scrim       = Color(0xB3000000)      // Velo detrás de modales

// ══════════════════════════════════════════════════════════════════════════════
//  CAPA 3 — TEXTO
//  Tres pesos de jerarquía. `TextMuted` es solo para texto deshabilitado o
//  marcas de agua: no llega al contraste mínimo de lectura sostenida.
// ══════════════════════════════════════════════════════════════════════════════
val TextPrimary   = Color(0xFFF0F0F0)
val TextSecondary = Color(0xFF9A9A9A)    // Subido desde 0xFF888888 para cumplir 4.5:1
val TextMuted     = Color(0xFF5A5A5A)    // Subido desde 0xFF4A4A4A

val OnPrimary    = Color(0xFFFFFFFF)
val OnSecondary  = Color(0xFF000000)
val OnBackground = TextPrimary
val OnSurface    = TextPrimary

// ══════════════════════════════════════════════════════════════════════════════
//  CAPA 4 — SEMÁNTICA
//  Estado, no marca. Estos son los únicos colores que pueden significar
//  "correcto", "atención" o "problema".
//
//  Antes `Error` y `RedAccent` eran el mismo hex, así que "músculo fatigado"
//  y "algo falló" se veían idénticos. Ahora son intenciones distintas aunque
//  compartan familia: el rojo de peligro es más saturado que el de fatiga.
// ══════════════════════════════════════════════════════════════════════════════
val Success    = Color(0xFF34D399)
val SuccessDim = Color(0x2634D399)
val OnSuccess  = Color(0xFF04241A)

val Warning    = Color(0xFFFBBF24)
val WarningDim = Color(0x26FBBF24)
val OnWarning  = Color(0xFF241A00)

val Danger     = Color(0xFFEF4444)       // Destructivo / error real
val DangerDim  = Color(0x26EF4444)
val OnDanger   = Color(0xFFFFFFFF)

val Info       = Color(0xFF60A5FA)
val InfoDim    = Color(0x2660A5FA)

/** Alias Material 3. Un error del sistema es peligro, no fatiga muscular. */
val Error = Danger

// ══════════════════════════════════════════════════════════════════════════════
//  CAPA 5 — DOMINIO: RECUPERACIÓN MUSCULAR
//  Escala propia del entrenamiento. Vive aparte de la semántica porque
//  "fatigado" no es un error: es información neutra sobre el cuerpo.
// ══════════════════════════════════════════════════════════════════════════════
val MuscleReady      = Color(0xFF34D399)  // Recuperado, listo para entrenar
val MuscleRecovering = Color(0xFFFBBF24)  // En recuperación
val MuscleFatigued   = Color(0xFFF87171)  // Fatigado (rojo suave, no alarmante)
val MuscleUntrained  = Color(0xFF3A3A3A)  // Sin datos en la ventana

// Nombres previos, mantenidos para que el barrido pantalla por pantalla no
// tenga que ser atómico. Migrar a los de arriba y luego borrar estos.
val GreenAccent = MuscleReady
val AmberAccent = MuscleRecovering
val RedAccent   = MuscleFatigued
