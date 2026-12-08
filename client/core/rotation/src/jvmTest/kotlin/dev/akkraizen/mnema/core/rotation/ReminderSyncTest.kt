package dev.akkraizen.mnema.core.rotation

import dev.akkraizen.mnema.core.common.CalendarDate
import dev.akkraizen.mnema.core.common.SecretChars
import dev.akkraizen.mnema.core.model.License
import dev.akkraizen.mnema.core.model.PhoneNumber
import dev.akkraizen.mnema.core.model.YearlyDate
import dev.akkraizen.mnema.core.testing.FakeTimeProvider
import dev.akkraizen.mnema.core.testing.InMemoryVaultStore
import dev.akkraizen.mnema.core.testing.SingleDispatcherProvider
import dev.akkraizen.mnema.core.vault.VaultSession
import dev.akkraizen.mnema.infra.crypto.sodium.SodiumCrypto
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ReminderSyncTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val crypto = runBlocking { SodiumCrypto.initialize() }

    private class FakeScheduler : ReminderScheduler {
        val reminders = mutableMapOf<String, Long>()

        override suspend fun list(): Set<String> = reminders.keys.toSet()

        override suspend fun put(id: String, dueAtMillis: Long) {
            reminders[id] = dueAtMillis
        }

        override suspend fun delete(id: String) {
            reminders.remove(id)
        }
    }

    @Test
    fun `reminders follow expiry dates and reveal nothing but ids and times`() = runTest(dispatcher) {
        val time = FakeTimeProvider(nowMillis = CalendarDate(2026, 11, 1).toEpochMillisUtc())
        val session = VaultSession(InMemoryVaultStore(), crypto, SingleDispatcherProvider(dispatcher), time, backgroundScope)
        session.create(SecretChars.copyOf("master password".toCharArray()))
        val number = session.addItem(PhoneNumber("Номер", "+7 000", expiresAtMillis = CalendarDate(2026, 11, 30).toEpochMillisUtc()))
        session.addItem(PhoneNumber("Скоро", "+7 001", expiresAtMillis = CalendarDate(2026, 11, 4).toEpochMillisUtc()))
        val scheduler = FakeScheduler()
        scheduler.reminders["stale"] = 1
        val sync = ReminderSync(session, InMemoryWorkflowDocuments(crypto), scheduler, crypto, time)

        sync.run()
        assertEquals(3, scheduler.reminders.size)
        assertTrue(scheduler.reminders.keys.all { it.matches(Regex("[0-9a-f]{32}")) })
        val first = scheduler.reminders.toMap()
        sync.run()
        assertEquals(first, scheduler.reminders)

        session.updateItem(number.id, PhoneNumber("Номер", "+7 000", expiresAtMillis = CalendarDate(2026, 12, 30).toEpochMillisUtc()))
        sync.run()
        assertEquals(3, scheduler.reminders.size)
        assertEquals(1, scheduler.reminders.keys.intersect(first.keys).size)

        session.deleteItem(number.id)
        sync.run()
        assertEquals(1, scheduler.reminders.size)
    }

    @Test
    fun `yearly reminders move to the next year once the day has passed`() = runTest(dispatcher) {
        val time = FakeTimeProvider(nowMillis = CalendarDate(2026, 11, 1).toEpochMillisUtc())
        val session = VaultSession(InMemoryVaultStore(), crypto, SingleDispatcherProvider(dispatcher), time, backgroundScope)
        session.create(SecretChars.copyOf("master password".toCharArray()))
        session.addItem(License("Domain", yearly = YearlyDate(3, 15)))
        session.addItem(License("Forever", noExpiry = true))
        val scheduler = FakeScheduler()
        val sync = ReminderSync(session, InMemoryWorkflowDocuments(crypto), scheduler, crypto, time)
        val nine = 9L * 60 * 60 * 1000
        val day = 86_400_000L

        sync.run()
        val due2027 = CalendarDate(2027, 3, 15).toEpochMillisUtc() + nine
        assertEquals(setOf(due2027 - 7 * day, due2027 - day), scheduler.reminders.values.toSet())

        time.nowMillis = CalendarDate(2027, 3, 16).toEpochMillisUtc()
        sync.run()
        val due2028 = CalendarDate(2028, 3, 15).toEpochMillisUtc() + nine
        assertEquals(setOf(due2028 - 7 * day, due2028 - day), scheduler.reminders.values.toSet())
    }
}
