package dev.akkraizen.mnema.infra.keystore.windows

import com.sun.jna.Function
import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.platform.win32.Guid
import com.sun.jna.ptr.IntByReference
import com.sun.jna.ptr.PointerByReference
import dev.akkraizen.mnema.core.vault.DeviceKeyException

internal class ComObject(val pointer: Pointer) : AutoCloseable {
    fun invoke(slot: Int, vararg arguments: Any?): Int {
        val vtable = pointer.getPointer(0)
        val function = Function.getFunction(vtable.getPointer(slot.toLong() * Native.POINTER_SIZE), Function.ALT_CONVENTION)
        return function.invokeInt(arrayOf<Any?>(pointer, *arguments))
    }

    fun objectFrom(slot: Int, vararg arguments: Any?): ComObject {
        val result = PointerByReference()
        requireSuccess(invoke(slot, *arguments, result), slot)
        return ComObject(result.value ?: throw DeviceKeyException.Failed("WinRT returned no object from slot $slot"))
    }

    fun intFrom(slot: Int): Int {
        val result = IntByReference()
        requireSuccess(invoke(slot, result), slot)
        return result.value
    }

    fun queryInterface(iid: Guid.GUID): ComObject = objectFrom(QUERY_INTERFACE, Guid.GUID.ByReference(iid))

    override fun close() {
        invoke(RELEASE)
    }

    override fun toString(): String = "ComObject"

    companion object {
        private const val QUERY_INTERFACE = 0
        private const val RELEASE = 2

        fun requireSuccess(result: Int, slot: Int) {
            if (result < 0) throw DeviceKeyException.Failed("WinRT call to slot $slot failed with 0x%08X".format(result))
        }
    }
}
