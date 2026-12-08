package dev.akkraizen.mnema.presentation.settings

import dev.akkraizen.mnema.core.testing.InMemorySettingsStore
import dev.akkraizen.mnema.core.vault.AccentColor
import dev.akkraizen.mnema.core.vault.Appearance
import dev.akkraizen.mnema.core.vault.AppearanceSettings
import dev.akkraizen.mnema.core.vault.ListDensity
import dev.akkraizen.mnema.core.vault.PaletteVariant
import dev.akkraizen.mnema.core.vault.TextSize
import dev.akkraizen.mnema.core.vault.ThemeMode
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

class AppearanceViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val store = InMemorySettingsStore()
    private val settings = AppearanceSettings(store)

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `the stored appearance is loaded on start`() = runTest {
        val stored = Appearance(ThemeMode.LIGHT, AccentColor.ORANGE, PaletteVariant.NEUTRAL)
        settings.save(stored)
        val viewModel = AppearanceViewModel(settings)
        assertTrue(viewModel.state.value.loaded)
        assertEquals(stored, viewModel.state.value.appearance)
    }

    @Test
    fun `each choice is applied at once and saved`() = runTest {
        val viewModel = AppearanceViewModel(settings)
        viewModel.onIntent(AppearanceIntent.SetMode(ThemeMode.DARK))
        viewModel.onIntent(AppearanceIntent.SetAccent(AccentColor.BLUE))
        viewModel.onIntent(AppearanceIntent.SetPalette(PaletteVariant.VIBRANT))
        viewModel.onIntent(AppearanceIntent.SetDensity(ListDensity.COMPACT))
        viewModel.onIntent(AppearanceIntent.SetTextSize(TextSize.LARGEST))
        val expected = Appearance(ThemeMode.DARK, AccentColor.BLUE, PaletteVariant.VIBRANT, ListDensity.COMPACT, TextSize.LARGEST)
        assertEquals(expected, viewModel.state.value.appearance)
        assertEquals(expected, settings.load())
    }
}
