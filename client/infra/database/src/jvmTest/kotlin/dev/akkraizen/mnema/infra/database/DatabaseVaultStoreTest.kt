package dev.akkraizen.mnema.infra.database

import dev.akkraizen.mnema.core.common.SecretChars
import dev.akkraizen.mnema.core.crypto.CryptoSizes
import dev.akkraizen.mnema.core.crypto.EncryptedRecord
import dev.akkraizen.mnema.core.crypto.PasswordHashParameters
import dev.akkraizen.mnema.core.crypto.RecordId
import dev.akkraizen.mnema.core.crypto.RecordKind
import dev.akkraizen.mnema.core.crypto.VaultHeader
import dev.akkraizen.mnema.core.model.Login
import dev.akkraizen.mnema.core.model.Secret
import dev.akkraizen.mnema.core.testing.FakeTimeProvider
import dev.akkraizen.mnema.core.testing.SingleDispatcherProvider
import dev.akkraizen.mnema.core.vault.SeenVersions
import dev.akkraizen.mnema.core.vault.VaultChange
import dev.akkraizen.mnema.core.vault.VaultSession
import dev.akkraizen.mnema.core.vault.VaultState
import dev.akkraizen.mnema.infra.crypto.sodium.SodiumCrypto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DatabaseVaultStoreTest {
    private val store = DatabaseVaultStore(createJvmVaultDatabase(null), Dispatchers.Unconfined)

    private fun header(passwordVersion: Long, recoveryVersion: Long) = VaultHeader(
        formatVersion = 1,
        vaultId = RecordId.parse("0f0e0d0c-0b0a-4908-8706-050403020100"),
        passwordVersion = passwordVersion,
        recoveryVersion = recoveryVersion,
        passwordHashParameters = PasswordHashParameters.DEFAULT,
        salt = ByteArray(CryptoSizes.SALT) { 1 },
        wrappedByPassword = ByteArray(CryptoSizes.WRAPPED_KEY) { 2 },
        wrappedByRecovery = ByteArray(CryptoSizes.WRAPPED_KEY) { 3 },
    )

    private fun record(id: String, version: Long, fill: Int = version.toInt()) =
        EncryptedRecord(RecordKind.ITEM, RecordId.parse(id), version, ByteArray(CryptoSizes.SEALED_OVERHEAD + 4) { fill.toByte() })

    @Test
    fun `an empty store has nothing`() = runTest {
        assertNull(store.loadHeader())
        assertEquals(emptyList(), store.loadRecords())
        assertEquals(SeenVersions.NONE, store.seenVersions())
    }

    @Test
    fun `header and records round trip`() = runTest {
        val first = record("00000000-0000-4000-8000-000000000001", 1)
        store.commit(VaultChange(header = header(1, 1), upserts = listOf(first)))
        assertContentEquals(header(1, 1).encode(), store.loadHeader()!!.encode())
        val loaded = store.loadRecords().single()
        assertEquals(first.id, loaded.id)
        assertEquals(first.kind, loaded.kind)
        assertEquals(1, loaded.version)
        assertContentEquals(first.payload, loaded.payload)
    }

    @Test
    fun `seen versions only ever go up`() = runTest {
        val id = "00000000-0000-4000-8000-000000000002"
        store.commit(VaultChange(header = header(3, 2), upserts = listOf(record(id, 5))))
        store.commit(VaultChange(header = header(1, 4), upserts = listOf(record(id, 2))))
        val seen = store.seenVersions()
        assertEquals(5, seen.records[RecordId.parse(id)])
        assertEquals(3, seen.passwordVersion)
        assertEquals(4, seen.recoveryVersion)
        assertEquals(2, store.loadRecords().single().version)
    }

    @Test
    fun `deleting a record keeps its seen version`() = runTest {
        val id = "00000000-0000-4000-8000-000000000003"
        store.commit(VaultChange(upserts = listOf(record(id, 7))))
        store.commit(VaultChange(deletions = listOf(RecordId.parse(id))))
        assertEquals(emptyList(), store.loadRecords())
        assertEquals(7, store.seenVersions().records[RecordId.parse(id)])
    }

    @Test
    fun `the sealed device key is stored and removed`() = runTest {
        assertNull(store.loadDeviceUnlock())
        store.saveDeviceUnlock(byteArrayOf(1, 2, 3))
        assertContentEquals(byteArrayOf(1, 2, 3), store.loadDeviceUnlock())
        store.saveDeviceUnlock(byteArrayOf(4))
        assertContentEquals(byteArrayOf(4), store.loadDeviceUnlock())
        store.saveDeviceUnlock(null)
        assertNull(store.loadDeviceUnlock())
    }

    @Test
    fun `a vault session works on a database file across restarts`() = runTest {
        val crypto = runBlocking { SodiumCrypto.initialize() }
        val file = Files.createTempDirectory("mnema-test").resolve("vault.db").toFile()
        val dispatchers = SingleDispatcherProvider(StandardTestDispatcher(testScheduler))
        val password = { SecretChars.copyOf("generated master".toCharArray()) }

        val first = VaultSession(DatabaseVaultStore(createJvmVaultDatabase(file), dispatchers.storage), crypto, dispatchers, FakeTimeProvider(), backgroundScope)
        first.create(password())
        first.addItem(Login("Mail", username = "owner@example.test", password = Secret.fromText("generated-secret")))
        first.lock()

        val second = VaultSession(DatabaseVaultStore(createJvmVaultDatabase(file), dispatchers.storage), crypto, dispatchers, FakeTimeProvider(), backgroundScope)
        second.load()
        assertEquals(VaultState.Locked, second.state.value)
        second.unlock(password())
        val login = (second.state.value as VaultState.Unlocked).items.single().payload as Login
        assertEquals("generated-secret", login.password!!.read { it.concatToString() })
        file.delete()
    }
}
