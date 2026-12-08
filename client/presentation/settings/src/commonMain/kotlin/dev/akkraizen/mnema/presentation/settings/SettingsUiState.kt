package dev.akkraizen.mnema.presentation.settings

import dev.akkraizen.mnema.core.vault.AutoLockPolicy
import dev.akkraizen.mnema.core.vault.DeviceUnlockStatus

data class SettingsUiState(
    val deviceUnlock: DeviceUnlockStatus = DeviceUnlockStatus.UNSUPPORTED,
    val autoLock: AutoLockPolicy = AutoLockPolicy.DEFAULT,
    val dialog: SettingsDialog? = null,
    val busy: Boolean = false,
    val message: SettingsMessage? = null,
    val recoveryKey: String? = null,
) {
    override fun toString(): String = "SettingsUiState(deviceUnlock=$deviceUnlock, dialog=$dialog, busy=$busy, message=$message)"

    companion object {
        const val MINIMUM_PASSWORD_LENGTH = 8
    }
}
