package dev.akkraizen.mnema.app.desktop

import com.sun.jna.Native
import com.sun.jna.platform.win32.WinDef
import java.awt.Window

internal object CaptureProtection {
    private const val WDA_MONITOR = 0x01
    private const val WDA_EXCLUDEFROMCAPTURE = 0x11

    fun apply(window: Window): Boolean {
        if (!HostOs.isWindows || !window.isDisplayable) return false
        val handle = WinDef.HWND(Native.getComponentPointer(window))
        val affinity = DisplayAffinity.INSTANCE
        return affinity.SetWindowDisplayAffinity(handle, WDA_EXCLUDEFROMCAPTURE) || affinity.SetWindowDisplayAffinity(handle, WDA_MONITOR)
    }
}
