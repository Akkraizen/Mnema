package dev.akkraizen.mnema.infra.keystore.windows

import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.WString
import com.sun.jna.platform.win32.Guid
import com.sun.jna.ptr.PointerByReference
import com.sun.jna.win32.StdCallLibrary

internal interface Combase : StdCallLibrary {
    fun RoInitialize(initType: Int): Int

    fun WindowsCreateString(sourceString: WString, length: Int, string: PointerByReference): Int

    fun WindowsDeleteString(string: Pointer?): Int

    fun RoGetActivationFactory(activatableClassId: Pointer?, iid: Guid.GUID.ByReference, factory: PointerByReference): Int

    companion object {
        val INSTANCE: Combase by lazy { Native.load("combase", Combase::class.java) }
    }
}
