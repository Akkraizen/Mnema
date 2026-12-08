package dev.akkraizen.mnema.ui.sync

import androidx.compose.runtime.Composable
import dev.akkraizen.mnema.core.sync.SyncFailure
import dev.akkraizen.mnema.core.sync.SyncStatus
import dev.akkraizen.mnema.presentation.sync.SyncError
import dev.akkraizen.mnema.ui.resources.*
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

internal val SyncError.message: StringResource
    get() = when (this) {
        SyncError.INVALID_ADDRESS -> Res.string.sync_error_address
        SyncError.NAME_REQUIRED -> Res.string.sync_error_name
        SyncError.UNREACHABLE -> Res.string.sync_error_unreachable
        SyncError.UNAUTHORIZED -> Res.string.sync_error_unauthorized
        SyncError.FORBIDDEN -> Res.string.sync_error_forbidden
        SyncError.ALREADY_SET_UP -> Res.string.sync_error_already_set_up
        SyncError.NOT_SET_UP -> Res.string.sync_error_not_set_up
        SyncError.PASSWORD_REQUIRED -> Res.string.sync_error_password_required
        SyncError.WRONG_PASSWORD -> Res.string.sync_error_wrong_password
        SyncError.VAULT_EXISTS -> Res.string.sync_error_vault_exists
        SyncError.REJECTED -> Res.string.sync_error_rejected
        SyncError.SECOND_FACTOR_REQUIRED -> Res.string.sync_error_second_factor_required
        SyncError.SECOND_FACTOR_INVALID -> Res.string.sync_error_second_factor_invalid
    }

@Composable
internal fun syncStatusText(status: SyncStatus): String = when (status) {
    SyncStatus.Disconnected -> stringResource(Res.string.sync_status_disconnected)
    SyncStatus.Syncing -> stringResource(Res.string.sync_status_syncing)
    SyncStatus.AwaitingApproval -> stringResource(Res.string.sync_status_awaiting)
    SyncStatus.NeedsPassword -> stringResource(Res.string.sync_status_needs_password)
    SyncStatus.NeedsSecondFactor -> stringResource(Res.string.sync_status_needs_second_factor)
    is SyncStatus.Idle -> if (status.lastSyncedAtMillis == null) stringResource(Res.string.sync_status_never) else stringResource(Res.string.sync_status_idle)
    is SyncStatus.Failed -> stringResource(
        when (status.failure) {
            SyncFailure.UNREACHABLE -> Res.string.sync_error_unreachable
            SyncFailure.UNAUTHORIZED -> Res.string.sync_error_unauthorized
            SyncFailure.REJECTED -> Res.string.sync_error_rejected
            SyncFailure.CORRUPTED -> Res.string.sync_error_corrupted
        },
    )
}
