package dev.akkraizen.mnema.core.ssh

internal class SshReader(private val bytes: ByteArray, private var offset: Int = 0) {
    val remaining: Int
        get() = bytes.size - offset

    fun byte(): Int {
        need(1)
        return bytes[offset++].toInt() and 0xFF
    }

    fun uint32(): Long {
        need(4)
        var value = 0L
        repeat(4) { value = (value shl 8) or (bytes[offset++].toLong() and 0xFF) }
        return value
    }

    fun string(): ByteArray {
        val length = uint32()
        if (length > remaining) throw SshKeyException.Malformed()
        val value = bytes.copyOfRange(offset, offset + length.toInt())
        offset += length.toInt()
        return value
    }

    fun text(): String = string().decodeToString()

    fun mpint(): ByteArray {
        val value = string()
        val start = value.indexOfFirst { it.toInt() != 0 }.takeIf { it >= 0 } ?: return ByteArray(0)
        return value.copyOfRange(start, value.size).also { value.fill(0) }
    }

    private fun need(count: Int) {
        if (remaining < count) throw SshKeyException.Malformed()
    }
}
