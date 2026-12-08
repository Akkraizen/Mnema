package dev.akkraizen.mnema.infra.crypto.sodium

internal expect fun jdkP256Generate(random: (Int) -> ByteArray): Pair<ByteArray, ByteArray>

internal expect fun jdkP256Sign(privateKey: ByteArray, message: ByteArray, random: (Int) -> ByteArray): ByteArray

internal expect fun jdkRsaSign(modulus: ByteArray, privateExponent: ByteArray, sha512: Boolean, message: ByteArray): ByteArray
