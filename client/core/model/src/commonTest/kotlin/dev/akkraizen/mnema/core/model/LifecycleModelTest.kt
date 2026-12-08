package dev.akkraizen.mnema.core.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class LifecycleModelTest {
    private val day = 86_400_000L

    @Test
    fun `prices parse amounts with a dot or a comma and format without trailing zeros`() {
        assertEquals(35_000, Price.parseAmount("350"))
        assertEquals(499, Price.parseAmount("4.99"))
        assertEquals(450, Price.parseAmount("4,5"))
        assertEquals(1_250_000, Price.parseAmount("12 500"))
        assertNull(Price.parseAmount("4.999"))
        assertNull(Price.parseAmount("-1"))
        assertNull(Price.parseAmount("abc"))
        assertEquals("350 RUB", Price(35_000, "RUB").format())
        assertEquals("4.99 USD", Price(499, "USD").format())
        assertEquals("4.50", Price(450, "EUR").formatAmount())
    }

    @Test
    fun `currencies accept codes and common symbols`() {
        assertEquals("RUB", Price.parseCurrency("₽"))
        assertEquals("RUB", Price.parseCurrency("руб."))
        assertEquals("USD", Price.parseCurrency("$"))
        assertEquals("EUR", Price.parseCurrency(" eur "))
        assertNull(Price.parseCurrency("dollars"))
        assertNull(Price.parseCurrency(""))
        assertFailsWith<IllegalArgumentException> { Price(1, "usd") }
        assertFailsWith<IllegalArgumentException> { Price(-1, "USD") }
    }

    @Test
    fun `an item is marked used at most once a day and only logins and mailboxes qualify`() {
        val login = Login("Forum")
        val marked = ItemUsage.markedUsed(login, 10 * day + 5) as Login
        assertEquals(10 * day + 5, marked.lastUsedAtMillis)
        assertNull(ItemUsage.markedUsed(marked, 10 * day + 1_000))
        assertEquals(11 * day, (ItemUsage.markedUsed(marked, 11 * day) as Login).lastUsedAtMillis)
        assertEquals(3 * day, ItemUsage.lastUsed(ItemUsage.markedUsed(EmailAddress("Mail", "owner@example.test"), 3 * day)!!))
        assertNull(ItemUsage.markedUsed(SecureNote("Note", Secret.fromText("text")), day))
    }

    @Test
    fun `the item's own rotation period wins over tags and the shortest tag period applies`() {
        val policies = mapOf("Banks" to 90, "work" to 30)
        fun item(payload: ItemPayload, vararg tags: String) = Item(ItemId.parse("6f1c2a3b-4d5e-4f60-8a7b-9c0d1e2f3a4b"), payload, 0, 0, tags = tags.toList())
        assertEquals(30, PasswordRotation.effectiveDays(item(Login("Bank"), "banks", "Work"), policies))
        assertEquals(365, PasswordRotation.effectiveDays(item(Login("Bank", rotationDays = 365), "work"), policies))
        assertEquals(90, PasswordRotation.effectiveDays(item(EmailAddress("Mail", "owner@example.test"), "BANKS"), policies))
        assertNull(PasswordRotation.effectiveDays(item(Login("Other"), "home"), policies))
        assertNull(PasswordRotation.effectiveDays(item(Server("VPS"), "work"), policies))
        assertFailsWith<IllegalArgumentException> { Login("Broken", rotationDays = 0) }
    }
}
