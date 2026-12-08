package dev.akkraizen.mnema.core.model

import kotlinx.serialization.Serializable

@Serializable
data class Totp(
    val secret: Secret,
    val algorithm: TotpAlgorithm = TotpAlgorithm.SHA1,
    val digits: Int = 6,
    val periodSeconds: Int = 30,
) {
    init {
        require(digits in MIN_DIGITS..MAX_DIGITS) { "TOTP codes have between $MIN_DIGITS and $MAX_DIGITS digits" }
        require(periodSeconds in 1..MAX_PERIOD_SECONDS) { "A TOTP period is between 1 and $MAX_PERIOD_SECONDS seconds" }
    }

    companion object {
        const val MIN_DIGITS = 6
        const val MAX_DIGITS = 8
        const val MAX_PERIOD_SECONDS = 300
    }
}
