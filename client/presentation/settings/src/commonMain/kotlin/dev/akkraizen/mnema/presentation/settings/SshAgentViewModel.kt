package dev.akkraizen.mnema.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.akkraizen.mnema.core.ssh.SshAgent
import dev.akkraizen.mnema.core.ssh.SshAgentEndpoint
import dev.akkraizen.mnema.core.ssh.SshAgentSettings
import dev.akkraizen.mnema.core.ssh.SshApprovals
import dev.akkraizen.mnema.core.vault.VaultSession
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SshAgentViewModel(
    private val session: VaultSession,
    private val agent: SshAgent,
    private val settings: SshAgentSettings,
    private val approvals: SshApprovals,
    private val endpoint: SshAgentEndpoint,
) : ViewModel() {
    private val keys = MutableStateFlow<List<SshKeyEntry>>(emptyList())

    val state: StateFlow<SshAgentUiState> = combine(settings.enabled, keys, approvals.pending, session.state) { enabled, entries, pending, _ ->
        SshAgentUiState(endpoint.available, endpoint.address, enabled, entries, pending)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, SshAgentUiState(endpoint.available, endpoint.address))

    init {
        viewModelScope.launch {
            settings.load()
            refresh()
        }
    }

    fun onIntent(intent: SshAgentIntent) {
        session.recordActivity()
        when (intent) {
            is SshAgentIntent.SetEnabled -> viewModelScope.launch { settings.setEnabled(intent.enabled && endpoint.available) }
            SshAgentIntent.Refresh -> refresh()
            SshAgentIntent.Approve -> approvals.respond(true)
            SshAgentIntent.Deny -> approvals.respond(false)
        }
    }

    private fun refresh() {
        keys.value = agent.identities().map { SshKeyEntry(it.title, it.fingerprint) }
    }
}
