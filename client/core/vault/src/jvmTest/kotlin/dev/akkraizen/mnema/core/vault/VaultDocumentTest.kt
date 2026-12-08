package dev.akkraizen.mnema.core.vault

import dev.akkraizen.mnema.core.common.SecretChars
import dev.akkraizen.mnema.core.crypto.RecordId
import dev.akkraizen.mnema.core.crypto.RecordKind
import dev.akkraizen.mnema.core.testing.FakeTimeProvider
import dev.akkraizen.mnema.core.testing.InMemoryVaultStore
import dev.akkraizen.mnema.core.testing.SingleDispatcherProvider
import dev.akkraizen.mnema.infra.crypto.sodium.SodiumCrypto
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class VaultDocumentTest {
    private val crypto = runBlocking { SodiumCrypto.initialize() }
    private val store = InMemoryVaultStore()

    private fun password() = SecretChars.copyOf("master password".toCharArray())

    private fun TestScope.session() =
        VaultSession(store, crypto, SingleDispatcherProvider(StandardTestDispatcher(testScheduler)), FakeTimeProvider(), backgroundScope)

    @Test
    fun `documents are encrypted, versioned and survive locking`() = runTest {
        val session = session()
        session.create(password())
        val graphId = session.graphDocumentId()
        session.writeDocument(RecordKind.GRAPH, graphId, byteArrayOf(1, 2, 3))
        session.writeDocument(RecordKind.GRAPH, graphId, byteArrayOf(4, 5))
        val record = store.rawRecord(graphId)!!
        assertEquals(RecordKind.GRAPH, record.kind)
        assertEquals(2, record.version)
        assertTrue(record.payload.toList().windowed(2).none { it == listOf<Byte>(4, 5) })
        val revision = session.documentRevision.value
        session.lock()
        assertTrue(session.documentRevision.value > revision)
        assertFailsWith<VaultException.NotUnlocked> { session.readDocument(graphId) }
        session.unlock(password())
        assertContentEquals(byteArrayOf(4, 5), session.readDocument(graphId))
        assertEquals(listOf(graphId), session.documentIds(RecordKind.GRAPH))
    }

    @Test
    fun `workflow documents are listed by kind and can be deleted`() = runTest {
        val session = session()
        session.create(password())
        val first = RecordId.random(crypto)
        val second = RecordId.random(crypto)
        session.writeDocument(RecordKind.WORKFLOW, first, byteArrayOf(1))
        session.writeDocument(RecordKind.WORKFLOW, second, byteArrayOf(2))
        assertEquals(setOf(first, second), session.documentIds(RecordKind.WORKFLOW).toSet())
        assertTrue(session.documentIds(RecordKind.GRAPH).isEmpty())
        session.deleteDocument(first)
        assertNull(session.readDocument(first))
        assertNull(store.rawRecord(first))
        assertFailsWith<IllegalArgumentException> { session.writeDocument(RecordKind.ITEM, second, byteArrayOf(3)) }
        assertFailsWith<IllegalArgumentException> { session.writeDocument(RecordKind.GRAPH, second, byteArrayOf(3)) }
    }

    @Test
    fun `an older document version is refused and rotation keeps documents readable`() = runTest {
        val session = session()
        session.create(password())
        val graphId = session.graphDocumentId()
        session.writeDocument(RecordKind.GRAPH, graphId, byteArrayOf(1))
        session.rotateVaultKey(password())
        session.lock()
        session.unlock(password())
        assertContentEquals(byteArrayOf(1), session.readDocument(graphId))
        val current = store.rawRecord(graphId)!!
        session.writeDocument(RecordKind.GRAPH, graphId, byteArrayOf(2))
        session.lock()
        store.replaceRecordWithoutTracking(current)
        assertFailsWith<VaultException.Corrupted> { session.unlock(password()) }
    }
}
