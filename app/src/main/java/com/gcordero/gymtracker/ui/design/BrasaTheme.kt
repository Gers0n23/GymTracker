package com.gcordero.gymtracker.ui.design

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

/**
 * Radios del rediseño. La app tenía más de 20; aquí hay tres y la píldora.
 */
object BrasaShapes {
    /** Chips, celdas de un segmentado, botones pequeños. */
    val small = RoundedCornerShape(10.dp)

    /** Botones −/+, botón principal, campos. */
    val medium = RoundedCornerShape(14.dp)

    /** Bloques de contenido y hojas inferiores. */
    val large = RoundedCornerShape(18.dp)

    /** Solo para indicadores redondos (avatar, racha). */
    val pill = RoundedCornerShape(percent = 50)
}

/** Tamaños táctiles. En el gym se toca con dedos sudados y sin mirar mucho. */
object BrasaSizes {
    /** Mínimo para cualquier cosa que se toque. */
    val touchMin = 48.dp

    /** Botones −/+ y segmentos del RIR en la sesión. */
    val touchLarge = 56.dp

    /** Botón principal de una pantalla. */
    val primaryButton = 56.dp

    /** Fila de lista con título y subtítulo. */
    val listRow = 56.dp
}

private val BrasaColorScheme = darkColorScheme(
    primary = BrasaColors.Accent,
    onPrimary = BrasaColors.OnAccent,
    primaryContainer = BrasaColors.AccentDim,
    onPrimaryContainer = BrasaColors.TextPrimary,
    inversePrimary = BrasaColors.AccentText,

    secondary = BrasaColors.TextPrimary,
    onSecondary = BrasaColors.Background,
    secondaryContainer = BrasaColors.Control,
    onSecondaryContainer = BrasaColors.TextPrimary,

    tertiary = BrasaColors.AccentText,
    onTertiary = BrasaColors.OnAccent,
    tertiaryContainer = BrasaColors.Control,
    onTertiaryContainer = BrasaColors.TextPrimary,

    background = BrasaColors.Background,
    onBackground = BrasaColors.TextPrimary,
    surface = BrasaColors.Background,
    onSurface = BrasaColors.TextPrimary,
    surfaceVariant = BrasaColors.Block,
    onSurfaceVariant = BrasaColors.TextSecondary,
    surfaceTint = BrasaColors.Background,
    inverseSurface = BrasaColors.TextPrimary,
    inverseOnSurface = BrasaColors.Background,

    surfaceContainerLowest = BrasaColors.Background,
    surfaceContainerLow = BrasaColors.Block,
    surfaceContainer = BrasaColors.Block,
    surfaceContainerHigh = BrasaColors.Control,
    surfaceContainerHighest = BrasaColors.Control,
    surfaceBright = BrasaColors.Control,
    surfaceDim = BrasaColors.Background,

    error = BrasaColors.Danger,
    onError = BrasaColors.Background,
    errorContainer = BrasaColors.Block,
    onErrorContainer = BrasaColors.Danger,

    outline = BrasaColors.Line,
    outlineVariant = BrasaColors.Line,
    scrim = BrasaColors.Background.copy(alpha = 0.8f)
)

/**
 * Los componentes de Material (diálogos, hojas, menús, campos) toman de aquí lo que no
 * se les pasa a mano, así que una pantalla envuelta en [BrasaTheme] ya no cae al índigo.
 */
private val BrasaTypography = Typography(
    displayLarge = BrasaType.hero,
    displayMedium = BrasaType.number,
    displaySmall = BrasaType.screenTitle,
    headlineLarge = BrasaType.screenTitle,
    headlineMedium = BrasaType.headline,
    headlineSmall = BrasaType.blockTitle,
    titleLarge = BrasaType.blockTitle,
    titleMedium = BrasaType.body,
    titleSmall = BrasaType.bodySmall,
    bodyLarge = BrasaType.body,
    bodyMedium = BrasaType.bodySmall,
    bodySmall = BrasaType.label,
    labelLarge = BrasaType.button,
    labelMedium = BrasaType.label,
    labelSmall = BrasaType.label
)

private val BrasaMaterialShapes = Shapes(
    extraSmall = BrasaShapes.small,
    small = BrasaShapes.small,
    medium = BrasaShapes.medium,
    large = BrasaShapes.large,
    extraLarge = BrasaShapes.large
)

/**
 * Tema del rediseño. Mientras dure la migración se aplica pantalla por pantalla:
 * la pantalla migrada envuelve su contenido en `BrasaTheme { … }` y el resto de la app
 * sigue con `GymTrackerTheme`. Cuando todas estén migradas, este pasa a ser el tema raíz.
 */
@Composable
fun BrasaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = BrasaColorScheme,
        typography = BrasaTypography,
        shapes = BrasaMaterialShapes,
        content = content
    )
}
