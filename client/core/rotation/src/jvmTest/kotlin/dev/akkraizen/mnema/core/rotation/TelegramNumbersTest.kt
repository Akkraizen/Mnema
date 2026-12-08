package dev.akkraizen.mnema.core.rotation

import dev.akkraizen.mnema.core.common.CalendarDate
import dev.akkraizen.mnema.core.common.SecretChars
import dev.akkraizen.mnema.core.graph.AccountGraph
import dev.akkraizen.mnema.core.graph.EdgeType
import dev.akkraizen.mnema.core.graph.GraphEdge
import dev.akkraizen.mnema.core.model.Card
import dev.akkraizen.mnema.core.model.Login
import dev.akkraizen.mnema.core.model.NumberKind
import dev.akkraizen.mnema.core.model.NumberStatus
import dev.akkraizen.mnema.core.model.PhoneNumber
import dev.akkraizen.mnema.core.testing.FakeTimeProvider
import dev.akkraizen.mnema.core.testing.InMemoryGraphStorage
import dev.akkraizen.mnema.core.testing.InMemoryVaultStore
import dev.akkraizen.mnema.core.testing.SingleDispatcherProvider
import dev.akkraizen.mnema.core.vault.VaultSession
import dev.akkraizen.mnema.core.vault.VaultState
import dev.akkraizen.mnema.infra.crypto.sodium.SodiumCrypto
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TelegramNumbersTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val crypto = runBlocking { SodiumCrypto.initialize() }
    private val time = FakeTimeProvider(nowMillis = CalendarDate(2026, 11, 1).toEpochMillisUtc())

    private fun numberStatus(session: VaultSession, title: String) =
        ((session.state.value as VaultState.Unlocked).items.single { it.payload.title == title }.payload as PhoneNumber).status

    @Test
    fun `the tracker follows the number the owner changed in telegram`() = runTest(dispatcher) {
        val session = VaultSession(InMemoryVaultStore(), crypto, SingleDispatcherProvider(dispatcher), time, backgroundScope)
        session.create(SecretChars.copyOf("master password".toCharArray()))
        val account = session.addItem(Login("Telegram"))
        val old = session.addItem(PhoneNumber("Старый", "+7 000 000-00-01"))
        val new = session.addItem(PhoneNumber("Новый", "+7 000 000-00-02"))
        val bank = session.addItem(Login("Банк"))
        val graph = InMemoryGraphStorage()
        graph.save(AccountGraph(listOf(GraphEdge(account.id, old.id, EdgeType.USES_NUMBER), GraphEdge(account.id, old.id, EdgeType.RECOVERS_WITH), GraphEdge(bank.id, old.id, EdgeType.RECOVERS_WITH))))
        val numbers = TelegramNumbers(session, InMemoryWorkflowDocuments(crypto), graph, time)
        val telegram = FakeTelegram("70000000001")

        assertFailsWith<TelegramAccountException> { numbers.check(old.id, telegram) }
        var tracked = numbers.check(account.id, telegram)
        assertEquals("70000000001", tracked.phone)
        assertEquals(old.id, tracked.numberId)
        assertEquals(null, tracked.previousNumberId)
        assertEquals(null, tracked.changedAtMillis)
        assertEquals(TelegramSecurity(hasPassword = true, hasRecoveryEmail = true, selfDestructDays = 365), tracked.security)
        assertEquals(0, telegram.opened)

        telegram.security = TelegramSecurity(hasPassword = false, hasRecoveryEmail = false, selfDestructDays = 30)
        numbers.check(account.id, telegram)
        assertEquals(false, numbers.tracked(account.id)?.security?.hasPassword)
        assertEquals(30, numbers.tracked().single().security?.selfDestructDays)

        telegram.phone = "70000000002"
        time.nowMillis = CalendarDate(2026, 11, 10).toEpochMillisUtc()
        tracked = numbers.check(account.id, telegram)
        assertEquals(new.id, tracked.numberId)
        assertEquals(old.id, tracked.previousNumberId)
        assertEquals(time.nowMillis, tracked.changedAtMillis)
        val edges = graph.graph.first().edges
        assertTrue(GraphEdge(account.id, new.id, EdgeType.USES_NUMBER) in edges)
        assertTrue(GraphEdge(account.id, new.id, EdgeType.RECOVERS_WITH) in edges)
        assertTrue(edges.none { it.from == account.id && it.to == old.id })
        assertTrue(GraphEdge(bank.id, old.id, EdgeType.RECOVERS_WITH) in edges)
        assertEquals(NumberStatus.ACTIVE, numberStatus(session, "Старый"))

        tracked = numbers.releasePrevious(account.id)
        assertEquals(null, tracked.previousNumberId)
        assertEquals(NumberStatus.RELEASED, numberStatus(session, "Старый"))
        assertEquals(NumberStatus.ACTIVE, numberStatus(session, "Новый"))
        assertEquals(1, numbers.tracked().size)
    }

    @Test
    fun `a number missing from the vault is tracked until the owner adds it`() = runTest(dispatcher) {
        val session = VaultSession(InMemoryVaultStore(), crypto, SingleDispatcherProvider(dispatcher), time, backgroundScope)
        session.create(SecretChars.copyOf("master password".toCharArray()))
        val account = session.addItem(Login("Telegram"))
        val old = session.addItem(PhoneNumber("Старый", "+7 000 000-00-01"))
        val graph = InMemoryGraphStorage(AccountGraph(listOf(GraphEdge(account.id, old.id, EdgeType.USES_NUMBER))))
        val numbers = TelegramNumbers(session, InMemoryWorkflowDocuments(crypto), graph, time)
        val telegram = FakeTelegram("+7 000 000-00-09")

        var tracked = numbers.check(account.id, telegram)
        assertEquals("70000000009", tracked.phone)
        assertEquals(null, tracked.numberId)
        assertEquals(old.id, tracked.previousNumberId)
        assertTrue(GraphEdge(account.id, old.id, EdgeType.USES_NUMBER) in graph.graph.first().edges)

        val added = session.addItem(PhoneNumber("Новый", "+7 (000) 000-00-09"))
        tracked = numbers.check(account.id, telegram)
        assertEquals(added.id, tracked.numberId)
        assertEquals(old.id, tracked.previousNumberId)
        assertEquals(setOf(GraphEdge(account.id, added.id, EdgeType.USES_NUMBER)), graph.graph.first().edges)

        numbers.forget(account.id)
        assertEquals(null, numbers.tracked(account.id))
    }

    @Test
    fun `telegram sessions and api credentials stay in workflow documents`() = runTest(dispatcher) {
        val documents = InMemoryWorkflowDocuments(crypto)
        val telegram = FakeTelegram("1")
        val accounts = TelegramAccounts(documents, telegram, crypto)
        val account = dev.akkraizen.mnema.core.model.ItemId.parse("00112233-4455-6677-8899-aabbccddeeff")
        assertFailsWith<TelegramException.NotConfigured> { accounts.connect(account) }
        accounts.configure(12345, SecretChars.copyOf("hash".toCharArray()))
        val connection = accounts.connect(account)
        assertEquals(0, telegram.lastSession!!.size)
        accounts.disconnect(account, connection)
        assertTrue(account in accounts.sessionAccounts())
        accounts.connect(account)
        assertEquals(listOf<Byte>(4, 2), telegram.lastSession!!.toList())
        accounts.forget(account)
        assertFalse(account in accounts.sessionAccounts())
        assertEquals(1, documents.documents.size)
    }

    @Test
    fun `expiries come from rented numbers and cards`() {
        val now = CalendarDate(2026, 11, 20).toEpochMillisUtc()
        val items = listOf(
            item(PhoneNumber("Аренда", "1", expiresAtMillis = CalendarDate(2026, 11, 25).toEpochMillisUtc())),
            item(PhoneNumber("Своя SIM", "2", expiresAtMillis = CalendarDate(2026, 11, 22).toEpochMillisUtc(), kind = NumberKind.OWNED_SIM)),
            item(PhoneNumber("Отпущен", "3", expiresAtMillis = CalendarDate(2026, 11, 22).toEpochMillisUtc(), status = NumberStatus.RELEASED)),
            item(Card("Карта", expiryMonth = 2, expiryYear = 2028)),
        )
        val entries = ExpiryTracker.entries(items, now)
        assertEquals(listOf("Аренда", "Карта"), entries.map { it.title })
        assertEquals(5, entries.first().daysLeft)
        assertEquals(CalendarDate(2028, 2, 29), entries.last().date)
    }

    @Test
    fun `server payments and license expiry are tracked`() {
        val now = CalendarDate(2026, 11, 20).toEpochMillisUtc()
        val items = listOf(
            item(dev.akkraizen.mnema.core.model.Server("VPS", paidUntilMillis = CalendarDate(2026, 12, 1).toEpochMillisUtc())),
            item(dev.akkraizen.mnema.core.model.License("Editor", expiresAtMillis = CalendarDate(2026, 11, 23).toEpochMillisUtc())),
            item(dev.akkraizen.mnema.core.model.License("Perpetual")),
        )
        val entries = ExpiryTracker.entries(items, now)
        assertEquals(listOf(ExpiryKind.LICENSE to 3L, ExpiryKind.SERVER to 11L), entries.map { it.kind to it.daysLeft })
    }

    @Test
    fun `identity documents are tracked unless they never expire`() {
        val now = CalendarDate(2026, 11, 20).toEpochMillisUtc()
        val expiring = dev.akkraizen.mnema.core.model.IdentityDocument(
            "Passport",
            kind = dev.akkraizen.mnema.core.model.DocumentKind.PASSPORT,
            issuedAtMillis = CalendarDate(2016, 12, 10).toEpochMillisUtc(),
            expiresAtMillis = CalendarDate(2026, 12, 10).toEpochMillisUtc(),
        )
        val items = listOf(
            item(expiring),
            item(dev.akkraizen.mnema.core.model.IdentityDocument("ID card", noExpiry = true)),
            item(dev.akkraizen.mnema.core.model.IdentityDocument("Undated")),
        )
        val entries = ExpiryTracker.entries(items, now)
        assertEquals(listOf(ExpiryKind.DOCUMENT to 20L), entries.map { it.kind to it.daysLeft })
        assertEquals(null, entries.single().renewalDays)
        assertEquals(null, ExpiryRenewal.renew(expiring, CalendarDate.fromEpochMillisUtc(now)))
    }

    private fun item(payload: dev.akkraizen.mnema.core.model.ItemPayload) =
        dev.akkraizen.mnema.core.model.Item(dev.akkraizen.mnema.core.model.ItemId.parse("00112233-4455-6677-8899-" + payload.title.hashCode().toUInt().toString(16).padStart(12, '0').take(12)), payload, 0, 0)
}
