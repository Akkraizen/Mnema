package dev.akkraizen.mnema.presentation.editor

import dev.akkraizen.mnema.core.model.NumberStatus
import dev.akkraizen.mnema.core.model.NumberKind
import dev.akkraizen.mnema.core.common.CalendarDate
import dev.akkraizen.mnema.core.model.Card
import dev.akkraizen.mnema.core.model.DocumentKind
import dev.akkraizen.mnema.core.model.EmailAddress
import dev.akkraizen.mnema.core.model.Identity
import dev.akkraizen.mnema.core.model.IdentityDocument
import dev.akkraizen.mnema.core.model.ItemPayload
import dev.akkraizen.mnema.core.model.ItemType
import dev.akkraizen.mnema.core.model.License
import dev.akkraizen.mnema.core.model.Login
import dev.akkraizen.mnema.core.model.MonthlyDate
import dev.akkraizen.mnema.core.model.PasswordHistory
import dev.akkraizen.mnema.core.model.PasswordHistoryEntry
import dev.akkraizen.mnema.core.model.ItemUsage
import dev.akkraizen.mnema.core.model.PasswordRotation
import dev.akkraizen.mnema.core.model.PhoneNumber
import dev.akkraizen.mnema.core.model.Price
import dev.akkraizen.mnema.core.model.RecoveryCodes
import dev.akkraizen.mnema.core.model.RecoveryHint
import dev.akkraizen.mnema.core.model.TwoFactorMethod
import dev.akkraizen.mnema.core.model.RenewalPeriod
import dev.akkraizen.mnema.core.model.Secret
import dev.akkraizen.mnema.core.model.SecureNote
import dev.akkraizen.mnema.core.model.Server
import dev.akkraizen.mnema.core.model.Totp
import dev.akkraizen.mnema.core.model.YearlyDate

