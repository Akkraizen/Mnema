package dev.akkraizen.mnema.infra.importers

internal object ByteMutations {
    private val MASKS = intArrayOf(0x01, 0x80)
    private val VALUES = byteArrayOf(0x00, 0x7F, 0xFF.toByte())

    fun of(original: ByteArray): Sequence<ByteArray> = sequence {
        for (size in 0 until original.size) yield(original.copyOf(size))
        for (index in original.indices) {
            for (mask in MASKS) yield(original.copyOf().also { it[index] = (it[index].toInt() xor mask).toByte() })
            for (value in VALUES) yield(original.copyOf().also { it[index] = value })
            yield(original.copyOfRange(0, index) + original.copyOfRange(index + 1, original.size))
            for (value in VALUES) yield(original.copyOfRange(0, index) + value + original.copyOfRange(index, original.size))
        }
    }

    inline fun <reified E : Throwable> rejectOnlyWith(original: ByteArray, decode: (ByteArray) -> Unit) {
        for (input in of(original)) {
            try {
                decode(input)
            } catch (error: Throwable) {
                if (error !is E) throw AssertionError("${error::class.simpleName} instead of ${E::class.simpleName} for ${input.size} bytes", error)
            }
        }
    }
}
