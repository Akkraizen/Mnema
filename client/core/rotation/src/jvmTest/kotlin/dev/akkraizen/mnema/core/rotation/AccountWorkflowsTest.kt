package dev.akkraizen.mnema.core.rotation

import dev.akkraizen.mnema.core.common.SecretChars
import dev.akkraizen.mnema.core.graph.AccountGraph
import dev.akkraizen.mnema.core.graph.EdgeType
import dev.akkraizen.mnema.core.graph.GraphEdge
import dev.akkraizen.mnema.core.model.EmailAddress
import dev.akkraizen.mnema.core.model.Login
import dev.akkraizen.mnema.core.model.PhoneNumber
import dev.akkraizen.mnema.core.model.Secret
import dev.akkraizen.mnema.core.testing.FakeTimeProvider
import dev.akkraizen.mnema.core.testing.InMemoryGraphStorage
import dev.akkraizen.mnema.core.testing.InMemoryVaultStore
import dev.akkraizen.mnema.core.testing.SingleDispatcherProvider
import dev.akkraizen.mnema.core.vault.VaultSession
import dev.akkraizen.mnema.core.vault.VaultState
import dev.akkraizen.mnema.infra.crypto.sodium.SodiumCrypto
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AccountWorkflowsTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val crypto = runBlocking { SodiumCrypto.initialize() }
    private val time = FakeTimeProvider(nowMillis = 1_000)

    private suspend fun TestScope.session(): VaultSession {
        val session = VaultSession(InMemoryVaultStore(), crypto, SingleDispatcherProvider(dispatcher), time, backgroundScope)
        session.create(SecretChars.copyOf("master password".toCharArray()))
        return session
    }

    private fun VaultSession.payload(title: String) = (state.value as VaultState.Unlocked).items.single { it.payload.title == title }.payload

    private fun Secret?.text() = this?.read { it.concatToString() }

    @Test
    fun `a password change keeps the old password until the site change is confirmed`() = runTest(dispatcher) {
        val session = session()
        val login = session.addItem(Login("Forum", password = Secret.fromText("old")))
        val documents = InMemoryWorkflowDocuments(crypto)
        val engine = PasswordChangeEngine(session, documents, time)
        val change = engine.start(login.id, Secret.fromText("new"))
        assertFailsWith<RotationException.AlreadyRunning> { engine.start(login.id, Secret.fromText("other")) }
        assertEquals("old", (session.payload("Forum") as Login).password.text())

        val resumed = PasswordChangeEngine(session, documents, time).changeFor(login.id)!!
        assertEquals("new", resumed.pendingPassword.text())
        assertEquals(PasswordChangeStep.PENDING, resumed.step)

        time.nowMillis = 5_000
        engine.confirmChanged(change.id)
        val saved = session.payload("Forum") as Login
        assertEquals("new", saved.password.text())
        assertEquals(5_000, saved.passwordChangedAtMillis)
        assertEquals(listOf("old"), saved.passwordHistory.map { it.password.text() })
        assertNull(engine.changeFor(login.id))
    }

    @Test
    fun `a pending change can be cancelled and only logins and mailboxes qualify`() = runTest(dispatcher) {
        val session = session()
        val mailbox = session.addItem(EmailAddress("Mail", "owner@example.test", password = Secret.fromText("old")))
        val card = session.addItem(PhoneNumber("Number", "+10000000001"))
        val engine = PasswordChangeEngine(session, InMemoryWorkflowDocuments(crypto), time)
        assertFailsWith<RotationException.InvalidAccount> { engine.start(card.id, Secret.fromText("x")) }
        assertFailsWith<RotationException.InvalidAccount> { engine.start(mailbox.id, Secret.fromText("")) }
        val change = engine.start(mailbox.id, Secret.fromText("new"))
        engine.cancel(change.id)
        assertNull(engine.changeFor(mailbox.id))
        assertEquals("old", (session.payload("Mail") as EmailAddress).password.text())
    }

    @Test
    fun `a compromise lists the account first and then whatever it can open, channels before leaves`() = runTest(dispatcher) {
        val session = session()
        val mail = session.addItem(EmailAddress("Mail", "owner@example.test"))
        val backup = session.addItem(EmailAddress("Backup", "backup@example.test"))
        val shop = session.addItem(Login("Shop"))
        val bank = session.addItem(Login("Bank"))
        val phone = session.addItem(PhoneNumber("Phone", "+10000000000"))
        val graph = InMemoryGraphStorage()
        graph.save(
            AccountGraph(
                listOf(
                    GraphEdge(shop.id, backup.id, EdgeType.RECOVERS_WITH),
                    GraphEdge(backup.id, mail.id, EdgeType.FORWARDS_TO),
                    GraphEdge(bank.id, mail.id, EdgeType.USES_EMAIL),
                    GraphEdge(bank.id, phone.id, EdgeType.USES_NUMBER),
                ),
            ),
        )
        val playbook = CompromisePlaybook(session, InMemoryWorkflowDocuments(crypto), graph, time)
        var compromise = playbook.start(mail.id)
        assertEquals(listOf(mail.id, backup.id, bank.id, shop.id), compromise.steps.map { it.itemId })
        assertEquals(compromise.id, playbook.start(mail.id).id)
        compromise = playbook.setDone(compromise.id, mail.id, true)
        assertEquals(backup.id, compromise.next!!.itemId)
        compromise.steps.forEach { compromise = playbook.setDone(compromise.id, it.itemId, true) }
        assertTrue(compromise.finished)
        playbook.close(compromise.id)
        assertTrue(playbook.playbooks().isEmpty())
    }
}
