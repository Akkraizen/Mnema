package dev.akkraizen.mnema.core.update

internal class SshWireReader(private val buffer: ByteArray) {
    private var position = 0

    val exhausted: Boolean
        get() = position == buffer.size

    fun fixed(count: Int): ByteArray {
        if (count < 0 || buffer.size - position < count) throw MalformedSignatureException()
        return buffer.copyOfRange(position, position + count).also { position += count }
    }

    fun uint32(): Long {
        val bytes = fixed(UINT32_BYTES)
        return bytes.fold(0L) { value, byte -> (value shl 8) or (byte.toLong() and 0xFF) }
    }

    fun string(): ByteArray {
        val length = uint32()
        if (length > buffer.size - position) throw MalformedSignatureException()
        return fixed(length.toInt())
    }

    companion object {
        private const val UINT32_BYTES = 4

        fun encodeString(value: ByteArray): ByteArray = encodeUint32(value.size.toLong()) + value

        private fun encodeUint32(value: Long): ByteArray = ByteArray(UINT32_BYTES) { index -> (value shr (8 * (UINT32_BYTES - 1 - index))).toByte() }
    }
}
