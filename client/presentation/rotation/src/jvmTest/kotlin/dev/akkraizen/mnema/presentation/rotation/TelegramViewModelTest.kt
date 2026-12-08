package dev.akkraizen.mnema.presentation.rotation

import dev.akkraizen.mnema.core.common.SecretBytes
import dev.akkraizen.mnema.core.common.SecretChars
import dev.akkraizen.mnema.core.crypto.Crypto
import dev.akkraizen.mnema.core.crypto.RecordId
import dev.akkraizen.mnema.core.graph.EdgeType
import dev.akkraizen.mnema.core.graph.GraphEdge
import dev.akkraizen.mnema.core.model.Login
import dev.akkraizen.mnema.core.model.NumberStatus
import dev.akkraizen.mnema.core.model.PhoneNumber
import dev.akkraizen.mnema.core.rotation.ActiveTelegramSession
import dev.akkraizen.mnema.core.common.CalendarDate
import dev.akkraizen.mnema.core.rotation.TelegramNumbers
import dev.akkraizen.mnema.core.rotation.TelegramAccounts
import dev.akkraizen.mnema.core.rotation.TelegramException
import dev.akkraizen.mnema.core.rotation.TelegramApiCredentials
import dev.akkraizen.mnema.core.rotation.TelegramAuthState
import dev.akkraizen.mnema.core.rotation.TelegramConnection
import dev.akkraizen.mnema.core.rotation.TelegramGateway
import dev.akkraizen.mnema.core.rotation.TelegramSessionData
import dev.akkraizen.mnema.core.rotation.TelegramSecurity
import dev.akkraizen.mnema.core.rotation.WorkflowDocuments
import dev.akkraizen.mnema.core.testing.FakeTimeProvider
import dev.akkraizen.mnema.core.testing.InMemoryGraphStorage
import dev.akkraizen.mnema.core.testing.InMemoryVaultStore
import dev.akkraizen.mnema.core.testing.SingleDispatcherProvider
import dev.akkraizen.mnema.core.vault.VaultSession
import dev.akkraizen.mnema.core.vault.VaultState
import dev.akkraizen.mnema.infra.crypto.sodium.SodiumCrypto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TelegramViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val crypto = runBlocking { SodiumCrypto.initialize() }

    private class Documents(private val crypto: Crypto) : WorkflowDocuments {
        private val map = linkedMapOf<RecordId, ByteArray>()

        override suspend fun all(): Map<RecordId, ByteArray> = map.mapValues { it.value.copyOf() }

        override suspend fun save(id: RecordId?, content: ByteArray): RecordId = (id ?: RecordId.random(crypto)).also { map[it] = content.copyOf() }

        override suspend fun delete(id: RecordId) {
            map.remove(id)
        }
    }

    private class Telegram : TelegramGateway, TelegramConnection {
        var phone = "70000000001"
        val sessions = mutableListOf(
            ActiveTelegramSession(1, current = true, passwordPending = false, "Mnema 1.0", "Mnema", "", "", "", 0, 0),
            ActiveTelegramSession(2, current = false, passwordPending = false, "Telegram Desktop", "PC", "Windows", "Somewhere", "192.0.2.1", 0, 0),
        )
        override val isSupported = true
        override val state: StateFlow<TelegramAuthState> = MutableStateFlow(TelegramAuthState.READY)

        override suspend fun open(credentials: TelegramApiCredentials, session: TelegramSessionData): TelegramConnection = this

        override suspend fun submitPhone(e164: String) = Unit

        override suspend fun submitCode(code: String) = Unit

        override suspend fun submitPassword(password: SecretChars) = Unit

        override suspend fun currentPhone(): String = phone

        override suspend fun security() = TelegramSecurity(hasPassword = true, hasRecoveryEmail = false, recoveryEmailPending = true, selfDestructDays = 180)

        override suspend fun activeSessions(): List<ActiveTelegramSession> = sessions.toList()

        override suspend fun terminateSession(id: Long) {
            if (sessions.firstOrNull { it.id == id }?.current != false) throw TelegramException.Failed(400)
            sessions.removeAll { it.id == id }
        }

        override suspend fun close() = TelegramSessionData(SecretBytes.copyOf(ByteArray(32)), SecretBytes.copyOf(ByteArray(0)))
    }

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `the screen reads the current number and counts the rental down`() = runTest(dispatcher) {
        val time = FakeTimeProvider(nowMillis = CalendarDate(2026, 12, 6).toEpochMillisUtc())
        val session = VaultSession(InMemoryVaultStore(), crypto, SingleDispatcherProvider(dispatcher), time, backgroundScope)
        session.create(SecretChars.copyOf("master password".toCharArray()))
        val account = session.addItem(Login("Telegram"))
        val old = session.addItem(PhoneNumber("Старый", "+7 000 000-00-01", expiresAtMillis = CalendarDate(2026, 12, 10).toEpochMillisUtc()))
        val new = session.addItem(PhoneNumber("Новый", "+7 000 000-00-02", expiresAtMillis = CalendarDate(2027, 1, 5).toEpochMillisUtc()))
        val documents = Documents(crypto)
        val gateway = Telegram()
        val graph = InMemoryGraphStorage()
        val telegram = TelegramAccounts(documents, gateway, crypto)
        val model = TelegramViewModel(session, TelegramNumbers(session, documents, graph, time), telegram, time)

        model.onIntent(TelegramIntent.ConfigureApi("abc", SecretChars.copyOf("hash".toCharArray())))
        assertEquals(TelegramError.INVALID_API, model.state.value.error)
        model.onIntent(TelegramIntent.ConfigureApi("12345", SecretChars.copyOf("hash".toCharArray())))
        assertEquals(true, model.state.value.telegramConfigured)
        assertEquals(listOf("Telegram"), model.state.value.choices.map { it.title })

        model.onIntent(TelegramIntent.Select(account.id))
        assertEquals(TelegramNumberTerm.NOT_CHECKED, model.state.value.selected?.term)
        model.onIntent(TelegramIntent.CheckNumber)
        assertEquals(TelegramError.TELEGRAM_FAILED, model.state.value.error)
        model.onIntent(TelegramIntent.Connect(SecretChars.copyOf("wrong".toCharArray())))
        assertEquals(TelegramError.WRONG_MASTER_PASSWORD, model.state.value.error)
        model.onIntent(TelegramIntent.Connect(SecretChars.copyOf("master password".toCharArray())))
        assertEquals(TelegramAuthState.READY, model.state.value.connection)
        var selected = model.state.value.selected!!
        assertEquals("+70000000001", selected.phone)
        assertEquals("Старый", selected.number)
        assertEquals(TelegramNumberTerm.RENTED, selected.term)
        assertEquals(4L, selected.daysLeft)
        assertEquals(TelegramSecurity(hasPassword = true, hasRecoveryEmail = false, recoveryEmailPending = true, selfDestructDays = 180), model.state.value.selected?.security)
        assertTrue(GraphEdge(account.id, old.id, EdgeType.USES_NUMBER) in graph.graph.value.edges)

        gateway.phone = "70000000002"
        model.onIntent(TelegramIntent.CheckNumber)
        selected = model.state.value.selected!!
        assertEquals("Новый", selected.number)
        assertEquals(30L, selected.daysLeft)
        assertEquals("Старый · +7 000 000-00-01", selected.previousNumber)
        assertEquals(CalendarDate(2026, 12, 6), selected.changedOn)
        assertTrue(GraphEdge(account.id, new.id, EdgeType.USES_NUMBER) in graph.graph.value.edges)

        model.onIntent(TelegramIntent.ReleasePrevious)
        assertEquals(null, model.state.value.selected?.previousNumber)
        assertEquals(NumberStatus.RELEASED, ((session.state.value as VaultState.Unlocked).items.single { it.id == old.id }.payload as PhoneNumber).status)

        gateway.phone = "70000000009"
        model.onIntent(TelegramIntent.CheckNumber)
        assertEquals(TelegramNumberTerm.NOT_IN_VAULT, model.state.value.selected?.term)

        model.onIntent(TelegramIntent.LoadSessions)
        assertEquals(listOf(1L, 2L), model.state.value.sessions?.map { it.id })
        model.onIntent(TelegramIntent.TerminateSession(1))
        assertEquals(TelegramError.TELEGRAM_FAILED, model.state.value.error)
        model.onIntent(TelegramIntent.DismissError)
        model.onIntent(TelegramIntent.TerminateSession(2))
        assertEquals(listOf(1L), model.state.value.sessions?.map { it.id })
        model.onIntent(TelegramIntent.Disconnect)
        assertEquals(null, model.state.value.connection)
        assertEquals(null, model.state.value.sessions)
        assertEquals(true, account.id in telegram.sessionAccounts())

        model.onIntent(TelegramIntent.Select(null))
        assertEquals(null, model.state.value.selected)
        assertEquals(listOf("Telegram"), model.state.value.accounts.map { it.account })
    }
}
