package dev.akkraizen.mnema.presentation.settings

import dev.akkraizen.mnema.core.common.SecretChars

sealed interface SettingsIntent {
    data class Open(val dialog: SettingsDialog) : SettingsIntent

    data object CloseDialog : SettingsIntent

    class ChangePassword(val current: SecretChars, val new: SecretChars, val confirmation: SecretChars) : SettingsIntent

    class ReplaceRecoveryKey(val password: SecretChars) : SettingsIntent

    class RotateVaultKey(val password: SecretChars) : SettingsIntent

    class EnableDeviceUnlock(val password: SecretChars) : SettingsIntent

    data object DisableDeviceUnlock : SettingsIntent

    data object RecoveryKeySaved : SettingsIntent

    data object DismissMessage : SettingsIntent

    data object Lock : SettingsIntent

    data object Refresh : SettingsIntent

    data class SetIdleTimeout(val millis: Long) : SettingsIntent

    data class SetBackgroundTimeout(val millis: Long) : SettingsIntent
}
