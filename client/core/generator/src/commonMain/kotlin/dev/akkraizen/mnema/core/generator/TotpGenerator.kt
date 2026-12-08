package dev.akkraizen.mnema.core.generator

import dev.akkraizen.mnema.core.common.SecretBytes
import dev.akkraizen.mnema.core.crypto.Crypto
import dev.akkraizen.mnema.core.crypto.HmacAlgorithm
import dev.akkraizen.mnema.core.model.Totp
import dev.akkraizen.mnema.core.model.TotpAlgorithm

class TotpGenerator(private val crypto: Crypto) {
    fun code(totp: Totp, epochSeconds: Long): String = totp.secret.read(Base32Secret::decode).use { key ->
        codeForKey(key, totp.algorithm, totp.digits, counter(totp, epochSeconds))
    }

    fun secondsRemaining(totp: Totp, epochSeconds: Long): Int = totp.periodSeconds - epochSeconds.mod(totp.periodSeconds.toLong()).toInt()

    internal fun codeForKey(key: SecretBytes, algorithm: TotpAlgorithm, digits: Int, counter: Long): String {
        val message = ByteArray(8) { index -> (counter ushr (56 - 8 * index)).toByte() }
        val mac = crypto.hmac(algorithm.toHmac(), key, message)
        val offset = mac.last().toInt() and 0x0F
        val binary = ((mac[offset].toInt() and 0x7F) shl 24) or
            ((mac[offset + 1].toInt() and 0xFF) shl 16) or
            ((mac[offset + 2].toInt() and 0xFF) shl 8) or
            (mac[offset + 3].toInt() and 0xFF)
        mac.fill(0)
        return (binary % POWERS_OF_TEN[digits]).toString().padStart(digits, '0')
    }

    private fun counter(totp: Totp, epochSeconds: Long): Long = epochSeconds.floorDiv(totp.periodSeconds.toLong())

    private fun TotpAlgorithm.toHmac(): HmacAlgorithm = when (this) {
        TotpAlgorithm.SHA1 -> HmacAlgorithm.SHA1
        TotpAlgorithm.SHA256 -> HmacAlgorithm.SHA256
        TotpAlgorithm.SHA512 -> HmacAlgorithm.SHA512
    }

    private companion object {
        val POWERS_OF_TEN = intArrayOf(1, 10, 100, 1_000, 10_000, 100_000, 1_000_000, 10_000_000, 100_000_000)
    }
}
