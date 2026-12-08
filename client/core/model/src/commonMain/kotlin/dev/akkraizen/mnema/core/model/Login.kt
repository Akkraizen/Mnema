package dev.akkraizen.mnema.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
@SerialName("login")
data class Login(
    override val title: String,
    val username: String = "",
    val password: Secret? = null,
    val urls: List<String> = emptyList(),
    val totp: Totp? = null,
    val notes: Secret? = null,
    val smsTwoFactor: Boolean = false,
    val passwordChangedAtMillis: Long? = null,
    val twoFactor: Set<TwoFactorMethod> = emptySet(),
    val recoveryHints: List<RecoveryHint> = emptyList(),
    val passwordHistory: List<PasswordHistoryEntry> = emptyList(),
    val passkeys: List<Passkey> = emptyList(),
    val email: String = "",
    val phone: String = "",
    val lastUsedAtMillis: Long? = null,
    val rotationDays: Int? = null,
) : ItemPayload {
    init {
        PasswordRotation.requireValid(rotationDays)
    }

    val twoFactorMethods: Set<TwoFactorMethod>
        get() = buildSet {
            if (totp != null) add(TwoFactorMethod.AUTHENTICATOR)
            if (smsTwoFactor) add(TwoFactorMethod.SMS)
            addAll(twoFactor)
        }

    override fun secrets(): List<Secret> = listOfNotNull(password, totp?.secret, notes) + recoveryHints.map(RecoveryHint::text) +
        passwordHistory.map(PasswordHistoryEntry::password) + passkeys.map(Passkey::privateKey)

    override fun searchableText(): List<String> = listOf(title, username, email, phone) + urls
}
