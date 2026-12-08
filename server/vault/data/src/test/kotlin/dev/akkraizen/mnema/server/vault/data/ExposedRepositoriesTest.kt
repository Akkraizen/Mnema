package dev.akkraizen.mnema.server.vault.data

import dev.akkraizen.mnema.server.vault.domain.Account
import dev.akkraizen.mnema.server.vault.domain.Device
import dev.akkraizen.mnema.server.vault.domain.Prelogin
import dev.akkraizen.mnema.server.vault.domain.RecordWrite
import dev.akkraizen.mnema.server.vault.domain.StoredHeader
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ExposedRepositoriesTest {
    private val database = TestDatabase.create()
    private val accounts = ExposedAccountRepository(database)
    private val devices = ExposedDeviceRepository(database)
    private val records = ExposedRecordRepository(database)
    private val prelogin = Prelogin(ByteArray(16) { 1 }, 3, 1024)

    @AfterTest
    fun tearDown() = database.close()

    @Test
    fun `the account exists once and its header moves forward`() = runTest {
        assertNull(accounts.find())
        assertTrue(accounts.create(Account("hash", prelogin, StoredHeader(byteArrayOf(1), 1))))
        assertFalse(accounts.create(Account("other", prelogin, StoredHeader(byteArrayOf(2), 1))))
        assertNull(accounts.replaceHeader(byteArrayOf(3), 5, prelogin, null))
        assertEquals(2L, accounts.replaceHeader(byteArrayOf(3), 1, prelogin, "new-hash"))
        val account = accounts.find()!!
        assertEquals("new-hash", account.authHash)
        assertContentEquals(byteArrayOf(3), account.header.content)
        assertContentEquals(prelogin.salt, account.prelogin.salt)
    }

    @Test
    fun `devices and sessions`() = runTest {
        devices.create(Device("d1", "Laptop", false, 1, 1))
        assertTrue(devices.approve("d1"))
        devices.touch("d1", 5)
        assertEquals(Device("d1", "Laptop", true, 1, 5), devices.find("d1"))
        devices.create("digest", "d1", 5)
        assertEquals("d1", devices.deviceFor("digest"))
        assertTrue(devices.delete("d1"))
        assertNull(devices.deviceFor("digest"))
        assertFalse(devices.approve("d1"))
    }

    @Test
    fun `records are pulled by revision and stale writes are conflicts`() = runTest {
        accounts.create(Account("hash", prelogin, StoredHeader(byteArrayOf(1), 1)))
        val first = records.push(listOf(write("a", 1, 0), write("b", 1, 0)), 10)
        assertEquals(mapOf("a" to 1L, "b" to 2L), first.applied)
        val second = records.push(listOf(write("a", 2, 1), write("b", 2, 0)), 20)
        assertEquals(mapOf("a" to 3L), second.applied)
        assertEquals(listOf("b"), second.conflicts.map { it.id })
        assertEquals(3, second.revision)

        val pulled = records.pull(1, 100)
        assertEquals(listOf("b", "a"), pulled.records.map { it.id })
        assertEquals(3, pulled.revision)
        assertFalse(pulled.complete)
        assertEquals(1, records.pull(0, 1).records.size)
        assertEquals(2, records.pull(0, 1).revision)
    }

    @Test
    fun `old tombstones are purged and older clients get a complete list`() = runTest {
        accounts.create(Account("hash", prelogin, StoredHeader(byteArrayOf(1), 1)))
        records.push(listOf(write("a", 1, 0), write("b", 1, 0)), 10)
        records.push(listOf(RecordWrite("b", 1, 2, 2, true, null)), 20)
        assertEquals(1, records.purgeTombstones(30))
        val pulled = records.pull(1, 100)
        assertTrue(pulled.complete)
        assertEquals(listOf("a"), pulled.records.map { it.id })
        assertFalse(records.pull(3, 100).complete)
    }

    @Test
    fun `secrets hash and verify`() = runTest {
        val secrets = SodiumSecrets.initialize(opsLimit = 1UL, memLimitBytes = 8 * 1024 * 1024)
        val hash = secrets.hash(ByteArray(32) { 4 })
        assertTrue(secrets.verify(hash, ByteArray(32) { 4 }))
        assertFalse(secrets.verify(hash, ByteArray(32) { 5 }))
        val token = secrets.newToken()
        assertEquals(secrets.digest(token), secrets.digest(token))
        assertTrue(secrets.newDeviceId().length == 32)
    }

    private fun write(id: String, version: Long, base: Long) = RecordWrite(id, 1, version, base, false, byteArrayOf(version.toByte()))
}
