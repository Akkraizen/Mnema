package dev.akkraizen.mnema.app.desktop

import dev.akkraizen.mnema.ui.window.CaptionArea
import java.awt.Window
import java.awt.event.WindowAdapter
import java.awt.event.WindowEvent

internal class NativeWindowDecoration(
    private val window: Window,
    private val caption: CaptionArea,
    private val captureProtected: Boolean,
) {
    private var frame: WindowsFrame? = null
    private val openListener = object : WindowAdapter() {
        override fun windowOpened(event: WindowEvent) = install()
    }

    fun attach() {
        window.addWindowListener(openListener)
        if (window.isShowing) install()
    }

    fun detach() {
        window.removeWindowListener(openListener)
        frame?.detach()
        frame = null
    }

    private fun install() {
        if (captureProtected) CaptureProtection.apply(window)
        if (frame == null) frame = WindowsFrame.install(window, caption)
    }
}
