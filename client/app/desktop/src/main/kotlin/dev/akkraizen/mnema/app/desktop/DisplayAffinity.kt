package dev.akkraizen.mnema.app.desktop

import com.sun.jna.Native
import com.sun.jna.platform.win32.WinDef
import com.sun.jna.win32.StdCallLibrary
import com.sun.jna.win32.W32APIOptions

internal interface DisplayAffinity : StdCallLibrary {
    fun SetWindowDisplayAffinity(hWnd: WinDef.HWND, dwAffinity: Int): Boolean

    companion object {
        val INSTANCE: DisplayAffinity by lazy { Native.load("user32", DisplayAffinity::class.java, W32APIOptions.DEFAULT_OPTIONS) }
    }
}
