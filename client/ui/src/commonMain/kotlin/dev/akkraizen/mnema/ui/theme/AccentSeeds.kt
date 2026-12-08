package dev.akkraizen.mnema.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.materialkolor.PaletteStyle
import dev.akkraizen.mnema.core.vault.AccentColor
import dev.akkraizen.mnema.core.vault.PaletteVariant

internal val DefaultSeed = Color(0xFF7A4FC9)

internal val AccentColor.seed: Color?
    get() = when (this) {
        AccentColor.SYSTEM -> null
        AccentColor.TEAL -> Color(0xFF00696B)
        AccentColor.BLUE -> Color(0xFF3D64D8)
        AccentColor.VIOLET -> DefaultSeed
        AccentColor.PINK -> Color(0xFFC2417A)
        AccentColor.RED -> Color(0xFFBF3B2C)
        AccentColor.ORANGE -> Color(0xFFD9731C)
        AccentColor.YELLOW -> Color(0xFFC9A227)
        AccentColor.GREEN -> Color(0xFF3B8B44)
    }

@Composable
internal fun AccentColor.resolveSeed(): Color = seed ?: systemSeedColor() ?: DefaultSeed

internal val PaletteVariant.style: PaletteStyle
    get() = when (this) {
        PaletteVariant.EXPRESSIVE -> PaletteStyle.Expressive
        PaletteVariant.TONAL -> PaletteStyle.TonalSpot
        PaletteVariant.VIBRANT -> PaletteStyle.Vibrant
        PaletteVariant.NEUTRAL -> PaletteStyle.Neutral
    }
