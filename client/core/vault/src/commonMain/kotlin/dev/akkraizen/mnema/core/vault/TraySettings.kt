package dev.akkraizen.mnema.core.vault

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class TraySettings(private val store: SettingsStore) {
    private val mutableCloseToTray = MutableStateFlow(DEFAULT_CLOSE_TO_TRAY)

    val closeToTray: StateFlow<Boolean> = mutableCloseToTray.asStateFlow()

    suspend fun load(): Boolean {
        val stored = store.read(CLOSE_TO_TRAY_KEY)?.toBooleanStrictOrNull() ?: DEFAULT_CLOSE_TO_TRAY
        mutableCloseToTray.value = stored
        return stored
    }

    suspend fun setCloseToTray(enabled: Boolean) {
        mutableCloseToTray.value = enabled
        store.write(CLOSE_TO_TRAY_KEY, enabled.toString())
    }

    companion object {
        const val CLOSE_TO_TRAY_KEY = "window.closeToTray"
        const val DEFAULT_CLOSE_TO_TRAY = true
    }
}
