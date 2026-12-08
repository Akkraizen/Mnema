package dev.akkraizen.mnema.presentation.audit

import dev.akkraizen.mnema.core.common.SecretChars
import dev.akkraizen.mnema.core.crypto.RecordId
import dev.akkraizen.mnema.core.graph.audit.AccountBreach
import dev.akkraizen.mnema.core.graph.audit.BreachKeyRejected
import dev.akkraizen.mnema.core.graph.audit.BreachedAccounts
import dev.akkraizen.mnema.core.model.EmailAddress
import dev.akkraizen.mnema.core.rotation.AccountBreachMonitor
import dev.akkraizen.mnema.core.graph.audit.AuditRuleId
import dev.akkraizen.mnema.core.graph.audit.BreachCheck
import dev.akkraizen.mnema.core.graph.audit.BreachCheckUnavailable
import dev.akkraizen.mnema.core.graph.audit.PwnedPasswordsRange
import dev.akkraizen.mnema.core.model.Login
import dev.akkraizen.mnema.core.model.Secret
import dev.akkraizen.mnema.core.common.SecretBytes
import dev.akkraizen.mnema.core.common.TimeProvider
import dev.akkraizen.mnema.core.graph.AccountGraph
import dev.akkraizen.mnema.core.graph.EdgeType
import dev.akkraizen.mnema.core.graph.GraphEdge
import dev.akkraizen.mnema.core.model.PhoneNumber
import dev.akkraizen.mnema.core.rotation.ActiveTelegramSession
import dev.akkraizen.mnema.core.rotation.PasswordRotationPolicies
import dev.akkraizen.mnema.core.rotation.TelegramAuthState
import dev.akkraizen.mnema.core.rotation.TelegramConnection
import dev.akkraizen.mnema.core.rotation.TelegramNumbers
import dev.akkraizen.mnema.core.rotation.TelegramSecurity
import dev.akkraizen.mnema.core.rotation.TelegramSessionData
import dev.akkraizen.mnema.core.rotation.WorkflowDocuments
import dev.akkraizen.mnema.core.testing.FakeTimeProvider
import dev.akkraizen.mnema.core.testing.InMemoryGraphStorage
import dev.akkraizen.mnema.core.testing.InMemoryVaultStore
import dev.akkraizen.mnema.core.testing.SingleDispatcherProvider
import dev.akkraizen.mnema.core.vault.VaultSession
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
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
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AuditViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val crypto = runBlocking { SodiumCrypto.initialize() }
    private var available = true
    private val range = object : PwnedPasswordsRange {
        override suspend fun suffixes(prefix: String): Map<String, Int> {
            if (!available) throw BreachCheckUnavailable("offline")
            return mapOf("1E4C9B93F3F0682250B6CF8331B7EE68FD8" to 3)
        }
    }

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `findings follow the vault and the breach check adds leaked passwords`() = runTest(dispatcher) {
        val time = FakeTimeProvider()
        val session = VaultSession(InMemoryVaultStore(), crypto, SingleDispatcherProvider(dispatcher), time, backgroundScope)
        session.create(SecretChars.copyOf("master password".toCharArray()))
        val model = AuditViewModel(session, InMemoryGraphStorage(), BreachCheck(crypto, range), time, PasswordRotationPolicies(Documents()), numbers(session, time), monitor())
        assertTrue(model.state.value.findings.isEmpty())

        val forum = session.addItem(Login("Форум", password = Secret.fromText("password")))
        assertEquals(setOf(AuditRuleId.WEAK_PASSWORD, AuditRuleId.NO_TWO_FACTOR, AuditRuleId.NO_RECOVERY_PATH), model.state.value.findings.map { it.rule }.toSet())
        assertEquals(listOf(forum.id to "Форум"), model.state.value.findings.first().items)

        model.onIntent(AuditIntent.CheckBreaches)
        assertEquals(BreachStatus.CHECKED, model.state.value.breachStatus)
        assertEquals(1, model.state.value.breachedCount)
        assertEquals(AuditRuleId.BREACHED_PASSWORD, model.state.value.findings.first().rule)

        session.lock()
        assertEquals(BreachStatus.NOT_CHECKED, model.state.value.breachStatus)
        session.unlock(SecretChars.copyOf("master password".toCharArray()))
        available = false
        model.onIntent(AuditIntent.CheckBreaches)
        assertEquals(BreachStatus.FAILED, model.state.value.breachStatus)
    }

    @Test
    fun `tag rotation policies feed the audit`() = runTest(dispatcher) {
        val day = 86_400_000L
        val time = FakeTimeProvider(nowMillis = 1_000 * day)
        val session = VaultSession(InMemoryVaultStore(), crypto, SingleDispatcherProvider(dispatcher), time, backgroundScope)
        session.create(SecretChars.copyOf("master password".toCharArray()))
        val policies = PasswordRotationPolicies(Documents())
        policies.set("banks", 30)
        val model = AuditViewModel(session, InMemoryGraphStorage(), BreachCheck(crypto, range), time, policies, numbers(session, time), monitor())
        val bank = session.addItem(Login("Bank", password = Secret.fromText("long-and-random-Passphrase-77"), passwordChangedAtMillis = 900 * day), tags = listOf("Banks"))
        val finding = model.state.value.findings.single { it.rule == AuditRuleId.ROTATION_OVERDUE }
        assertEquals(listOf(bank.id), finding.items.map { it.first })
        assertEquals(100, finding.count)
    }

    @Test
    fun `tracked telegram accounts without a cloud password on a rented number are flagged`() = runTest(dispatcher) {
        val time = FakeTimeProvider()
        val session = VaultSession(InMemoryVaultStore(), crypto, SingleDispatcherProvider(dispatcher), time, backgroundScope)
        session.create(SecretChars.copyOf("master password".toCharArray()))
        val account = session.addItem(Login("Telegram"))
        val number = session.addItem(PhoneNumber("Rent", "+1 000 000-00-01"))
        val graph = InMemoryGraphStorage(AccountGraph(listOf(GraphEdge(account.id, number.id, EdgeType.USES_NUMBER))))
        val numbers = TelegramNumbers(session, Documents(), graph, time)
        numbers.check(account.id, Connection("10000000001", TelegramSecurity(hasPassword = false, hasRecoveryEmail = false)))
        val model = AuditViewModel(session, graph, BreachCheck(crypto, range), time, PasswordRotationPolicies(Documents()), numbers, monitor())
        val finding = model.state.value.findings.single { it.rule == AuditRuleId.TELEGRAM_NO_CLOUD_PASSWORD }
        assertEquals(listOf(account.id, number.id), finding.items.map { it.first })
    }

    private fun numbers(session: VaultSession, time: TimeProvider) = TelegramNumbers(session, Documents(), InMemoryGraphStorage(), time)

    private val accountsService = object : BreachedAccounts {
        override suspend fun verify(apiKey: SecretChars) {
            if (apiKey.read { it.concatToString() } != "good-key") throw BreachKeyRejected()
        }

        override suspend fun breaches(apiKey: SecretChars, address: String): List<AccountBreach> =
            if (address == "owner@example.test") listOf(AccountBreach("Adobe", "Adobe", "2013-10-04"), AccountBreach("Forum", "Example Forum", "2020-01-01")) else emptyList()
    }

    private fun monitor() = AccountBreachMonitor(Documents(), accountsService)

    @Test
    fun `the address check needs a key and reports breached mailboxes`() = runTest(dispatcher) {
        val time = FakeTimeProvider()
        val session = VaultSession(InMemoryVaultStore(), crypto, SingleDispatcherProvider(dispatcher), time, backgroundScope)
        session.create(SecretChars.copyOf("master password".toCharArray()))
        val model = AuditViewModel(session, InMemoryGraphStorage(), BreachCheck(crypto, range), time, PasswordRotationPolicies(Documents()), numbers(session, time), monitor())
        val mailbox = session.addItem(EmailAddress("Main mail", "Owner@Example.test"))
        session.addItem(EmailAddress("Other mail", "other@example.test"))
        assertFalse(model.state.value.accounts.configured)

        model.onIntent(AuditIntent.SaveBreachKey(SecretChars.copyOf("bad-key".toCharArray())))
        assertEquals(AccountKeyError.REJECTED, model.state.value.accounts.keyError)
        assertFalse(model.state.value.accounts.configured)

        model.onIntent(AuditIntent.SaveBreachKey(SecretChars.copyOf("good-key".toCharArray())))
        assertTrue(model.state.value.accounts.configured)

        model.onIntent(AuditIntent.CheckAccounts)
        assertEquals(BreachStatus.CHECKED, model.state.value.accounts.status)
        assertEquals(2, model.state.value.accounts.checkedAddresses)
        assertEquals(1, model.state.value.accounts.breachedAddresses)
        val finding = model.state.value.findings.single { it.rule == AuditRuleId.BREACHED_ACCOUNT }
        assertEquals(listOf(mailbox.id), finding.items.map { it.first })
        assertEquals(2, finding.count)
        assertEquals(listOf("Example Forum", "Adobe"), finding.details)

        model.onIntent(AuditIntent.RemoveBreachKey)
        assertFalse(model.state.value.accounts.configured)
        assertTrue(model.state.value.findings.none { it.rule == AuditRuleId.BREACHED_ACCOUNT })
    }

    private class Connection(private val phone: String, private val security: TelegramSecurity) : TelegramConnection {
        override val state: StateFlow<TelegramAuthState> = MutableStateFlow(TelegramAuthState.READY)

        override suspend fun submitPhone(e164: String) = Unit

        override suspend fun submitCode(code: String) = Unit

        override suspend fun submitPassword(password: SecretChars) = Unit

        override suspend fun currentPhone(): String = phone

        override suspend fun security(): TelegramSecurity = security

        override suspend fun activeSessions(): List<ActiveTelegramSession> = emptyList()

        override suspend fun terminateSession(id: Long) = Unit

        override suspend fun close() = TelegramSessionData(SecretBytes.copyOf(ByteArray(32)), SecretBytes.copyOf(ByteArray(1)))
    }

    private inner class Documents : WorkflowDocuments {
        private val documents = linkedMapOf<RecordId, ByteArray>()

        override suspend fun all(): Map<RecordId, ByteArray> = documents.mapValues { it.value.copyOf() }

        override suspend fun save(id: RecordId?, content: ByteArray): RecordId {
            val target = id ?: RecordId.random(crypto)
            documents[target] = content.copyOf()
            return target
        }

        override suspend fun delete(id: RecordId) {
            documents.remove(id)
        }
    }
}
