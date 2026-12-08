package dev.akkraizen.mnema.infra.crypto.sodium

import java.math.BigInteger
import java.security.AlgorithmParameters
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.SecureRandom
import java.security.SecureRandomSpi
import java.security.Signature
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec
import java.security.spec.ECParameterSpec
import java.security.spec.ECPrivateKeySpec
import java.security.spec.RSAPrivateKeySpec

private const val P256_CURVE = "secp256r1"
private const val COORDINATE_SIZE = 32

internal actual fun jdkP256Generate(random: (Int) -> ByteArray): Pair<ByteArray, ByteArray> {
    val generator = KeyPairGenerator.getInstance("EC")
    generator.initialize(ECGenParameterSpec(P256_CURVE), SodiumSecureRandom(random))
    val pair = generator.generateKeyPair()
    val scalar = (pair.private as java.security.interfaces.ECPrivateKey).s
    val point = (pair.public as ECPublicKey).w
    val publicKey = byteArrayOf(4) + unsigned(point.affineX) + unsigned(point.affineY)
    return unsigned(scalar) to publicKey
}

internal actual fun jdkP256Sign(privateKey: ByteArray, message: ByteArray, random: (Int) -> ByteArray): ByteArray {
    val parameters = AlgorithmParameters.getInstance("EC").apply { init(ECGenParameterSpec(P256_CURVE)) }.getParameterSpec(ECParameterSpec::class.java)
    val key = KeyFactory.getInstance("EC").generatePrivate(ECPrivateKeySpec(BigInteger(1, privateKey), parameters))
    val signer = Signature.getInstance("SHA256withECDSA")
    signer.initSign(key, SodiumSecureRandom(random))
    signer.update(message)
    return derToRaw(signer.sign())
}

internal actual fun jdkRsaSign(modulus: ByteArray, privateExponent: ByteArray, sha512: Boolean, message: ByteArray): ByteArray {
    val key = KeyFactory.getInstance("RSA").generatePrivate(RSAPrivateKeySpec(BigInteger(1, modulus), BigInteger(1, privateExponent)))
    val signer = Signature.getInstance(if (sha512) "SHA512withRSA" else "SHA256withRSA")
    signer.initSign(key)
    signer.update(message)
    return signer.sign()
}

private fun unsigned(value: BigInteger): ByteArray {
    val bytes = value.toByteArray()
    val trimmed = if (bytes.size > COORDINATE_SIZE) bytes.copyOfRange(bytes.size - COORDINATE_SIZE, bytes.size) else bytes
    return ByteArray(COORDINATE_SIZE - trimmed.size) + trimmed
}

private fun derToRaw(der: ByteArray): ByteArray {
    var offset = 2
    if (der[1].toInt() and 0x80 != 0) offset += der[1].toInt() and 0x7F
    val (r, afterR) = derInteger(der, offset)
    val (s, _) = derInteger(der, afterR)
    return unsigned(r) + unsigned(s)
}

private fun derInteger(der: ByteArray, offset: Int): Pair<BigInteger, Int> {
    require(der[offset].toInt() == 0x02) { "an ECDSA signature holds two integers" }
    val length = der[offset + 1].toInt() and 0xFF
    val start = offset + 2
    return BigInteger(1, der.copyOfRange(start, start + length)) to start + length
}

private class SodiumSecureRandom(random: (Int) -> ByteArray) : SecureRandom(SodiumRandomSpi(random), null)

private class SodiumRandomSpi(private val random: (Int) -> ByteArray) : SecureRandomSpi() {
    override fun engineSetSeed(seed: ByteArray) = Unit

    override fun engineNextBytes(bytes: ByteArray) {
        val drawn = random(bytes.size)
        drawn.copyInto(bytes)
        drawn.fill(0)
    }

    override fun engineGenerateSeed(numBytes: Int): ByteArray = random(numBytes)
}
