package dev.akkraizen.mnema.presentation.items

import dev.akkraizen.mnema.core.common.CalendarDate
import dev.akkraizen.mnema.core.model.Card
import dev.akkraizen.mnema.core.model.EmailAddress
import dev.akkraizen.mnema.core.model.Identity
import dev.akkraizen.mnema.core.model.IdentityDocument
import dev.akkraizen.mnema.core.model.ItemPayload
import dev.akkraizen.mnema.core.model.License
import dev.akkraizen.mnema.core.model.Login
import dev.akkraizen.mnema.core.model.MonthlyDate
import dev.akkraizen.mnema.core.model.PasswordHistoryEntry
import dev.akkraizen.mnema.core.model.PhoneNumber
import dev.akkraizen.mnema.core.model.RecoveryCodes
import dev.akkraizen.mnema.core.model.RecoveryHintKind
import dev.akkraizen.mnema.core.model.Secret
import dev.akkraizen.mnema.core.model.SecureNote
import dev.akkraizen.mnema.core.model.Server
import dev.akkraizen.mnema.core.model.YearlyDate

internal class ExtractedField(val id: FieldId, val plain: String?, val secret: Secret?)

internal object ItemFields {
    fun of(payload: ItemPayload): List<ExtractedField> = when (payload) {
        is Login -> listOfNotNull(plain(FieldKey.USERNAME, payload.username), secret(FieldKey.PASSWORD, payload.password), plain(FieldKey.EMAIL, payload.email), plain(FieldKey.PHONE, payload.phone)) +
            payload.urls.mapIndexedNotNull { index, url -> plain(FieldKey.URL, url, index) } +
            payload.recoveryHints.mapIndexedNotNull { index, hint -> secret(hint.kind.fieldKey, hint.text, index) } +
            listOfNotNull(
                plain(FieldKey.ROTATION_DAYS, payload.rotationDays?.toString().orEmpty()),
                plain(FieldKey.LAST_USED, payload.lastUsedAtMillis?.let(::formatDate).orEmpty()),
                secret(FieldKey.NOTES, payload.notes),
            ) +
            history(payload.passwordHistory)
        is Card -> listOfNotNull(
            plain(FieldKey.CARDHOLDER, payload.cardholder),
            secret(FieldKey.CARD_NUMBER, payload.number),
            plain(FieldKey.EXPIRY, expiry(payload)),
            secret(FieldKey.SECURITY_CODE, payload.securityCode),
            secret(FieldKey.NOTES, payload.notes),
        )
        is SecureNote -> listOfNotNull(secret(FieldKey.TEXT, payload.text))
        is Identity -> listOfNotNull(
            plain(FieldKey.FULL_NAME, payload.fullName),
            plain(FieldKey.EMAIL, payload.email),
            plain(FieldKey.PHONE, payload.phone),
            plain(FieldKey.ADDRESS, payload.address),
            secret(FieldKey.NOTES, payload.notes),
        )
        is IdentityDocument -> listOfNotNull(
            plain(FieldKey.DOCUMENT_KIND, payload.kind.name),
            secret(FieldKey.DOCUMENT_NUMBER, payload.number),
            plain(FieldKey.FULL_NAME, payload.holder),
            plain(FieldKey.ISSUER, payload.issuer),
            plain(FieldKey.ISSUED_ON, payload.issuedAtMillis?.let(::formatDate).orEmpty()),
            term(payload.noExpiry, payload.expiresAtMillis, null, null),
            secret(FieldKey.NOTES, payload.notes),
        )
        is PhoneNumber -> listOfNotNull(
            plain(FieldKey.NUMBER, payload.number),
            plain(FieldKey.NUMBER_KIND, payload.kind.name),
            plain(FieldKey.NUMBER_STATUS, payload.status.name),
            plain(FieldKey.PROVIDER, payload.provider),
            term(payload.noExpiry, payload.expiresAtMillis, payload.yearly, payload.monthly),
            plain(FieldKey.PRICE, payload.price?.format().orEmpty()),
            secret(FieldKey.NOTES, payload.notes),
        )
        is EmailAddress -> listOfNotNull(
            plain(FieldKey.EMAIL_ADDRESS, payload.address),
            secret(FieldKey.PASSWORD, payload.password),
            plain(FieldKey.PROVIDER, payload.provider),
        ) + payload.urls.mapIndexedNotNull { index, url -> plain(FieldKey.URL, url, index) } +
            listOfNotNull(
                plain(FieldKey.ROTATION_DAYS, payload.rotationDays?.toString().orEmpty()),
                plain(FieldKey.LAST_USED, payload.lastUsedAtMillis?.let(::formatDate).orEmpty()),
                secret(FieldKey.NOTES, payload.notes),
            ) +
            history(payload.passwordHistory)
        is RecoveryCodes -> payload.codes.mapIndexedNotNull { index, code -> secret(FieldKey.RECOVERY_CODE, code, index) } +
            listOfNotNull(secret(FieldKey.NOTES, payload.notes))
        is Server -> listOfNotNull(
            plain(FieldKey.HOST, payload.host),
            plain(FieldKey.PORT, payload.port?.toString().orEmpty()),
            plain(FieldKey.USERNAME, payload.username),
            secret(FieldKey.PASSWORD, payload.password),
            secret(FieldKey.PRIVATE_KEY, payload.privateKey),
            secret(FieldKey.PASSPHRASE, payload.passphrase),
            plain(FieldKey.PROVIDER, payload.provider),
            plain(FieldKey.PROVIDER_URL, payload.providerUrl),
            term(payload.noExpiry, payload.paidUntilMillis, payload.yearly, payload.monthly),
            plain(FieldKey.PRICE, payload.price?.format().orEmpty()),
            secret(FieldKey.NOTES, payload.notes),
        )
        is License -> listOfNotNull(
            plain(FieldKey.PRODUCT, payload.product),
            plain(FieldKey.LICENSEE, payload.licensee),
            plain(FieldKey.EMAIL, payload.email),
            secret(FieldKey.LICENSE_KEY, payload.key),
            plain(FieldKey.SELLER, payload.seller),
            plain(FieldKey.URL, payload.url),
            term(payload.noExpiry, payload.expiresAtMillis, payload.yearly, payload.monthly),
            plain(FieldKey.PRICE, payload.price?.format().orEmpty()),
            secret(FieldKey.NOTES, payload.notes),
        )
    }

