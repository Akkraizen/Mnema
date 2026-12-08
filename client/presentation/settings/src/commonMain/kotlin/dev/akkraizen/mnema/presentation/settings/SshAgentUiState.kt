package dev.akkraizen.mnema.presentation.settings

import dev.akkraizen.mnema.core.ssh.SshSignApproval

data class SshAgentUiState(
    val available: Boolean = false,
    val address: String? = null,
    val enabled: Boolean = false,
    val keys: List<SshKeyEntry> = emptyList(),
    val pending: SshSignApproval? = null,
)
