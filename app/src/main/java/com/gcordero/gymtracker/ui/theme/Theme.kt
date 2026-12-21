package com.gcordero.gymtracker.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

// Antes se poblaban 10 de los ~30 roles del esquema, así que cualquier
// componente Material que tocara un rol vacío caía en el morado por defecto de
// la librería. Ahora están todos.
private val DarkColorScheme = darkColorScheme(
    primary = Primary,
    onPrimary = OnPrimary,
    primaryContainer = PrimaryVariant,
    onPrimaryContainer = TextPrimary,
    inversePrimary = PrimaryLight,

    secondary = Secondary,
    onSecondary = OnSecondary,
    secondaryContainer = SurfaceElevated,
    onSecondaryContainer = TextPrimary,

    tertiary = PrimaryLight,
    onTertiary = OnSecondary,
    tertiaryContainer = PrimaryDim,
    onTertiaryContainer = TextPrimary,

    background = Background,
    onBackground = OnBackground,

    surface = Surface,
    onSurface = OnSurface,
    surfaceVariant = SurfaceElevated,
    onSurfaceVariant = TextSecondary,
    surfaceTint = Primary,
    inverseSurface = TextPrimary,
    inverseOnSurface = Background,

    surfaceContainerLowest = SurfaceSunken,
    surfaceContainerLow = Surface,
    surfaceContainer = SurfaceModal,
    surfaceContainerHigh = SurfaceElevated,
    surfaceContainerHighest = SurfaceElevated,
    surfaceBright = SurfaceElevated,
    surfaceDim = Background,

    error = Danger,
    onError = OnDanger,
    errorContainer = DangerDim,
    onErrorContainer = Danger,

    outline = Outline,
    outlineVariant = Divider,
    scrim = Scrim
)

@Composable
fun GymTrackerTheme(
    darkTheme: Boolean = true, // La app es oscura por diseño, no por preferencia
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = DarkColorScheme,
        typography = Typography,
        shapes = Shapes,
        content = content
    )
}
