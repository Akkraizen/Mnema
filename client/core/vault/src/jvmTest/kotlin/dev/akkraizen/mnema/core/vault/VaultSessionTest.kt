package dev.akkraizen.mnema.core.vault

import dev.akkraizen.mnema.core.common.SecretChars
import dev.akkraizen.mnema.core.crypto.Crypto
import dev.akkraizen.mnema.core.crypto.EncryptedRecord
import dev.akkraizen.mnema.core.crypto.RecordId
import dev.akkraizen.mnema.core.model.ItemPayload
import dev.akkraizen.mnema.core.model.Login
import dev.akkraizen.mnema.core.model.Secret
import dev.akkraizen.mnema.core.model.SecureNote
import dev.akkraizen.mnema.core.testing.FakeTimeProvider
import dev.akkraizen.mnema.core.testing.InMemoryVaultStore
import dev.akkraizen.mnema.core.testing.SingleDispatcherProvider
import dev.akkraizen.mnema.infra.crypto.sodium.SodiumCrypto
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class VaultSessionTest {
    private val crypto: Crypto = runBlocking { SodiumCrypto.initialize() }
    private val store = InMemoryVaultStore()
    private val time = FakeTimeProvider()

    private fun password(text: String) = SecretChars.copyOf(text.toCharArray())

    private fun TestScope.session(policy: AutoLockPolicy = AutoLockPolicy.DEFAULT, scope: CoroutineScope = backgroundScope) =
        VaultSession(store, crypto, SingleDispatcherProvider(StandardTestDispatcher(testScheduler)), time, scope, policy)

    private fun login(title: String, secret: String = "generated-secret") =
        Login(title = title, username = "owner@example.test", password = Secret.fromText(secret))

    private fun VaultSession.items() = (state.value as VaultState.Unlocked).items

    @Test
    fun `a fresh store has no vault and creating one unlocks it`() = runTest {
        val session = session()
        session.load()
        assertEquals(VaultState.Absent, session.state.value)
        val recoveryKey = session.create(password("master"))
        assertEquals(VaultState.Unlocked(emptyList()), session.state.value)
        assertEquals(64, recoveryKey.format().size)
        assertFailsWith<VaultException.AlreadyExists> { session.create(password("other")) }
    }

    @Test
    fun `items survive locking and a new session`() = runTest {
        val first = session()
        first.create(password("master"))
        val added = first.addItem(login("Mail"))
        first.addItem(SecureNote("Diary", Secret.fromText("private text")))
        first.lock()
        assertEquals(VaultState.Locked, first.state.value)

        val second = session()
        second.load()
        assertEquals(VaultState.Locked, second.state.value)
        second.unlock(password("master"))
        val items = second.items()
        assertEquals(listOf("Diary", "Mail"), items.map { it.payload.title })
        val loaded = items.single { it.id == added.id }
        assertEquals(added.createdAtMillis, loaded.createdAtMillis)
        assertEquals("generated-secret", (loaded.payload as Login).password!!.read { it.concatToString() })
        assertTrue(added.payload.secrets().all { it.isWiped })
    }

    @Test
    fun `a wrong master password leaves the vault locked`() = runTest {
        session().create(password("master"))
        val session = session()
        session.load()
        assertFailsWith<VaultException.WrongPassword> { session.unlock(password("Master")) }
        assertEquals(VaultState.Locked, session.state.value)
    }

    @Test
    fun `updating bumps the record version and deleting moves the item to the trash`() = runTest {
        val session = session()
        session.create(password("master"))
        val item = session.addItem(login("Mail"))
        time.advanceBy(1000)
        val updated = session.updateItem(item.id, login("Mail", secret = "rotated-secret"))
        assertEquals(item.createdAtMillis, updated.createdAtMillis)
        assertEquals(item.createdAtMillis + 1000, updated.updatedAtMillis)
        assertEquals(2, store.rawRecord(RecordId.parse(item.id.value))!!.version)
        session.deleteItem(item.id)
        assertTrue(session.items().isEmpty())
        val trashed = (session.state.value as VaultState.Unlocked).trash.single()
        assertEquals(time.nowMillis, trashed.deletedAtMillis)
        assertEquals(3, store.rawRecord(RecordId.parse(item.id.value))!!.version)
        assertTrue(session.search("Mail").isEmpty())
        assertFailsWith<VaultException.ItemNotFound> { session.deleteItem(item.id) }

        session.restoreItem(item.id)
        assertEquals(listOf("Mail"), session.items().map { it.payload.title })
        assertFailsWith<VaultException.ItemNotFound> { session.restoreItem(item.id) }
        assertFailsWith<VaultException.ItemNotFound> { session.purgeItem(item.id) }

        session.deleteItem(item.id)
        session.purgeItem(item.id)
        assertTrue((session.state.value as VaultState.Unlocked).trash.isEmpty())
        assertEquals(null, store.rawRecord(RecordId.parse(item.id.value)))
        assertFailsWith<VaultException.ItemNotFound> { session.updateItem(item.id, login("Gone")) }
    }

    @Test
    fun `marking an item used records the time once a day without touching its modification date`() = runTest {
        val session = session()
        session.create(password("master"))
        val item = session.addItem(login("Mail"))
        val note = session.addItem(SecureNote("Note", Secret.fromText("text")))
        time.advanceBy(1000)
        session.markUsed(item.id)
        val used = session.items().single { it.id == item.id }
        assertEquals(time.nowMillis, (used.payload as Login).lastUsedAtMillis)
        assertEquals(item.updatedAtMillis, used.updatedAtMillis)
        assertEquals(2, store.rawRecord(RecordId.parse(item.id.value))!!.version)
        time.advanceBy(1000)
        session.markUsed(item.id)
        session.markUsed(note.id)
        assertEquals(2, store.rawRecord(RecordId.parse(item.id.value))!!.version)
        assertEquals(1, store.rawRecord(RecordId.parse(note.id.value))!!.version)
        session.deleteItem(item.id)
        time.advanceBy(2 * 86_400_000L)
        session.markUsed(item.id)
        assertEquals(3, store.rawRecord(RecordId.parse(item.id.value))!!.version)
    }

    @Test
    fun `the trash survives locking and empties itself after thirty days`() = runTest {
        val session = session()
        session.create(password("master"))
        val old = session.addItem(login("Old"))
        val recent = session.addItem(login("Recent"))
        val kept = session.addItem(login("Kept"))
        session.deleteItem(old.id)
        time.advanceBy(VaultSession.TRASH_RETENTION_MILLIS / 2)
        session.deleteItem(recent.id)
        session.lock()
        session.unlock(password("master"))
        assertEquals(listOf("Recent", "Old"), (session.state.value as VaultState.Unlocked).trash.map { it.payload.title })

        time.advanceBy(VaultSession.TRASH_RETENTION_MILLIS / 2)
        session.lock()
        session.unlock(password("master"))
        assertEquals(listOf("Recent"), (session.state.value as VaultState.Unlocked).trash.map { it.payload.title })
        assertEquals(null, store.rawRecord(RecordId.parse(old.id.value)))
        assertEquals(listOf(kept.id), session.items().map { it.id })

        assertEquals(1, session.emptyTrash())
        assertEquals(null, store.rawRecord(RecordId.parse(recent.id.value)))
        assertEquals(0, session.emptyTrash())
    }

    @Test
    fun `search looks at titles, usernames and urls`() = runTest {
        val session = session()
        session.create(password("master"))
        session.addItem(Login("Bank", username = "owner", urls = listOf("https://bank.example.test")))
        session.addItem(Login("Forum", username = "nick"))
        assertEquals(listOf("Bank"), session.search("bank.example").map { it.payload.title })
        assertEquals(listOf("Forum"), session.search("NICK").map { it.payload.title })
        assertEquals(2, session.search("").size)
    }

    @Test
    fun `locking wipes the secrets of loaded items`() = runTest {
        val session = session()
        session.create(password("master"))
        val item = session.addItem(login("Mail"))
        session.lock()
        assertTrue(item.payload.secrets().all { it.isWiped })
    }

    @Test
    fun `operations need an unlocked vault`() = runTest {
        val session = session()
        session.create(password("master"))
        session.lock()
        assertFailsWith<VaultException.NotUnlocked> { session.addItem(login("Mail")) }
        assertTrue(session.search("").isEmpty())
    }

    @Test
    fun `the recovery key unlocks and sets a new master password`() = runTest {
        val recoveryKey = session().create(password("forgotten"))
        val session = session()
        session.unlockWithRecoveryKey(recoveryKey, password("fresh"))
        session.lock()
        assertFailsWith<VaultException.WrongPassword> { session.unlock(password("forgotten")) }
        session.unlock(password("fresh"))
        assertIs<VaultState.Unlocked>(session.state.value)
    }

    @Test
    fun `a wrong recovery key is reported`() = runTest {
        session().create(password("master"))
        val otherVault = VaultSession(InMemoryVaultStore(), crypto, SingleDispatcherProvider(StandardTestDispatcher(testScheduler)), time, backgroundScope)
        val otherRecoveryKey = otherVault.create(password("x"))
        assertFailsWith<VaultException.WrongRecoveryKey> { session().unlockWithRecoveryKey(otherRecoveryKey, password("fresh")) }
    }

    @Test
    fun `changing the master password requires the current one`() = runTest {
        val session = session()
        session.create(password("master"))
        assertFailsWith<VaultException.WrongPassword> { session.changeMasterPassword(password("guess"), password("new")) }
        session.changeMasterPassword(password("master"), password("new"))
        session.lock()
        assertFailsWith<VaultException.WrongPassword> { session.unlock(password("master")) }
        session.unlock(password("new"))
    }

    @Test
    fun `rotating the vault key re-encrypts every record and replaces the recovery key`() = runTest {
        val session = session()
        val oldRecoveryKey = session.create(password("master"))
        val item = session.addItem(login("Mail"))
        val before = store.rawRecord(RecordId.parse(item.id.value))!!
        val newRecoveryKey = session.rotateVaultKey(password("master"))
        val after = store.rawRecord(RecordId.parse(item.id.value))!!
        assertEquals(before.version + 1, after.version)
        assertFalse(before.payload.contentEquals(after.payload))
        val header = store.loadHeader()!!
        assertEquals(2, header.passwordVersion)
        assertEquals(2, header.recoveryVersion)
        session.updateItem(item.id, login("Mail", "after rotation"))
        assertEquals(after.version + 1, store.rawRecord(RecordId.parse(item.id.value))!!.version)
        session.lock()

        session.unlock(password("master"))
        assertEquals("after rotation", (session.items().single().payload as Login).password!!.read { it.concatToString() })
        session.lock()
        assertFailsWith<VaultException.WrongRecoveryKey> { session.unlockWithRecoveryKey(oldRecoveryKey, password("x")) }
        session.unlockWithRecoveryKey(newRecoveryKey, password("x"))
        assertEquals(1, session.items().size)
    }

    @Test
    fun `rotation needs the master password`() = runTest {
        val session = session()
        session.create(password("master"))
        assertFailsWith<VaultException.WrongPassword> { session.rotateVaultKey(password("guess")) }
    }

    @Test
    fun `replacing the recovery key invalidates the old one`() = runTest {
        val session = session()
        val old = session.create(password("master"))
        val replacement = session.replaceRecoveryKey(password("master"))
        session.lock()
        assertFailsWith<VaultException.WrongRecoveryKey> { session.unlockWithRecoveryKey(old, password("x")) }
        session.unlockWithRecoveryKey(replacement, password("x"))
    }

    @Test
    fun `a record replaced by an older version is refused`() = runTest {
        val session = session()
        session.create(password("master"))
        val item = session.addItem(login("Mail", "v1"))
        val v1 = store.rawRecord(RecordId.parse(item.id.value))!!
        session.updateItem(item.id, login("Mail", "v2"))
        session.lock()
        store.replaceRecordWithoutTracking(v1)
        val error = assertFailsWith<VaultException.Corrupted> { session.unlock(password("master")) }
        assertTrue(error.message!!.contains("older version"))
        assertEquals(VaultState.Locked, session.state.value)
    }

    @Test
    fun `a tampered record is refused`() = runTest {
        val session = session()
        session.create(password("master"))
        val item = session.addItem(login("Mail"))
        session.lock()
        val original = store.rawRecord(RecordId.parse(item.id.value))!!
        val payload = original.payload.also { it[it.size - 1] = (it[it.size - 1].toInt() xor 1).toByte() }
        store.replaceRecordWithoutTracking(EncryptedRecord(original.kind, original.id, original.version, payload))
        assertFailsWith<VaultException.Corrupted> { session.unlock(password("master")) }
    }

    @Test
    fun `a failed write keeps the previous state`() = runTest {
        val session = session()
        session.create(password("master"))
        store.failNextCommit = true
        assertFailsWith<IllegalStateException> { session.addItem(login("Mail")) }
        assertTrue(session.items().isEmpty())
    }

    @Test
    fun `the vault locks after the idle timeout and activity postpones it`() = runTest {
        val session = session(AutoLockPolicy(idleTimeoutMillis = 1_000, backgroundTimeoutMillis = 100))
        session.create(password("master"))
        advanceTimeBy(900)
        session.recordActivity()
        advanceTimeBy(900)
        runCurrent()
        assertIs<VaultState.Unlocked>(session.state.value)
        advanceTimeBy(101)
        runCurrent()
        assertEquals(VaultState.Locked, session.state.value)
    }

    @Test
    fun `the vault locks soon after going to the background`() = runTest {
        val session = session(AutoLockPolicy(idleTimeoutMillis = 60_000, backgroundTimeoutMillis = 100))
        session.create(password("master"))
        session.onBackground()
        advanceTimeBy(101)
        runCurrent()
        assertEquals(VaultState.Locked, session.state.value)
    }

    @Test
    fun `returning to the foreground in time keeps the vault open`() = runTest {
        val session = session(AutoLockPolicy(idleTimeoutMillis = 60_000, backgroundTimeoutMillis = 100))
        session.create(password("master"))
        session.onBackground()
        advanceTimeBy(50)
        session.onForeground()
        advanceTimeBy(1_000)
        runCurrent()
        assertIs<VaultState.Unlocked>(session.state.value)
    }

    @Test
    fun `seen versions are recorded for every write`() = runTest {
        val session = session()
        session.create(password("master"))
        val item = session.addItem(login("Mail"))
        session.updateItem(item.id, login("Mail", "v2"))
        val seen = store.seenVersions()
        assertEquals(2, seen.records[RecordId.parse(item.id.value)])
        assertEquals(1, seen.passwordVersion)
        session.changeMasterPassword(password("master"), password("new"))
        assertEquals(2, store.seenVersions().passwordVersion)
    }

    @Test
    fun `item payloads keep their exact content`() = runTest {
        val session = session()
        session.create(password("master"))
        val payload: ItemPayload = SecureNote("Note", Secret.fromText("line one\nline two 🔐"))
        val item = session.addItem(payload)
        session.lock()
        session.unlock(password("master"))
        val loaded = session.items().single()
        assertEquals(item.id, loaded.id)
        assertContentEquals("line one\nline two 🔐".toCharArray(), (loaded.payload as SecureNote).text.read { it.copyOf() })
    }
}
