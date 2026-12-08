package dev.akkraizen.mnema.core.update

class ReleaseChecksums private constructor(private val digests: Map<String, ByteArray>) {
    val names: Set<String>
        get() = digests.keys

    fun sha256(name: String): ByteArray? = digests[name]?.copyOf()

    companion object {
        private const val DIGEST_HEX_LENGTH = 64
        private val LINE = Regex("""^([0-9a-fA-F]{$DIGEST_HEX_LENGTH}) [ *](\S.*)$""")

        fun parse(text: String): ReleaseChecksums {
            val digests = LinkedHashMap<String, ByteArray>()
            for (line in text.lineSequence().map { it.trimEnd('\r') }.filter { it.isNotBlank() }) {
                val match = LINE.matchEntire(line) ?: continue
                val (hex, name) = match.destructured
                if (name !in digests) digests[name] = decodeHex(hex)
            }
            return ReleaseChecksums(digests)
        }

        private fun decodeHex(hex: String): ByteArray = ByteArray(hex.length / 2) { index -> hex.substring(2 * index, 2 * index + 2).toInt(16).toByte() }
    }
}
