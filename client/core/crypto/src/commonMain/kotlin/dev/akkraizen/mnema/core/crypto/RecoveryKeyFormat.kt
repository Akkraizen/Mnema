package dev.akkraizen.mnema.core.crypto

import dev.akkraizen.mnema.core.common.SecretBytes

internal object RecoveryKeyFormat {
    private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"
    private const val BITS_PER_SYMBOL = 5
    const val SYMBOLS = (CryptoSizes.KEY * 8 + BITS_PER_SYMBOL - 1) / BITS_PER_SYMBOL
    const val GROUP_SIZE = 4
    const val SEPARATOR = '-'
    const val FORMATTED_LENGTH = SYMBOLS + (SYMBOLS - 1) / GROUP_SIZE

    fun encode(key: SymmetricKey): CharArray = key.read { bytes ->
        val output = CharArray(FORMATTED_LENGTH)
        var position = 0
        var buffer = 0
        var bits = 0
        var symbols = 0
        fun emit(value: Int) {
            if (symbols > 0 && symbols % GROUP_SIZE == 0) output[position++] = SEPARATOR
            output[position++] = ALPHABET[value]
            symbols++
        }
        for (byte in bytes) {
            buffer = (buffer shl 8) or (byte.toInt() and 0xFF)
            bits += 8
            while (bits >= BITS_PER_SYMBOL) {
                bits -= BITS_PER_SYMBOL
                emit((buffer shr bits) and 0x1F)
                buffer = buffer and ((1 shl bits) - 1)
            }
        }
        if (bits > 0) emit((buffer shl (BITS_PER_SYMBOL - bits)) and 0x1F)
        output
    }

    fun decode(input: CharArray): SymmetricKey {
        val output = ByteArray(CryptoSizes.KEY)
        try {
            var position = 0
            var buffer = 0
            var bits = 0
            var symbols = 0
            for (char in input) {
                if (char == SEPARATOR || char.isWhitespace()) continue
                val value = valueOf(char) ?: throw malformed("contains a character outside the alphabet")
                if (++symbols > SYMBOLS) throw malformed("is too long")
                buffer = (buffer shl BITS_PER_SYMBOL) or value
                bits += BITS_PER_SYMBOL
                if (bits >= 8) {
                    bits -= 8
                    output[position++] = (buffer shr bits).toByte()
                    buffer = buffer and ((1 shl bits) - 1)
                }
            }
            if (symbols != SYMBOLS) throw malformed("is too short")
            if (buffer != 0) throw malformed("has invalid trailing bits")
            return SymmetricKey.takeOwnership(SecretBytes.takeOwnership(output))
        } catch (error: CryptoException) {
            output.fill(0)
            throw error
        }
    }

    private fun valueOf(char: Char): Int? = when (val upper = char.uppercaseChar()) {
        in 'A'..'Z' -> upper - 'A'
        in '2'..'7' -> upper - '2' + 26
        '0' -> 'O' - 'A'
        '1' -> 'I' - 'A'
        '8' -> 'B' - 'A'
        else -> null
    }

    private fun malformed(reason: String) = CryptoException.MalformedData("the recovery key $reason")
}
