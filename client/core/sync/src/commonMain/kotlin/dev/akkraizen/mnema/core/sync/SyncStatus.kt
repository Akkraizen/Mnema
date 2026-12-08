package dev.akkraizen.mnema.core.sync

sealed interface SyncStatus {
    data object Disconnected : SyncStatus

    data object Syncing : SyncStatus

    data object AwaitingApproval : SyncStatus

    data object NeedsPassword : SyncStatus

    data object NeedsSecondFactor : SyncStatus

    data class Idle(val lastSyncedAtMillis: Long?) : SyncStatus

    data class Failed(val failure: SyncFailure) : SyncStatus
}