    fun subtitle(payload: ItemPayload): String = when (payload) {
        is Login -> payload.username.ifBlank { payload.email }.ifBlank { payload.phone }.ifBlank { payload.urls.firstOrNull().orEmpty() }
        is Card -> payload.cardholder
        is SecureNote -> ""
        is Identity -> payload.fullName.ifBlank { payload.email }
        is IdentityDocument -> payload.holder.ifBlank { payload.issuer }
        is PhoneNumber -> payload.number
        is EmailAddress -> payload.address
        is RecoveryCodes -> ""
        is Server -> listOf(payload.username, payload.host).filter(String::isNotBlank).joinToString("@")
        is License -> payload.product.ifBlank { payload.licensee }
    }

    private val RecoveryHintKind.fieldKey: FieldKey
        get() = when (this) {
            RecoveryHintKind.SECURITY_QUESTION -> FieldKey.SECURITY_QUESTION
            RecoveryHintKind.TRUSTED_CONTACT -> FieldKey.TRUSTED_CONTACT
            RecoveryHintKind.OTHER -> FieldKey.RECOVERY_OTHER
        }

    private fun term(noExpiry: Boolean, dateMillis: Long?, yearly: YearlyDate?, monthly: MonthlyDate?): ExtractedField? = when {
        noExpiry -> ExtractedField(FieldId(FieldKey.TERM, 0), "", null)
        yearly != null -> plain(FieldKey.EXPIRES_YEARLY, yearly.formatDayMonth())
        monthly != null -> plain(FieldKey.EXPIRES_MONTHLY, monthly.formatDay())
        else -> plain(FieldKey.EXPIRES_ON, dateMillis?.let(::formatDate).orEmpty())
    }

    private fun formatDate(millis: Long): String = CalendarDate.fromEpochMillisUtc(millis).formatDayMonthYear()

    private fun history(entries: List<PasswordHistoryEntry>): List<ExtractedField> =
        entries.mapIndexedNotNull { index, entry -> secret(FieldKey.PREVIOUS_PASSWORD, entry.password, index) }

    private fun expiry(card: Card): String {
        val month = card.expiryMonth?.toString()?.padStart(2, '0')
        val year = card.expiryYear?.toString()
        return listOfNotNull(month, year).joinToString("/")
    }

    private fun plain(key: FieldKey, value: String, index: Int = 0): ExtractedField? =
        value.takeIf { it.isNotBlank() }?.let { ExtractedField(FieldId(key, index), it, null) }

    private fun secret(key: FieldKey, value: Secret?, index: Int = 0): ExtractedField? =
        value?.takeIf { !it.isWiped && !it.isEmpty }?.let { ExtractedField(FieldId(key, index), null, it) }
}
