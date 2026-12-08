package dev.akkraizen.mnema.infra.importers

internal class ProtobufReader(private val bytes: ByteArray) {
    private var position = 0

    val exhausted: Boolean
        get() = position >= bytes.size

    fun tag(): Pair<Int, Int> {
        val key = varint()
        if (key <= 0 || key > Int.MAX_VALUE) throw MalformedProtobuf()
        return (key ushr 3).toInt() to (key and WIRE_MASK).toInt()
    }

    fun varint(): Long {
        var result = 0L
        var shift = 0
        while (true) {
            if (position >= bytes.size || shift >= MAX_VARINT_BITS) throw MalformedProtobuf()
            val byte = bytes[position++].toInt()
            result = result or ((byte and 0x7F).toLong() shl shift)
            if (byte and 0x80 == 0) return result
            shift += 7
        }
    }

    fun lengthDelimited(): ByteArray {
        val length = varint()
        if (length < 0 || length > bytes.size - position) throw MalformedProtobuf()
        val end = position + length.toInt()
        return bytes.copyOfRange(position, end).also { position = end }
    }

    fun skip(wireType: Int) {
        when (wireType) {
            VARINT -> varint()
            FIXED64 -> advance(8)
            LENGTH_DELIMITED -> lengthDelimited().fill(0)
            FIXED32 -> advance(4)
            else -> throw MalformedProtobuf()
        }
    }

    private fun advance(count: Int) {
        if (count > bytes.size - position) throw MalformedProtobuf()
        position += count
    }

    class MalformedProtobuf : Exception("malformed protobuf")

    companion object {
        const val VARINT = 0
        const val FIXED64 = 1
        const val LENGTH_DELIMITED = 2
        const val FIXED32 = 5
        private const val WIRE_MASK = 0x7L
        private const val MAX_VARINT_BITS = 64
    }
}
