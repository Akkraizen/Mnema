package dev.akkraizen.mnema.infra.sshagent

import dev.akkraizen.mnema.core.common.ignoring
import com.sun.jna.platform.win32.Kernel32
import com.sun.jna.platform.win32.WinBase
import com.sun.jna.platform.win32.WinNT
import com.sun.jna.ptr.IntByReference
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.io.RandomAccessFile
import kotlin.concurrent.thread

internal class NamedPipeListener(private val name: String, private val serve: (InputStream, OutputStream) -> Unit) {
    @Volatile
    private var stopped = false

    fun start(scope: CoroutineScope): Job {
        val path = SshAgentServer.pipePath(name)
        val first = create(path, firstInstance = true)
        val job = scope.launch(Dispatchers.IO) {
            var pipe = first
            while (!stopped) {
                if (!connect(pipe)) {
                    Kernel32.INSTANCE.CloseHandle(pipe)
                    if (stopped) break
                    pipe = create(path, firstInstance = false)
                    continue
                }
                if (stopped) {
                    Kernel32.INSTANCE.CloseHandle(pipe)
                    break
                }
                val client = pipe
                thread(isDaemon = true, name = "mnema-ssh-agent-client") { handle(client) }
                pipe = create(path, firstInstance = false)
            }
        }
        job.invokeOnCompletion {
            stopped = true
            ignoring(IOException::class) { RandomAccessFile(path, "rw").close() }
        }
        return job
    }

    private fun handle(pipe: WinNT.HANDLE) {
        try {
            serve(PipeInput(pipe), PipeOutput(pipe))
        } finally {
            Kernel32.INSTANCE.FlushFileBuffers(pipe)
            Kernel32.INSTANCE.DisconnectNamedPipe(pipe)
            Kernel32.INSTANCE.CloseHandle(pipe)
        }
    }

    private fun create(path: String, firstInstance: Boolean): WinNT.HANDLE {
        val openMode = PIPE_ACCESS_DUPLEX or if (firstInstance) FILE_FLAG_FIRST_PIPE_INSTANCE else 0
        val pipeMode = PIPE_TYPE_BYTE or PIPE_READMODE_BYTE or PIPE_WAIT or PIPE_REJECT_REMOTE_CLIENTS
        val handle = Kernel32.INSTANCE.CreateNamedPipe(path, openMode, pipeMode, MAX_INSTANCES, BUFFER_SIZE, BUFFER_SIZE, 0, null)
        if (handle == null || handle == WinBase.INVALID_HANDLE_VALUE) {
            throw IOException("The named pipe $path could not be created, error ${Kernel32.INSTANCE.GetLastError()}")
        }
        return handle
    }

    private fun connect(pipe: WinNT.HANDLE): Boolean =
        Kernel32.INSTANCE.ConnectNamedPipe(pipe, null) || Kernel32.INSTANCE.GetLastError() == ERROR_PIPE_CONNECTED

    private class PipeInput(private val pipe: WinNT.HANDLE) : InputStream() {
        override fun read(): Int {
            val one = ByteArray(1)
            return if (read(one, 0, 1) <= 0) -1 else one[0].toInt() and 0xFF
        }

        override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
            if (length == 0) return 0
            val chunk = ByteArray(length)
            val count = IntByReference()
            if (!Kernel32.INSTANCE.ReadFile(pipe, chunk, length, count, null) || count.value == 0) return -1
            chunk.copyInto(buffer, offset, 0, count.value)
            chunk.fill(0)
            return count.value
        }
    }

    private class PipeOutput(private val pipe: WinNT.HANDLE) : OutputStream() {
        override fun write(value: Int) = write(byteArrayOf(value.toByte()), 0, 1)

        override fun write(buffer: ByteArray, offset: Int, length: Int) {
            val chunk = buffer.copyOfRange(offset, offset + length)
            val written = IntByReference()
            val ok = Kernel32.INSTANCE.WriteFile(pipe, chunk, length, written, null)
            chunk.fill(0)
            if (!ok || written.value != length) throw IOException("The SSH client closed the pipe")
        }
    }

    private companion object {
        const val PIPE_ACCESS_DUPLEX = 0x00000003
        const val FILE_FLAG_FIRST_PIPE_INSTANCE = 0x00080000
        const val PIPE_TYPE_BYTE = 0x00000000
        const val PIPE_READMODE_BYTE = 0x00000000
        const val PIPE_WAIT = 0x00000000
        const val PIPE_REJECT_REMOTE_CLIENTS = 0x00000008
        const val MAX_INSTANCES = 255
        const val BUFFER_SIZE = 64 * 1024
        const val ERROR_PIPE_CONNECTED = 535
    }
}
