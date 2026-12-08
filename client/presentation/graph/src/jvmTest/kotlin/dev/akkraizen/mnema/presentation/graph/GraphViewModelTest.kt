package dev.akkraizen.mnema.presentation.graph

import dev.akkraizen.mnema.core.common.SecretChars
import dev.akkraizen.mnema.core.graph.EdgeType
import dev.akkraizen.mnema.core.model.Login
import dev.akkraizen.mnema.core.model.PhoneNumber
import dev.akkraizen.mnema.core.testing.FakeTimeProvider
import dev.akkraizen.mnema.core.testing.InMemoryGraphStorage
import dev.akkraizen.mnema.core.testing.InMemoryVaultStore
import dev.akkraizen.mnema.core.testing.SingleDispatcherProvider
import dev.akkraizen.mnema.core.vault.VaultSession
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
import kotlin.test.assertTrue

class GraphViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val crypto = runBlocking { SodiumCrypto.initialize() }

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `links are added, analysed and removed`() = runTest(dispatcher) {
        val session = VaultSession(InMemoryVaultStore(), crypto, SingleDispatcherProvider(dispatcher), FakeTimeProvider(), backgroundScope)
        session.create(SecretChars.copyOf("master password".toCharArray()))
        val mail = session.addItem(Login("Почта"))
        val phone = session.addItem(PhoneNumber("Номер", "+7 000 000-00-01"))
        val bank = session.addItem(Login("Банк"))
        val storage = InMemoryGraphStorage()
        val model = GraphViewModel(session, storage)

        model.onIntent(GraphIntent.Select(mail.id))
        model.onIntent(GraphIntent.Link(EdgeType.RECOVERS_WITH, phone.id))
        model.onIntent(GraphIntent.Select(phone.id))
        model.onIntent(GraphIntent.Link(EdgeType.RECOVERS_WITH, mail.id))
        model.onIntent(GraphIntent.Select(bank.id))
        model.onIntent(GraphIntent.Link(EdgeType.USES_NUMBER, phone.id))
        model.onIntent(GraphIntent.Link(EdgeType.USES_NUMBER, bank.id))

        assertEquals(3, model.state.value.edgeCount)
        assertEquals(listOf(phone.id), model.state.value.outgoing.map { it.other.id })
        assertEquals(1, model.state.value.cycles.size)

        model.onIntent(GraphIntent.Select(phone.id))
        assertEquals(setOf(mail.id, bank.id), model.state.value.incoming.map { it.other.id }.toSet())
        assertEquals(listOf("Банк", "Почта"), model.state.value.blastRadius.map { it.title })
        assertTrue(model.state.value.weakPoints.any { it.node.id == phone.id && it.dependents.size == 2 })

        model.onIntent(GraphIntent.Unlink(model.state.value.outgoing.single().edge))
        assertTrue(model.state.value.cycles.isEmpty())

        session.deleteItem(bank.id)
        assertEquals(1, model.state.value.edgeCount)
    }

    @Test
    fun `detected links are suggested until accepted or dismissed`() = runTest(dispatcher) {
        val session = VaultSession(InMemoryVaultStore(), crypto, SingleDispatcherProvider(dispatcher), FakeTimeProvider(), backgroundScope)
        session.create(SecretChars.copyOf("master password".toCharArray()))
        val phone = session.addItem(PhoneNumber("Номер", "+7 000 000-00-01"))
        val telegram = session.addItem(Login("Telegram", username = "+7 000 000-00-01"))
        val other = session.addItem(PhoneNumber("Второй", "+7 000 000-00-02"))
        val bank = session.addItem(Login("Банк", username = "+7 000 000-00-02"))
        val storage = InMemoryGraphStorage()
        val model = GraphViewModel(session, storage)

        assertEquals(2, model.state.value.suggestions.size)
        val first = model.state.value.suggestions.single { it.from.id == telegram.id }
        assertEquals(phone.id, first.to.id)
        assertEquals(EdgeType.USES_NUMBER, first.edge.type)
        model.onIntent(GraphIntent.AcceptSuggestion(first.edge))
        assertEquals(1, model.state.value.edgeCount)
        assertEquals(listOf(bank.id), model.state.value.suggestions.map { it.from.id })

        model.onIntent(GraphIntent.DismissSuggestion(model.state.value.suggestions.single().edge))
        assertTrue(model.state.value.suggestions.isEmpty())
        assertTrue(GraphViewModel(session, storage).state.value.suggestions.isEmpty())
        assertEquals(1, model.state.value.connections.size)
        assertTrue(model.state.value.connections.none { it.to.id == other.id })
    }

    @Test
    fun `all suggestions can be accepted at once`() = runTest(dispatcher) {
        val session = VaultSession(InMemoryVaultStore(), crypto, SingleDispatcherProvider(dispatcher), FakeTimeProvider(), backgroundScope)
        session.create(SecretChars.copyOf("master password".toCharArray()))
        session.addItem(PhoneNumber("Номер", "+7 000 000-00-01"))
        session.addItem(Login("Telegram", username = "+7 000 000-00-01"))
        session.addItem(Login("WhatsApp", username = "8 000 000-00-01"))
        val model = GraphViewModel(session, InMemoryGraphStorage())
        model.onIntent(GraphIntent.AcceptAllSuggestions)
        assertEquals(2, model.state.value.edgeCount)
        assertTrue(model.state.value.suggestions.isEmpty())
    }
}
