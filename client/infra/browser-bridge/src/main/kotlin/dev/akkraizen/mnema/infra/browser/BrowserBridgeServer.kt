package dev.akkraizen.mnema.infra.browser

import dev.akkraizen.mnema.core.common.ignoring
import dev.akkraizen.mnema.core.browser.BrowserService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.net.StandardProtocolFamily
import java.net.UnixDomainSocketAddress
import java.nio.channels.ServerSocketChannel
import java.nio.channels.SocketChannel
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.PosixFilePermissions

class BrowserBridgeServer(private val service: BrowserService, private val socket: Path) {
    fun start(scope: CoroutineScope): Job {
        Files.createDirectories(socket.parent)
        Files.deleteIfExists(socket)
        val server = ServerSocketChannel.open(StandardProtocolFamily.UNIX)
        server.bind(UnixDomainSocketAddress.of(socket))
        restrict(socket)
        val job = scope.launch(Dispatchers.IO) {
            while (isActive) {
                val client = try {
                    server.accept()
                } catch (error: Exception) {
                    break
                }
                launch(Dispatchers.IO) { serve(client) }
            }
        }
        job.invokeOnCompletion {
            server.close()
            Files.deleteIfExists(socket)
        }
        return job
    }

    private suspend fun serve(client: SocketChannel) {
        val writes = Mutex()
        client.use { channel ->
            coroutineScope {
                while (true) {
                    val frame = try {
                        Frames.read(channel)
                    } catch (error: Exception) {
                        null
                    } ?: break
                    val decoded = BrowserMessageCodec.decode(frame)
                    frame.fill(0)
                    launch { reply(channel, writes, decoded) }
                }
            }
        }
    }

    private suspend fun reply(channel: SocketChannel, writes: Mutex, decoded: BrowserMessageCodec.Decoded) {
        val request = decoded.request
        val reply = if (request == null) BrowserMessageCodec.invalid(decoded.id) else BrowserMessageCodec.encode(decoded.id, service.handle(request))
        try {
            ignoring(Exception::class) { writes.withLock { Frames.write(channel, reply) } }
        } finally {
            reply.fill(0)
        }
    }

    private fun restrict(path: Path) {
        ignoring(UnsupportedOperationException::class) {
            Files.setPosixFilePermissions(path, PosixFilePermissions.fromString("rw-------"))
        }
    }
}
