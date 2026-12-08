package dev.akkraizen.mnema.presentation.rotation

import dev.akkraizen.mnema.core.common.CalendarDate
import dev.akkraizen.mnema.core.common.SecretChars
import dev.akkraizen.mnema.core.model.Price
import dev.akkraizen.mnema.core.model.Server
import dev.akkraizen.mnema.core.rotation.CurrencySpending
import dev.akkraizen.mnema.core.testing.FakeTimeProvider
import dev.akkraizen.mnema.core.testing.InMemoryVaultStore
import dev.akkraizen.mnema.core.testing.SingleDispatcherProvider
import dev.akkraizen.mnema.core.vault.VaultSession
import dev.akkraizen.mnema.core.vault.VaultState
import dev.akkraizen.mnema.infra.crypto.sodium.SodiumCrypto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ExpiryViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val crypto = runBlocking { SodiumCrypto.initialize() }
    private val time = FakeTimeProvider(nowMillis = CalendarDate(2026, 11, 28).toEpochMillisUtc())

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `renewing moves the date forward by the period`() = runTest(dispatcher) {
        val session = VaultSession(InMemoryVaultStore(), crypto, SingleDispatcherProvider(dispatcher), time, backgroundScope)
        session.create(SecretChars.copyOf("master password".toCharArray()))
        val server = session.addItem(Server("VPS", paidUntilMillis = CalendarDate(2026, 11, 30).toEpochMillisUtc(), renewalDays = 30, price = Price(500, "USD")))
        val model = ExpiryViewModel(session, time)
        assertEquals(2L, model.state.value.entries.single().daysLeft)
        assertEquals(30, model.state.value.entries.single().renewalDays)
        assertEquals(listOf(CurrencySpending("USD", 507, 6_083, 500)), model.state.value.spending)
        assertEquals(listOf(Price(500, "USD")), ExpiryMonth.of(model.state.value.entries).single().totals)

        model.onIntent(ExpiryIntent.Renew(server.id))

        val saved = (session.state.value as VaultState.Unlocked).items.single().payload as Server
        assertEquals(CalendarDate(2026, 12, 30), CalendarDate.fromEpochMillisUtc(saved.paidUntilMillis!!))
        assertEquals(32L, model.state.value.entries.single().daysLeft)
        assertEquals(Price(500, "USD"), saved.price)
        assertEquals(0, model.state.value.spending.single().upcoming)
        assertEquals(ExpiryMessage.RENEWED, model.state.value.message)
        model.onIntent(ExpiryIntent.DismissMessage)
        assertNull(model.state.value.message)
    }

    @Test
    fun `search narrows the entries but keeps the total and spending`() = runTest(dispatcher) {
        val session = VaultSession(InMemoryVaultStore(), crypto, SingleDispatcherProvider(dispatcher), time, backgroundScope)
        session.create(SecretChars.copyOf("master password".toCharArray()))
        val paidUntil = CalendarDate(2026, 12, 10).toEpochMillisUtc()
        session.addItem(Server("VPS Frankfurt", paidUntilMillis = paidUntil, renewalDays = 30, price = Price(500, "USD")))
        session.addItem(Server("Backup box", paidUntilMillis = paidUntil, renewalDays = 30, price = Price(300, "USD")))
        val model = ExpiryViewModel(session, time)
        val spending = model.state.value.spending

        model.onIntent(ExpiryIntent.Search("frank"))

        assertEquals(listOf("VPS Frankfurt"), model.state.value.entries.map { it.title })
        assertEquals(2, model.state.value.total)
        assertEquals(spending, model.state.value.spending)

        model.onIntent(ExpiryIntent.Search("nothing like this"))
        assertEquals(emptyList(), model.state.value.entries)

        model.onIntent(ExpiryIntent.Search(""))
        assertEquals(2, model.state.value.entries.size)
    }
}
