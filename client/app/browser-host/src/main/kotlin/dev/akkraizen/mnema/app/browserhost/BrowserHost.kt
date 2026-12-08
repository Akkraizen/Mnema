package dev.akkraizen.mnema.app.browserhost

import java.io.InputStream
import java.io.OutputStream
import java.net.StandardProtocolFamily
import java.net.UnixDomainSocketAddress
import java.nio.channels.Channels
import java.nio.channels.SocketChannel
import java.nio.file.Path
import kotlin.system.exitProcess

fun main(args: Array<String>) {
    val socket = args.firstOrNull()?.let { Path.of(it) } ?: exitProcess(2)
    val channel = try {
        SocketChannel.open(StandardProtocolFamily.UNIX).apply { connect(UnixDomainSocketAddress.of(socket)) }
    } catch (error: Exception) {
        exitProcess(1)
    }
    channel.use {
        relay(System.`in`, Channels.newOutputStream(it), Channels.newInputStream(it), System.out) { it.shutdownOutput() }
    }
}

fun relay(fromBrowser: InputStream, toApp: OutputStream, fromApp: InputStream, toBrowser: OutputStream, onBrowserClosed: () -> Unit) {
    val upstream = Thread {
        pump(fromBrowser, toApp)
        runCatching { onBrowserClosed() }
    }.apply {
        isDaemon = true
        start()
    }
    pump(fromApp, toBrowser)
    runCatching { toBrowser.close() }
    upstream.interrupt()
}

fun pump(input: InputStream, output: OutputStream) {
    val buffer = ByteArray(BUFFER_BYTES)
    try {
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            output.write(buffer, 0, read)
            output.flush()
        }
    } catch (error: Exception) {
        return
    } finally {
        buffer.fill(0)
    }
}

private const val BUFFER_BYTES = 8192
