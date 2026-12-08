package dev.akkraizen.mnema.infra.crypto.sodium

import com.ionspin.kotlin.crypto.LibsodiumInitializer
import com.ionspin.kotlin.crypto.aead.AeadCorrupedOrTamperedDataException
import com.ionspin.kotlin.crypto.aead.AuthenticatedEncryptionWithAssociatedData
import com.ionspin.kotlin.crypto.generichash.GenericHash
import com.ionspin.kotlin.crypto.hash.Hash
import com.ionspin.kotlin.crypto.kdf.Kdf
import com.ionspin.kotlin.crypto.util.LibsodiumRandom
import com.ionspin.kotlin.crypto.signature.InvalidSignatureException
import com.ionspin.kotlin.crypto.signature.Signature
import dev.akkraizen.mnema.core.common.SecretBytes
import dev.akkraizen.mnema.core.crypto.Crypto
import dev.akkraizen.mnema.core.crypto.CryptoException
import dev.akkraizen.mnema.core.crypto.CryptoSizes
import dev.akkraizen.mnema.core.crypto.HashStream
import dev.akkraizen.mnema.core.crypto.HmacAlgorithm
import dev.akkraizen.mnema.core.crypto.PasswordHashParameters
import dev.akkraizen.mnema.core.crypto.SymmetricKey
import dev.akkraizen.mnema.core.crypto.P256KeyPair
import dev.akkraizen.mnema.core.crypto.RsaHash
import dev.akkraizen.mnema.core.crypto.RsaPrivateKey

class SodiumCrypto private constructor() : Crypto {
    override fun randomBytes(size: Int): ByteArray {
        require(size >= 0) { "Size must not be negative" }
        return LibsodiumRandom.buf(size).asByteArray()
    }

    override fun randomUniform(upperBound: Int): Int {
        require(upperBound > 0) { "Upper bound must be positive" }
        return LibsodiumRandom.uniform(upperBound.toUInt()).toInt()
    }

    override fun hashPassword(password: SecretBytes, salt: ByteArray, parameters: PasswordHashParameters, outputLength: Int): SecretBytes {
        require(salt.size == CryptoSizes.SALT) { "A salt must be ${CryptoSizes.SALT} bytes" }
        require(outputLength >= MIN_HASH_LENGTH) { "Password hash output must be at least $MIN_HASH_LENGTH bytes" }
        val output = ByteArray(outputLength)
        val result = password.read { sodiumPasswordHash(output, it, salt, parameters.opsLimit, parameters.memLimitBytes) }
        if (result != 0) {
            output.fill(0)
            throw CryptoException.OperationFailed("password hashing")
        }
        return SecretBytes.takeOwnership(output)
    }

    override fun deriveSubkey(key: SymmetricKey, subkeyId: Int, context: String, length: Int): SecretBytes {
        require(subkeyId >= 0) { "Subkey id must not be negative" }
        require(context.length == CryptoSizes.KDF_CONTEXT && context.all { it.code in 0x20..0x7E }) {
            "A key derivation context must be ${CryptoSizes.KDF_CONTEXT} printable ASCII characters"
        }
        require(length in MIN_SUBKEY_LENGTH..MAX_SUBKEY_LENGTH) { "Subkey length must be between $MIN_SUBKEY_LENGTH and $MAX_SUBKEY_LENGTH" }
        val subkey = key.read { Kdf.deriveFromKey(subkeyId.toUInt(), length, context, it.asUByteArray()) }
        return SecretBytes.takeOwnership(subkey.asByteArray())
    }

    override fun encrypt(key: SymmetricKey, plaintext: SecretBytes, associatedData: ByteArray): ByteArray =
        seal(key, randomBytes(CryptoSizes.NONCE), plaintext, associatedData)

    override fun decrypt(key: SymmetricKey, sealed: ByteArray, associatedData: ByteArray): SecretBytes {
        if (sealed.size < CryptoSizes.SEALED_OVERHEAD) throw CryptoException.AuthenticationFailed()
        val nonce = sealed.copyOfRange(0, CryptoSizes.NONCE)
        val ciphertext = sealed.copyOfRange(CryptoSizes.NONCE, sealed.size)
        val plaintext = try {
            key.read {
                AuthenticatedEncryptionWithAssociatedData.xChaCha20Poly1305IetfDecrypt(
                    ciphertextAndTag = ciphertext.asUByteArray(),
                    associatedData = associatedData.asUByteArray(),
                    nonce = nonce.asUByteArray(),
                    key = it.asUByteArray(),
                )
            }
        } catch (error: AeadCorrupedOrTamperedDataException) {
            throw CryptoException.AuthenticationFailed()
        }
        return SecretBytes.takeOwnership(plaintext.asByteArray())
    }

