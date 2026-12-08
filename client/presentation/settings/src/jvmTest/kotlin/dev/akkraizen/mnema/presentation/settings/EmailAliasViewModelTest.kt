package dev.akkraizen.mnema.presentation.settings

import dev.akkraizen.mnema.core.common.SecretChars
import dev.akkraizen.mnema.core.crypto.RecordId
import dev.akkraizen.mnema.core.rotation.EmailAliasException
import dev.akkraizen.mnema.core.rotation.EmailAliasGateway
import dev.akkraizen.mnema.core.rotation.EmailAliasService
import dev.akkraizen.mnema.core.rotation.EmailAliasSetup
import dev.akkraizen.mnema.core.rotation.EmailAliases
import dev.akkraizen.mnema.core.rotation.WorkflowDocuments
import dev.akkraizen.mnema.core.testing.FakeTimeProvider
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
import kotlin.test.assertNull

class EmailAliasViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val crypto = runBlocking { SodiumCrypto.initialize() }

    private inner class Documents : WorkflowDocuments {
        private val map = linkedMapOf<RecordId, ByteArray>()

        override suspend fun all(): Map<RecordId, ByteArray> = map.mapValues { it.value.copyOf() }

        override suspend fun save(id: RecordId?, content: ByteArray): RecordId = (id ?: RecordId.random(crypto)).also { map[it] = content.copyOf() }

        override suspend fun delete(id: RecordId) {
            map.remove(id)
        }
    }

    private object Gateway : EmailAliasGateway {
        override suspend fun verify(service: EmailAliasService, apiKey: SecretChars) {
            if (apiKey.read { it.concatToString() } != "good-key") throw EmailAliasException.InvalidKey()
        }

        override suspend fun create(service: EmailAliasService, apiKey: SecretChars, domain: String) = "a@b.example"
    }

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `a service is saved only with a working key and can be removed`() = runTest(dispatcher) {
        val session = VaultSession(InMemoryVaultStore(), crypto, SingleDispatcherProvider(dispatcher), FakeTimeProvider(), backgroundScope)
        session.create(SecretChars.copyOf("master password".toCharArray()))
        val model = EmailAliasViewModel(session, EmailAliases(Documents(), Gateway))

        model.onIntent(EmailAliasIntent.Configure(EmailAliasService.SIMPLE_LOGIN, SecretChars.copyOf("bad".toCharArray()), ""))
        assertEquals(EmailAliasSetupError.INVALID_KEY, model.state.value.error)
        model.onIntent(EmailAliasIntent.Configure(EmailAliasService.ADDY, SecretChars.copyOf("good-key".toCharArray()), "no domain"))
        assertEquals(EmailAliasSetupError.INVALID_DOMAIN, model.state.value.error)
        model.onIntent(EmailAliasIntent.Configure(EmailAliasService.ADDY, SecretChars.copyOf("good-key".toCharArray()), "anonaddy.me"))
        assertNull(model.state.value.error)
        assertEquals(EmailAliasSetup(EmailAliasService.ADDY, "anonaddy.me"), model.state.value.setup)
        model.onIntent(EmailAliasIntent.Remove)
        assertNull(model.state.value.setup)
    }
}
