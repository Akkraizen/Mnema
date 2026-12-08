package dev.akkraizen.mnema.infra.keystore.windows

import com.sun.jna.Memory
import com.sun.jna.Pointer
import com.sun.jna.WString
import com.sun.jna.platform.win32.Guid
import com.sun.jna.platform.win32.Ole32
import com.sun.jna.ptr.IntByReference
import com.sun.jna.ptr.PointerByReference
import dev.akkraizen.mnema.core.common.SecretBytes
import dev.akkraizen.mnema.core.vault.DeviceKeyException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

internal object WinRt {
    private const val RO_INIT_MULTITHREADED = 1
    private const val RPC_E_CHANGED_MODE = 0x80010106.toInt()
    private const val POLL_MILLIS = 50L
    private val initialized = ThreadLocal.withInitial { false }

    val IID_ASYNC_INFO: Guid.GUID = Guid.GUID("{00000036-0000-0000-C000-000000000046}")

    private const val ASYNC_STATUS = 7
    private const val ASYNC_ERROR_CODE = 8
    private const val ASYNC_CANCEL = 9
    private const val ASYNC_STARTED = 0
    private const val ASYNC_COMPLETED = 1
    private const val ASYNC_CANCELED = 2

    const val GET_RESULTS = 8

    fun ensureInitialized() {
        if (initialized.get()) return
        val result = Combase.INSTANCE.RoInitialize(RO_INIT_MULTITHREADED)
        if (result < 0 && result != RPC_E_CHANGED_MODE) ComObject.requireSuccess(result, -1)
        initialized.set(true)
    }

    inline fun <T> withHString(text: String, block: (Pointer?) -> T): T {
        val handle = PointerByReference()
        ComObject.requireSuccess(Combase.INSTANCE.WindowsCreateString(WString(text), text.length, handle), -1)
        try {
            return block(handle.value)
        } finally {
            Combase.INSTANCE.WindowsDeleteString(handle.value)
        }
    }

    fun activationFactory(className: String, iid: Guid.GUID): ComObject = withHString(className) { name ->
        val factory = PointerByReference()
        ComObject.requireSuccess(Combase.INSTANCE.RoGetActivationFactory(name, Guid.GUID.ByReference(iid), factory), -1)
        ComObject(factory.value ?: throw DeviceKeyException.Failed("No activation factory for $className"))
    }

    suspend fun await(operation: ComObject) {
        operation.queryInterface(IID_ASYNC_INFO).use { info ->
            try {
                while (true) {
                    when (info.intFrom(ASYNC_STATUS)) {
                        ASYNC_STARTED -> delay(POLL_MILLIS)
                        ASYNC_COMPLETED -> return
                        ASYNC_CANCELED -> throw DeviceKeyException.Cancelled()
                        else -> throw DeviceKeyException.Failed("WinRT operation failed with 0x%08X".format(info.intFrom(ASYNC_ERROR_CODE)))
                    }
                }
            } catch (cancellation: CancellationException) {
                info.invoke(ASYNC_CANCEL)
                throw cancellation
            }
        }
    }

    fun bufferFrom(statics: ComObject, slot: Int, bytes: ByteArray): ComObject {
        val memory = Memory(maxOf(bytes.size, 1).toLong())
        memory.write(0, bytes, 0, bytes.size)
        return statics.objectFrom(slot, bytes.size, memory)
    }

    fun bytesOf(statics: ComObject, slot: Int, buffer: ComObject): SecretBytes {
        val length = IntByReference()
        val data = PointerByReference()
        ComObject.requireSuccess(statics.invoke(slot, buffer.pointer, length, data), slot)
        val pointer = data.value ?: return SecretBytes.takeOwnership(ByteArray(0))
        try {
            return SecretBytes.takeOwnership(pointer.getByteArray(0, length.value))
        } finally {
            pointer.clear(length.value.toLong())
            Ole32.INSTANCE.CoTaskMemFree(pointer)
        }
    }
}
