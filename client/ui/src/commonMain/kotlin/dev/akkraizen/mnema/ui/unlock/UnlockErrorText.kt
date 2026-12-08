package dev.akkraizen.mnema.ui.unlock

import androidx.compose.runtime.Composable
import dev.akkraizen.mnema.presentation.unlock.UnlockError
import dev.akkraizen.mnema.presentation.unlock.UnlockUiState
import dev.akkraizen.mnema.ui.resources.*
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun unlockErrorText(error: UnlockError?): String? = when (error) {
    null -> null
    UnlockError.WRONG_PASSWORD -> stringResource(Res.string.error_wrong_password)
    UnlockError.WRONG_RECOVERY_KEY -> stringResource(Res.string.error_wrong_recovery_key)
    UnlockError.MALFORMED_RECOVERY_KEY -> stringResource(Res.string.error_malformed_recovery_key)
    UnlockError.PASSWORDS_DIFFER -> stringResource(Res.string.error_passwords_differ)
    UnlockError.PASSWORD_TOO_SHORT -> stringResource(Res.string.error_password_too_short, UnlockUiState.MINIMUM_PASSWORD_LENGTH)
    UnlockError.DEVICE_UNLOCK_FAILED -> stringResource(Res.string.error_device_unlock_failed)
    UnlockError.DEVICE_UNLOCK_INVALIDATED -> stringResource(Res.string.error_device_unlock_invalidated)
    UnlockError.CORRUPTED -> stringResource(Res.string.error_corrupted)
    UnlockError.UNEXPECTED -> stringResource(Res.string.error_unexpected)
}
