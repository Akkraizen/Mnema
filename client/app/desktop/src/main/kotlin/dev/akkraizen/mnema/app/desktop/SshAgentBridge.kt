package dev.akkraizen.mnema.app.desktop

import dev.akkraizen.mnema.core.ssh.SshAgent
import dev.akkraizen.mnema.core.ssh.SshAgentEndpoint
import dev.akkraizen.mnema.core.ssh.SshAgentSettings
import dev.akkraizen.mnema.infra.sshagent.SshAgentServer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.io.File

internal object SshAgentBridge {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun endpoint(dataDirectory: File): SshAgentEndpoint =
        SshAgentEndpoint(if (HostOs.isWindows) SshAgentServer.pipePath() else File(dataDirectory, SshAgentServer.SOCKET_NAME).path)

    fun start(agent: SshAgent, settings: SshAgentSettings, dataDirectory: File) {
        scope.launch {
            settings.load()
            settings.enabled.collectLatest { enabled ->
                if (enabled) coroutineScope { serve(this, agent, dataDirectory) }
            }
        }
    }

    private suspend fun serve(scope: CoroutineScope, agent: SshAgent, dataDirectory: File) {
        val server = SshAgentServer(agent)
        val job = try {
            if (HostOs.isWindows) {
                server.startOnNamedPipe(scope, SshAgentServer.PIPE_NAME)
            } else {
                server.startOnUnixSocket(scope, File(dataDirectory, SshAgentServer.SOCKET_NAME).toPath())
            }
        } catch (error: Exception) {
            System.err.println("The SSH agent is unavailable: ${error.javaClass.simpleName}")
            return
        }
        try {
            awaitCancellation()
        } finally {
            job.cancel()
        }
    }
}
