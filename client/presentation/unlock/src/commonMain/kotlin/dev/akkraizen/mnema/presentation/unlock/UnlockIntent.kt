package dev.akkraizen.mnema.presentation.unlock

import dev.akkraizen.mnema.core.common.SecretChars

sealed interface UnlockIntent {
    class Create(val password: SecretChars, val confirmation: SecretChars) : UnlockIntent

    class Unlock(val password: SecretChars) : UnlockIntent

    data object UnlockWithDevice : UnlockIntent

    data object StartRecovery : UnlockIntent

    data object CancelRecovery : UnlockIntent

    class Recover(val recoveryKey: SecretChars, val password: SecretChars, val confirmation: SecretChars) : UnlockIntent

    data object RecoveryKeySaved : UnlockIntent

    data object DismissError : UnlockIntent

    data object UserActivity : UnlockIntent
}
