package dev.akkraizen.mnema.infra.sshagent

import dev.akkraizen.mnema.core.ssh.SshAgent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.runBlocking
import java.io.InputStream
import java.io.OutputStream
import java.nio.file.Path

class SshAgentServer(private val agent: SshAgent) {
    fun startOnUnixSocket(scope: CoroutineScope, socket: Path): Job = UnixSocketListener(socket, ::serve).start(scope)

    fun startOnNamedPipe(scope: CoroutineScope, pipeName: String): Job = NamedPipeListener(pipeName, ::serve).start(scope)

    private fun serve(input: InputStream, output: OutputStream) {
        while (true) {
            val request = try {
                AgentFrames.read(input)
            } catch (error: Exception) {
                null
            } ?: return
            val reply = runBlocking { agent.handle(request) }
            request.fill(0)
            try {
                AgentFrames.write(output, reply)
            } catch (error: Exception) {
                return
            } finally {
                reply.fill(0)
            }
        }
    }

    companion object {
        const val PIPE_NAME = "mnema-ssh-agent"
        const val SOCKET_NAME = "ssh-agent.sock"

        fun pipePath(name: String = PIPE_NAME): String = "\\\\.\\pipe\\$name"
    }
}
