package dev.akkraizen.mnema.infra.sshagent

import java.io.EOFException
import java.io.InputStream
import java.io.OutputStream

internal object AgentFrames {
    const val MAX_FRAME = 256 * 1024

    fun read(input: InputStream): ByteArray? {
        val header = readFully(input, 4) ?: return null
        val length = ((header[0].toInt() and 0xFF) shl 24) or ((header[1].toInt() and 0xFF) shl 16) or ((header[2].toInt() and 0xFF) shl 8) or (header[3].toInt() and 0xFF)
        if (length <= 0 || length > MAX_FRAME) return null
        return readFully(input, length) ?: throw EOFException()
    }

    fun write(output: OutputStream, message: ByteArray) {
        val length = message.size
        output.write(byteArrayOf((length shr 24).toByte(), (length shr 16).toByte(), (length shr 8).toByte(), length.toByte()) + message)
        output.flush()
    }

    private fun readFully(input: InputStream, count: Int): ByteArray? {
        val buffer = ByteArray(count)
        var read = 0
        while (read < count) {
            val chunk = input.read(buffer, read, count - read)
            if (chunk < 0) return if (read == 0) null else throw EOFException()
            read += chunk
        }
        return buffer
    }
}
