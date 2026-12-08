package dev.akkraizen.mnema.presentation.sync

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.akkraizen.mnema.core.generator.OtpAuthUri
import dev.akkraizen.mnema.core.model.TotpAlgorithm
import dev.akkraizen.mnema.core.sync.ServerAddress
import dev.akkraizen.mnema.core.sync.SyncEngine
import dev.akkraizen.mnema.core.sync.SyncException
import dev.akkraizen.mnema.core.vault.VaultException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class SyncViewModel(private val engine: SyncEngine) : ViewModel() {
    private val mutableState = MutableStateFlow(SyncUiState())

    val state: StateFlow<SyncUiState> = mutableState.asStateFlow()

    init {
        viewModelScope.launch {
            engine.refreshStatus()
            val server = engine.serverAddress().orEmpty()
            val name = engine.deviceName().orEmpty()
            mutableState.update { it.copy(server = it.server.ifEmpty { server }, deviceName = it.deviceName.ifEmpty { name }) }
        }
        viewModelScope.launch { engine.status.collect { status -> mutableState.update { it.copy(status = status) } } }
    }

    fun onIntent(intent: SyncIntent) {
        when (intent) {
            is SyncIntent.SetServer -> mutableState.update { it.copy(server = intent.value, error = null) }
            is SyncIntent.SetDeviceName -> mutableState.update { it.copy(deviceName = intent.value, error = null) }
            is SyncIntent.Connect -> withTarget(intent.setupToken::wipe) { server, name ->
                val token = intent.setupToken.read { it.concatToString() }
                intent.setupToken.wipe()
                engine.connect(server, token, name)
                loadDevices()
            }
            is SyncIntent.Join -> withTarget(intent.password::wipe) { server, name ->
                intent.password.use { engine.join(server, it, name, intent.secondFactorCode?.trim()?.takeIf(String::isNotEmpty)) }
            }
            is SyncIntent.SubmitSecondFactorCode -> run { engine.signInWithCode(intent.code.trim()) }
            SyncIntent.BeginSecondFactor -> run {
                val setup = engine.beginSecondFactor().use { remote ->
                    SecondFactorSetup(
                        secret = OtpAuthUri.base32(remote.secret).chunked(SECRET_GROUP).joinToString(" "),
                        uri = OtpAuthUri.format(remote.secret, algorithmOf(remote.algorithm), remote.digits, remote.periodSeconds, ISSUER, accountName()),
                    )
                }
                mutableState.update { it.copy(secondFactorSetup = setup) }
            }
            is SyncIntent.ConfirmSecondFactor -> run {
                engine.confirmSecondFactor(intent.code.trim())
                mutableState.update { it.copy(secondFactorSetup = null, secondFactorEnabled = true) }
            }
            is SyncIntent.DisableSecondFactor -> run {
                engine.disableSecondFactor(intent.code.trim())
                mutableState.update { it.copy(secondFactorEnabled = false) }
            }
            SyncIntent.CancelSecondFactor -> mutableState.update { it.copy(secondFactorSetup = null) }
            SyncIntent.SyncNow -> run { engine.sync() }
            SyncIntent.RefreshDevices -> run { loadDevices() }
            is SyncIntent.Approve -> run {
                engine.approve(intent.deviceId)
                loadDevices()
            }
            is SyncIntent.Revoke -> run {
                engine.revoke(intent.deviceId)
                loadDevices()
            }
            SyncIntent.Disconnect -> run {
                engine.disconnect()
                mutableState.update { it.copy(devices = emptyList(), secondFactorEnabled = null, secondFactorSetup = null) }
            }
            SyncIntent.DismissError -> mutableState.update { it.copy(error = null) }
        }
    }

    private suspend fun loadDevices() {
        val devices = engine.devices()
        val secondFactor = engine.secondFactorEnabled()
        mutableState.update { it.copy(devices = devices, secondFactorEnabled = secondFactor) }
    }

    private fun accountName(): String = mutableState.value.server.substringAfter("://").substringBefore('/').ifEmpty { ISSUER }

    private fun algorithmOf(name: String): TotpAlgorithm = when (name.uppercase()) {
        "SHA1" -> TotpAlgorithm.SHA1
        "SHA512" -> TotpAlgorithm.SHA512
        else -> TotpAlgorithm.SHA256
    }

    private fun withTarget(discard: () -> Unit, block: suspend (String, String) -> Unit) {
        val current = mutableState.value
        val server = ServerAddress.normalize(current.server)
        val name = current.deviceName.trim()
        val error = when {
            server == null -> SyncError.INVALID_ADDRESS
            name.isEmpty() || name.length > MAX_NAME_LENGTH -> SyncError.NAME_REQUIRED
            else -> null
        }
        if (error != null || server == null) {
            discard()
            mutableState.update { it.copy(error = error) }
            return
        }
        mutableState.update { it.copy(server = server, deviceName = name) }
        run { block(server, name) }
    }

    private fun run(block: suspend () -> Unit) {
        if (mutableState.value.busy) return
        mutableState.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            val error = try {
                block()
                null
            } catch (error: SyncException) {
                error.toUiError()
            } catch (error: VaultException.WrongPassword) {
                SyncError.WRONG_PASSWORD
            } catch (error: VaultException.Corrupted) {
                SyncError.REJECTED
            }
            mutableState.update { it.copy(busy = false, error = error) }
        }
    }

    private fun SyncException.toUiError(): SyncError = when (this) {
        is SyncException.Unreachable -> SyncError.UNREACHABLE
        is SyncException.Unauthorized -> SyncError.UNAUTHORIZED
        is SyncException.Forbidden -> SyncError.FORBIDDEN
        is SyncException.AlreadySetUp -> SyncError.ALREADY_SET_UP
        is SyncException.NotSetUp -> SyncError.NOT_SET_UP
        is SyncException.PasswordRequired -> SyncError.PASSWORD_REQUIRED
        is SyncException.VaultExists -> SyncError.VAULT_EXISTS
        is SyncException.SecondFactorRequired -> SyncError.SECOND_FACTOR_REQUIRED
        is SyncException.SecondFactorInvalid -> SyncError.SECOND_FACTOR_INVALID
        is SyncException.StaleHeader, is SyncException.Rejected, is SyncException.NotConnected -> SyncError.REJECTED
    }

    private companion object {
        const val MAX_NAME_LENGTH = 100
        const val SECRET_GROUP = 4
        const val ISSUER = "Mnema"
    }
}
