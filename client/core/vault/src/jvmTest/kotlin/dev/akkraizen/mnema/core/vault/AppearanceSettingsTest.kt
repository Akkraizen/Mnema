package dev.akkraizen.mnema.core.vault

import dev.akkraizen.mnema.core.testing.InMemorySettingsStore
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class AppearanceSettingsTest {
    private val store = InMemorySettingsStore()
    private val settings = AppearanceSettings(store)

    @Test
    fun `defaults apply until something is saved`() = runTest {
        assertEquals(Appearance.DEFAULT, settings.load())
        val chosen = Appearance(ThemeMode.DARK, AccentColor.VIOLET, PaletteVariant.VIBRANT, ListDensity.COMPACT, TextSize.LARGE)
        settings.save(chosen)
        assertEquals(chosen, settings.load())
    }

    @Test
    fun `unknown values fall back to the defaults one by one`() = runTest {
        store.values[AppearanceSettings.MODE_KEY] = "SEPIA"
        store.values[AppearanceSettings.ACCENT_KEY] = "GREEN"
        store.values[AppearanceSettings.PALETTE_KEY] = ""
        store.values[AppearanceSettings.DENSITY_KEY] = "COMPACT"
        store.values[AppearanceSettings.TEXT_SIZE_KEY] = "HUGE"
        assertEquals(Appearance(accent = AccentColor.GREEN, density = ListDensity.COMPACT), settings.load())
    }

    @Test
    fun `the current appearance is published for other windows`() = runTest {
        assertEquals(Appearance.DEFAULT, settings.appearance.value)
        val chosen = Appearance(ThemeMode.LIGHT, AccentColor.PINK, PaletteVariant.TONAL)
        settings.save(chosen)
        assertEquals(chosen, settings.appearance.value)
        assertEquals(chosen, AppearanceSettings(store).also { it.load() }.appearance.value)
    }
}
