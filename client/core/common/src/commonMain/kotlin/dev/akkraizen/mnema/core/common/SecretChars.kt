package dev.akkraizen.mnema.core.common

class SecretChars private constructor(private var chars: CharArray?) : AutoCloseable {
    val length: Int
        get() = checkedChars().size

    val isWiped: Boolean
        get() = chars == null

    fun <T> read(block: (CharArray) -> T): T = block(checkedChars())

    fun encodeToUtf8(): SecretBytes = SecretBytes.takeOwnership(Utf8.encode(checkedChars()))

    fun encodeToNfcUtf8(): SecretBytes {
        val chars = checkedChars()
        val normalized = normalizeToNfcOrNull(chars) ?: return SecretBytes.takeOwnership(Utf8.encode(chars))
        return try {
            SecretBytes.takeOwnership(Utf8.encode(normalized))
        } finally {
            normalized.fill('\u0000')
        }
    }

    fun wipe() {
        chars?.fill('\u0000')
        chars = null
    }

    override fun close() = wipe()

    override fun toString(): String = "SecretChars(***)"

    private fun checkedChars(): CharArray = chars ?: throw IllegalStateException("The secret has been wiped")

    companion object {
        fun takeOwnership(chars: CharArray): SecretChars = SecretChars(chars)

        fun copyOf(chars: CharArray): SecretChars = SecretChars(chars.copyOf())
    }
}
