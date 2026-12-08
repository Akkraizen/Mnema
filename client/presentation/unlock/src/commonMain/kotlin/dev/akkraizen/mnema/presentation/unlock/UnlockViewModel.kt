package dev.akkraizen.mnema.presentation.unlock

import dev.akkraizen.mnema.core.common.attempt
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.akkraizen.mnema.core.common.SecretChars
import dev.akkraizen.mnema.core.crypto.CryptoException
import dev.akkraizen.mnema.core.crypto.RecoveryKey
import dev.akkraizen.mnema.core.vault.DeviceKeyException
import dev.akkraizen.mnema.core.vault.DeviceUnlockStatus
import dev.akkraizen.mnema.core.vault.VaultException
import dev.akkraizen.mnema.core.vault.VaultSession
import dev.akkraizen.mnema.core.vault.VaultState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

class UnlockViewModel(private val session: VaultSession) : ViewModel() {
    private val local = MutableStateFlow(LocalState())
    private var lastActivity: TimeSource.Monotonic.ValueTimeMark? = null

    val state: StateFlow<UnlockUiState> = combine(session.state, local) { vault, current ->
        UnlockUiState(
            stage = stageOf(vault, current),
            busy = current.busy,
            error = current.error,
            deviceUnlockEnabled = current.deviceUnlockEnabled,
            recoveryKey = current.recoveryKey,
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, UnlockUiState())

    init {
        viewModelScope.launch {
            session.load()
            refreshDeviceUnlock()
        }
        viewModelScope.launch {
            session.state.collect { if (it == VaultState.Locked) refreshDeviceUnlock() }
        }
    }

    fun onIntent(intent: UnlockIntent) {
        when (intent) {
            is UnlockIntent.Create -> create(intent.password, intent.confirmation)
            is UnlockIntent.Unlock -> perform(intent.password) { session.unlock(intent.password) }
            UnlockIntent.UnlockWithDevice -> perform { session.unlockWithDevice() }
            UnlockIntent.StartRecovery -> local.value = local.value.copy(recovering = true, error = null)
            UnlockIntent.CancelRecovery -> local.value = local.value.copy(recovering = false, error = null)
            is UnlockIntent.Recover -> recover(intent)
            UnlockIntent.RecoveryKeySaved -> local.value = local.value.copy(recoveryKey = null)
            UnlockIntent.DismissError -> local.value = local.value.copy(error = null)
            UnlockIntent.UserActivity -> recordActivity()
        }
    }

    private fun recordActivity() {
        val last = lastActivity
        if (last == null || last.elapsedNow() >= ACTIVITY_THROTTLE) {
            lastActivity = TimeSource.Monotonic.markNow()
            session.recordActivity()
        }
    }

    private fun create(password: SecretChars, confirmation: SecretChars) {
        val problem = passwordProblem(password, confirmation)
        confirmation.wipe()
        if (problem != null) {
            password.wipe()
            local.value = local.value.copy(error = problem)
            return
        }
        perform(password) {
            val recoveryKey = session.create(password)
            val formatted = recoveryKey.format()
            local.value = local.value.copy(recoveryKey = formatted.concatToString())
            formatted.fill('\u0000')
            recoveryKey.wipe()
        }
    }

    private fun recover(intent: UnlockIntent.Recover) {
        val problem = passwordProblem(intent.password, intent.confirmation)
        intent.confirmation.wipe()
        if (problem != null) {
            intent.password.wipe()
            intent.recoveryKey.wipe()
            local.value = local.value.copy(error = problem)
            return
        }
        perform(intent.password, intent.recoveryKey) {
            val recoveryKey = intent.recoveryKey.read { RecoveryKey.parse(it) }
            recoveryKey.use { session.unlockWithRecoveryKey(it, intent.password) }
            local.value = local.value.copy(recovering = false)
        }
    }

    private fun passwordProblem(password: SecretChars, confirmation: SecretChars): UnlockError? {
        if (password.length < UnlockUiState.MINIMUM_PASSWORD_LENGTH) return UnlockError.PASSWORD_TOO_SHORT
        val same = password.read { first -> confirmation.read { second -> first.contentEquals(second) } }
        return if (same) null else UnlockError.PASSWORDS_DIFFER
    }

    private fun perform(vararg secrets: SecretChars, action: suspend () -> Unit) {
        if (local.value.busy) {
            secrets.forEach(SecretChars::wipe)
            return
        }
        local.value = local.value.copy(busy = true, error = null)
        viewModelScope.launch {
            val error = try {
                action()
                null
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (failure: Throwable) {
                errorOf(failure)
            } finally {
                secrets.forEach(SecretChars::wipe)
            }
            if (error == UnlockError.DEVICE_UNLOCK_INVALIDATED) refreshDeviceUnlock()
            local.value = local.value.copy(busy = false, error = error)
        }
    }

    private suspend fun refreshDeviceUnlock() {
        val enabled = attempt { session.deviceUnlockStatus() == DeviceUnlockStatus.ENABLED }.getOrDefault(false)
        local.value = local.value.copy(deviceUnlockEnabled = enabled)
    }

    private fun errorOf(failure: Throwable): UnlockError? = when (failure) {
        is VaultException.WrongPassword -> UnlockError.WRONG_PASSWORD
        is VaultException.WrongRecoveryKey -> UnlockError.WRONG_RECOVERY_KEY
        is CryptoException.MalformedData -> UnlockError.MALFORMED_RECOVERY_KEY
        is VaultException.Corrupted -> UnlockError.CORRUPTED
        is DeviceKeyException.Cancelled -> null
        is DeviceKeyException.Invalidated -> UnlockError.DEVICE_UNLOCK_INVALIDATED
        is DeviceKeyException, is VaultException.DeviceUnlockNotEnabled -> UnlockError.DEVICE_UNLOCK_FAILED
        else -> UnlockError.UNEXPECTED
    }

    private fun stageOf(vault: VaultState, current: LocalState): UnlockStage = when {
        current.recoveryKey != null -> UnlockStage.SHOW_RECOVERY_KEY
        vault == VaultState.Loading -> UnlockStage.LOADING
        vault == VaultState.Absent -> UnlockStage.CREATE
        vault is VaultState.Unlocked -> UnlockStage.UNLOCKED
        current.recovering -> UnlockStage.RECOVER
        else -> UnlockStage.UNLOCK
    }

    private data class LocalState(
        val busy: Boolean = false,
        val error: UnlockError? = null,
        val recovering: Boolean = false,
        val deviceUnlockEnabled: Boolean = false,
        val recoveryKey: String? = null,
    ) {
        override fun toString(): String = "LocalState(busy=$busy, error=$error, recovering=$recovering)"
    }

    private companion object {
        val ACTIVITY_THROTTLE = 1.seconds
    }
}
