package dev.akkraizen.mnema.core.ssh

internal class SshWriter {
    private var buffer = ByteArray(64)
    private var size = 0

    fun byte(value: Int) = apply { append(byteArrayOf(value.toByte())) }

    fun uint32(value: Long) = apply {
        append(byteArrayOf((value shr 24).toByte(), (value shr 16).toByte(), (value shr 8).toByte(), value.toByte()))
    }

    fun string(value: ByteArray) = apply {
        uint32(value.size.toLong())
        append(value)
    }

    fun text(value: String) = string(value.encodeToByteArray())

    fun mpint(unsigned: ByteArray) = apply {
        val start = unsigned.indexOfFirst { it.toInt() != 0 }.takeIf { it >= 0 }
        if (start == null) {
            uint32(0)
        } else {
            val magnitude = unsigned.copyOfRange(start, unsigned.size)
            string(if (magnitude[0].toInt() and 0x80 != 0) byteArrayOf(0) + magnitude else magnitude)
        }
    }

    fun toByteArray(): ByteArray = buffer.copyOf(size)

    private fun append(value: ByteArray) {
        if (size + value.size > buffer.size) buffer = buffer.copyOf(maxOf(buffer.size * 2, size + value.size))
        value.copyInto(buffer, size)
        size += value.size
    }
}
