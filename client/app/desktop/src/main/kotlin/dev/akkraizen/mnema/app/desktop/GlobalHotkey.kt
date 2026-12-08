package dev.akkraizen.mnema.app.desktop

import com.sun.jna.platform.win32.Kernel32
import com.sun.jna.platform.win32.User32
import com.sun.jna.platform.win32.WinDef
import com.sun.jna.platform.win32.WinUser
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

internal object GlobalHotkey {
    const val LABEL = "Ctrl+Shift+Space"
    private const val HOTKEY_ID = 0x4D4E
    private const val MOD_CONTROL = 0x0002
    private const val MOD_SHIFT = 0x0004
    private const val MOD_NOREPEAT = 0x4000
    private const val VK_SPACE = 0x20
    private const val WM_QUIT = 0x0012

    @Volatile
    private var threadId = 0

    val supported: Boolean
        get() = HostOs.isWindows

    fun start(onPress: () -> Unit): Boolean {
        if (!supported || threadId != 0) return false
        val registered = AtomicBoolean(false)
        val ready = CountDownLatch(1)
        thread(isDaemon = true, name = "mnema-hotkey") {
            val user32 = User32.INSTANCE
            registered.set(user32.RegisterHotKey(null, HOTKEY_ID, MOD_CONTROL or MOD_SHIFT or MOD_NOREPEAT, VK_SPACE))
            if (registered.get()) threadId = Kernel32.INSTANCE.GetCurrentThreadId()
            ready.countDown()
            if (!registered.get()) return@thread
            val message = WinUser.MSG()
            while (user32.GetMessage(message, null, 0, 0) > 0) {
                if (message.message == WinUser.WM_HOTKEY && message.wParam.toInt() == HOTKEY_ID) onPress()
            }
            user32.UnregisterHotKey(null, HOTKEY_ID)
        }
        ready.await(WAIT_MILLIS, TimeUnit.MILLISECONDS)
        return registered.get()
    }

    fun stop() {
        val id = threadId
        if (id != 0) User32.INSTANCE.PostThreadMessage(id, WM_QUIT, WinDef.WPARAM(0), WinDef.LPARAM(0))
        threadId = 0
    }

    private const val WAIT_MILLIS = 2_000L
}
