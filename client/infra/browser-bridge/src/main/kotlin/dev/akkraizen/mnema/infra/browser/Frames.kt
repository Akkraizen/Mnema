package dev.akkraizen.mnema.infra.browser

import java.io.EOFException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.ReadableByteChannel
import java.nio.channels.WritableByteChannel

object Frames {
    const val MAX_FRAME_BYTES = 1024 * 1024

    fun read(channel: ReadableByteChannel): ByteArray? {
        val header = ByteBuffer.allocate(Int.SIZE_BYTES).order(ByteOrder.LITTLE_ENDIAN)
        if (!fill(channel, header, allowEmpty = true)) return null
        val size = header.flip().int
        require(size in 1..MAX_FRAME_BYTES) { "A browser message has an invalid size" }
        val body = ByteBuffer.allocate(size)
        if (!fill(channel, body, allowEmpty = false)) throw EOFException()
        return body.array()
    }

    fun write(channel: WritableByteChannel, content: ByteArray) {
        require(content.size in 1..MAX_FRAME_BYTES) { "A browser message has an invalid size" }
        val buffer = ByteBuffer.allocate(Int.SIZE_BYTES + content.size).order(ByteOrder.LITTLE_ENDIAN)
        buffer.putInt(content.size).put(content).flip()
        while (buffer.hasRemaining()) channel.write(buffer)
        buffer.array().fill(0)
    }

    private fun fill(channel: ReadableByteChannel, buffer: ByteBuffer, allowEmpty: Boolean): Boolean {
        while (buffer.hasRemaining()) {
            if (channel.read(buffer) < 0) {
                if (allowEmpty && buffer.position() == 0) return false
                throw EOFException()
            }
        }
        return true
    }
}
