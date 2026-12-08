package dev.akkraizen.mnema.core.sync

import dev.akkraizen.mnema.core.common.SecretChars
import dev.akkraizen.mnema.core.crypto.RecordKind
import dev.akkraizen.mnema.core.graph.AccountGraph
import dev.akkraizen.mnema.core.graph.EdgeType
import dev.akkraizen.mnema.core.graph.GraphCodec
import dev.akkraizen.mnema.core.graph.GraphEdge
import dev.akkraizen.mnema.core.model.Login
import dev.akkraizen.mnema.core.model.SecureNote
import dev.akkraizen.mnema.core.model.Secret
import dev.akkraizen.mnema.core.testing.FakeTimeProvider
import dev.akkraizen.mnema.core.testing.InMemorySettingsStore
import dev.akkraizen.mnema.core.testing.InMemoryVaultStore
import dev.akkraizen.mnema.core.testing.SingleDispatcherProvider
import dev.akkraizen.mnema.core.vault.VaultSession
import dev.akkraizen.mnema.core.vault.VaultState
import dev.akkraizen.mnema.infra.crypto.sodium.SodiumCrypto
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class SyncEngineTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val crypto = runBlocking { SodiumCrypto.initialize() }
    private val server = FakeSyncServer()

    private inner class Device(scope: CoroutineScope) {
        val store = InMemoryVaultStore()
        val settings = InMemorySettingsStore()
        val session = VaultSession(store, crypto, SingleDispatcherProvider(dispatcher), FakeTimeProvider(), scope)
        val engine = SyncEngine(session, store, store, settings, server, crypto, SingleDispatcherProvider(dispatcher), FakeTimeProvider())

        val titles: List<String>
            get() = (session.state.value as VaultState.Unlocked).items.map { it.payload.title }.sorted()
    }

    private fun password(text: String = "master password") = SecretChars.copyOf(text.toCharArray())

    private suspend fun TestScope.pair(): Pair<Device, Device> {
        val laptop = Device(backgroundScope)
        laptop.session.create(password())
        laptop.session.addItem(Login("Почта", username = "owner"))
        laptop.engine.connect(URL, FakeSyncServer.SETUP_TOKEN, "Laptop")
        val phone = Device(backgroundScope)
        phone.session.load()
        assertFalse(phone.engine.join(URL, password(), "Phone"))
        assertEquals(SyncStatus.AwaitingApproval, phone.engine.status.value)
        val pending = laptop.engine.devices().single { !it.approved }
        laptop.engine.approve(pending.id)
        assertTrue(phone.engine.join(URL, password(), "Phone"))
        return laptop to phone
    }

    @Test
    fun `a second device joins after approval and sees the vault`() = runTest(dispatcher) {
        val (laptop, phone) = pair()
        assertEquals(1, server.recordCount)
        assertEquals(listOf("Почта"), phone.titles)
        assertIs<SyncStatus.Idle>(phone.engine.status.value)
        assertEquals(listOf("Laptop", "Phone"), laptop.engine.devices().map { it.name })
    }

    @Test
    fun `a revoked session waits for a one-time code once the second factor is on`() = runTest(dispatcher) {
        val (laptop, phone) = pair()
        laptop.engine.beginSecondFactor().use { assertEquals("SHA256", it.algorithm) }
        laptop.engine.confirmSecondFactor("123456")
        assertTrue(laptop.engine.secondFactorEnabled())
        server.revokeAllSessions()
        phone.engine.sync()
        assertEquals(SyncStatus.NeedsSecondFactor, phone.engine.status.value)
        phone.engine.signInWithCode("123456")
        assertIs<SyncStatus.Idle>(phone.engine.status.value)
    }

    @Test
    fun `joining with the second factor on needs the code`() = runTest(dispatcher) {
        val laptop = Device(backgroundScope)
        laptop.session.create(password())
        laptop.engine.connect(URL, FakeSyncServer.SETUP_TOKEN, "Laptop")
        laptop.engine.confirmSecondFactor("654321")
        val phone = Device(backgroundScope)
        phone.session.load()
        kotlin.test.assertFailsWith<SyncException.SecondFactorRequired> { phone.engine.join(URL, password(), "Phone") }
        kotlin.test.assertFailsWith<SyncException.SecondFactorInvalid> { phone.engine.join(URL, password(), "Phone", "000000") }
        assertFalse(phone.engine.join(URL, password(), "Phone", "654321"))
    }

    @Test
    fun `changes and deletions travel both ways`() = runTest(dispatcher) {
        val (laptop, phone) = pair()
        val bank = phone.session.addItem(Login("Банк", password = Secret.fromText("p")))
        phone.engine.sync()
        laptop.engine.sync()
        assertEquals(listOf("Банк", "Почта"), laptop.titles)

        laptop.session.deleteItem(bank.id)
        laptop.engine.sync()
        phone.engine.sync()
        assertEquals(listOf("Почта"), phone.titles)
        assertEquals(listOf(bank.id), (phone.session.state.value as VaultState.Unlocked).trash.map { it.id })
        assertTrue(phone.store.pending().isEmpty())

        phone.session.purgeItem(bank.id)
        phone.engine.sync()
        laptop.engine.sync()
        assertTrue((laptop.session.state.value as VaultState.Unlocked).trash.isEmpty())
    }

    @Test
    fun `an evicted record stays on the server and a full resync brings it back`() = runTest(dispatcher) {
        val (laptop, phone) = pair()
        val bank = phone.session.addItem(Login("Банк", password = Secret.fromText("p")), tags = listOf("travel"))
        assertTrue(phone.engine.syncNow())

        val record = dev.akkraizen.mnema.core.crypto.RecordId.parse(bank.id.value)
        assertTrue(phone.engine.pendingIds().isEmpty())
        phone.session.evict(listOf(bank.id))
        assertEquals(listOf("Почта"), phone.titles)
        assertTrue(phone.store.pending().isEmpty())
        assertTrue(phone.engine.syncNow())
        assertEquals(listOf("Почта"), phone.titles)
        assertEquals(2, server.recordCount)
        laptop.engine.sync()
        assertEquals(listOf("Банк", "Почта"), laptop.titles)

        phone.engine.forget(listOf(record))
        assertTrue(phone.engine.resync())
        assertEquals(listOf("Банк", "Почта"), phone.titles)
    }

    @Test
    fun `a conflicting edit keeps both versions`() = runTest(dispatcher) {
        val (laptop, phone) = pair()
        val mail = laptop.titles.let { (laptop.session.state.value as VaultState.Unlocked).items.single() }
        laptop.session.updateItem(mail.id, Login("Почта", username = "laptop"))
        phone.session.updateItem(mail.id, Login("Почта", username = "phone"))
        laptop.engine.sync()
        phone.engine.sync()
        laptop.engine.sync()

        val usernames = { device: Device -> (device.session.state.value as VaultState.Unlocked).items.map { (it.payload as Login).username }.sorted() }
        assertEquals(listOf("laptop", "phone"), usernames(phone))
        assertEquals(listOf("laptop", "phone"), usernames(laptop))
    }

    @Test
    fun `graph edits from two devices are merged`() = runTest(dispatcher) {
        val (laptop, phone) = pair()
        val a = laptop.session.addItem(SecureNote("A", Secret.fromText("a")))
        val b = laptop.session.addItem(SecureNote("B", Secret.fromText("b")))
        laptop.engine.sync()
        phone.engine.sync()
        val graphId = laptop.session.graphDocumentId()
        laptop.session.writeDocument(RecordKind.GRAPH, graphId, GraphCodec.encode(AccountGraph(listOf(GraphEdge(a.id, b.id, EdgeType.RECOVERS_WITH)))))
        laptop.engine.sync()
        phone.session.writeDocument(RecordKind.GRAPH, graphId, GraphCodec.encode(AccountGraph(listOf(GraphEdge(b.id, a.id, EdgeType.SIGNS_IN_WITH)))))
        phone.engine.sync()
        laptop.engine.sync()

        val graph = GraphCodec.decode(laptop.session.readDocument(graphId)!!)
        assertEquals(2, graph.edges.size)
    }

    @Test
    fun `a password change moves to the server and locks the other device`() = runTest(dispatcher) {
        val (laptop, phone) = pair()
        laptop.session.changeMasterPassword(password(), password("new password"))
        laptop.engine.sync()
        assertIs<SyncStatus.Idle>(laptop.engine.status.value)

        phone.engine.sync()
        assertEquals(VaultState.Locked, phone.session.state.value)
        phone.session.unlock(password("new password"))
        phone.engine.sync()
        assertIs<SyncStatus.Idle>(phone.engine.status.value)
        assertEquals(listOf("Почта"), phone.titles)
    }

    @Test
    fun `an unreachable server is reported and changes wait`() = runTest(dispatcher) {
        val (laptop, phone) = pair()
        server.online = false
        laptop.session.addItem(Login("Форум"))
        laptop.engine.sync()
        assertEquals(SyncStatus.Failed(SyncFailure.UNREACHABLE), laptop.engine.status.value)
        server.online = true
        laptop.engine.sync()
        phone.engine.sync()
        assertEquals(listOf("Почта", "Форум"), phone.titles)
    }

    @Test
    fun `disconnecting forgets the server`() = runTest(dispatcher) {
        val (laptop, _) = pair()
        laptop.engine.disconnect()
        assertEquals(SyncStatus.Disconnected, laptop.engine.status.value)
        assertEquals(null, laptop.engine.serverAddress())
        assertEquals(null, laptop.session.readLocalSecret())
    }

    private companion object {
        const val URL = "https://vault.example.test"
    }
}
