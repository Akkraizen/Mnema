package dev.akkraizen.mnema.presentation.settings

sealed interface SshAgentIntent {
    data class SetEnabled(val enabled: Boolean) : SshAgentIntent

    data object Refresh : SshAgentIntent

    data object Approve : SshAgentIntent

    data object Deny : SshAgentIntent
}
