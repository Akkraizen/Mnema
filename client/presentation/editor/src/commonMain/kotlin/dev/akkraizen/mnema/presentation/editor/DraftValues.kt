package dev.akkraizen.mnema.presentation.editor

import dev.akkraizen.mnema.core.common.CalendarDate
import dev.akkraizen.mnema.core.model.Card
import dev.akkraizen.mnema.core.model.EmailAddress
import dev.akkraizen.mnema.core.model.Identity
import dev.akkraizen.mnema.core.model.IdentityDocument
import dev.akkraizen.mnema.core.model.ItemPayload
import dev.akkraizen.mnema.core.model.License
import dev.akkraizen.mnema.core.model.Login
import dev.akkraizen.mnema.core.model.MonthlyDate
import dev.akkraizen.mnema.core.model.PhoneNumber
import dev.akkraizen.mnema.core.model.Price
import dev.akkraizen.mnema.core.model.RecoveryCodes
import dev.akkraizen.mnema.core.model.Secret
import dev.akkraizen.mnema.core.model.SecureNote
import dev.akkraizen.mnema.core.model.Server
import dev.akkraizen.mnema.core.model.YearlyDate

internal class DraftValues private constructor(title: String) {
    private val values = mutableMapOf(EditorField.TITLE to title)

    private fun put(field: EditorField, value: String?) {
        if (!value.isNullOrEmpty()) values[field] = value
    }

    private fun putSecret(field: EditorField, value: Secret?) = put(field, value?.takeIf { !it.isWiped }?.read { it.concatToString() })

    private fun putToggle(field: EditorField, on: Boolean) {
        if (on) values[field] = EditorField.TOGGLED
    }

    private fun putPrice(price: Price?) {
        put(EditorField.PRICE, price?.formatAmount())
        put(EditorField.CURRENCY, price?.currency)
    }

    private fun putTerm(noExpiry: Boolean, dateMillis: Long?, yearly: YearlyDate?, monthly: MonthlyDate?, renewalDays: Int?) {
        putToggle(EditorField.NO_EXPIRY, noExpiry)
        put(EditorField.EXPIRES_ON, yearly?.formatDayMonth() ?: monthly?.formatDay() ?: dateMillis?.let(::formatDate))
        put(EditorField.RENEWAL_DAYS, renewalDays?.toString())
    }

    private fun login(payload: Login) {
        put(EditorField.USERNAME, payload.username)
        putSecret(EditorField.PASSWORD, payload.password)
        put(EditorField.URLS, payload.urls.joinToString("\n"))
        put(EditorField.EMAIL, payload.email)
        put(EditorField.PHONE, payload.phone)
        putSecret(EditorField.TOTP_SECRET, payload.totp?.secret)
        put(EditorField.ROTATION_DAYS, payload.rotationDays?.toString())
        put(EditorField.LAST_USED, payload.lastUsedAtMillis?.let(::formatDate))
        putSecret(EditorField.NOTES, payload.notes)
    }

    private fun card(payload: Card) {
        put(EditorField.CARDHOLDER, payload.cardholder)
        put(EditorField.CARD_NUMBER, payload.number?.takeIf { !it.isWiped }?.read { chars -> chars.filter(Char::isDigit).joinToString("") })
        put(EditorField.CARD_EXPIRY, CardExpiry.digitsOf(payload.expiryMonth, payload.expiryYear))
        putSecret(EditorField.SECURITY_CODE, payload.securityCode)
        putSecret(EditorField.NOTES, payload.notes)
    }

    private fun identity(payload: Identity) {
        put(EditorField.FULL_NAME, payload.fullName)
        put(EditorField.EMAIL, payload.email)
        put(EditorField.PHONE, payload.phone)
        put(EditorField.ADDRESS, payload.address)
        putSecret(EditorField.NOTES, payload.notes)
    }

