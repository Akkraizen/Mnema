package dev.akkraizen.mnema.infra.importers

import dev.akkraizen.mnema.core.generator.OtpAuthUri
import dev.akkraizen.mnema.core.model.ItemPayload
import dev.akkraizen.mnema.core.model.Login
import dev.akkraizen.mnema.core.model.Secret
import dev.akkraizen.mnema.core.model.SecureNote
import dev.akkraizen.mnema.core.model.Totp
import dev.akkraizen.mnema.core.vault.ImportedItem

internal object ImportFields {
    fun secret(value: String?): Secret? = value?.takeIf { it.isNotEmpty() }?.let(Secret::fromText)

    fun totp(value: String?): Totp? {
        val text = value?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return try {
            if (OtpAuthUri.looksLikeOtpAuth(text)) OtpAuthUri.parse(text).totp else Totp(Secret.fromText(text.replace(" ", "").uppercase()))
        } catch (error: Exception) {
            null
        }
    }

    fun urls(vararg values: String?): List<String> = values.flatMap { it.orEmpty().split('\n') }.map(String::trim).filter(String::isNotEmpty).distinct()

    fun login(
        title: String,
        username: String?,
        password: String?,
        urls: List<String>,
        notes: String?,
        totp: String?,
        email: String? = null,
        phone: String? = null,
    ) = Login(
        title = title.ifBlank { urls.firstOrNull() ?: username.orEmpty() }.ifBlank { email.orEmpty().trim() }.ifBlank { phone.orEmpty().trim() }.ifBlank { UNTITLED },
        username = username.orEmpty().trim(),
        email = email.orEmpty().trim(),
        phone = phone.orEmpty().trim(),
        password = secret(password),
        urls = urls,
        totp = totp(totp),
        notes = secret(notes),
    )

    fun note(title: String, text: String?) = SecureNote(title.ifBlank { UNTITLED }, Secret.fromText(text.orEmpty()))

    fun imported(payload: ItemPayload, markers: NoteMarkers) = ImportedItem(payload, markers.tags, markers.status)

    const val UNTITLED = "Без названия"
}
