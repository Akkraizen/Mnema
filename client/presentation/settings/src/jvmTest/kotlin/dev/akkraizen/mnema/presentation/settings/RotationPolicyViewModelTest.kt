package dev.akkraizen.mnema.presentation.settings

import dev.akkraizen.mnema.core.common.SecretChars
import dev.akkraizen.mnema.core.crypto.RecordId
import dev.akkraizen.mnema.core.model.Login
import dev.akkraizen.mnema.core.rotation.PasswordRotationPolicies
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
import kotlin.test.assertTrue

class RotationPolicyViewModelTest {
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

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `policies are added and removed and tags without a policy are offered`() = runTest(dispatcher) {
        val session = VaultSession(InMemoryVaultStore(), crypto, SingleDispatcherProvider(dispatcher), FakeTimeProvider(), backgroundScope)
        session.create(SecretChars.copyOf("master password".toCharArray()))
        session.addItem(Login("Bank"), tags = listOf("Banks", "Work"))
        val model = RotationPolicyViewModel(session, PasswordRotationPolicies(Documents()))
        assertEquals(listOf("Banks", "Work"), model.state.value.tags)

        model.onIntent(RotationPolicyIntent.Set("banks", 90))
        assertEquals(listOf(TagRotation("banks", 90)), model.state.value.policies)
        assertEquals(listOf("Work"), model.state.value.tags)

        model.onIntent(RotationPolicyIntent.Set("banks", 0))
        assertTrue(model.state.value.failed)
        model.onIntent(RotationPolicyIntent.DismissError)

        model.onIntent(RotationPolicyIntent.Remove("BANKS"))
        assertTrue(model.state.value.policies.isEmpty())
        assertEquals(listOf("Banks", "Work"), model.state.value.tags)
    }
}
