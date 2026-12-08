package dev.akkraizen.mnema.server.vault.data

import com.ionspin.kotlin.crypto.LibsodiumInitializer
import com.ionspin.kotlin.crypto.auth.Auth
import com.ionspin.kotlin.crypto.generichash.GenericHash
import com.ionspin.kotlin.crypto.pwhash.PasswordHash
import com.ionspin.kotlin.crypto.util.LibsodiumRandom
import dev.akkraizen.mnema.server.vault.domain.OneTimeCodes
import dev.akkraizen.mnema.server.vault.domain.SecretHasher
import dev.akkraizen.mnema.server.vault.domain.TokenFactory
import kotlin.io.encoding.Base64

@OptIn(ExperimentalUnsignedTypes::class)
class SodiumSecrets private constructor(private val opsLimit: ULong, private val memLimitBytes: Int) : SecretHasher, TokenFactory, OneTimeCodes {
    override fun hash(secret: ByteArray): String = PasswordHash.str(secret.toHexString(), opsLimit, memLimitBytes).toByteArray().decodeHash()

    override fun verify(hash: String, secret: ByteArray): Boolean = PasswordHash.strVerify(hash, secret.toHexString())

    override fun newToken(): String = Base64.UrlSafe.encode(LibsodiumRandom.buf(TOKEN_BYTES).toByteArray())

    override fun newDeviceId(): String = LibsodiumRandom.buf(DEVICE_ID_BYTES).toByteArray().toHexString()

    override fun digest(token: String): String =
        GenericHash.genericHash(token.encodeToByteArray().toUByteArray(), DIGEST_BYTES).toByteArray().toHexString()

    override fun newSecret(): ByteArray = LibsodiumRandom.buf(TOTP_SECRET_BYTES).toByteArray()

    override fun code(secret: ByteArray, step: Long): String {
        val message = ByteArray(Long.SIZE_BYTES) { index -> (step ushr (8 * (Long.SIZE_BYTES - 1 - index))).toByte() }
        val mac = Auth.authHmacSha256(message.toUByteArray(), secret.toUByteArray()).toByteArray()
        val offset = mac.last().toInt() and 0x0F
        val binary = ((mac[offset].toInt() and 0x7F) shl 24) or
            ((mac[offset + 1].toInt() and 0xFF) shl 16) or
            ((mac[offset + 2].toInt() and 0xFF) shl 8) or
            (mac[offset + 3].toInt() and 0xFF)
        mac.fill(0)
        return (binary % TOTP_MODULUS).toString().padStart(TOTP_DIGITS, '0')
    }

    private fun ByteArray.decodeHash(): String = takeWhile { it != 0.toByte() }.toByteArray().decodeToString()

    companion object {
        private const val TOKEN_BYTES = 32
        private const val DEVICE_ID_BYTES = 16
        private const val DIGEST_BYTES = 32
        private const val TOTP_SECRET_BYTES = 32
        private const val TOTP_DIGITS = 6
        private const val TOTP_MODULUS = 1_000_000
        const val DEFAULT_OPS_LIMIT = 3UL
        const val DEFAULT_MEM_LIMIT_BYTES = 64 * 1024 * 1024

        suspend fun initialize(opsLimit: ULong = DEFAULT_OPS_LIMIT, memLimitBytes: Int = DEFAULT_MEM_LIMIT_BYTES): SodiumSecrets {
            LibsodiumInitializer.initialize()
            return SodiumSecrets(opsLimit, memLimitBytes)
        }
    }
}
