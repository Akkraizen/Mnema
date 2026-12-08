package dev.akkraizen.mnema.core.vault

import dev.akkraizen.mnema.core.model.PasswordHistory
import dev.akkraizen.mnema.core.model.EmailAddress
import dev.akkraizen.mnema.core.model.ItemPayload
import dev.akkraizen.mnema.core.model.Login
import dev.akkraizen.mnema.core.model.Secret
import dev.akkraizen.mnema.core.model.Totp

object AutofillFields {
    fun urls(payload: ItemPayload): List<String> = when (payload) {
        is Login -> payload.urls
        is EmailAddress -> payload.urls
        else -> emptyList()
    }

    fun username(payload: ItemPayload): String = when (payload) {
        is Login -> payload.username.ifBlank { payload.email }.ifBlank { payload.phone }
        is EmailAddress -> payload.address
        else -> ""
    }

    fun password(payload: ItemPayload): Secret? = when (payload) {
        is Login -> payload.password
        is EmailAddress -> payload.password
        else -> null
    }

    fun totp(payload: ItemPayload): Totp? = (payload as? Login)?.totp

    fun withPassword(payload: ItemPayload, password: Secret, changedAtMillis: Long): ItemPayload? = when (payload) {
        is Login -> payload.copy(
            password = password,
            passwordChangedAtMillis = changedAtMillis,
            passwordHistory = PasswordHistory.after(payload.passwordHistory, payload.password, password, changedAtMillis),
        )
        is EmailAddress -> payload.copy(
            password = password,
            passwordChangedAtMillis = changedAtMillis,
            passwordHistory = PasswordHistory.after(payload.passwordHistory, payload.password, password, changedAtMillis),
        )
        else -> null
    }
}
