package dev.akkraizen.mnema.core.rotation

import kotlinx.serialization.Serializable

@Serializable
data class TelegramSecurity(
    val hasPassword: Boolean,
    val hasRecoveryEmail: Boolean,
    val recoveryEmailPending: Boolean = false,
    val selfDestructDays: Int? = null,
) {
    val complete: Boolean
        get() = hasPassword && hasRecoveryEmail
}
