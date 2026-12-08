package dev.akkraizen.mnema.core.crypto

internal object Hex {
    private const val DIGITS = "0123456789abcdef"

    fun encode(bytes: ByteArray): String = buildString(bytes.size * 2) {
        for (byte in bytes) {
            val value = byte.toInt() and 0xFF
            append(DIGITS[value shr 4])
            append(DIGITS[value and 0x0F])
        }
    }

    fun decode(text: String): ByteArray {
        require(text.length % 2 == 0) { "Hex text must have an even length" }
        return ByteArray(text.length / 2) { index -> ((digit(text[2 * index]) shl 4) or digit(text[2 * index + 1])).toByte() }
    }

    private fun digit(char: Char): Int = char.digitToIntOrNull(16) ?: throw IllegalArgumentException("Not a hex digit")
}
