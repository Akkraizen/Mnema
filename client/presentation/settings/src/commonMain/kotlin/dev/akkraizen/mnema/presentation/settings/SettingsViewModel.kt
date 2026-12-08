package dev.akkraizen.mnema.presentation.settings

import dev.akkraizen.mnema.core.common.attempt
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.akkraizen.mnema.core.common.SecretChars
import dev.akkraizen.mnema.core.crypto.RecoveryKey
import dev.akkraizen.mnema.core.vault.AutoLockPolicy
import dev.akkraizen.mnema.core.vault.AutoLockSettings
import dev.akkraizen.mnema.core.vault.DeviceKeyException
import dev.akkraizen.mnema.core.vault.VaultException
import dev.akkraizen.mnema.core.vault.VaultSession
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class SettingsViewModel(private val session: VaultSession, private val autoLockSettings: AutoLockSettings) : ViewModel() {
    private val mutableState = MutableStateFlow(SettingsUiState())

    val state: StateFlow<SettingsUiState> = mutableState.asStateFlow()

    init {
        refresh()
    }

    fun onIntent(intent: SettingsIntent) {
        session.recordActivity()
        when (intent) {
            is SettingsIntent.Open -> mutableState.value = mutableState.value.copy(dialog = intent.dialog, message = null)
            SettingsIntent.CloseDialog -> mutableState.value = mutableState.value.copy(dialog = null)
            is SettingsIntent.ChangePassword -> changePassword(intent)
            is SettingsIntent.ReplaceRecoveryKey -> perform(intent.password) { showRecoveryKey(session.replaceRecoveryKey(intent.password)) }
            is SettingsIntent.RotateVaultKey -> perform(intent.password) { showRecoveryKey(session.rotateVaultKey(intent.password)) }
            is SettingsIntent.EnableDeviceUnlock -> perform(intent.password, success = SettingsMessage.DEVICE_UNLOCK_ENABLED) {
                session.enableDeviceUnlock(intent.password)
            }
            SettingsIntent.DisableDeviceUnlock -> perform(success = SettingsMessage.DEVICE_UNLOCK_DISABLED) { session.disableDeviceUnlock() }
            SettingsIntent.RecoveryKeySaved -> mutableState.value = mutableState.value.copy(recoveryKey = null)
            SettingsIntent.DismissMessage -> mutableState.value = mutableState.value.copy(message = null)
            SettingsIntent.Lock -> viewModelScope.launch { session.lock() }
            SettingsIntent.Refresh -> refresh()
            is SettingsIntent.SetIdleTimeout -> updateAutoLock(mutableState.value.autoLock.copy(idleTimeoutMillis = intent.millis))
            is SettingsIntent.SetBackgroundTimeout -> updateAutoLock(mutableState.value.autoLock.copy(backgroundTimeoutMillis = intent.millis))
        }
    }

    private fun changePassword(intent: SettingsIntent.ChangePassword) {
        val problem = when {
            intent.new.length < SettingsUiState.MINIMUM_PASSWORD_LENGTH -> SettingsMessage.PASSWORD_TOO_SHORT
            !intent.new.read { new -> intent.confirmation.read { new.contentEquals(it) } } -> SettingsMessage.PASSWORDS_DIFFER
            else -> null
        }
        intent.confirmation.wipe()
        if (problem != null) {
            intent.current.wipe()
            intent.new.wipe()
            mutableState.value = mutableState.value.copy(message = problem)
            return
        }
        perform(intent.current, intent.new, success = SettingsMessage.PASSWORD_CHANGED) {
            session.changeMasterPassword(intent.current, intent.new)
        }
    }

    private fun showRecoveryKey(recoveryKey: RecoveryKey) {
        val formatted = recoveryKey.format()
        mutableState.value = mutableState.value.copy(recoveryKey = formatted.concatToString())
        formatted.fill('\u0000')
        recoveryKey.wipe()
    }

    private fun messageFor(error: Throwable): SettingsMessage? = when (error) {
        is VaultException.WrongPassword -> SettingsMessage.WRONG_PASSWORD
        is DeviceKeyException.Cancelled -> null
        is DeviceKeyException -> SettingsMessage.DEVICE_UNLOCK_FAILED
        else -> SettingsMessage.FAILED
    }

    private fun perform(vararg secrets: SecretChars, success: SettingsMessage? = null, action: suspend () -> Unit) {
        if (mutableState.value.busy) {
            secrets.forEach(SecretChars::wipe)
            return
        }
        mutableState.value = mutableState.value.copy(busy = true, message = null)
        viewModelScope.launch {
            val message = try {
                attempt { action() }.fold(onSuccess = { success }, onFailure = ::messageFor)
            } finally {
                secrets.forEach(SecretChars::wipe)
            }
            val closeDialog = message == success
            mutableState.value = mutableState.value.copy(
                busy = false,
                message = message,
                dialog = if (closeDialog) null else mutableState.value.dialog,
                deviceUnlock = attempt { session.deviceUnlockStatus() }.getOrDefault(mutableState.value.deviceUnlock),
            )
        }
    }

    private fun refresh() {
        viewModelScope.launch {
            val status = attempt { session.deviceUnlockStatus() }.getOrDefault(mutableState.value.deviceUnlock)
            mutableState.value = mutableState.value.copy(deviceUnlock = status, autoLock = autoLockSettings.load())
        }
    }

    private fun updateAutoLock(policy: AutoLockPolicy) {
        mutableState.value = mutableState.value.copy(autoLock = policy)
        session.autoLockPolicy = policy
        viewModelScope.launch { autoLockSettings.save(policy) }
    }
}
