package dev.akkraizen.mnema.presentation.rotation

import dev.akkraizen.mnema.core.common.SecretChars
import dev.akkraizen.mnema.core.crypto.Crypto
import dev.akkraizen.mnema.core.crypto.RecordId
import dev.akkraizen.mnema.core.generator.PasswordGenerator
import dev.akkraizen.mnema.core.graph.AccountGraph
import dev.akkraizen.mnema.core.graph.EdgeType
import dev.akkraizen.mnema.core.graph.GraphEdge
import dev.akkraizen.mnema.core.model.EmailAddress
import dev.akkraizen.mnema.core.model.ItemStatus
import dev.akkraizen.mnema.core.model.Login
import dev.akkraizen.mnema.core.model.Secret
import dev.akkraizen.mnema.core.rotation.AccountDeletionEngine
import dev.akkraizen.mnema.core.rotation.CompromisePlaybook
import dev.akkraizen.mnema.core.rotation.DeletionStepKind
import dev.akkraizen.mnema.core.rotation.PasswordChangeEngine
import dev.akkraizen.mnema.core.rotation.PasswordChangeStep
import dev.akkraizen.mnema.core.rotation.WorkflowDocuments
import dev.akkraizen.mnema.core.testing.FakeClipboard
import dev.akkraizen.mnema.core.testing.FakeTimeProvider
import dev.akkraizen.mnema.core.testing.InMemoryGraphStorage
import dev.akkraizen.mnema.core.testing.InMemoryVaultStore
import dev.akkraizen.mnema.core.testing.SingleDispatcherProvider
import dev.akkraizen.mnema.core.vault.SecretClipboard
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
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WorkflowsViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val crypto = runBlocking { SodiumCrypto.initialize() }
    private val time = FakeTimeProvider()

    private class Documents(private val crypto: Crypto) : WorkflowDocuments {
        private val map = linkedMapOf<RecordId, ByteArray>()

        override suspend fun all(): Map<RecordId, ByteArray> = map.mapValues { it.value.copyOf() }

        override suspend fun save(id: RecordId?, content: ByteArray): RecordId = (id ?: RecordId.random(crypto)).also { map[it] = content.copyOf() }

        override suspend fun delete(id: RecordId) {
            map.remove(id)
        }
    }

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `a generated password waits masked until the owner confirms the change`() = runTest(dispatcher) {
        val session = VaultSession(InMemoryVaultStore(), crypto, SingleDispatcherProvider(dispatcher), time, backgroundScope)
        session.create(SecretChars.copyOf("master password".toCharArray()))
        val login = session.addItem(Login("Forum", password = Secret.fromText("old"), urls = listOf("https://forum.example.test")))
        val mail = session.addItem(EmailAddress("Mail", "owner@example.test"))
        val graph = InMemoryGraphStorage(AccountGraph(listOf(GraphEdge(login.id, mail.id, EdgeType.USES_EMAIL))))
        val documents = Documents(crypto)
        val clipboard = FakeClipboard()
        val model = WorkflowsViewModel(
            session,
            PasswordChangeEngine(session, documents, time),
            CompromisePlaybook(session, documents, graph, time),
            PasswordGenerator(crypto),
            SecretClipboard(clipboard, backgroundScope),
            AccountDeletionEngine(session, documents, graph, time),
        )

        model.onIntent(WorkflowsIntent.StartPasswordChange(login.id))
        val change = model.state.value.changes.single()
        assertEquals("Forum", change.title)
        assertEquals(listOf("https://forum.example.test"), change.urls)
        assertNull(change.pending)
        model.onIntent(WorkflowsIntent.RevealPending(change.id))
        val pending = model.state.value.changes.single().pending!!
        assertTrue(pending.length >= 16)
        model.onIntent(WorkflowsIntent.CopyPending(change.id))
        assertEquals(pending, clipboard.content)
        assertEquals(PasswordChangeStep.PENDING, model.state.value.changes.single().step)

        model.onIntent(WorkflowsIntent.ConfirmChanged(change.id))
        assertTrue(model.state.value.changes.isEmpty())
        val saved = (session.state.value as VaultState.Unlocked).items.single { it.id == login.id }.payload as Login
        assertEquals(pending, saved.password!!.read { it.concatToString() })
        assertNotEquals("old", pending)

        model.onIntent(WorkflowsIntent.StartCompromise(mail.id))
        val compromise = model.state.value.compromises.single()
        assertEquals(listOf("Mail", "Forum"), compromise.steps.map { it.title })
        assertTrue(compromise.steps.first().compromised)
        model.onIntent(WorkflowsIntent.SetStepDone(compromise.id, mail.id, true))
        assertTrue(model.state.value.compromises.single().steps.first().done)
        model.onIntent(WorkflowsIntent.CloseCompromise(compromise.id))
        assertTrue(model.state.value.compromises.isEmpty())

        model.onIntent(WorkflowsIntent.StartDeletion(mail.id))
        val deletion = model.state.value.deletions.single()
        assertEquals("Mail", deletion.title)
        assertEquals(listOf(DeletionStepKind.MOVE_DEPENDENT, DeletionStepKind.DELETE_ON_SITE), deletion.steps.map { it.kind })
        assertEquals("Forum", deletion.steps.first().title)
        model.onIntent(WorkflowsIntent.FinishDeletion(deletion.id))
        assertEquals(WorkflowsError.FAILED, model.state.value.error)
        deletion.steps.forEach { model.onIntent(WorkflowsIntent.SetDeletionStepDone(deletion.id, it.index, true)) }
        assertTrue(model.state.value.deletions.single().ready)
        model.onIntent(WorkflowsIntent.FinishDeletion(deletion.id))
        assertTrue(model.state.value.deletions.isEmpty())
        assertEquals(ItemStatus.CLOSED, (session.state.value as VaultState.Unlocked).items.single { it.id == mail.id }.status)
        assertTrue(graph.graph.value.edges.isEmpty())
    }
}
