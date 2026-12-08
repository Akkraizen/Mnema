package dev.akkraizen.mnema.presentation.settings

import dev.akkraizen.mnema.core.update.UpdateState
import dev.akkraizen.mnema.core.update.Updates
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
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

class UpdateViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()

    private class FakeUpdates : Updates {
        override val currentVersion = "0.1.0"
        override val state = MutableStateFlow<UpdateState>(UpdateState.Idle)
        var checks = 0
        var installs = 0

        override suspend fun check() {
            checks++
            state.value = UpdateState.Ready("0.2.0")
        }

        override suspend fun installNow(): Boolean {
            installs++
            return true
        }

        override suspend fun installOnExit(): Boolean = false
    }

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `checking finds an update that installs on request`() = runTest(dispatcher) {
        val updates = FakeUpdates()
        val model = UpdateViewModel(updates)
        assertEquals("0.1.0", model.state.value.currentVersion)
        assertFalse(model.state.value.canInstall)
        model.onIntent(UpdateIntent.InstallNow)
        assertEquals(0, updates.installs)

        model.onIntent(UpdateIntent.Check)
        assertEquals(UpdateState.Ready("0.2.0"), model.state.value.update)
        assertTrue(model.state.value.canInstall)
        model.onIntent(UpdateIntent.InstallNow)
        assertEquals(1, updates.installs)
    }

    @Test
    fun `without an updater nothing is offered and busy states block another check`() = runTest(dispatcher) {
        val none = UpdateViewModel(Updates.NONE)
        assertFalse(none.state.value.available)
        assertFalse(none.state.value.canCheck)

        val updates = FakeUpdates()
        updates.state.value = UpdateState.Downloading("0.2.0", 10, 100)
        val model = UpdateViewModel(updates)
        model.onIntent(UpdateIntent.Check)
        assertEquals(0, updates.checks)
    }
}
