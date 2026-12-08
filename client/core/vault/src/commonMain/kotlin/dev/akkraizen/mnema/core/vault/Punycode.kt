package dev.akkraizen.mnema.core.vault

internal object Punycode {
    private const val PREFIX = "xn--"
    private const val BASE = 36
    private const val T_MIN = 1
    private const val T_MAX = 26
    private const val SKEW = 38
    private const val DAMP = 700
    private const val INITIAL_BIAS = 72
    private const val INITIAL_N = 128
    private const val MAX_CODE_POINT = 0x10FFFF

    fun decodeHost(host: String): String = host.split('.').joinToString(".") { label ->
        if (label.startsWith(PREFIX)) decodeLabel(label.substring(PREFIX.length)) ?: label else label
    }

    fun decodeLabel(input: String): String? {
        val delimiter = input.lastIndexOf('-')
        val output = mutableListOf<Int>()
        if (delimiter > 0) {
            val basic = input.substring(0, delimiter)
            if (basic.any { it.code >= INITIAL_N }) return null
            basic.forEach { output += it.code }
        }
        var n = INITIAL_N
        var bias = INITIAL_BIAS
        var i = 0
        var position = if (delimiter > 0) delimiter + 1 else 0
        while (position < input.length) {
            val oldI = i
            var weight = 1
            var k = BASE
            while (true) {
                if (position >= input.length) return null
                val digit = digitOf(input[position++]) ?: return null
                if (digit > (Int.MAX_VALUE - i) / weight) return null
                i += digit * weight
                val threshold = (k - bias).coerceIn(T_MIN, T_MAX)
                if (digit < threshold) break
                if (weight > Int.MAX_VALUE / (BASE - threshold)) return null
                weight *= BASE - threshold
                k += BASE
            }
            bias = adapt(i - oldI, output.size + 1, oldI == 0)
            if (i / (output.size + 1) > MAX_CODE_POINT - n) return null
            n += i / (output.size + 1)
            i %= output.size + 1
            if (n > MAX_CODE_POINT || n in 0xD800..0xDFFF) return null
            output.add(i, n)
            i++
        }
        return buildString { output.forEach { appendCodePoint(it) } }
    }

    private fun StringBuilder.appendCodePoint(codePoint: Int) {
        if (codePoint < 0x10000) {
            append(codePoint.toChar())
        } else {
            val offset = codePoint - 0x10000
            append((0xD800 + (offset shr 10)).toChar())
            append((0xDC00 + (offset and 0x3FF)).toChar())
        }
    }

    private fun digitOf(char: Char): Int? = when (char) {
        in 'a'..'z' -> char - 'a'
        in 'A'..'Z' -> char - 'A'
        in '0'..'9' -> char - '0' + 26
        else -> null
    }

    private fun adapt(delta: Int, points: Int, first: Boolean): Int {
        var scaled = if (first) delta / DAMP else delta / 2
        scaled += scaled / points
        var k = 0
        while (scaled > ((BASE - T_MIN) * T_MAX) / 2) {
            scaled /= BASE - T_MIN
            k += BASE
        }
        return k + (BASE - T_MIN + 1) * scaled / (scaled + SKEW)
    }
}
