package dev.akkraizen.mnema.core.vault

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class AppearanceSettings(private val store: SettingsStore) {
    private val mutableAppearance = MutableStateFlow(Appearance.DEFAULT)

    val appearance: StateFlow<Appearance> = mutableAppearance.asStateFlow()

    suspend fun load(): Appearance = Appearance(
        mode = store.read(MODE_KEY).toEnum(Appearance.DEFAULT.mode),
        accent = store.read(ACCENT_KEY).toEnum(Appearance.DEFAULT.accent),
        palette = store.read(PALETTE_KEY).toEnum(Appearance.DEFAULT.palette),
        density = store.read(DENSITY_KEY).toEnum(Appearance.DEFAULT.density),
        textSize = store.read(TEXT_SIZE_KEY).toEnum(Appearance.DEFAULT.textSize),
    ).also { mutableAppearance.value = it }

    suspend fun save(appearance: Appearance) {
        mutableAppearance.value = appearance
        store.write(MODE_KEY, appearance.mode.name)
        store.write(ACCENT_KEY, appearance.accent.name)
        store.write(PALETTE_KEY, appearance.palette.name)
        store.write(DENSITY_KEY, appearance.density.name)
        store.write(TEXT_SIZE_KEY, appearance.textSize.name)
    }

    private inline fun <reified E : Enum<E>> String?.toEnum(fallback: E): E =
        enumValues<E>().firstOrNull { it.name == this } ?: fallback

    companion object {
        const val MODE_KEY = "appearance.mode"
        const val ACCENT_KEY = "appearance.accent"
        const val PALETTE_KEY = "appearance.palette"
        const val DENSITY_KEY = "appearance.density"
        const val TEXT_SIZE_KEY = "appearance.textSize"
    }
}
