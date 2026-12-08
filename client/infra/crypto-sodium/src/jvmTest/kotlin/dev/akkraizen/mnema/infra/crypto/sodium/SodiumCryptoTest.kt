package dev.akkraizen.mnema.infra.crypto.sodium

import dev.akkraizen.mnema.core.common.SecretBytes
import dev.akkraizen.mnema.core.crypto.CryptoException
import dev.akkraizen.mnema.core.crypto.PasswordHashParameters
import dev.akkraizen.mnema.core.crypto.SymmetricKey
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class SodiumCryptoTest {
    private val crypto = runBlocking { SodiumCrypto.initialize() }

    @Test
    fun `xchacha20poly1305 matches the libsodium test vector`() {
        val key = key(ByteArray(32) { (0x80 + it).toByte() })
        val nonce = hex("07000000404142434445464748494a4b4c4d4e4f50515253")
        val associatedData = hex("50515253c0c1c2c3c4c5c6c7")
        val message = "Ladies and Gentlemen of the class of '99: If I could offer you only one tip for the future, sunscreen would be it."
        val sealed = crypto.seal(key, nonce, SecretBytes.copyOf(message.encodeToByteArray()), associatedData)
        assertContentEquals(nonce + hex(LibsodiumTestVectors.XCHACHA_CIPHERTEXT), sealed)
        val opened = crypto.decrypt(key, sealed, associatedData).read { it.decodeToString() }
        assertEquals(message, opened)
    }

    @Test
    fun `blake2b key derivation matches the libsodium test vectors`() {
        val masterKey = key(ByteArray(32) { it.toByte() })
        LibsodiumTestVectors.KDF_SUBKEYS.forEachIndexed { subkeyId, expected ->
            val subkey = crypto.deriveSubkey(masterKey, subkeyId, "KDF test", 64).read { it.copyOf() }
            assertContentEquals(hex(expected), subkey, "subkey $subkeyId")
        }
    }

    @Test
    fun `argon2id matches the libsodium test vectors`() {
        for (vector in LibsodiumTestVectors.ARGON2ID) {
            val expected = hex(vector.outputHex)
            val output = crypto.hashPassword(
                password = SecretBytes.copyOf(hex(vector.passwordHex)),
                salt = hex(vector.saltHex),
                parameters = PasswordHashParameters(vector.opsLimit, vector.memLimitBytes),
                outputLength = expected.size,
            ).read { it.copyOf() }
            assertContentEquals(expected, output, vector.name)
        }
    }

    @Test
    fun `argon2id accepts non ascii passwords as raw utf8 bytes`() {
        val salt = ByteArray(16) { 1 }
        val parameters = PasswordHashParameters(opsLimit = 1, memLimitBytes = 8192)
        val first = crypto.hashPassword(SecretBytes.copyOf("пароль".encodeToByteArray()), salt, parameters, 32).read { it.copyOf() }
        val second = crypto.hashPassword(SecretBytes.copyOf("пароль".encodeToByteArray()), salt, parameters, 32).read { it.copyOf() }
        val other = crypto.hashPassword(SecretBytes.copyOf("парол".encodeToByteArray()), salt, parameters, 32).read { it.copyOf() }
        assertContentEquals(first, second)
        assertFalse(first.contentEquals(other))
    }

    @Test
    fun `argon2id reports invalid parameters as a failure`() {
        assertFailsWith<CryptoException.OperationFailed> {
            crypto.hashPassword(SecretBytes.copyOf(byteArrayOf(1)), ByteArray(16), PasswordHashParameters(opsLimit = 0, memLimitBytes = 8192), 32)
        }
    }

    @Test
    fun `encryption uses a fresh nonce every time`() {
        val key = crypto.generateKey()
        val plaintext = SecretBytes.copyOf(byteArrayOf(1, 2, 3))
        val first = crypto.encrypt(key, plaintext, ByteArray(0))
        val second = crypto.encrypt(key, plaintext, ByteArray(0))
        assertFalse(first.copyOfRange(0, 24).contentEquals(second.copyOfRange(0, 24)))
        assertEquals(24 + 3 + 16, first.size)
    }

    @Test
    fun `truncated ciphertext fails authentication`() {
        assertFailsWith<CryptoException.AuthenticationFailed> { crypto.decrypt(crypto.generateKey(), ByteArray(39), ByteArray(0)) }
    }

    @Test
    fun `key derivation rejects malformed contexts`() {
        val key = crypto.generateKey()
        assertFailsWith<IllegalArgumentException> { crypto.deriveSubkey(key, 1, "short", 32) }
        assertFailsWith<IllegalArgumentException> { crypto.deriveSubkey(key, 1, "contexts", 8) }
    }

    @Test
    fun `random uniform stays within bounds`() {
        repeat(1000) {
            val value = crypto.randomUniform(7)
            assertTrue(value in 0 until 7)
        }
        assertNotEquals(crypto.randomBytes(32).toList(), crypto.randomBytes(32).toList())
    }

    private fun key(bytes: ByteArray) = SymmetricKey.takeOwnership(SecretBytes.takeOwnership(bytes))

    private fun hex(text: String): ByteArray = ByteArray(text.length / 2) { text.substring(2 * it, 2 * it + 2).toInt(16).toByte() }
}
