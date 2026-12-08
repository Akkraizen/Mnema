package dev.akkraizen.mnema.presentation.settings

import dev.akkraizen.mnema.core.testing.InMemorySettingsStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SetupViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val store = InMemorySettingsStore()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `a saved kit and a dismissal survive a restart`() = runTest {
        val first = SetupViewModel(store)
        assertTrue(first.state.value.loaded)
        assertFalse(first.state.value.kitSaved)
        first.onIntent(SetupIntent.KitSaved)
        first.onIntent(SetupIntent.Dismiss)
        val second = SetupViewModel(store)
        assertEquals(SetupUiState(kitSaved = true, dismissed = true, loaded = true), second.state.value)
    }

    @Test
    fun `the checklist lists what is left and hides when everything is done`() {
        val setup = SetupUiState(kitSaved = true, loaded = true)
        val partial = SetupChecklist.of(setup, backupsEnabled = true, browserPaired = false, syncConnected = false)
        assertEquals(listOf(SetupStep.BROWSER, SetupStep.SYNC), partial.remaining)
        assertTrue(partial.visible)
        val complete = SetupChecklist.of(setup, backupsEnabled = true, browserPaired = true, syncConnected = true)
        assertFalse(complete.visible)
    }

    @Test
    fun `the checklist stays hidden until settings load and after a dismissal`() {
        assertFalse(SetupChecklist.of(SetupUiState(), false, false, false).visible)
        assertFalse(SetupChecklist.of(SetupUiState(dismissed = true, loaded = true), false, false, false).visible)
    }
}
