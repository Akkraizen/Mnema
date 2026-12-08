package dev.akkraizen.mnema.presentation.editor

import dev.akkraizen.mnema.core.model.DocumentKind
import dev.akkraizen.mnema.core.model.ItemStatus
import dev.akkraizen.mnema.core.model.ItemType
import dev.akkraizen.mnema.core.model.NumberKind

enum class EditorField(
    val types: Set<ItemType>,
    val section: EditorSection = EditorSection.GENERAL,
    val secret: Boolean = false,
    val multiline: Boolean = false,
    val toggle: Boolean = false,
    val required: Boolean = false,
    val choices: List<String> = emptyList(),
) {
    TITLE(ItemType.entries.toSet(), required = true),
    DOCUMENT_KIND(setOf(ItemType.DOCUMENT), choices = DocumentKind.entries.map { it.name }),
    DOCUMENT_NUMBER(setOf(ItemType.DOCUMENT), secret = true),
    HOST(setOf(ItemType.SERVER)),
    PORT(setOf(ItemType.SERVER)),
    PRODUCT(setOf(ItemType.LICENSE)),
    LICENSEE(setOf(ItemType.LICENSE)),
    USERNAME(setOf(ItemType.LOGIN, ItemType.SERVER), EditorSection.ACCESS),
    PASSWORD(setOf(ItemType.LOGIN, ItemType.SERVER, ItemType.EMAIL), EditorSection.ACCESS, secret = true),
    PRIVATE_KEY(setOf(ItemType.SERVER), EditorSection.ACCESS, secret = true, multiline = true),
    PASSPHRASE(setOf(ItemType.SERVER), EditorSection.ACCESS, secret = true),
    URLS(setOf(ItemType.LOGIN, ItemType.EMAIL), multiline = true),
    TOTP_SECRET(setOf(ItemType.LOGIN), EditorSection.ACCESS, secret = true),
    ROTATION_DAYS(setOf(ItemType.LOGIN, ItemType.EMAIL), EditorSection.ACCESS),
    CARDHOLDER(setOf(ItemType.CARD)),
    CARD_NUMBER(setOf(ItemType.CARD), EditorSection.ACCESS, secret = true),
    SECURITY_CODE(setOf(ItemType.CARD), EditorSection.ACCESS, secret = true),
    CARD_EXPIRY(setOf(ItemType.CARD), EditorSection.TERMS),
    TEXT(setOf(ItemType.NOTE), secret = true, multiline = true),
    FULL_NAME(setOf(ItemType.IDENTITY, ItemType.DOCUMENT)),
    ISSUER(setOf(ItemType.DOCUMENT)),
    EMAIL(setOf(ItemType.LOGIN, ItemType.IDENTITY, ItemType.LICENSE)),
    LICENSE_KEY(setOf(ItemType.LICENSE), EditorSection.ACCESS, secret = true, multiline = true),
    SELLER(setOf(ItemType.LICENSE)),
    WEBSITE(setOf(ItemType.LICENSE)),
    PHONE(setOf(ItemType.LOGIN, ItemType.IDENTITY)),
    ADDRESS(setOf(ItemType.IDENTITY), multiline = true),
    NUMBER(setOf(ItemType.PHONE), required = true),
    EMAIL_ADDRESS(setOf(ItemType.EMAIL), required = true),
    PROVIDER(setOf(ItemType.PHONE, ItemType.EMAIL, ItemType.SERVER)),
    PROVIDER_URL(setOf(ItemType.SERVER)),
    NUMBER_KIND(setOf(ItemType.PHONE), choices = NumberKind.entries.map { it.name }),
    ISSUED_ON(setOf(ItemType.DOCUMENT), EditorSection.TERMS),
    NO_EXPIRY(setOf(ItemType.PHONE, ItemType.SERVER, ItemType.LICENSE, ItemType.DOCUMENT), EditorSection.TERMS, toggle = true),
    EXPIRES_ON(setOf(ItemType.PHONE, ItemType.SERVER, ItemType.LICENSE, ItemType.DOCUMENT), EditorSection.TERMS),
    RENEWAL_DAYS(setOf(ItemType.PHONE, ItemType.SERVER, ItemType.LICENSE), EditorSection.TERMS),
    PRICE(setOf(ItemType.PHONE, ItemType.SERVER, ItemType.LICENSE), EditorSection.TERMS),
    CURRENCY(setOf(ItemType.PHONE, ItemType.SERVER, ItemType.LICENSE), EditorSection.TERMS),
    CODES(setOf(ItemType.RECOVERY_CODES), EditorSection.ACCESS, secret = true, multiline = true),
    LAST_USED(setOf(ItemType.LOGIN, ItemType.EMAIL), EditorSection.ORGANIZE),
    TAGS(ItemType.entries.toSet(), EditorSection.ORGANIZE),
    STATUS(ItemType.entries.toSet(), EditorSection.ORGANIZE, choices = ItemStatus.entries.map { it.name }),
    NOTES(ItemType.entries.toSet() - ItemType.NOTE, EditorSection.NOTES, secret = true, multiline = true),
    ;

    companion object {
        const val TOGGLED = "true"

        val RENEWAL_PRESETS = listOf(30, 90, 180, 365)

        val DATE_STEPS_MONTHS = listOf(1, 3, 12)

        val HIDDEN_WITHOUT_EXPIRY = setOf(EXPIRES_ON, RENEWAL_DAYS)

        fun forType(type: ItemType): List<EditorField> = entries.filter { type in it.types }

        fun sectionsFor(type: ItemType): List<Pair<EditorSection, List<EditorField>>> =
            forType(type).groupBy { it.section }.toList().sortedBy { it.first.ordinal }
    }
}