internal class ItemDraft(
    private val type: ItemType,
    private val values: Map<EditorField, String>,
    private val existingTotp: Totp?,
    private val existing: ItemPayload?,
    private val nowMillis: Long,
    private val isValidTotpSecret: (String) -> Boolean,
    private val existingPhone: PhoneNumber? = null,
    private val twoFactor: Set<TwoFactorMethod> = emptySet(),
    private val recoveryHints: List<RecoveryHintDraft> = emptyList(),
) {
    private val errors = mutableMapOf<EditorField, EditorError>()

    fun build(): Result {
        if (text(EditorField.TITLE).isBlank()) errors[EditorField.TITLE] = EditorError.TITLE_REQUIRED
        val payload = payload()
        if (errors.isEmpty()) return Result(payload, emptyMap())
        payload.wipe()
        return Result(null, errors.toMap())
    }

    private fun payload(): ItemPayload = when (type) {
        ItemType.LOGIN -> login()
        ItemType.CARD -> card()
        ItemType.NOTE -> note()
        ItemType.IDENTITY -> identity()
        ItemType.DOCUMENT -> document()
        ItemType.PHONE -> phone()
        ItemType.EMAIL -> email()
        ItemType.RECOVERY_CODES -> recoveryCodes()
        ItemType.SERVER -> server()
        ItemType.LICENSE -> license()
    }

    private fun login(): Login {
        val password = secret(EditorField.PASSWORD)
        return Login(
            title = title(),
            username = text(EditorField.USERNAME).trim(),
            password = password,
            urls = urls(),
            email = text(EditorField.EMAIL).trim(),
            phone = text(EditorField.PHONE).trim(),
            totp = totp(),
            notes = secret(EditorField.NOTES),
            passwordChangedAtMillis = passwordChangedAt(password),
            twoFactor = twoFactor,
            recoveryHints = recoveryHints.filter { it.text.isNotBlank() }.map { RecoveryHint(it.kind, Secret.fromText(it.text.trim())) },
            passwordHistory = passwordHistory(password),
            passkeys = (existing as? Login)?.passkeys.orEmpty(),
            lastUsedAtMillis = lastUsed(),
            rotationDays = rotation(),
        )
    }

    private fun card(): Card {
        val expiry = cardExpiry()
        return Card(
            title = title(),
            cardholder = text(EditorField.CARDHOLDER).trim(),
            number = secret(EditorField.CARD_NUMBER, compact = true),
            expiryMonth = expiry?.first,
            expiryYear = expiry?.second,
            securityCode = secret(EditorField.SECURITY_CODE),
            notes = secret(EditorField.NOTES),
        )
    }

    private fun note(): SecureNote = SecureNote(title = title(), text = Secret.fromText(text(EditorField.TEXT)))

    private fun identity(): Identity = Identity(
        title = title(),
        fullName = text(EditorField.FULL_NAME).trim(),
        email = text(EditorField.EMAIL).trim(),
        phone = text(EditorField.PHONE).trim(),
        address = text(EditorField.ADDRESS).trim(),
        notes = secret(EditorField.NOTES),
    )

    private fun document(): IdentityDocument {
        val noExpiry = text(EditorField.NO_EXPIRY) == EditorField.TOGGLED
        val issued = fullDate(EditorField.ISSUED_ON)
        val expires = if (noExpiry) null else fullDate(EditorField.EXPIRES_ON)
        val ordered = issued == null || expires == null || issued <= expires
        if (!ordered) errors[EditorField.EXPIRES_ON] = EditorError.EXPIRES_BEFORE_ISSUE
        return IdentityDocument(
            title = title(),
            kind = DocumentKind.entries.firstOrNull { it.name == text(EditorField.DOCUMENT_KIND) } ?: DocumentKind.entries.first(),
            number = secret(EditorField.DOCUMENT_NUMBER),
            holder = text(EditorField.FULL_NAME).trim(),
            issuer = text(EditorField.ISSUER).trim(),
            issuedAtMillis = issued,
            expiresAtMillis = expires.takeIf { ordered },
            noExpiry = noExpiry,
            notes = secret(EditorField.NOTES),
        )
    }

    private fun phone(): PhoneNumber {
        val term = term()
        return PhoneNumber(
            title = title(),
            number = required(EditorField.NUMBER),
            provider = text(EditorField.PROVIDER).trim(),
            expiresAtMillis = term.dateMillis,
            kind = NumberKind.entries.firstOrNull { it.name == text(EditorField.NUMBER_KIND) } ?: NumberKind.RENTED,
            status = existingPhone?.status ?: NumberStatus.ACTIVE,
            notes = secret(EditorField.NOTES),
            renewalDays = term.renewalDays,
            noExpiry = term.noExpiry,
            yearly = term.yearly,
            monthly = term.monthly,
            price = price(),
        )
    }

    private fun email(): EmailAddress {
        val password = secret(EditorField.PASSWORD)
        return EmailAddress(
            title = title(),
            address = required(EditorField.EMAIL_ADDRESS),
            provider = text(EditorField.PROVIDER).trim(),
            notes = secret(EditorField.NOTES),
            urls = urls(),
            password = password,
            passwordChangedAtMillis = passwordChangedAt(password),
            passwordHistory = passwordHistory(password),
            lastUsedAtMillis = lastUsed(),
            rotationDays = rotation(),
        )
    }

    private fun recoveryCodes(): RecoveryCodes = RecoveryCodes(
        title = title(),
        codes = text(EditorField.CODES).lines().map(String::trim).filter(String::isNotEmpty).map(Secret::fromText),
        notes = secret(EditorField.NOTES),
    )

    private fun server(): Server {
        val term = term()
        return Server(
            title = title(),
            host = text(EditorField.HOST).trim(),
            port = number(EditorField.PORT, Server.PORT_RANGE, EditorError.INVALID_PORT),
            username = text(EditorField.USERNAME).trim(),
            password = secret(EditorField.PASSWORD),
            privateKey = secret(EditorField.PRIVATE_KEY),
            provider = text(EditorField.PROVIDER).trim(),
            paidUntilMillis = term.dateMillis,
            notes = secret(EditorField.NOTES),
            renewalDays = term.renewalDays,
            noExpiry = term.noExpiry,
            yearly = term.yearly,
            monthly = term.monthly,
            passphrase = secret(EditorField.PASSPHRASE),
            providerUrl = text(EditorField.PROVIDER_URL).trim(),
            price = price(),
        )
    }

    private fun license(): License {
        val term = term()
        return License(
            title = title(),
            product = text(EditorField.PRODUCT).trim(),
            licensee = text(EditorField.LICENSEE).trim(),
            email = text(EditorField.EMAIL).trim(),
            key = secret(EditorField.LICENSE_KEY),
            seller = text(EditorField.SELLER).trim(),
            expiresAtMillis = term.dateMillis,
            notes = secret(EditorField.NOTES),
            renewalDays = term.renewalDays,
            noExpiry = term.noExpiry,
            yearly = term.yearly,
            monthly = term.monthly,
            url = text(EditorField.WEBSITE).trim(),
            price = price(),
        )
    }

    private fun text(field: EditorField): String = values[field].orEmpty()

    private fun urls(): List<String> = text(EditorField.URLS).lines().map(String::trim).filter(String::isNotEmpty)

    private fun passwordChangedAt(password: Secret?): Long? {
        val (previousPassword, previousChangedAt) = when (existing) {
            is Login -> existing.password to existing.passwordChangedAtMillis
            is EmailAddress -> existing.password to existing.passwordChangedAtMillis
            else -> return password?.let { nowMillis }
        }
        return when {
            password == null -> null
            previousPassword == password -> previousChangedAt
            else -> nowMillis
        }
    }

    private fun passwordHistory(password: Secret?): List<PasswordHistoryEntry> = when (existing) {
        is Login -> PasswordHistory.after(existing.passwordHistory, existing.password, password, nowMillis)
        is EmailAddress -> PasswordHistory.after(existing.passwordHistory, existing.password, password, nowMillis)
        else -> emptyList()
    }

    private fun title(): String = text(EditorField.TITLE).trim()

    private fun cardExpiry(): Pair<Int, Int>? {
        val digits = text(EditorField.CARD_EXPIRY).filter(Char::isDigit)
        if (digits.isEmpty()) return null
        val parsed = CardExpiry.parse(digits)
        if (parsed == null) errors[EditorField.CARD_EXPIRY] = EditorError.INVALID_EXPIRY
        return parsed
    }

    private fun fullDate(field: EditorField): Long? {
        val value = text(field).trim()
        if (value.isEmpty()) return null
        val parsed = CalendarDate.parseDayMonthYear(value)
        if (parsed == null) errors[field] = EditorError.INVALID_DATE
        return parsed?.toEpochMillisUtc()
    }

    private fun lastUsed(): Long? {
        val previous = ItemUsage.lastUsed(existing ?: return fullDate(EditorField.LAST_USED))
        val value = text(EditorField.LAST_USED).trim()
        if (previous != null && value == DraftValues.formatDate(previous)) return previous
        return fullDate(EditorField.LAST_USED)
    }

    private fun rotation(): Int? = number(EditorField.ROTATION_DAYS, PasswordRotation.DAYS, EditorError.INVALID_ROTATION)

    private fun price(): Price? {
        val amountText = text(EditorField.PRICE).trim()
        if (amountText.isEmpty()) return null
        val amount = Price.parseAmount(amountText)
        if (amount == null) errors[EditorField.PRICE] = EditorError.INVALID_PRICE
        val currencyText = text(EditorField.CURRENCY).trim()
        val currency = Price.parseCurrency(currencyText)
        when {
            currencyText.isEmpty() -> errors[EditorField.CURRENCY] = EditorError.VALUE_REQUIRED
            currency == null -> errors[EditorField.CURRENCY] = EditorError.INVALID_CURRENCY
        }
        return if (amount != null && currency != null) Price(amount, currency) else null
    }

    private fun renewal(): Int? = number(EditorField.RENEWAL_DAYS, RenewalPeriod.DAYS, EditorError.INVALID_RENEWAL)

    private fun term(): DraftTerm {
        if (text(EditorField.NO_EXPIRY) == EditorField.TOGGLED) return DraftTerm(noExpiry = true)
        val renewal = renewal()
        val value = text(EditorField.EXPIRES_ON).trim()
        if (value.isEmpty()) {
            val fromRenewal = renewal?.let { CalendarDate.fromEpochMillisUtc(nowMillis).plusDays(it.toLong()).toEpochMillisUtc() }
            return DraftTerm(dateMillis = fromRenewal, renewalDays = renewal)
        }
        CalendarDate.parseDayMonthYear(value)?.let { return DraftTerm(dateMillis = it.toEpochMillisUtc(), renewalDays = renewal) }
        YearlyDate.parseDayMonth(value)?.let { return DraftTerm(yearly = it, renewalDays = renewal) }
        MonthlyDate.parseDay(value)?.let { return DraftTerm(monthly = it, renewalDays = renewal) }
        errors[EditorField.EXPIRES_ON] = EditorError.INVALID_DATE
        return DraftTerm(renewalDays = renewal)
    }

    private class DraftTerm(
        val noExpiry: Boolean = false,
        val dateMillis: Long? = null,
        val yearly: YearlyDate? = null,
        val monthly: MonthlyDate? = null,
        val renewalDays: Int? = null,
    )

    private fun required(field: EditorField): String {
        val value = text(field).trim()
        if (value.isEmpty()) errors[field] = EditorError.VALUE_REQUIRED
        return value
    }

    private fun secret(field: EditorField, compact: Boolean = false): Secret? {
        val value = text(field).let { if (compact) it.filterNot(Char::isWhitespace) else it }
        return if (value.isBlank()) null else Secret.fromText(value)
    }

    private fun number(field: EditorField, range: IntRange, error: EditorError): Int? {
        val value = text(field).trim()
        if (value.isEmpty()) return null
        val parsed = value.toIntOrNull()?.takeIf { it in range }
        if (parsed == null) errors[field] = error
        return parsed
    }

    private fun totp(): Totp? {
        val value = text(EditorField.TOTP_SECRET).trim()
        if (value.isEmpty()) return null
        if (!isValidTotpSecret(value)) {
            errors[EditorField.TOTP_SECRET] = EditorError.INVALID_TOTP_SECRET
            return null
        }
        val template = existingTotp
        return if (template == null) Totp(Secret.fromText(value)) else template.copy(secret = Secret.fromText(value))
    }

    class Result(val payload: ItemPayload?, val errors: Map<EditorField, EditorError>)
}
