package dev.akkraizen.mnema.core.common

object Utf8 {
    private const val REPLACEMENT = 0xFFFD
    private const val SUPPLEMENTARY_START = 0x10000

    fun encode(chars: CharArray): ByteArray {
        var length = 0
        forEachCodePoint(chars) { length += byteCount(it) }
        val output = ByteArray(length)
        var position = 0
        forEachCodePoint(chars) { position = write(it, output, position) }
        return output
    }

    fun decode(bytes: ByteArray): CharArray {
        var length = 0
        forEachDecodedCodePoint(bytes) { length += if (it >= SUPPLEMENTARY_START) 2 else 1 }
        val output = CharArray(length)
        var position = 0
        forEachDecodedCodePoint(bytes) { codePoint ->
            if (codePoint >= SUPPLEMENTARY_START) {
                val offset = codePoint - SUPPLEMENTARY_START
                output[position++] = (0xD800 + (offset shr 10)).toChar()
                output[position++] = (0xDC00 + (offset and 0x3FF)).toChar()
            } else {
                output[position++] = codePoint.toChar()
            }
        }
        return output
    }

    private inline fun forEachCodePoint(chars: CharArray, action: (Int) -> Unit) {
        var index = 0
        while (index < chars.size) {
            val current = chars[index]
            val next = chars.getOrNull(index + 1)
            if (current.isHighSurrogate() && next != null && next.isLowSurrogate()) {
                action(combine(current, next))
                index += 2
            } else {
                action(if (current.isSurrogate()) REPLACEMENT else current.code)
                index += 1
            }
        }
    }

    private inline fun forEachDecodedCodePoint(bytes: ByteArray, action: (Int) -> Unit) {
        var index = 0
        while (index < bytes.size) {
            val length = sequenceLength(bytes[index].toInt() and 0xFF)
            val codePoint = if (length == 0 || index + length > bytes.size) null else decodeSequence(bytes, index, length)
            if (codePoint == null) {
                action(REPLACEMENT)
                index += 1
            } else {
                action(codePoint)
                index += length
            }
        }
    }

    private fun sequenceLength(lead: Int): Int = when (lead) {
        in 0x00..0x7F -> 1
        in 0xC2..0xDF -> 2
        in 0xE0..0xEF -> 3
        in 0xF0..0xF4 -> 4
        else -> 0
    }

    private fun decodeSequence(bytes: ByteArray, start: Int, length: Int): Int? {
        val lead = bytes[start].toInt() and 0xFF
        var codePoint = if (length == 1) lead else lead and (0xFF shr (length + 1))
        for (offset in 1 until length) {
            val continuation = bytes[start + offset].toInt() and 0xFF
            if (continuation and 0xC0 != 0x80) return null
            codePoint = (codePoint shl 6) or (continuation and 0x3F)
        }
        val minimum = when (length) {
            1 -> 0
            2 -> 0x80
            3 -> 0x800
            else -> SUPPLEMENTARY_START
        }
        if (codePoint < minimum || codePoint > 0x10FFFF || codePoint in 0xD800..0xDFFF) return null
        return codePoint
    }

    private fun combine(high: Char, low: Char): Int = ((high.code - 0xD800) shl 10) + (low.code - 0xDC00) + SUPPLEMENTARY_START

    private fun byteCount(codePoint: Int): Int = when {
        codePoint < 0x80 -> 1
        codePoint < 0x800 -> 2
        codePoint < SUPPLEMENTARY_START -> 3
        else -> 4
    }

    private fun write(codePoint: Int, output: ByteArray, start: Int): Int {
        val count = byteCount(codePoint)
        if (count == 1) {
            output[start] = codePoint.toByte()
            return start + 1
        }
        val leadingMarker = when (count) {
            2 -> 0xC0
            3 -> 0xE0
            else -> 0xF0
        }
        output[start] = (leadingMarker or (codePoint shr (6 * (count - 1)))).toByte()
        for (index in 1 until count) {
            output[start + index] = (0x80 or ((codePoint shr (6 * (count - 1 - index))) and 0x3F)).toByte()
        }
        return start + count
    }
}
