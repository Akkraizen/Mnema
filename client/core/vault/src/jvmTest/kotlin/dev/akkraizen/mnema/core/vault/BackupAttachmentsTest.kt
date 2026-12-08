package dev.akkraizen.mnema.core.vault

import dev.akkraizen.mnema.core.common.SecretBytes
import dev.akkraizen.mnema.core.common.SecretChars
import dev.akkraizen.mnema.core.model.IdentityDocument
import dev.akkraizen.mnema.core.model.Login
import dev.akkraizen.mnema.core.testing.FakeTimeProvider
import dev.akkraizen.mnema.core.testing.InMemoryAttachmentStore
import dev.akkraizen.mnema.core.testing.InMemorySettingsStore
import dev.akkraizen.mnema.core.testing.InMemoryVaultStore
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

class BackupAttachmentsTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val crypto = runBlocking { SodiumCrypto.initialize() }

    private fun password() = SecretChars.copyOf("master password".toCharArray())

    private suspend fun source(scope: CoroutineScope): VaultSession {
        val session = VaultSession(InMemoryVaultStore(), crypto, SingleDispatcherProvider(dispatcher), FakeTimeProvider(), scope)
        session.create(password())
        return session
    }

    private suspend fun target(scope: CoroutineScope): VaultSession {
        val session = VaultSession(InMemoryVaultStore(), crypto, SingleDispatcherProvider(dispatcher), FakeTimeProvider(), scope)
        session.load()
        return session
    }

    private fun bytesOf(text: String) = SecretBytes.copyOf(text.encodeToByteArray())

    private fun VaultSession.unlocked() = state.value as VaultState.Unlocked

    @Test
    fun `a backup carries the attached files of items and of the trash`() = runTest(dispatcher) {
        val session = source(backgroundScope)
        val store = InMemoryAttachmentStore()
        val attachments = Attachments(session, store, InMemorySettingsStore(), crypto)
        val passport = session.addItem(IdentityDocument("Паспорт", holder = "Owner Name"))
        val old = session.addItem(Login("Старый"))
        attachments.add(passport.id, "passport.pdf", bytesOf("passport scan"))
        attachments.add(old.id, "old.txt", bytesOf("old file"))
        session.deleteItem(old.id)

        val backup = session.exportBackup(store)
        assertFalse(backup.decodeToString(throwOnInvalidSequence = false).contains("passport scan"))
        assertEquals(store.blobs.keys, VaultBackup.decode(backup).attachments.keys)

        val restored = target(backgroundScope)
        val restoredStore = InMemoryAttachmentStore()
        restored.restoreBackup(backup, password(), restoredStore)
        assertEquals(store.blobs.keys, restoredStore.blobs.keys)
        val reopened = Attachments(restored, restoredStore, InMemorySettingsStore(), crypto)
        val scan = restored.unlocked().items.single().attachments.single()
        assertEquals("passport scan", reopened.read(scan).read { it.decodeToString() })
        assertEquals(1, restored.unlocked().trash.single().attachments.size)
    }

    @Test
    fun `a backup without files keeps the records only format`() = runTest(dispatcher) {
        val session = source(backgroundScope)
        session.addItem(Login("Почта"))
        val withoutStore = session.exportBackup()
        val withEmptyStore = session.exportBackup(InMemoryAttachmentStore())
        assertTrue(withoutStore.contentEquals(withEmptyStore))
        assertTrue(VaultBackup.decode(withoutStore).attachments.isEmpty())
        val restoredStore = InMemoryAttachmentStore()
        val restored = target(backgroundScope)
        restored.restoreBackup(withoutStore, password(), restoredStore)
        assertEquals(listOf("Почта"), restored.unlocked().items.map { it.payload.title })
        assertTrue(restoredStore.blobs.isEmpty())
    }

    @Test
    fun `a file that is missing on the device is left out`() = runTest(dispatcher) {
        val session = source(backgroundScope)
        val store = InMemoryAttachmentStore()
        val attachments = Attachments(session, store, InMemorySettingsStore(), crypto)
        val item = session.addItem(Login("Сайт"))
        val kept = attachments.add(item.id, "a.txt", bytesOf("a"))
        val lost = attachments.add(item.id, "b.txt", bytesOf("b"))
        store.blobs.remove(lost.id)
        assertEquals(setOf(kept.id), VaultBackup.decode(session.exportBackup(store)).attachments.keys)
    }

    @Test
    fun `a tampered or foreign file refuses the whole backup`() = runTest(dispatcher) {
        val session = source(backgroundScope)
        val store = InMemoryAttachmentStore()
        val attachments = Attachments(session, store, InMemorySettingsStore(), crypto)
        val item = session.addItem(IdentityDocument("Паспорт"))
        val scan = attachments.add(item.id, "scan.pdf", bytesOf("scan"))
        val contents = VaultBackup.decode(session.exportBackup(store))

        val flipped = contents.attachments.getValue(scan.id).copyOf().also { it[it.size - 1] = (it[it.size - 1].toInt() xor 1).toByte() }
        val tampered = VaultBackup.encode(contents.header, contents.records, mapOf(scan.id to flipped))
        val foreign = VaultBackup.encode(contents.header, contents.records, contents.attachments + ("0".repeat(32) to contents.attachments.getValue(scan.id)))
        val moved = VaultBackup.encode(contents.header, contents.records, mapOf("f".repeat(32) to contents.attachments.getValue(scan.id)))

        for (backup in listOf(tampered, foreign, moved)) {
            val restored = target(backgroundScope)
            val restoredStore = InMemoryAttachmentStore()
            assertFailsWith<VaultException.Corrupted> { restored.restoreBackup(backup, password(), restoredStore) }
            assertEquals(VaultState.Absent, restored.state.value)
            assertTrue(restoredStore.blobs.isEmpty())
        }
    }

    @Test
    fun `malformed attachment ids are refused while decoding`() = runTest(dispatcher) {
        val session = source(backgroundScope)
        val contents = VaultBackup.decode(session.exportBackup())
        val invalid = VaultBackup.encode(contents.header, contents.records, mapOf("../etc/passwd" to byteArrayOf(1)))
        assertFailsWith<VaultException.Corrupted> { VaultBackup.decode(invalid) }
    }
}
