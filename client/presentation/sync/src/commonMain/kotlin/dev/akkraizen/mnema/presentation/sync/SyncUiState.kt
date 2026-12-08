package dev.akkraizen.mnema.presentation.sync

import dev.akkraizen.mnema.core.sync.RemoteDevice
import dev.akkraizen.mnema.core.sync.SyncStatus

data class SyncUiState(
    val status: SyncStatus = SyncStatus.Disconnected,
    val server: String = "",
    val deviceName: String = "",
    val devices: List<RemoteDevice> = emptyList(),
    val busy: Boolean = false,
    val secondFactorEnabled: Boolean? = null,
    val secondFactorSetup: SecondFactorSetup? = null,
    val error: SyncError? = null,
) {
    val connected: Boolean
        get() = status != SyncStatus.Disconnected
}
