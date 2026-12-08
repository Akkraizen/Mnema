package dev.akkraizen.mnema.core.ssh

import dev.akkraizen.mnema.core.common.SecretBytes
import dev.akkraizen.mnema.core.crypto.Crypto
import dev.akkraizen.mnema.core.crypto.RsaHash
import dev.akkraizen.mnema.core.crypto.RsaPrivateKey

sealed class SshKey(val publicBlob: ByteArray, val comment: String) : AutoCloseable {
    abstract fun sign(crypto: Crypto, data: ByteArray, flags: Long): ByteArray?

    abstract fun wipe()

    override fun close() = wipe()

    override fun toString(): String = "SshKey(***)"

    class Ed25519(publicKey: ByteArray, private val seed: SecretBytes, comment: String) :
        SshKey(SshWriter().text(TYPE).string(publicKey).toByteArray(), comment) {
        override fun sign(crypto: Crypto, data: ByteArray, flags: Long): ByteArray =
            SshWriter().text(TYPE).string(crypto.ed25519Sign(seed, data)).toByteArray()

        override fun wipe() = seed.wipe()

        companion object {
            const val TYPE = "ssh-ed25519"
        }
    }

    class EcdsaP256(publicPoint: ByteArray, private val scalar: SecretBytes, comment: String) :
        SshKey(SshWriter().text(TYPE).text(CURVE).string(publicPoint).toByteArray(), comment) {
        override fun sign(crypto: Crypto, data: ByteArray, flags: Long): ByteArray {
            val raw = crypto.p256Sign(scalar, data)
            val inner = SshWriter().mpint(raw.copyOfRange(0, 32)).mpint(raw.copyOfRange(32, 64)).toByteArray()
            return SshWriter().text(TYPE).string(inner).toByteArray()
        }

        override fun wipe() = scalar.wipe()

        companion object {
            const val TYPE = "ecdsa-sha2-nistp256"
            const val CURVE = "nistp256"
        }
    }

    class Rsa(exponent: ByteArray, private val modulus: ByteArray, private val privateExponent: SecretBytes, comment: String) :
        SshKey(SshWriter().text(TYPE).mpint(exponent).mpint(modulus).toByteArray(), comment) {
        override fun sign(crypto: Crypto, data: ByteArray, flags: Long): ByteArray? {
            val (name, hash) = when {
                flags and SHA512_FLAG != 0L -> "rsa-sha2-512" to RsaHash.SHA512
                flags and SHA256_FLAG != 0L -> "rsa-sha2-256" to RsaHash.SHA256
                else -> return null
            }
            val signature = crypto.rsaSign(RsaPrivateKey(modulus, privateExponent), hash, data)
            return SshWriter().text(name).string(signature).toByteArray()
        }

        override fun wipe() = privateExponent.wipe()

        companion object {
            const val TYPE = "ssh-rsa"
            const val SHA256_FLAG = 2L
            const val SHA512_FLAG = 4L
        }
    }
}
