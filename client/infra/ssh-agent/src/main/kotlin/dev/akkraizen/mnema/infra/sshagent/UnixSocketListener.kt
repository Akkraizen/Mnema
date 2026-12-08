package dev.akkraizen.mnema.infra.sshagent

import dev.akkraizen.mnema.core.common.ignoring
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.InputStream
import java.io.OutputStream
import java.net.StandardProtocolFamily
import java.net.UnixDomainSocketAddress
import java.nio.channels.Channels
import java.nio.channels.ServerSocketChannel
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.PosixFilePermissions

internal class UnixSocketListener(private val socket: Path, private val serve: (InputStream, OutputStream) -> Unit) {
    fun start(scope: CoroutineScope): Job {
        Files.createDirectories(socket.parent)
        Files.deleteIfExists(socket)
        val server = ServerSocketChannel.open(StandardProtocolFamily.UNIX)
        server.bind(UnixDomainSocketAddress.of(socket))
        ignoring(UnsupportedOperationException::class) {
            Files.setPosixFilePermissions(socket, PosixFilePermissions.fromString("rw-------"))
        }
        val job = scope.launch(Dispatchers.IO) {
            while (isActive) {
                val client = try {
                    server.accept()
                } catch (error: Exception) {
                    break
                }
                launch(Dispatchers.IO) { client.use { serve(Channels.newInputStream(it), Channels.newOutputStream(it)) } }
            }
        }
        job.invokeOnCompletion {
            server.close()
            Files.deleteIfExists(socket)
        }
        return job
    }
}
