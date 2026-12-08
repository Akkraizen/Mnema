package dev.akkraizen.mnema.presentation.editor

import dev.akkraizen.mnema.core.model.Card
import dev.akkraizen.mnema.core.model.EmailAddress
import dev.akkraizen.mnema.core.model.Identity
import dev.akkraizen.mnema.core.model.IdentityDocument
import dev.akkraizen.mnema.core.model.Item
import dev.akkraizen.mnema.core.model.ItemPayload
import dev.akkraizen.mnema.core.model.License
import dev.akkraizen.mnema.core.model.Login
import dev.akkraizen.mnema.core.model.NumberStatus
import dev.akkraizen.mnema.core.model.PhoneNumber
import dev.akkraizen.mnema.core.model.Secret
import dev.akkraizen.mnema.core.model.Server
import dev.akkraizen.mnema.core.rotation.SpendingSummary

internal object EditorSuggestions {
    private const val LIMIT = 5

    private val TEXT_FIELDS = setOf(
        EditorField.USERNAME,
        EditorField.EMAIL,
        EditorField.PROVIDER,
        EditorField.SELLER,
        EditorField.CARDHOLDER,
        EditorField.FULL_NAME,
        EditorField.LICENSEE,
        EditorField.ISSUER,
        EditorField.CURRENCY,
    )

    private val ADDRESS_FIELDS = listOf(EditorField.EMAIL, EditorField.USERNAME)

    fun of(field: EditorField, values: Map<EditorField, String>, items: List<Item>): List<EditorSuggestion> = when (field) {
        EditorField.PASSWORD -> mailboxPasswords(values, items)
        EditorField.PHONE -> phones(values[field].orEmpty(), items.map(Item::payload))
        in TEXT_FIELDS -> texts(field, values[field].orEmpty(), items.map(Item::payload))
        else -> emptyList()
    }

    private fun texts(field: EditorField, query: String, payloads: List<ItemPayload>): List<EditorSuggestion.Text> {
        val candidates = payloads.flatMap { candidatesFor(field, it) }
            .map { it.copy(value = it.value.trim()) }
            .filter { it.value.isNotEmpty() }
        val counts = candidates.groupingBy { it.value }.eachCount()
        val details = candidates.groupBy { it.value }.mapValues { (_, same) -> same.map { it.detail }.firstOrNull(String::isNotBlank).orEmpty() }
        val needle = query.trim().lowercase()
        return counts.keys
            .filter { candidate -> candidate.lowercase() != needle && candidate.lowercase().contains(needle) }
            .sortedWith(compareBy<String>({ !it.lowercase().startsWith(needle) }, { -counts.getValue(it) }, { it.lowercase() }))
            .take(LIMIT)
            .map { EditorSuggestion.Text(it, details.getValue(it)) }
    }

    private fun candidatesFor(field: EditorField, payload: ItemPayload): List<EditorSuggestion.Text> = when (field) {
        EditorField.USERNAME -> usernames(payload).map(EditorSuggestion::Text) + mailboxes(payload)
        EditorField.EMAIL -> mailboxes(payload)
        EditorField.PROVIDER -> providers(payload).map(EditorSuggestion::Text)
        EditorField.SELLER -> listOfNotNull((payload as? License)?.seller).map(EditorSuggestion::Text)
        EditorField.ISSUER -> listOfNotNull((payload as? IdentityDocument)?.issuer).map(EditorSuggestion::Text)
        EditorField.CURRENCY -> listOfNotNull(SpendingSummary.priceOf(payload)?.currency).map(EditorSuggestion::Text)
        else -> names(payload).map(EditorSuggestion::Text)
    }

    private fun usernames(payload: ItemPayload): List<String> = when (payload) {
        is Login -> listOf(payload.username).filterNot { '@' in it }
        is Server -> listOf(payload.username)
        else -> emptyList()
    }

    private fun mailboxes(payload: ItemPayload): List<EditorSuggestion.Text> {
        val mailbox = payload as? EmailAddress ?: return emptyList()
        return listOf(EditorSuggestion.Text(mailbox.address, mailboxDetail(mailbox)))
    }

    private fun mailboxDetail(mailbox: EmailAddress): String {
        val detail = mailbox.provider.trim().ifEmpty { mailbox.title.trim() }
        return if (detail.equals(mailbox.address.trim(), ignoreCase = true)) "" else detail
    }

    private fun phones(query: String, payloads: List<ItemPayload>): List<EditorSuggestion.Text> {
        val needle = query.trim()
        val needleDigits = needle.filter(Char::isDigit)
        return payloads
            .filterIsInstance<PhoneNumber>()
            .filter { it.status != NumberStatus.RELEASED && it.number.isNotBlank() }
            .distinctBy { digitsOf(it).ifEmpty { it.number.trim() } }
            .filter { phone -> phoneMatches(phone.number.trim(), needle, needleDigits) }
            .sortedWith(compareBy<PhoneNumber>({ !digitsOf(it).startsWith(needleDigits) }, { it.title.lowercase() }))
            .take(LIMIT)
            .map { EditorSuggestion.Text(it.number.trim(), phoneDetail(it)) }
    }

    private fun digitsOf(number: PhoneNumber): String = number.number.filter(Char::isDigit)

    private fun phoneMatches(number: String, needle: String, needleDigits: String): Boolean {
        if (needle.isEmpty()) return true
        if (number == needle) return false
        if (needleDigits.isEmpty()) return number.lowercase().contains(needle.lowercase())
        val digits = number.filter(Char::isDigit)
        return digits != needleDigits && digits.contains(needleDigits)
    }

    private fun phoneDetail(phone: PhoneNumber): String {
        val detail = phone.provider.trim().ifEmpty { phone.title.trim() }
        return if (detail == phone.number.trim()) "" else detail
    }

    private fun providers(payload: ItemPayload): List<String> = when (payload) {
        is PhoneNumber -> listOf(payload.provider)
        is EmailAddress -> listOf(payload.provider)
        is Server -> listOf(payload.provider)
        else -> emptyList()
    }

    private fun names(payload: ItemPayload): List<String> = when (payload) {
        is Card -> listOf(payload.cardholder)
        is Identity -> listOf(payload.fullName)
        is IdentityDocument -> listOf(payload.holder)
        is License -> listOf(payload.licensee)
        else -> emptyList()
    }

    private fun mailboxPasswords(values: Map<EditorField, String>, items: List<Item>): List<EditorSuggestion> {
        val addresses = ADDRESS_FIELDS.map { values[it].orEmpty().trim().lowercase() }.filter { '@' in it }.toSet()
        if (addresses.isEmpty()) return emptyList()
        val typed = values[EditorField.PASSWORD].orEmpty()
        return items
            .mapNotNull { item ->
                val mailbox = item.payload as? EmailAddress ?: return@mapNotNull null
                val password = mailbox.password?.takeIf { !it.isWiped && !it.isEmpty } ?: return@mapNotNull null
                val address = mailbox.address.trim()
                if (address.lowercase() !in addresses || matches(password, typed)) return@mapNotNull null
                EditorSuggestion.MailboxPassword(item.id, address)
            }
            .sortedBy { it.address.lowercase() }
            .take(LIMIT)
    }

    private fun matches(secret: Secret, text: String): Boolean {
        val chars = text.toCharArray()
        try {
            return secret.read { it.contentEquals(chars) }
        } finally {
            chars.fill('\u0000')
        }
    }
}
