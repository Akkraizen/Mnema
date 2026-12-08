package dev.akkraizen.mnema.presentation.editor

import dev.akkraizen.mnema.core.model.EmailAddress
import dev.akkraizen.mnema.core.model.Item
import dev.akkraizen.mnema.core.model.ItemId
import dev.akkraizen.mnema.core.model.ItemPayload
import dev.akkraizen.mnema.core.model.ItemType
import dev.akkraizen.mnema.core.model.Login
import dev.akkraizen.mnema.core.model.NumberStatus
import dev.akkraizen.mnema.core.model.PhoneNumber
import dev.akkraizen.mnema.core.model.Secret
import dev.akkraizen.mnema.core.model.Server
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class EditorHelpersTest {
    @Test
    fun `card brands are detected and numbers grouped`() {
        assertEquals(CardBrand.VISA, CardBrand.detect("4111111111111111"))
        assertEquals(CardBrand.MIR, CardBrand.detect("2200123412341234"))
        assertEquals(CardBrand.MASTERCARD, CardBrand.detect("5500000000000004"))
        assertEquals(CardBrand.MASTERCARD, CardBrand.detect("2221000000000009"))
        assertEquals(CardBrand.AMEX, CardBrand.detect("378282246310005"))
        assertNull(CardBrand.detect("9"))
        assertEquals("4111 1111 1111 1111", CardBrand.format("4111111111111111"))
        assertEquals("3782 822463 10005", CardBrand.format("378282246310005"))
        assertEquals("4111 1", CardBrand.format("41111"))
    }

    @Test
    fun `the luhn check accepts published test numbers and rejects typos`() {
        assertTrue(CardBrand.passesLuhn("4111111111111111"))
        assertTrue(CardBrand.passesLuhn("378282246310005"))
        assertFalse(CardBrand.passesLuhn("4111111111111112"))
        assertFalse(CardBrand.passesLuhn("4111"))
    }

    @Test
    fun `card expiry digits parse in short and long form`() {
        assertEquals(12 to 2030, CardExpiry.parse("1230"))
        assertEquals(1 to 2031, CardExpiry.parse("012031"))
        assertNull(CardExpiry.parse("1330"))
        assertNull(CardExpiry.parse("123"))
        assertEquals("0330", CardExpiry.digitsOf(3, 2030))
        assertEquals("12/30", CardExpiry.format("1230"))
        assertEquals("1", CardExpiry.format("1"))
    }

    @Test
    fun `server addresses are split into user, host and port`() {
        assertEquals(ServerAddress("vps.example.test", 2222, "admin"), ServerAddress.parse("ssh://admin@vps.example.test:2222"))
        assertEquals(ServerAddress("vps.example.test", 22, null), ServerAddress.parse("vps.example.test:22"))
        assertEquals(ServerAddress("2001:db8::1", 22, "root"), ServerAddress.parse("root@[2001:db8::1]:22"))
        assertEquals(ServerAddress("2001:db8::1", null, null), ServerAddress.parse("2001:db8::1"))
        assertEquals(ServerAddress("vps.example.test", null, null), ServerAddress.parse("vps.example.test"))
        assertNull(ServerAddress.parse("vps.example.test:99999"))
        assertFalse(ServerAddress.parse("vps.example.test")!!.composite)
    }

    @Test
    fun `titles come from the first url without trivial subdomains`() {
        assertEquals("example.test", TitleSuggestion.fromUrls("https://www.example.test/login\nhttps://other.test"))
        assertEquals("mail.example.test", TitleSuggestion.fromUrls("mail.example.test"))
        assertEquals("example.test", TitleSuggestion.fromUrls("https://accounts.example.test"))
        assertNull(TitleSuggestion.fromUrls("localhost"))
        assertEquals("vps.example.test", TitleSuggestion.fromHost("admin@vps.example.test:22"))
    }

    @Test
    fun `suggestions come from plain fields of other items, most used first`() {
        val items = items(
            Login("A", username = "owner@example.test"),
            Login("B", username = "nick"),
            Login("C", username = "nick"),
            Server("D", username = "admin"),
            EmailAddress("E", "backup@example.test", provider = "Example Mail"),
            PhoneNumber("F", "+10000000001", provider = "Example SMS"),
        )
        assertEquals(listOf("nick", "admin", "backup@example.test"), texts(EditorField.USERNAME, "", items))
        assertEquals(listOf("admin"), texts(EditorField.USERNAME, "ad", items))
        assertEquals(listOf("Example Mail", "Example SMS"), texts(EditorField.PROVIDER, "ex", items))
        assertEquals(emptyList(), texts(EditorField.USERNAME, "admin", items))
        assertEquals(emptyList(), EditorSuggestions.of(EditorField.PASSWORD, emptyMap(), items))
    }

    @Test
    fun `email suggestions come only from mailboxes and carry their provider`() {
        val items = items(
            Login("A", username = "owner@example.test", email = "login@example.test"),
            EmailAddress("Work", "work@example.test", provider = "Example Mail"),
            EmailAddress("Spare", "spare@example.test"),
            EmailAddress("same@example.test", "same@example.test"),
        )
        assertEquals(
            listOf(
                EditorSuggestion.Text("same@example.test"),
                EditorSuggestion.Text("spare@example.test", "Spare"),
                EditorSuggestion.Text("work@example.test", "Example Mail"),
            ),
            EditorSuggestions.of(EditorField.EMAIL, emptyMap(), items),
        )
        assertEquals(emptyList(), EditorSuggestions.of(EditorField.EMAIL_ADDRESS, emptyMap(), items))
    }

    @Test
    fun `phone suggestions come from phone numbers that are still held`() {
        val items = items(
            Login("A", phone = "+10000000009"),
            PhoneNumber("Main", "+1 000 000 0001", provider = "Example SMS"),
            PhoneNumber("Spare", "+10000000002"),
            PhoneNumber("Old", "+10000000003", status = NumberStatus.RELEASED),
        )
        assertEquals(
            listOf(
                EditorSuggestion.Text("+1 000 000 0001", "Example SMS"),
                EditorSuggestion.Text("+10000000002", "Spare"),
            ),
            EditorSuggestions.of(EditorField.PHONE, emptyMap(), items),
        )
        assertEquals(
            listOf(EditorSuggestion.Text("+1 000 000 0001", "Example SMS")),
            EditorSuggestions.of(EditorField.PHONE, mapOf(EditorField.PHONE to "000 0001"), items),
        )
        assertEquals(emptyList(), EditorSuggestions.of(EditorField.PHONE, mapOf(EditorField.PHONE to "+10000000002"), items))
    }

    @Test
    fun `the password field offers the password of the mailbox the login uses`() {
        val items = items(
            EmailAddress("Work", "Work@Example.test", password = Secret.fromText("mailbox-Password-1")),
            EmailAddress("Empty", "empty@example.test"),
            Login("Other", username = "work@example.test", password = Secret.fromText("login-Password-1")),
        )
        val work = items.first().id
        assertEquals(emptyList(), EditorSuggestions.of(EditorField.PASSWORD, emptyMap(), items))
        assertEquals(
            listOf(EditorSuggestion.MailboxPassword(work, "Work@Example.test")),
            EditorSuggestions.of(EditorField.PASSWORD, mapOf(EditorField.EMAIL to " work@example.test "), items),
        )
        assertEquals(
            listOf(EditorSuggestion.MailboxPassword(work, "Work@Example.test")),
            EditorSuggestions.of(EditorField.PASSWORD, mapOf(EditorField.USERNAME to "work@example.test"), items),
        )
        assertEquals(emptyList(), EditorSuggestions.of(EditorField.PASSWORD, mapOf(EditorField.EMAIL to "empty@example.test"), items))
        assertEquals(
            emptyList(),
            EditorSuggestions.of(EditorField.PASSWORD, mapOf(EditorField.EMAIL to "work@example.test", EditorField.PASSWORD to "mailbox-Password-1"), items),
        )
    }

    private fun texts(field: EditorField, query: String, items: List<Item>): List<String> =
        EditorSuggestions.of(field, mapOf(field to query), items).map { (it as EditorSuggestion.Text).value }

    private fun items(vararg payloads: ItemPayload): List<Item> = payloads.mapIndexed { index, payload ->
        Item(ItemId.parse("00000000-0000-4000-8000-%012d".format(index + 100)), payload, 0, 0)
    }

    @Test
    fun `strength levels follow the audit threshold`() {
        assertEquals(PasswordStrengthLevel.WEAK, PasswordStrengthLevel.of(49.9))
        assertEquals(PasswordStrengthLevel.FAIR, PasswordStrengthLevel.of(50.0))
        assertEquals(PasswordStrengthLevel.STRONG, PasswordStrengthLevel.of(80.0))
        assertEquals(PasswordStrengthLevel.VERY_STRONG, PasswordStrengthLevel.of(120.0))
    }

    @Test
    fun `fields are grouped into sections in a stable order`() {
        val sections = EditorField.sectionsFor(ItemType.SERVER)
        assertEquals(listOf(EditorSection.GENERAL, EditorSection.ACCESS, EditorSection.TERMS, EditorSection.ORGANIZE, EditorSection.NOTES), sections.map { it.first })
        assertEquals(listOf(EditorField.NO_EXPIRY, EditorField.EXPIRES_ON, EditorField.RENEWAL_DAYS, EditorField.PRICE, EditorField.CURRENCY), sections.first { it.first == EditorSection.TERMS }.second)
    }

    @Test
    fun `candidates match every search term in their title regardless of case`() {
        val candidate = RecoveryCandidate(
            ItemId.parse("00000000-0000-4000-8000-000000000001"),
            ItemType.LOGIN,
            "Google Work Account",
        )
        assertTrue(candidate.matches(""))
        assertTrue(candidate.matches("   "))
        assertTrue(candidate.matches("goo"))
        assertTrue(candidate.matches("WORK google"))
        assertFalse(candidate.matches("apple"))
        assertFalse(candidate.matches("google personal"))
    }
}
