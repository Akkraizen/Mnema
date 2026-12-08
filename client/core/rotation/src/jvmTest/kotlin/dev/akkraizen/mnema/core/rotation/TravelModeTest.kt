package dev.akkraizen.mnema.core.rotation

import dev.akkraizen.mnema.core.common.SecretBytes
import dev.akkraizen.mnema.core.common.SecretChars
import dev.akkraizen.mnema.core.model.ItemId
import dev.akkraizen.mnema.core.model.Login
import dev.akkraizen.mnema.core.model.SecureNote
import dev.akkraizen.mnema.core.testing.FakeTimeProvider
import dev.akkraizen.mnema.core.testing.InMemoryAttachmentStore
import dev.akkraizen.mnema.core.testing.InMemoryBackupFolder
import dev.akkraizen.mnema.core.testing.InMemorySettingsStore
import dev.akkraizen.mnema.core.testing.InMemoryVaultStore
import dev.akkraizen.mnema.core.testing.SingleDispatcherProvider
import dev.akkraizen.mnema.core.vault.Attachments
import dev.akkraizen.mnema.core.vault.ScheduledBackups
import dev.akkraizen.mnema.core.vault.VaultSession
import dev.akkraizen.mnema.core.vault.VaultState
import dev.akkraizen.mnema.infra.crypto.sodium.SodiumCrypto
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TravelModeTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val crypto = runBlocking { SodiumCrypto.initialize() }

    private class FakeTravelSync : TravelSync {
        val syncs = MutableStateFlow(0L)
        var connected = true
        var succeeds = true
        var pending = emptySet<ItemId>()
        val forgotten = mutableListOf<ItemId>()
        var resyncs = 0

        override val completedSyncs: Flow<Long> = syncs

        override suspend fun connected(): Boolean = connected

        override suspend fun sync(): Boolean = succeeds

        override suspend fun resync(): Boolean {
            resyncs++
            return succeeds
        }

        override suspend fun pending(): Set<ItemId> = pending

        override suspend fun forget(ids: Collection<ItemId>) {
            forgotten += ids
        }
    }

    @Test
    fun `travel mode removes tagged items, their files and local backups until it is turned off`() = runTest(dispatcher) {
        val time = FakeTimeProvider()
        val session = VaultSession(InMemoryVaultStore(), crypto, SingleDispatcherProvider(dispatcher), time, backgroundScope)
        session.create(SecretChars.copyOf("master password".toCharArray()))
        val settings = InMemorySettingsStore()
        val blobs = InMemoryAttachmentStore()
        val attachments = Attachments(session, blobs, settings, crypto)
        val folder = InMemoryBackupFolder()
        val backups = ScheduledBackups(session, folder, settings, time)
        backups.load()
        val sync = FakeTravelSync()
        val travel = TravelMode(session, InMemoryWorkflowDocuments(crypto), sync, attachments, backups, settings)
        travel.load()

        val bank = session.addItem(Login("Bank"), tags = listOf("Money"))
        val old = session.addItem(SecureNote("Old card", dev.akkraizen.mnema.core.model.Secret.fromText("1234")), tags = listOf("money"))
        session.deleteItem(old.id)
        val mail = session.addItem(Login("Mail"), tags = listOf("Work"))
        attachments.add(bank.id, "scan.pdf", SecretBytes.copyOf(byteArrayOf(1, 2, 3)))
        attachments.add(mail.id, "note.txt", SecretBytes.copyOf(byteArrayOf(4)))
        assertTrue(backups.backUpNow())

        assertEquals(TravelFailure.NO_TAGS, assertFailsWith<TravelException> { travel.enable() }.failure)
        travel.setTags(listOf("MONEY"))
        assertEquals(listOf("MONEY"), travel.tags())
        sync.connected = false
        assertEquals(TravelFailure.NOT_CONNECTED, assertFailsWith<TravelException> { travel.enable() }.failure)
        sync.connected = true
        sync.pending = setOf(bank.id)
        assertEquals(TravelFailure.SYNC_FAILED, assertFailsWith<TravelException> { travel.enable() }.failure)
        assertEquals(3, items(session).size)
        assertFalse(travel.state.value.enabled)
        sync.pending = emptySet()

        travel.enable()
        assertEquals(listOf("Mail"), items(session).map { it.payload.title })
        assertTrue(sync.forgotten.isEmpty())
        assertEquals(1, blobs.blobs.size)
        assertTrue(folder.files.isEmpty())
        assertTrue(backups.status.value.suspended)
        assertFalse(backups.backUpNow())
        assertEquals(TravelState(enabled = true, hidden = 2), travel.state.value)

        val broker = session.addItem(Login("Broker"), tags = listOf("Money"))
        travel.sweep()
        assertEquals(listOf("Mail"), items(session).map { it.payload.title })
        assertEquals(3, travel.state.value.hidden)

        sync.succeeds = false
        assertEquals(TravelFailure.SYNC_FAILED, assertFailsWith<TravelException> { travel.disable() }.failure)
        assertTrue(travel.state.value.enabled)
        sync.succeeds = true
        travel.disable()
        assertEquals(2, sync.resyncs)
        assertEquals(setOf(bank.id, old.id, broker.id), sync.forgotten.toSet())
        assertEquals(TravelState(), travel.state.value)
        assertFalse(backups.status.value.suspended)
        assertTrue(backups.backUpNow())

        val restarted = TravelMode(session, InMemoryWorkflowDocuments(crypto), sync, attachments, backups, settings)
        restarted.load()
        assertEquals(TravelState(), restarted.state.value)
    }

    private fun items(session: VaultSession) = (session.state.value as VaultState.Unlocked).let { it.items + it.trash }
}