    internal fun seal(key: SymmetricKey, nonce: ByteArray, plaintext: SecretBytes, associatedData: ByteArray): ByteArray {
        require(nonce.size == CryptoSizes.NONCE) { "A nonce must be ${CryptoSizes.NONCE} bytes" }
        val ciphertext = key.read { keyBytes ->
            plaintext.read { message ->
                AuthenticatedEncryptionWithAssociatedData.xChaCha20Poly1305IetfEncrypt(
                    message = message.asUByteArray(),
                    associatedData = associatedData.asUByteArray(),
                    nonce = nonce.asUByteArray(),
                    key = keyBytes.asUByteArray(),
                )
            }
        }
        return nonce + ciphertext.asByteArray()
    }

    override fun hmac(algorithm: HmacAlgorithm, key: SecretBytes, message: ByteArray): ByteArray = key.read { keyBytes ->
        when (algorithm) {
            HmacAlgorithm.SHA1 -> jdkHmacSha1(keyBytes, message)
            HmacAlgorithm.SHA256 -> sodiumHmac("crypto_auth_hmacsha256", algorithm.outputBytes, keyBytes, message)
            HmacAlgorithm.SHA512 -> sodiumHmac("crypto_auth_hmacsha512", algorithm.outputBytes, keyBytes, message)
        }
    }

    override fun hash(message: SecretBytes, outputLength: Int): SecretBytes {
        require(outputLength in MIN_HASH_OUTPUT..MAX_HASH_OUTPUT) { "Hash output must be between $MIN_HASH_OUTPUT and $MAX_HASH_OUTPUT bytes" }
        val digest = message.read { GenericHash.genericHash(it.asUByteArray(), outputLength) }
        return SecretBytes.takeOwnership(digest.asByteArray())
    }

    override fun sha1(message: SecretBytes): ByteArray = message.read(::jdkSha1)

    override fun sha256(message: ByteArray): ByteArray = Hash.sha256(message.asUByteArray()).asByteArray()

    override fun sha256Stream(): HashStream = SodiumSha256Stream()

    override fun sha512(message: ByteArray): ByteArray = Hash.sha512(message.asUByteArray()).asByteArray()

    override fun ed25519PublicKey(seed: SecretBytes): ByteArray = seed.read { bytes ->
        require(bytes.size == ED25519_SEED) { "An Ed25519 seed must be $ED25519_SEED bytes" }
        val pair = Signature.seedKeypair(bytes.asUByteArray())
        pair.secretKey.fill(0u)
        pair.publicKey.asByteArray()
    }

    override fun ed25519Sign(seed: SecretBytes, message: ByteArray): ByteArray = seed.read { bytes ->
        require(bytes.size == ED25519_SEED) { "An Ed25519 seed must be $ED25519_SEED bytes" }
        val pair = Signature.seedKeypair(bytes.asUByteArray())
        try {
            Signature.detached(message.asUByteArray(), pair.secretKey).asByteArray()
        } finally {
            pair.secretKey.fill(0u)
        }
    }

    override fun ed25519Verify(publicKey: ByteArray, message: ByteArray, signature: ByteArray): Boolean {
        if (publicKey.size != ED25519_PUBLIC_KEY || signature.size != ED25519_SIGNATURE) return false
        return try {
            Signature.verifyDetached(signature.asUByteArray(), message.asUByteArray(), publicKey.asUByteArray())
            true
        } catch (error: InvalidSignatureException) {
            false
        }
    }

    override fun p256Generate(): P256KeyPair {
        val (privateKey, publicKey) = jdkP256Generate(::randomBytes)
        return P256KeyPair(SecretBytes.takeOwnership(privateKey), publicKey)
    }

    override fun p256Sign(privateKey: SecretBytes, message: ByteArray): ByteArray = privateKey.read { bytes ->
        require(bytes.size == P256KeyPair.PRIVATE_KEY_SIZE) { "A P-256 private key must be ${P256KeyPair.PRIVATE_KEY_SIZE} bytes" }
        jdkP256Sign(bytes, message, ::randomBytes)
    }

    override fun rsaSign(key: RsaPrivateKey, hash: RsaHash, message: ByteArray): ByteArray =
        key.privateExponent.read { exponent -> jdkRsaSign(key.modulus, exponent, hash == RsaHash.SHA512, message) }

    override fun toString(): String = "SodiumCrypto"

    companion object {
        private const val MIN_HASH_LENGTH = 16
        private const val MIN_SUBKEY_LENGTH = 16
        private const val MAX_SUBKEY_LENGTH = 64
        private const val MIN_HASH_OUTPUT = 16
        private const val MAX_HASH_OUTPUT = 64
        private const val ED25519_SEED = 32
        private const val ED25519_PUBLIC_KEY = 32
        private const val ED25519_SIGNATURE = 64

        suspend fun initialize(): SodiumCrypto {
            if (!LibsodiumInitializer.isInitialized()) LibsodiumInitializer.initialize()
            return SodiumCrypto()
        }
    }
}
