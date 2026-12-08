package dev.akkraizen.mnema.presentation.settings

import dev.akkraizen.mnema.core.vault.AccentColor
import dev.akkraizen.mnema.core.vault.ListDensity
import dev.akkraizen.mnema.core.vault.PaletteVariant
import dev.akkraizen.mnema.core.vault.TextSize
import dev.akkraizen.mnema.core.vault.ThemeMode

sealed interface AppearanceIntent {
    data class SetMode(val mode: ThemeMode) : AppearanceIntent

    data class SetAccent(val accent: AccentColor) : AppearanceIntent

    data class SetPalette(val palette: PaletteVariant) : AppearanceIntent

    data class SetDensity(val density: ListDensity) : AppearanceIntent

    data class SetTextSize(val textSize: TextSize) : AppearanceIntent
}
