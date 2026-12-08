package dev.akkraizen.mnema.core.browser

import dev.akkraizen.mnema.core.common.SecretChars

sealed interface BrowserResponse {
    data class PairPending(val requestId: String, val code: String) : BrowserResponse

    class PairApproved(val clientId: String, val token: String) : BrowserResponse {
        override fun toString(): String = "PairApproved(clientId=$clientId)"
    }

    data object PairDenied : BrowserResponse

    data class Status(val paired: Boolean, val locked: Boolean) : BrowserResponse

    data class Logins(val logins: List<LoginSummary>, val lookalike: String? = null) : BrowserResponse

    class Credentials(val username: String, val password: SecretChars?) : BrowserResponse {
        override fun toString(): String = "Credentials(***)"
    }

    class Totp(val code: String, val secondsRemaining: Int) : BrowserResponse {
        override fun toString(): String = "Totp(***)"
    }

    data class Saved(val created: Boolean, val updated: Boolean) : BrowserResponse

    data class Theme(val theme: BrowserTheme) : BrowserResponse

    class PasskeyCreated(
        val credentialId: String,
        val clientDataJson: String,
        val attestationObject: String,
        val authenticatorData: String,
        val publicKey: String,
        val algorithm: Int,
    ) : BrowserResponse {
        override fun toString(): String = "PasskeyCreated(***)"
    }

    class PasskeyAssertion(
        val credentialId: String,
        val clientDataJson: String,
        val authenticatorData: String,
        val signature: String,
        val userHandle: String,
    ) : BrowserResponse {
        override fun toString(): String = "PasskeyAssertion(***)"
    }

    data object Done : BrowserResponse

    data class Failure(val error: BrowserError) : BrowserResponse
}
