package dev.akkraizen.mnema.core.rotation

import dev.akkraizen.mnema.core.common.SecretChars
import dev.akkraizen.mnema.core.graph.AccountGraph
import dev.akkraizen.mnema.core.graph.EdgeType
import dev.akkraizen.mnema.core.graph.GraphEdge
import dev.akkraizen.mnema.core.model.EmailAddress
import dev.akkraizen.mnema.core.model.Item
import dev.akkraizen.mnema.core.model.ItemId
import dev.akkraizen.mnema.core.model.ItemStatus
import dev.akkraizen.mnema.core.model.License
import dev.akkraizen.mnema.core.model.Login
import dev.akkraizen.mnema.core.model.MonthlyDate
import dev.akkraizen.mnema.core.model.NumberStatus
import dev.akkraizen.mnema.core.model.PhoneNumber
import dev.akkraizen.mnema.core.model.Price
import dev.akkraizen.mnema.core.model.Server
import dev.akkraizen.mnema.core.model.YearlyDate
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
import kotlin.test.assertTrue

class AccountLifecycleTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val crypto = runBlocking { SodiumCrypto.initialize() }
    private val time = FakeTimeProvider(nowMillis = 1_000)
    private val day = 86_400_000L

    private suspend fun TestScope.session(): VaultSession {
        val session = VaultSession(InMemoryVaultStore(), crypto, SingleDispatcherProvider(dispatcher), time, backgroundScope)
        session.create(SecretChars.copyOf("master password".toCharArray()))
        return session
    }

    private fun VaultSession.item(id: ItemId) = (state.value as VaultState.Unlocked).items.single { it.id == id }

    @Test
    fun `deleting an account moves dependents first, detaches its channels and closes the item at the end`() = runTest(dispatcher) {
        val session = session()
        val mail = session.addItem(EmailAddress("Old mail", "old@example.test"))
        val phone = session.addItem(PhoneNumber("Phone", "+10000000000"))
        val shop = session.addItem(Login("Shop"))
        val forum = session.addItem(Login("Forum"))
        val backup = session.addItem(EmailAddress("Backup", "backup@example.test"))
        val graph = InMemoryGraphStorage(
            AccountGraph(
                listOf(
                    GraphEdge(shop.id, mail.id, EdgeType.USES_EMAIL),
                    GraphEdge(forum.id, mail.id, EdgeType.SIGNS_IN_WITH),
                    GraphEdge(mail.id, phone.id, EdgeType.USES_NUMBER),
                    GraphEdge(mail.id, backup.id, EdgeType.RECOVERS_WITH),
                    GraphEdge(shop.id, phone.id, EdgeType.USES_NUMBER),
                ),
            ),
        )
        val documents = InMemoryWorkflowDocuments(crypto)
        val engine = AccountDeletionEngine(session, documents, graph, time)
        var deletion = engine.start(mail.id)
        assertEquals(
            listOf(
                DeletionStepKind.MOVE_DEPENDENT to shop.id,
                DeletionStepKind.MOVE_DEPENDENT to forum.id,
                DeletionStepKind.DETACH_CHANNEL to phone.id,
                DeletionStepKind.DETACH_CHANNEL to backup.id,
                DeletionStepKind.DELETE_ON_SITE to null,
            ),
            deletion.steps.map { it.kind to it.itemId },
        )
        assertEquals(deletion.id, engine.start(mail.id).id)
        assertFailsWith<RotationException.WrongStep> { engine.finish(deletion.id) }

        deletion.steps.indices.forEach { deletion = AccountDeletionEngine(session, documents, graph, time).setDone(deletion.id, it, true) }
        assertTrue(deletion.ready)
        engine.finish(deletion.id)

        assertEquals(ItemStatus.CLOSED, session.item(mail.id).status)
        assertEquals(setOf(GraphEdge(shop.id, phone.id, EdgeType.USES_NUMBER)), graph.graph.value.edges)
        assertTrue(engine.deletions().isEmpty())
    }

    @Test
    fun `only logins and mailboxes can be deleted and a cancelled deletion leaves the item alone`() = runTest(dispatcher) {
        val session = session()
        val phone = session.addItem(PhoneNumber("Phone", "+10000000000"))
        val login = session.addItem(Login("Forum"))
        val engine = AccountDeletionEngine(session, InMemoryWorkflowDocuments(crypto), InMemoryGraphStorage(), time)
        assertFailsWith<RotationException.InvalidAccount> { engine.start(phone.id) }
        val deletion = engine.start(login.id)
        assertEquals(listOf(DeletionStepKind.DELETE_ON_SITE), deletion.steps.map { it.kind })
        engine.cancel(deletion.id)
        assertTrue(engine.deletions().isEmpty())
        assertEquals(ItemStatus.ACTIVE, session.item(login.id).status)
    }

    @Test
    fun `tag rotation policies are stored per tag, ignore case and merge copies from two devices`() = runTest(dispatcher) {
        session()
        val documents = InMemoryWorkflowDocuments(crypto)
        val policies = PasswordRotationPolicies(documents)
        policies.set("Banks", 90)
        policies.set(" work ", 30)
        policies.set("banks", 60)
        assertEquals(mapOf("banks" to 60, "work" to 30), policies.byTag())
        val other = WorkflowCodec.encode(WorkflowDocument.RotationPolicyRecord(listOf(WorkflowDocument.TagRotationRecord("Work", 14), WorkflowDocument.TagRotationRecord("home", 365))))
        documents.save(null, other)
        assertEquals(mapOf("banks" to 60, "work" to 14, "home" to 365), policies.byTag().mapKeys { it.key.lowercase() })
        policies.set("home", null)
        assertEquals(mapOf("banks" to 60, "work" to 14), policies.byTag().mapKeys { it.key.lowercase() })
        assertEquals(1, documents.all().size)
        policies.set("banks", null)
        policies.set("work", null)
        assertTrue(documents.all().isEmpty())
        assertFailsWith<RotationException.InvalidAccount> { policies.set("banks", 0) }
    }

    @Test
    fun `spending adds up recurring prices per currency and the payments due within thirty days`() {
        val now = 10_000 * day
        var counter = 0
        fun item(payload: dev.akkraizen.mnema.core.model.ItemPayload, status: ItemStatus = ItemStatus.ACTIVE) =
            Item(ItemId.parse("00000000-0000-4000-8000-${(++counter).toString().padStart(12, '0')}"), payload, 0, 0, status = status)
        val items = listOf(
            item(PhoneNumber("SIM", "+10000000001", expiresAtMillis = now + 5 * day, renewalDays = 30, price = Price(36_000, "RUB"))),
            item(Server("VPS", monthly = MonthlyDate(1), price = Price(500, "USD"))),
            item(License("Editor", yearly = YearlyDate(1, 1), price = Price(6_000, "USD"))),
            item(License("Once", expiresAtMillis = now + 3 * day, price = Price(1_000, "USD"))),
            item(License("Forever", noExpiry = true, price = Price(9_900, "USD"))),
            item(PhoneNumber("Released", "+10000000002", status = NumberStatus.RELEASED, renewalDays = 30, expiresAtMillis = now + 2 * day, price = Price(10_000, "RUB"))),
            item(Server("Closed", monthly = MonthlyDate(1), price = Price(700, "EUR")), status = ItemStatus.CLOSED),
        )
        val spending = SpendingSummary.of(items, now)
        assertEquals(
            listOf(
                CurrencySpending("RUB", 36_500, 438_000, 36_000),
                CurrencySpending("USD", 1_000, 12_000, 1_500),
            ),
            spending,
        )
        assertEquals(Price(36_000, "RUB"), ExpiryTracker.entries(items, now).first { it.title == "SIM" }.price)
    }
}
