package dev.akkraizen.mnema.presentation.settings

import dev.akkraizen.mnema.core.testing.InMemorySettingsStore
import dev.akkraizen.mnema.core.vault.TraySettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TrayViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val store = InMemorySettingsStore()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `the switch loads the stored choice and saves a change`() = runTest {
        TraySettings(store).setCloseToTray(false)
        val settings = TraySettings(store)
        val viewModel = TrayViewModel(settings)
        assertFalse(viewModel.closeToTray.value)
        viewModel.onIntent(TrayIntent.SetCloseToTray(true))
        assertTrue(viewModel.closeToTray.value)
        assertTrue(TraySettings(store).load())
    }
}
