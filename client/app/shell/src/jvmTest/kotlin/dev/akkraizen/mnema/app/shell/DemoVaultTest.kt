package dev.akkraizen.mnema.app.shell

import dev.akkraizen.mnema.core.common.SecretChars
import dev.akkraizen.mnema.core.graph.GraphAnalysis
import dev.akkraizen.mnema.core.graph.GraphCodec
import dev.akkraizen.mnema.core.model.ItemType
import dev.akkraizen.mnema.core.model.PhoneNumber
import dev.akkraizen.mnema.core.testing.FakeTimeProvider
import dev.akkraizen.mnema.core.testing.InMemoryVaultStore
import dev.akkraizen.mnema.core.testing.SingleDispatcherProvider
import dev.akkraizen.mnema.core.vault.VaultSession
import dev.akkraizen.mnema.core.vault.VaultState
import dev.akkraizen.mnema.infra.crypto.sodium.SodiumCrypto
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DemoVaultTest {
    private val crypto = runBlocking { SodiumCrypto.initialize() }

    @Test
    fun `an empty store is filled once and left locked`() = runTest {
        val time = FakeTimeProvider()
        val session = VaultSession(InMemoryVaultStore(), crypto, SingleDispatcherProvider(StandardTestDispatcher(testScheduler)), time, backgroundScope)
        assertTrue(DemoVault.seedIfAbsent(session, time.nowMillis))
        assertEquals(VaultState.Locked, session.state.value)
        assertFalse(DemoVault.seedIfAbsent(session, time.nowMillis))

        session.unlock(SecretChars.copyOf(DemoVault.PASSWORD.toCharArray()))
        val items = (session.state.value as VaultState.Unlocked).items
        assertEquals(DemoVault.items(time.nowMillis).size, items.size)
        assertEquals(ItemType.entries.toSet(), items.map { ItemType.of(it.payload) }.toSet())
        val expiring = items.mapNotNull { it.payload as? PhoneNumber }.mapNotNull { it.expiresAtMillis }
        assertEquals(listOf(time.nowMillis + 5 * 86_400_000L), expiring)
        val graph = GraphCodec.decode(session.readDocument(session.graphDocumentId())!!)
        assertEquals(DemoVault.links().size, graph.edges.size)
        assertEquals(1, GraphAnalysis.recoveryCycles(graph).size)
    }

    @Test
    fun `demo data uses reserved example domains only`() {
        val text = DemoVault.items(0).flatMap { it.searchableText() }
        assertTrue(text.filter { "@" in it || "://" in it }.all { ".example.test" in it || "@example.test" in it })
    }
}
