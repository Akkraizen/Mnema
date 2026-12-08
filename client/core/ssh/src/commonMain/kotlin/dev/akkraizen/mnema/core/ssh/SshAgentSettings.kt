package dev.akkraizen.mnema.core.ssh

import dev.akkraizen.mnema.core.vault.SettingsStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class SshAgentSettings(private val settings: SettingsStore) {
    private val mutableEnabled = MutableStateFlow(false)

    val enabled: StateFlow<Boolean> = mutableEnabled.asStateFlow()

    suspend fun load(): Boolean = (settings.read(KEY) == "true").also { mutableEnabled.value = it }

    suspend fun setEnabled(enabled: Boolean) {
        settings.write(KEY, if (enabled) "true" else null)
        mutableEnabled.value = enabled
    }

    companion object {
        const val KEY = "ssh.agent.enabled"
    }
}
