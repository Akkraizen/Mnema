package dev.akkraizen.mnema.core.vault

import dev.akkraizen.mnema.core.testing.InMemorySettingsStore
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TraySettingsTest {
    private val store = InMemorySettingsStore()

    @Test
    fun `closing hides to the tray until the owner turns it off`() = runTest {
        val settings = TraySettings(store)
        assertTrue(settings.load())
        settings.setCloseToTray(false)
        assertFalse(settings.closeToTray.value)
        assertFalse(TraySettings(store).load())
    }

    @Test
    fun `an unreadable value falls back to the default`() = runTest {
        store.values[TraySettings.CLOSE_TO_TRAY_KEY] = "maybe"
        val settings = TraySettings(store)
        assertEquals(TraySettings.DEFAULT_CLOSE_TO_TRAY, settings.load())
    }
}
