package dev.akkraizen.mnema.core.rotation

import dev.akkraizen.mnema.core.common.CalendarDate
import dev.akkraizen.mnema.core.model.Card
import dev.akkraizen.mnema.core.model.Item
import dev.akkraizen.mnema.core.model.ItemId
import dev.akkraizen.mnema.core.model.License
import dev.akkraizen.mnema.core.model.MonthlyDate
import dev.akkraizen.mnema.core.model.NumberStatus
import dev.akkraizen.mnema.core.model.PhoneNumber
import dev.akkraizen.mnema.core.model.Server
import dev.akkraizen.mnema.core.model.YearlyDate
import kotlin.test.assertTrue
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ExpiryRenewalTest {
    private val today = CalendarDate(2026, 11, 28)

    @Test
    fun `a renewal before the end extends from the current date`() {
        val server = Server("VPS", paidUntilMillis = CalendarDate(2026, 12, 5).toEpochMillisUtc(), renewalDays = 30)
        val renewed = ExpiryRenewal.renew(server, today) as Server
        assertEquals(CalendarDate(2027, 1, 4), CalendarDate.fromEpochMillisUtc(renewed.paidUntilMillis!!))
        assertEquals(30, renewed.renewalDays)
    }

    @Test
    fun `an overdue or undated item is renewed from today`() {
        val overdue = PhoneNumber("Rent", "+10000000001", expiresAtMillis = CalendarDate(2026, 11, 1).toEpochMillisUtc(), status = NumberStatus.ACTIVE, renewalDays = 7)
        val renewed = ExpiryRenewal.renew(overdue, today) as PhoneNumber
        assertEquals(CalendarDate(2026, 12, 5), CalendarDate.fromEpochMillisUtc(renewed.expiresAtMillis!!))
        assertEquals("+10000000001", renewed.number)
        val undated = ExpiryRenewal.renew(License("Editor", renewalDays = 365), today) as License
        assertEquals(CalendarDate(2027, 11, 28), CalendarDate.fromEpochMillisUtc(undated.expiresAtMillis!!))
    }

    @Test
    fun `items without a period are not renewed`() {
        assertNull(ExpiryRenewal.renew(Server("VPS", paidUntilMillis = 0), today))
        assertNull(ExpiryRenewal.renew(Card("Card", expiryMonth = 1, expiryYear = 2030), today))
    }

    @Test
    fun `expiry entries carry the renewal period`() {
        val item = Item(
            ItemId.parse("00112233-4455-6677-8899-aabbccddeeff"),
            License("Editor", expiresAtMillis = CalendarDate(2026, 12, 1).toEpochMillisUtc(), renewalDays = 90),
            0,
            0,
        )
        val entry = ExpiryTracker.entries(listOf(item), today.toEpochMillisUtc()).single()
        assertEquals(90, entry.renewalDays)
        assertEquals(3, entry.daysLeft)
    }

    @Test
    fun `yearly dates recur and terms without expiry are not tracked`() {
        fun item(id: String, payload: dev.akkraizen.mnema.core.model.ItemPayload) = Item(ItemId.parse("00112233-4455-6677-8899-$id"), payload, 0, 0)
        val items = listOf(
            item("000000000001", License("Domain", yearly = YearlyDate(3, 15), renewalDays = 365)),
            item("000000000002", License("Forever", noExpiry = true)),
            item("000000000003", Server("Free", noExpiry = true)),
        )
        val entry = ExpiryTracker.entries(items, today.toEpochMillisUtc()).single()
        assertEquals(CalendarDate(2027, 3, 15), entry.date)
        assertTrue(entry.yearly)
        assertNull(entry.renewalDays)
        assertEquals(107L, entry.daysLeft)
        assertNull(ExpiryRenewal.renew(License("Domain", yearly = YearlyDate(3, 15), renewalDays = 365), today))
        assertNull(ExpiryRenewal.renew(License("Forever", noExpiry = true), today))
    }

    @Test
    fun `monthly dates recur every month and are not renewed by a period`() {
        val items = listOf(
            Item(ItemId.parse("00112233-4455-6677-8899-000000000001"), Server("Hosting", monthly = MonthlyDate(5), renewalDays = 30), 0, 0),
            Item(ItemId.parse("00112233-4455-6677-8899-000000000002"), Server("Payday", monthly = MonthlyDate(30)), 0, 0),
        )
        val entries = ExpiryTracker.entries(items, today.toEpochMillisUtc())
        assertEquals(listOf("Payday", "Hosting"), entries.map { it.title })
        assertEquals(CalendarDate(2026, 11, 30), entries[0].date)
        assertEquals(CalendarDate(2026, 12, 5), entries[1].date)
        assertTrue(entries.all { it.monthly && !it.yearly && it.renewalDays == null })
        assertNull(ExpiryRenewal.renew(Server("Hosting", monthly = MonthlyDate(5), renewalDays = 30), today))
    }
}
