package dev.akkraizen.mnema.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import com.materialkolor.DynamicMaterialThemeState
import com.materialkolor.ktx.toDynamicScheme
import com.materialkolor.palettes.TonalPalette

internal val LiftedDarkSurfaces: DynamicMaterialThemeState.(ColorScheme) -> ColorScheme = { scheme ->
    if (isDark) scheme.withLiftedSurfaces(seedColor.toDynamicScheme(isDark, style, contrastLevel, specVersion, platform).neutralPalette) else scheme
}

internal fun ColorScheme.withLiftedSurfaces(neutral: TonalPalette): ColorScheme {
    fun tone(value: Int) = Color(neutral.tone(value))
    val surface = tone(SURFACE_TONE)
    return copy(
        background = surface,
        surface = surface,
        surfaceDim = surface,
        surfaceContainerLowest = tone(LOWEST_TONE),
        surfaceContainerLow = tone(LOW_TONE),
        surfaceContainer = tone(CONTAINER_TONE),
        surfaceContainerHigh = tone(HIGH_TONE),
        surfaceContainerHighest = tone(HIGHEST_TONE),
        surfaceBright = tone(BRIGHT_TONE),
    )
}

private const val LOWEST_TONE = 8
private const val SURFACE_TONE = 10
private const val LOW_TONE = 12
private const val CONTAINER_TONE = 15
private const val HIGH_TONE = 18
private const val HIGHEST_TONE = 21
private const val BRIGHT_TONE = 24
