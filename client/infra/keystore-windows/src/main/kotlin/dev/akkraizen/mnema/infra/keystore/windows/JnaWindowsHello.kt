package dev.akkraizen.mnema.infra.keystore.windows

import com.sun.jna.platform.win32.Guid
import com.sun.jna.ptr.ByteByReference
import dev.akkraizen.mnema.core.common.SecretBytes
import dev.akkraizen.mnema.core.vault.DeviceKeyException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExecutorCoroutineDispatcher
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors

class JnaWindowsHello(private val credentialName: String = DEFAULT_CREDENTIAL_NAME) : WindowsHello {
    private val dispatcher: ExecutorCoroutineDispatcher = Executors.newSingleThreadExecutor { task ->
        Thread(task, "mnema-winrt").apply { isDaemon = true }
    }.asCoroutineDispatcher()

    override suspend fun isAvailable(): Boolean = try {
        onComThread {
            manager().use { statics ->
                statics.objectFrom(IS_SUPPORTED_ASYNC).use { operation ->
                    WinRt.await(operation)
                    val supported = ByteByReference()
                    ComObject.requireSuccess(operation.invoke(WinRt.GET_RESULTS, supported), WinRt.GET_RESULTS)
                    supported.value.toInt() != 0
                }
            }
        }
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (error: Exception) {
        false
    } catch (error: LinkageError) {
        false
    }

    override suspend fun createCredential() = onComThread {
        manager().use { statics ->
            WinRt.withHString(credentialName) { name -> statics.objectFrom(REQUEST_CREATE_ASYNC, name, REPLACE_EXISTING) }.use { operation ->
                WinRt.await(operation)
                operation.objectFrom(WinRt.GET_RESULTS).use { retrieval -> requireStatus(retrieval.intFrom(RETRIEVAL_STATUS)) }
            }
        }
    }

    override suspend fun sign(challenge: ByteArray): SecretBytes = onComThread {
        manager().use { statics ->
            val retrieval = WinRt.withHString(credentialName) { name -> statics.objectFrom(OPEN_ASYNC, name) }.use { operation ->
                WinRt.await(operation)
                operation.objectFrom(WinRt.GET_RESULTS)
            }
            retrieval.use {
                requireStatus(it.intFrom(RETRIEVAL_STATUS))
                it.objectFrom(RETRIEVAL_CREDENTIAL).use { credential -> signWith(credential, challenge) }
            }
        }
    }

    override suspend fun deleteCredential() = onComThread {
        manager().use { statics ->
            WinRt.withHString(credentialName) { name -> statics.objectFrom(DELETE_ASYNC, name) }.use { operation ->
                try {
                    WinRt.await(operation)
                } catch (error: DeviceKeyException.Failed) {
                    return@use
                }
            }
        }
    }

    private suspend fun signWith(credential: ComObject, challenge: ByteArray): SecretBytes = buffers().use { statics ->
        WinRt.bufferFrom(statics, CREATE_FROM_BYTE_ARRAY, challenge).use { input ->
            val result = credential.objectFrom(REQUEST_SIGN_ASYNC, input.pointer).use { operation ->
                WinRt.await(operation)
                operation.objectFrom(WinRt.GET_RESULTS)
            }
            result.use { operationResult ->
                requireStatus(operationResult.intFrom(OPERATION_STATUS))
                operationResult.objectFrom(OPERATION_RESULT).use { signature -> WinRt.bytesOf(statics, COPY_TO_BYTE_ARRAY, signature) }
            }
        }
    }

    private fun manager(): ComObject = WinRt.activationFactory(KEY_CREDENTIAL_MANAGER, IID_KEY_CREDENTIAL_MANAGER_STATICS)

    private fun buffers(): ComObject = WinRt.activationFactory(CRYPTOGRAPHIC_BUFFER, IID_CRYPTOGRAPHIC_BUFFER_STATICS)

    private suspend fun <T> onComThread(block: suspend () -> T): T = withContext(dispatcher) {
        WinRt.ensureInitialized()
        block()
    }

    private fun requireStatus(status: Int) {
        when (status) {
            STATUS_SUCCESS -> Unit
            STATUS_NOT_FOUND -> throw DeviceKeyException.Invalidated()
            STATUS_USER_CANCELED, STATUS_USER_PREFERS_PASSWORD -> throw DeviceKeyException.Cancelled()
            STATUS_SECURITY_DEVICE_LOCKED -> throw DeviceKeyException.Failed("the security device is locked")
            else -> throw DeviceKeyException.Failed("Windows Hello returned status $status")
        }
    }

    override fun toString(): String = "JnaWindowsHello"

    private companion object {
        const val DEFAULT_CREDENTIAL_NAME = "Mnema"
        const val KEY_CREDENTIAL_MANAGER = "Windows.Security.Credentials.KeyCredentialManager"
        const val CRYPTOGRAPHIC_BUFFER = "Windows.Security.Cryptography.CryptographicBuffer"
        val IID_KEY_CREDENTIAL_MANAGER_STATICS: Guid.GUID = Guid.GUID("{6AAC468B-0EF1-4CE0-8290-4106DA6A63B5}")
        val IID_CRYPTOGRAPHIC_BUFFER_STATICS: Guid.GUID = Guid.GUID("{320B7E22-3CB0-4CDF-8663-1D28910065EB}")

        const val IS_SUPPORTED_ASYNC = 6
        const val REQUEST_CREATE_ASYNC = 8
        const val OPEN_ASYNC = 9
        const val DELETE_ASYNC = 10
        const val RETRIEVAL_CREDENTIAL = 6
        const val RETRIEVAL_STATUS = 7
        const val REQUEST_SIGN_ASYNC = 9
        const val OPERATION_RESULT = 6
        const val OPERATION_STATUS = 7
        const val CREATE_FROM_BYTE_ARRAY = 9
        const val COPY_TO_BYTE_ARRAY = 10

        const val REPLACE_EXISTING = 0
        const val STATUS_SUCCESS = 0
        const val STATUS_NOT_FOUND = 2
        const val STATUS_USER_CANCELED = 3
        const val STATUS_USER_PREFERS_PASSWORD = 4
        const val STATUS_SECURITY_DEVICE_LOCKED = 6
    }
}
