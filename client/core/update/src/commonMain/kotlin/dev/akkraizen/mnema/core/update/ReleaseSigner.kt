package dev.akkraizen.mnema.core.update

import kotlin.io.encoding.Base64

class ReleaseSigner private constructor(private val key: ByteArray) {
    val publicKey: ByteArray
        get() = key.copyOf()

    internal fun matchesWireKey(wireKey: ByteArray): Boolean = wireKey.contentEquals(wireKey(key))

    override fun toString(): String = "ReleaseSigner"

    companion object {
        internal const val KEY_TYPE = "ssh-ed25519"
        private const val PUBLIC_KEY_BYTES = 32

        fun parseAllowedSigners(text: String): ReleaseSigner? = text.lineSequence()
            .map(String::trim)
            .filter { it.isNotEmpty() && !it.startsWith("#") }
            .firstNotNullOfOrNull(::fromLine)

        private fun fromLine(line: String): ReleaseSigner? {
            val fields = line.split(Regex("""\s+"""))
            val typeIndex = fields.indexOf(KEY_TYPE)
            if (typeIndex < 0 || typeIndex + 1 >= fields.size) return null
            val wire = try {
                Base64.Default.decode(fields[typeIndex + 1])
            } catch (error: IllegalArgumentException) {
                return null
            }
            val reader = SshWireReader(wire)
            return try {
                if (reader.string().decodeToString() != KEY_TYPE) return null
                val key = reader.string()
                if (key.size != PUBLIC_KEY_BYTES || !reader.exhausted) null else ReleaseSigner(key)
            } catch (error: MalformedSignatureException) {
                null
            }
        }

        internal fun wireKey(key: ByteArray): ByteArray =
            SshWireReader.encodeString(KEY_TYPE.encodeToByteArray()) + SshWireReader.encodeString(key)
    }
}
