package dev.akkraizen.mnema.infra.crypto.sodium

import com.ionspin.kotlin.crypto.LibsodiumInitializer
import com.sun.jna.Library
import com.sun.jna.Native
import com.sun.jna.NativeLibrary
import java.lang.reflect.Proxy

private val sodiumLibrary: NativeLibrary
    get() = (Proxy.getInvocationHandler(LibsodiumInitializer.sodiumJna) as Library.Handler).nativeLibrary

internal actual fun callSodiumInt(function: String, arguments: Array<Any>): Int = sodiumLibrary.getFunction(function).invokeInt(arguments)

internal actual fun callSodiumSizeT(function: String): Long {
    val nativeFunction = sodiumLibrary.getFunction(function)
    return if (Native.SIZE_T_SIZE == Long.SIZE_BYTES) nativeFunction.invokeLong(emptyArray()) else nativeFunction.invokeInt(emptyArray()).toLong()
}

internal actual val sodiumSizeTBytes: Int
    get() = Native.SIZE_T_SIZE
