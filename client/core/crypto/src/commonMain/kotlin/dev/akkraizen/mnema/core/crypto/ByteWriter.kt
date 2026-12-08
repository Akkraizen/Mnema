package dev.akkraizen.mnema.core.crypto

internal class ByteWriter(size: Int) {
    private val buffer = ByteArray(size)
    private var position = 0

    fun bytes(value: ByteArray) {
        value.copyInto(buffer, position)
        position += value.size
    }

    fun u8(value: Int) {
        require(value in 0..0xFF) { "Value does not fit in one byte" }
        buffer[position++] = value.toByte()
    }

    fun u16(value: Int) {
        require(value in 0..0xFFFF) { "Value does not fit in two bytes" }
        buffer[position++] = (value ushr 8).toByte()
        buffer[position++] = value.toByte()
    }

    fun u64(value: Long) {
        require(value >= 0) { "Value must not be negative" }
        for (shift in 56 downTo 0 step 8) {
            buffer[position++] = (value ushr shift).toByte()
        }
    }

    fun toByteArray(): ByteArray {
        check(position == buffer.size) { "Buffer was not filled completely" }
        return buffer
    }
}
