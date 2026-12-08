package dev.akkraizen.mnema.core.vault

import dev.akkraizen.mnema.core.common.SecretBytes
import dev.akkraizen.mnema.core.common.SecretChars
import dev.akkraizen.mnema.core.crypto.EncryptedRecord
import dev.akkraizen.mnema.core.crypto.RecordKind
import dev.akkraizen.mnema.core.model.Login
import dev.akkraizen.mnema.core.testing.FakeTimeProvider
import dev.akkraizen.mnema.core.testing.InMemoryAttachmentStore
import dev.akkraizen.mnema.core.testing.InMemoryBackupFolder
import dev.akkraizen.mnema.core.testing.InMemorySettingsStore
import dev.akkraizen.mnema.core.testing.InMemoryVaultStore
import dev.akkraizen.mnema.core.testing.SingleDispatcherProvider
import dev.akkraizen.mnema.infra.crypto.sodium.SodiumCrypto
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ScheduledBackupsTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val crypto = runBlocking { SodiumCrypto.initialize() }
    private val day = 24 * 60 * 60 * 1000L

    @Test
    fun `backups run once a day while unlocked and keep the newest copies`() = runTest(dispatcher) {
        val time = FakeTimeProvider()
        val session = VaultSession(InMemoryVaultStore(), crypto, SingleDispatcherProvider(dispatcher), time, backgroundScope)
        val folder = InMemoryBackupFolder()
        folder.files["notes.txt"] = byteArrayOf(1)
        val backups = ScheduledBackups(session, folder, InMemorySettingsStore(), time, keep = 3)
        backups.load()
        assertFalse(backups.backUpIfDue())

        session.create(SecretChars.copyOf("master password".toCharArray()))
        session.addItem(Login("Почта"))
        assertTrue(backups.backUpIfDue())
        assertFalse(backups.backUpIfDue())
        val first = folder.files.getValue(ScheduledBackups.fileName(time.nowMillis))
        assertFalse(first.decodeToString(throwOnInvalidSequence = false).contains("Почта"))

        repeat(4) {
            time.advanceBy(day)
            assertTrue(backups.backUpIfDue())
        }
        val kept = folder.files.keys.mapNotNull(ScheduledBackups::millisOf).sorted()
        assertEquals(listOf(time.nowMillis - 2 * day, time.nowMillis - day, time.nowMillis), kept)
        assertTrue("notes.txt" in folder.files)
        assertEquals(BackupStatus(true, time.nowMillis, 3, "memory"), backups.status.value)

        val restored = VaultSession(InMemoryVaultStore(), crypto, SingleDispatcherProvider(dispatcher), time, backgroundScope)
        restored.load()
        restored.restoreBackup(folder.files.getValue(ScheduledBackups.fileName(time.nowMillis)), SecretChars.copyOf("master password".toCharArray()))
        assertEquals(listOf("Почта"), (restored.state.value as VaultState.Unlocked).items.map { it.payload.title })
    }

    @Test
    fun `scheduled backups include attached files`() = runTest(dispatcher) {
        val time = FakeTimeProvider()
        val session = VaultSession(InMemoryVaultStore(), crypto, SingleDispatcherProvider(dispatcher), time, backgroundScope)
        session.create(SecretChars.copyOf("master password".toCharArray()))
        val store = InMemoryAttachmentStore()
        val item = session.addItem(Login("Почта"))
        val scan = Attachments(session, store, InMemorySettingsStore(), crypto).add(item.id, "scan.pdf", SecretBytes.copyOf("scan".encodeToByteArray()))
        val folder = InMemoryBackupFolder()
        val backups = ScheduledBackups(session, folder, InMemorySettingsStore(), time, attachments = store)
        backups.load()
        assertTrue(backups.backUpNow())

        val restoredStore = InMemoryAttachmentStore()
        val restored = VaultSession(InMemoryVaultStore(), crypto, SingleDispatcherProvider(dispatcher), time, backgroundScope)
        restored.load()
        restored.restoreBackup(folder.files.getValue(ScheduledBackups.fileName(time.nowMillis)), SecretChars.copyOf("master password".toCharArray()), restoredStore)
        assertEquals(setOf(scan.id), restoredStore.blobs.keys)
    }

    @Test
    fun `disabled backups and failed writes are reported`() = runTest(dispatcher) {
        val time = FakeTimeProvider()
        val session = VaultSession(InMemoryVaultStore(), crypto, SingleDispatcherProvider(dispatcher), time, backgroundScope)
        session.create(SecretChars.copyOf("master password".toCharArray()))
        val folder = InMemoryBackupFolder()
        val settings = InMemorySettingsStore()
        val backups = ScheduledBackups(session, folder, settings, time)
        backups.setEnabled(false)
        assertEquals("false", settings.values[ScheduledBackups.ENABLED_KEY])
        assertFalse(backups.backUpIfDue())
        assertTrue(folder.files.isEmpty())

        folder.failing = true
        backups.setEnabled(true)
        assertTrue(backups.status.value.failed)
        folder.failing = false
        assertTrue(backups.backUpNow())
        assertFalse(backups.status.value.failed)
        assertEquals(1, backups.status.value.copies)
    }

    @Test
    fun `the latest backup is decrypted as a test once a week and tampering is reported`() = runTest(dispatcher) {
        val time = FakeTimeProvider()
        val session = VaultSession(InMemoryVaultStore(), crypto, SingleDispatcherProvider(dispatcher), time, backgroundScope)
        val folder = InMemoryBackupFolder()
        val settings = InMemorySettingsStore()
        val backups = ScheduledBackups(session, folder, settings, time)
        backups.load()
        session.create(SecretChars.copyOf("master password".toCharArray()))
        session.addItem(Login("Почта"))
        assertEquals(null, backups.verifyIfDue())

        assertTrue(backups.backUpIfDue())
        assertEquals(BackupVerification.VERIFIED, backups.verifyIfDue())
        assertEquals(time.nowMillis, backups.status.value.lastVerifiedAtMillis)
        assertEquals(time.nowMillis.toString(), settings.read(ScheduledBackups.VERIFIED_KEY))
        time.advanceBy(day)
        assertEquals(null, backups.verifyIfDue())

        val name = ScheduledBackups.fileName(time.nowMillis - day)
        val contents = VaultBackup.decode(folder.files.getValue(name))
        val records = contents.records.map { record ->
            if (record.kind != RecordKind.ITEM) return@map record
            val payload = record.payload.copyOf().also { it[it.size - 1] = (it[it.size - 1].toInt() xor 1).toByte() }
            EncryptedRecord(record.kind, record.id, record.version, payload)
        }
        folder.files[name] = VaultBackup.encode(contents.header, records)
        assertEquals(BackupVerification.CORRUPTED, backups.verifyNow())
        assertTrue(backups.status.value.verificationFailed)
        assertEquals(time.nowMillis - day, backups.status.value.lastVerifiedAtMillis)

        session.rotateVaultKey(SecretChars.copyOf("master password".toCharArray())).wipe()
        assertEquals(BackupVerification.VERIFIED, backups.verifyNow())
        assertFalse(backups.status.value.verificationFailed)
        assertEquals(2, folder.files.size)

        val reloaded = ScheduledBackups(session, folder, settings, time)
        reloaded.load()
        assertEquals(time.nowMillis, reloaded.status.value.lastVerifiedAtMillis)
    }
}
