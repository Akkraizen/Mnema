package dev.akkraizen.mnema.core.vault

import dev.akkraizen.mnema.core.testing.InMemorySettingsStore
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class AutoLockSettingsTest {
    private val store = InMemorySettingsStore()
    private val settings = AutoLockSettings(store)

    @Test
    fun `defaults apply until something is saved`() = runTest {
        assertEquals(AutoLockPolicy.DEFAULT, settings.load())
        settings.save(AutoLockPolicy(idleTimeoutMillis = 60_000, backgroundTimeoutMillis = 0))
        assertEquals(AutoLockPolicy(60_000, 0), settings.load())
    }

    @Test
    fun `broken values fall back to the defaults`() = runTest {
        store.values[AutoLockSettings.IDLE_KEY] = "soon"
        store.values[AutoLockSettings.BACKGROUND_KEY] = "-5"
        assertEquals(AutoLockPolicy.DEFAULT, settings.load())
    }
}
