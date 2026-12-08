package dev.akkraizen.mnema.presentation.sync

import dev.akkraizen.mnema.core.common.SecretChars

sealed interface SyncIntent {
    class SetServer(val value: String) : SyncIntent

    class SetDeviceName(val value: String) : SyncIntent

    class Connect(val setupToken: SecretChars) : SyncIntent

    class Join(val password: SecretChars, val secondFactorCode: String? = null) : SyncIntent

    class SubmitSecondFactorCode(val code: String) : SyncIntent

    data object BeginSecondFactor : SyncIntent

    class ConfirmSecondFactor(val code: String) : SyncIntent

    class DisableSecondFactor(val code: String) : SyncIntent

    data object CancelSecondFactor : SyncIntent

    data object SyncNow : SyncIntent

    data object RefreshDevices : SyncIntent

    class Approve(val deviceId: String) : SyncIntent

    class Revoke(val deviceId: String) : SyncIntent

    data object Disconnect : SyncIntent

    data object DismissError : SyncIntent
}