    private fun document(payload: IdentityDocument) {
        put(EditorField.DOCUMENT_KIND, payload.kind.name)
        putSecret(EditorField.DOCUMENT_NUMBER, payload.number)
        put(EditorField.FULL_NAME, payload.holder)
        put(EditorField.ISSUER, payload.issuer)
        put(EditorField.ISSUED_ON, payload.issuedAtMillis?.let(::formatDate))
        putToggle(EditorField.NO_EXPIRY, payload.noExpiry)
        put(EditorField.EXPIRES_ON, payload.expiresAtMillis?.let(::formatDate))
        putSecret(EditorField.NOTES, payload.notes)
    }

    private fun phone(payload: PhoneNumber) {
        put(EditorField.NUMBER, payload.number)
        put(EditorField.PROVIDER, payload.provider)
        put(EditorField.NUMBER_KIND, payload.kind.name)
        putTerm(payload.noExpiry, payload.expiresAtMillis, payload.yearly, payload.monthly, payload.renewalDays)
        putPrice(payload.price)
        putSecret(EditorField.NOTES, payload.notes)
    }

    private fun email(payload: EmailAddress) {
        put(EditorField.EMAIL_ADDRESS, payload.address)
        put(EditorField.PROVIDER, payload.provider)
        put(EditorField.URLS, payload.urls.joinToString("\n"))
        putSecret(EditorField.PASSWORD, payload.password)
        put(EditorField.ROTATION_DAYS, payload.rotationDays?.toString())
        put(EditorField.LAST_USED, payload.lastUsedAtMillis?.let(::formatDate))
        putSecret(EditorField.NOTES, payload.notes)
    }

    private fun recoveryCodes(payload: RecoveryCodes) {
        put(EditorField.CODES, payload.codes.filterNot { it.isWiped }.joinToString("\n") { code -> code.read { it.concatToString() } })
        putSecret(EditorField.NOTES, payload.notes)
    }

    private fun server(payload: Server) {
        put(EditorField.HOST, payload.host)
        put(EditorField.PORT, payload.port?.toString())
        put(EditorField.USERNAME, payload.username)
        putSecret(EditorField.PASSWORD, payload.password)
        putSecret(EditorField.PRIVATE_KEY, payload.privateKey)
        putSecret(EditorField.PASSPHRASE, payload.passphrase)
        put(EditorField.PROVIDER, payload.provider)
        put(EditorField.PROVIDER_URL, payload.providerUrl)
        putTerm(payload.noExpiry, payload.paidUntilMillis, payload.yearly, payload.monthly, payload.renewalDays)
        putPrice(payload.price)
        putSecret(EditorField.NOTES, payload.notes)
    }

    private fun license(payload: License) {
        put(EditorField.PRODUCT, payload.product)
        put(EditorField.LICENSEE, payload.licensee)
        put(EditorField.EMAIL, payload.email)
        putSecret(EditorField.LICENSE_KEY, payload.key)
        put(EditorField.SELLER, payload.seller)
        put(EditorField.WEBSITE, payload.url)
        putTerm(payload.noExpiry, payload.expiresAtMillis, payload.yearly, payload.monthly, payload.renewalDays)
        putPrice(payload.price)
        putSecret(EditorField.NOTES, payload.notes)
    }

    private fun fill(payload: ItemPayload): Map<EditorField, String> {
        when (payload) {
            is Login -> login(payload)
            is Card -> card(payload)
            is SecureNote -> putSecret(EditorField.TEXT, payload.text)
            is Identity -> identity(payload)
            is IdentityDocument -> document(payload)
            is PhoneNumber -> phone(payload)
            is EmailAddress -> email(payload)
            is RecoveryCodes -> recoveryCodes(payload)
            is Server -> server(payload)
            is License -> license(payload)
        }
        return values.toMap()
    }

    companion object {
        fun of(payload: ItemPayload): Map<EditorField, String> = DraftValues(payload.title).fill(payload)

        fun formatDate(millis: Long): String = CalendarDate.fromEpochMillisUtc(millis).formatDayMonthYear()
    }
}
