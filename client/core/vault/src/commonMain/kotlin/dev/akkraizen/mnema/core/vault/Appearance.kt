package dev.akkraizen.mnema.core.vault

data class Appearance(
    val mode: ThemeMode = ThemeMode.SYSTEM,
    val accent: AccentColor = AccentColor.VIOLET,
    val palette: PaletteVariant = PaletteVariant.EXPRESSIVE,
    val density: ListDensity = ListDensity.COMFORTABLE,
    val textSize: TextSize = TextSize.NORMAL,
) {
    companion object {
        val DEFAULT = Appearance()
    }
}
