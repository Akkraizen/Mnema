package dev.akkraizen.mnema.core.generator

import dev.akkraizen.mnema.core.common.SecretBytes
import dev.akkraizen.mnema.core.model.Secret
import dev.akkraizen.mnema.core.model.Totp
import dev.akkraizen.mnema.core.model.TotpAlgorithm

class OtpAuthUri private constructor(val totp: Totp, val issuer: String?, val account: String?) {
    override fun toString(): String = "OtpAuthUri(issuer=$issuer, account=$account)"

    companion object {
        private const val PREFIX = "otpauth://totp/"

        fun base32(secret: SecretBytes): String = secret.read(Base32Secret::encode)

        fun format(secret: SecretBytes, algorithm: TotpAlgorithm, digits: Int, periodSeconds: Int, issuer: String, account: String): String {
            val label = percentEncode(issuer) + ":" + percentEncode(account)
            val algorithmName = when (algorithm) {
                TotpAlgorithm.SHA1 -> "SHA1"
                TotpAlgorithm.SHA256 -> "SHA256"
                TotpAlgorithm.SHA512 -> "SHA512"
            }
            return PREFIX + label + "?secret=" + base32(secret) + "&issuer=" + percentEncode(issuer) +
                "&algorithm=" + algorithmName + "&digits=" + digits + "&period=" + periodSeconds
        }

        private fun percentEncode(text: String): String = buildString {
            for (byte in text.encodeToByteArray()) {
                val value = byte.toInt() and 0xFF
                val char = value.toChar()
                if (char.isLetterOrDigit() && value < 0x80 || char in "-._~") append(char) else append('%').append(HEX[value shr 4]).append(HEX[value and 0x0F])
            }
        }

        private const val HEX = "0123456789ABCDEF"

        fun looksLikeOtpAuth(text: String): Boolean = text.trim().startsWith("otpauth://", ignoreCase = true)

        fun parse(text: String): OtpAuthUri {
            val trimmed = text.trim()
            if (!trimmed.startsWith(PREFIX, ignoreCase = true)) throw InvalidTotpSecretException()
            val rest = trimmed.substring(PREFIX.length)
            val label = percentDecode(rest.substringBefore('?'))
            val parameters = rest.substringAfter('?', "").split('&').filter { '=' in it }.associate {
                it.substringBefore('=').lowercase() to percentDecode(it.substringAfter('='))
            }
            val secretText = parameters["secret"]?.takeIf { it.isNotBlank() } ?: throw InvalidTotpSecretException()
            val totp = totp(
                secretText,
                algorithmOf(parameters["algorithm"]),
                parameters["digits"]?.toIntOrNull() ?: DEFAULT_DIGITS,
                parameters["period"]?.toIntOrNull() ?: DEFAULT_PERIOD_SECONDS,
            )
            val labelIssuer = label.substringBefore(':', "").trim().takeIf { ':' in label }
            val account = (if (':' in label) label.substringAfter(':') else label).trim().takeIf { it.isNotEmpty() }
            val issuer = parameters["issuer"]?.trim()?.takeIf { it.isNotEmpty() } ?: labelIssuer?.takeIf { it.isNotEmpty() }
            return OtpAuthUri(totp, issuer, account)
        }

        fun totp(base32Secret: String, algorithm: TotpAlgorithm, digits: Int, periodSeconds: Int): Totp {
            val compact = base32Secret.filterNot { it.isWhitespace() || it == '-' }.trimEnd('=').uppercase()
            if (compact.isEmpty()) throw InvalidTotpSecretException()
            Base32Secret.decode(compact.toCharArray()).wipe()
            return try {
                Totp(Secret.fromText(compact), algorithm, digits, periodSeconds)
            } catch (error: IllegalArgumentException) {
                throw InvalidTotpSecretException()
            }
        }

        fun totp(rawSecret: SecretBytes, algorithm: TotpAlgorithm, digits: Int, periodSeconds: Int): Totp =
            totp(base32(rawSecret), algorithm, digits, periodSeconds)

        fun algorithmNamed(value: String?): TotpAlgorithm = algorithmOf(value)

        const val DEFAULT_DIGITS = 6
        const val DEFAULT_PERIOD_SECONDS = 30

        private fun algorithmOf(value: String?): TotpAlgorithm = when (value?.uppercase()) {
            null, "SHA1" -> TotpAlgorithm.SHA1
            "SHA256" -> TotpAlgorithm.SHA256
            "SHA512" -> TotpAlgorithm.SHA512
            else -> throw InvalidTotpSecretException()
        }

        private fun percentDecode(text: String): String {
            val bytes = ArrayList<Byte>(text.length)
            var index = 0
            while (index < text.length) {
                val char = text[index]
                if (char == '%' && index + 2 <= text.lastIndex) {
                    val value = text.substring(index + 1, index + 3).toIntOrNull(16)
                    if (value != null) {
                        bytes += value.toByte()
                        index += 3
                        continue
                    }
                }
                if (char == '+') bytes += ' '.code.toByte() else char.toString().encodeToByteArray().forEach { bytes += it }
                index += 1
            }
            return bytes.toByteArray().decodeToString()
        }
    }
}
