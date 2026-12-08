package dev.akkraizen.mnema.app.desktop

import dev.akkraizen.mnema.core.browser.BrowserService
import dev.akkraizen.mnema.infra.browser.BrowserBridgeServer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.io.File

internal object BrowserBridge {
    const val SOCKET_NAME = "browser.sock"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun start(service: BrowserService, socket: File) {
        try {
            BrowserBridgeServer(service, socket.toPath()).start(scope)
        } catch (error: Exception) {
            System.err.println("Browser integration is unavailable: ${error.javaClass.simpleName}")
        }
    }
}
