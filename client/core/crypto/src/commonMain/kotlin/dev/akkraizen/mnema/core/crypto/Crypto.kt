package dev.akkraizen.mnema.core.crypto

import dev.akkraizen.mnema.core.common.SecretBytes

interface Crypto {
    fun randomBytes(size: Int): ByteArray

    fun randomUniform(upperBound: Int): Int

    fun hashPassword(password: SecretBytes, salt: ByteArray, parameters: PasswordHashParameters, outputLength: Int): SecretBytes

    fun deriveSubkey(key: SymmetricKey, subkeyId: Int, context: String, length: Int): SecretBytes

    fun encrypt(key: SymmetricKey, plaintext: SecretBytes, associatedData: ByteArray): ByteArray

    fun decrypt(key: SymmetricKey, sealed: ByteArray, associatedData: ByteArray): SecretBytes

    fun hmac(algorithm: HmacAlgorithm, key: SecretBytes, message: ByteArray): ByteArray

    fun hash(message: SecretBytes, outputLength: Int): SecretBytes

    fun sha1(message: SecretBytes): ByteArray

    fun sha256(message: ByteArray): ByteArray

    fun sha256Stream(): HashStream

    fun sha512(message: ByteArray): ByteArray

    fun ed25519PublicKey(seed: SecretBytes): ByteArray

    fun ed25519Sign(seed: SecretBytes, message: ByteArray): ByteArray

    fun ed25519Verify(publicKey: ByteArray, message: ByteArray, signature: ByteArray): Boolean

    fun p256Generate(): P256KeyPair

    fun p256Sign(privateKey: SecretBytes, message: ByteArray): ByteArray

    fun rsaSign(key: RsaPrivateKey, hash: RsaHash, message: ByteArray): ByteArray

    fun generateKey(): SymmetricKey = SymmetricKey.takeOwnership(SecretBytes.takeOwnership(randomBytes(CryptoSizes.KEY)))
}
