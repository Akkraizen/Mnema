package dev.akkraizen.mnema.infra.crypto.sodium

import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

private const val HMAC_SHA1 = "HmacSHA1"

internal actual fun jdkHmacSha1(key: ByteArray, message: ByteArray): ByteArray {
    val mac = Mac.getInstance(HMAC_SHA1)
    mac.init(SecretKeySpec(key, HMAC_SHA1))
    return mac.doFinal(message)
}
