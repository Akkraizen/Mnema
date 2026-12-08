package dev.akkraizen.mnema.core.crypto

internal class ByteReader(private val buffer: ByteArray) {
    private var position = 0

    val remaining: Int
        get() = buffer.size - position

    fun bytes(count: Int): ByteArray {
        ensureAvailable(count)
        return buffer.copyOfRange(position, position + count).also { position += count }
    }

    fun u8(): Int {
        ensureAvailable(1)
        return buffer[position++].toInt() and 0xFF
    }

    fun u16(): Int = (u8() shl 8) or u8()

    fun u64(): Long {
        var value = 0L
        repeat(8) { value = (value shl 8) or u8().toLong() }
        if (value < 0) throw CryptoException.MalformedData("counter out of range")
        return value
    }

    private fun ensureAvailable(count: Int) {
        if (remaining < count) throw CryptoException.MalformedData("unexpected end of data")
    }
}
