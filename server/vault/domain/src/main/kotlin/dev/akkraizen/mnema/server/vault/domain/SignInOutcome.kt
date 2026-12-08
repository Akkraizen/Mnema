package dev.akkraizen.mnema.server.vault.domain

sealed interface SignInOutcome {
    val deviceId: String

    data class Pending(override val deviceId: String) : SignInOutcome

    class Approved(override val deviceId: String, val token: String) : SignInOutcome {
        override fun toString(): String = "Approved(deviceId=$deviceId)"
    }
}
