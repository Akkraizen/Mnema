package dev.akkraizen.mnema.core.generator

import dev.akkraizen.mnema.core.common.SecretBytes

internal object Base32Secret {
    private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"

    fun decode(input: CharArray): SecretBytes {
        val symbols = input.count { !isIgnored(it) }
        val output = ByteArray(symbols * 5 / 8)
        try {
            var buffer = 0
            var bits = 0
            var position = 0
            for (char in input) {
                if (isIgnored(char)) continue
                val value = ALPHABET.indexOf(char.uppercaseChar())
                if (value < 0) throw InvalidTotpSecretException()
                buffer = (buffer shl 5) or value
                bits += 5
                if (bits >= 8) {
                    bits -= 8
                    output[position++] = (buffer shr bits).toByte()
                    buffer = buffer and ((1 shl bits) - 1)
                }
            }
            if (output.isEmpty()) throw InvalidTotpSecretException()
            return SecretBytes.takeOwnership(output)
        } catch (error: InvalidTotpSecretException) {
            output.fill(0)
            throw error
        }
    }

    fun encode(bytes: ByteArray): String {
        val output = StringBuilder((bytes.size * 8 + 4) / 5)
        var buffer = 0
        var bits = 0
        for (byte in bytes) {
            buffer = (buffer shl 8) or (byte.toInt() and 0xFF)
            bits += 8
            while (bits >= 5) {
                bits -= 5
                output.append(ALPHABET[(buffer shr bits) and 0x1F])
            }
            buffer = buffer and ((1 shl bits) - 1)
        }
        if (bits > 0) output.append(ALPHABET[(buffer shl (5 - bits)) and 0x1F])
        return output.toString()
    }

    private fun isIgnored(char: Char): Boolean = char == '=' || char == '-' || char.isWhitespace()
}
