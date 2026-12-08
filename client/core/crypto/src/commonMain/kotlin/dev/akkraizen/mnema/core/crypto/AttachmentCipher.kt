package dev.akkraizen.mnema.core.crypto

import dev.akkraizen.mnema.core.common.SecretBytes

class AttachmentCipher(private val crypto: Crypto) {
    fun newId(): String = Hex.encode(crypto.randomBytes(ID_SIZE))

    fun newKey(): SymmetricKey = crypto.generateKey()

    fun seal(key: SymmetricKey, id: String, plaintext: SecretBytes): ByteArray {
        val sealed = crypto.encrypt(key, plaintext, aad(id))
        return ByteWriter(HEADER_SIZE + sealed.size).apply {
            bytes(MAGIC)
            u8(VERSION)
            bytes(sealed)
        }.toByteArray()
    }

    fun open(key: SymmetricKey, id: String, blob: ByteArray): SecretBytes {
        if (blob.size < HEADER_SIZE + CryptoSizes.SEALED_OVERHEAD) throw CryptoException.MalformedData("the attachment is too short")
        if (!blob.copyOfRange(0, MAGIC.size).contentEquals(MAGIC)) throw CryptoException.MalformedData("the attachment has no Mnema header")
        val version = blob[MAGIC.size].toInt() and 0xFF
        if (version != VERSION) throw CryptoException.MalformedData("unsupported attachment version $version")
        return crypto.decrypt(key, blob.copyOfRange(HEADER_SIZE, blob.size), aad(id))
    }

    private fun aad(id: String): ByteArray {
        require(ID.matches(id)) { "an attachment id is ${ID_SIZE * 2} lowercase hex digits" }
        return ByteWriter(HEADER_SIZE + ID_SIZE).apply {
            bytes(MAGIC)
            u8(VERSION)
            bytes(Hex.decode(id))
        }.toByteArray()
    }

    companion object {
        const val VERSION = 1
        const val ID_SIZE = 16
        const val OVERHEAD = 5 + CryptoSizes.SEALED_OVERHEAD
        private const val HEADER_SIZE = 5
        private val MAGIC = "MNAB".encodeToByteArray()
        private val ID = Regex("[0-9a-f]{32}")
        private const val DIGITS = "0123456789abcdef"

        fun encodeKey(key: SymmetricKey): CharArray = key.read { bytes ->
            CharArray(bytes.size * 2) { index ->
                val value = bytes[index / 2].toInt() and 0xFF
                DIGITS[if (index % 2 == 0) value shr 4 else value and 0x0F]
            }
        }

        fun decodeKey(hex: CharArray): SymmetricKey {
            require(hex.size == CryptoSizes.KEY * 2) { "an attachment key is ${CryptoSizes.KEY * 2} hex digits" }
            val bytes = ByteArray(CryptoSizes.KEY) { index -> ((digit(hex[2 * index]) shl 4) or digit(hex[2 * index + 1])).toByte() }
            return SymmetricKey.takeOwnership(SecretBytes.takeOwnership(bytes))
        }

        private fun digit(char: Char): Int = char.digitToIntOrNull(16) ?: throw IllegalArgumentException("Not a hex digit")
    }
}
