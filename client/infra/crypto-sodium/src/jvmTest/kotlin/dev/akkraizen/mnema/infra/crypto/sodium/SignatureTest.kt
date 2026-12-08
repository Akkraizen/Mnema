package dev.akkraizen.mnema.infra.crypto.sodium

import dev.akkraizen.mnema.core.common.SecretBytes
import dev.akkraizen.mnema.core.crypto.P256KeyPair
import dev.akkraizen.mnema.core.crypto.RsaHash
import dev.akkraizen.mnema.core.crypto.RsaPrivateKey
import kotlinx.coroutines.runBlocking
import java.math.BigInteger
import java.security.AlgorithmParameters
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.interfaces.RSAPrivateKey
import java.security.spec.ECGenParameterSpec
import java.security.spec.ECParameterSpec
import java.security.spec.ECPoint
import java.security.spec.ECPublicKeySpec
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SignatureTest {
    private val crypto = runBlocking { SodiumCrypto.initialize() }

    private fun hexOf(text: String): ByteArray = text.chunked(2).map { it.toInt(16).toByte() }.toByteArray()

    @Test
    fun `ed25519 matches RFC 8032 test 1 and test 2`() {
        val seed = SecretBytes.copyOf(hexOf("9d61b19deffd5a60ba844af492ec2cc44449c5697b326919703bac031cae7f60"))
        assertContentEquals(hexOf("d75a980182b10ab7d54bfed3c964073a0ee172f3daa62325af021a68f707511a"), crypto.ed25519PublicKey(seed))
        assertContentEquals(
            hexOf("e5564300c360ac729086e2cc806e828a84877f1eb8e5d974d873e065224901555fb8821590a33bacc61e39701cf9b46bd25bf5f0595bbe24655141438e7a100b"),
            crypto.ed25519Sign(seed, ByteArray(0)),
        )
        val second = SecretBytes.copyOf(hexOf("4ccd089b28ff96da9db6c346ec114e0f5b8a319f35aba624da8cf6ed4fb8a6fb"))
        assertContentEquals(
            hexOf("92a009a9f0d4cab8720e820b5f642540a2b27b5416503f8fb3762223ebdb69da085ac1e43e15996e458f3613d0f11d8c387b2eaeb4302aeeb00d291612bb0c00"),
            crypto.ed25519Sign(second, hexOf("72")),
        )
    }

    @Test
    fun `ed25519 verification accepts the RFC 8032 signature and refuses tampering`() {
        val publicKey = hexOf("d75a980182b10ab7d54bfed3c964073a0ee172f3daa62325af021a68f707511a")
        val signature = hexOf("e5564300c360ac729086e2cc806e828a84877f1eb8e5d974d873e065224901555fb8821590a33bacc61e39701cf9b46bd25bf5f0595bbe24655141438e7a100b")
        assertTrue(crypto.ed25519Verify(publicKey, ByteArray(0), signature))
        assertFalse(crypto.ed25519Verify(publicKey, byteArrayOf(0), signature))
        assertFalse(crypto.ed25519Verify(publicKey, ByteArray(0), signature.copyOf().also { it[10] = (it[10].toInt() xor 1).toByte() }))
        assertFalse(crypto.ed25519Verify(publicKey.copyOf().also { it[0] = (it[0].toInt() xor 1).toByte() }, ByteArray(0), signature))
        assertFalse(crypto.ed25519Verify(publicKey.copyOf(31), ByteArray(0), signature))
        assertFalse(crypto.ed25519Verify(publicKey, ByteArray(0), signature.copyOf(63)))
    }

    @Test
    fun `p256 signatures verify with the generated public key and fail for other data`() {
        val pair = crypto.p256Generate()
        assertEquals(P256KeyPair.PUBLIC_KEY_SIZE, pair.publicKey.size)
        assertEquals(4, pair.publicKey[0].toInt())
        val message = "authenticator data and client data hash".encodeToByteArray()
        val raw = crypto.p256Sign(pair.privateKey, message)
        assertEquals(P256KeyPair.SIGNATURE_SIZE, raw.size)
        assertTrue(verifyP256(pair.publicKey, message, raw))
        assertFalse(verifyP256(pair.publicKey, message + 1, raw))
        val second = crypto.p256Sign(pair.privateKey, message)
        assertFalse(raw.contentEquals(second))
    }

    @Test
    fun `rsa signatures match the JDK for both hashes`() {
        val generator = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }
        val pair = generator.generateKeyPair()
        val private = pair.private as RSAPrivateKey
        val key = RsaPrivateKey(private.modulus.toByteArray(), SecretBytes.copyOf(private.privateExponent.toByteArray()))
        val message = "session identifier".encodeToByteArray()
        for ((hash, algorithm) in listOf(RsaHash.SHA256 to "SHA256withRSA", RsaHash.SHA512 to "SHA512withRSA")) {
            val signature = crypto.rsaSign(key, hash, message)
            val verifier = Signature.getInstance(algorithm).apply {
                initVerify(pair.public)
                update(message)
            }
            assertTrue(verifier.verify(signature), algorithm)
        }
    }

    private fun verifyP256(publicKey: ByteArray, message: ByteArray, raw: ByteArray): Boolean {
        val parameters = AlgorithmParameters.getInstance("EC").apply { init(ECGenParameterSpec("secp256r1")) }.getParameterSpec(ECParameterSpec::class.java)
        val point = ECPoint(BigInteger(1, publicKey.copyOfRange(1, 33)), BigInteger(1, publicKey.copyOfRange(33, 65)))
        val key = KeyFactory.getInstance("EC").generatePublic(ECPublicKeySpec(point, parameters))
        val verifier = Signature.getInstance("SHA256withECDSAinP1363Format").apply {
            initVerify(key)
            update(message)
        }
        return verifier.verify(raw)
    }
}
