package dev.akkraizen.mnema.core.vault

import dev.akkraizen.mnema.core.common.SecretBytes
import dev.akkraizen.mnema.core.common.SecretChars
import dev.akkraizen.mnema.core.model.Attachment
import dev.akkraizen.mnema.core.model.ItemCodec
import dev.akkraizen.mnema.core.model.Login
import dev.akkraizen.mnema.core.testing.FakeTimeProvider
import dev.akkraizen.mnema.core.testing.InMemoryAttachmentRemote
import dev.akkraizen.mnema.core.testing.InMemoryAttachmentStore
import dev.akkraizen.mnema.core.testing.InMemoryVaultStore
import dev.akkraizen.mnema.core.testing.InMemorySettingsStore
import dev.akkraizen.mnema.core.testing.SingleDispatcherProvider
import dev.akkraizen.mnema.infra.crypto.sodium.SodiumCrypto
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AttachmentsTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val crypto = runBlocking { SodiumCrypto.initialize() }

    private suspend fun session(scope: CoroutineScope): VaultSession {
        val session = VaultSession(InMemoryVaultStore(), crypto, SingleDispatcherProvider(dispatcher), FakeTimeProvider(), scope)
        session.create(SecretChars.copyOf("master password".toCharArray()))
        return session
    }

    private fun bytesOf(text: String) = SecretBytes.copyOf(text.encodeToByteArray())

    private fun VaultSession.items() = (state.value as VaultState.Unlocked).items

    @Test
    fun `an attachment is stored encrypted and opens again`() = runTest(dispatcher) {
        val session = session(backgroundScope)
        val store = InMemoryAttachmentStore()
        val attachments = Attachments(session, store, InMemorySettingsStore(), crypto)
        val note = session.addItem(Login("Паспорт"))
        val attachment = attachments.add(note.id, "C:\\scans\\passport.pdf", bytesOf("passport scan"))

        assertEquals("passport.pdf", attachment.name)
        assertEquals(13L, attachment.size)
        assertEquals(listOf(attachment.id), session.items().single().attachments.map { it.id })
        val blob = store.blobs.getValue(attachment.id)
        assertFalse(blob.decodeToString(throwOnInvalidSequence = false).contains("passport scan"))
        assertEquals("passport scan", attachments.read(session.items().single().attachments.single()).read { it.decodeToString() })
        val encodedItem = ItemCodec.encode(session.items().single())
        assertEquals(attachment.id, ItemCodec.decode(note.id, encodedItem).attachments.single().id)

        attachments.remove(note.id, attachment.id)
        assertTrue(session.items().single().attachments.isEmpty())
        assertTrue(store.blobs.isEmpty())
    }

    @Test
    fun `size and count limits are enforced and a damaged blob is reported`() = runTest(dispatcher) {
        val session = session(backgroundScope)
        val store = InMemoryAttachmentStore()
        val attachments = Attachments(session, store, InMemorySettingsStore(), crypto)
        val note = session.addItem(Login("Ключи"))
        assertFailsWith<AttachmentException.TooLarge> {
            attachments.add(note.id, "big.bin", SecretBytes.takeOwnership(ByteArray(Attachment.MAX_SIZE_BYTES.toInt() + 1)))
        }
        repeat(Attachment.MAX_PER_ITEM) { attachments.add(note.id, "file$it.txt", bytesOf("$it")) }
        assertFailsWith<AttachmentException.TooMany> { attachments.add(note.id, "one-more.txt", bytesOf("x")) }

        val first = session.items().single().attachments.first()
        store.blobs.getValue(first.id).let { it[it.size - 1] = (it[it.size - 1].toInt() xor 1).toByte() }
        assertFailsWith<AttachmentException.Damaged> { attachments.read(first) }
    }

    @Test
    fun `reconcile uploads new blobs and deletes only what this device removed`() = runTest(dispatcher) {
        val session = session(backgroundScope)
        val store = InMemoryAttachmentStore()
        val remote = InMemoryAttachmentRemote()
        val attachments = Attachments(session, store, InMemorySettingsStore(), crypto, remote)
        val note = session.addItem(Login("Договор"))
        val attachment = attachments.add(note.id, "contract.pdf", bytesOf("contract"))
        val orphan = "0123456789abcdef0123456789abcdef"
        val unknown = "fedcba9876543210fedcba9876543210"
        store.blobs[orphan] = byteArrayOf(1)
        remote.blobs[orphan] = byteArrayOf(1)
        remote.blobs[unknown] = byteArrayOf(2)

        attachments.reconcile()
        assertEquals(setOf(attachment.id), store.blobs.keys)
        assertEquals(setOf(attachment.id, unknown), remote.blobs.keys)

        store.blobs.clear()
        assertEquals("contract", attachments.read(session.items().single().attachments.single()).read { it.decodeToString() })
        assertEquals(setOf(attachment.id), store.blobs.keys)

        store.blobs.clear()
        remote.connected = false
        assertFailsWith<AttachmentException.Missing> { attachments.read(session.items().single().attachments.single()) }

        remote.connected = true
        attachments.read(session.items().single().attachments.single())
        session.deleteItem(note.id)
        attachments.reconcile()
        assertEquals(setOf(attachment.id, unknown), remote.blobs.keys)
        session.purgeItem(note.id)
        remote.connected = false
        attachments.cleanUp()
        assertTrue(store.blobs.isEmpty())
        remote.connected = true
        attachments.reconcile()
        assertEquals(setOf(unknown), remote.blobs.keys)
    }
}
