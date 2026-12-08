package dev.akkraizen.mnema.infra.database

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import java.nio.file.Files
import java.sql.DriverManager
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

class DatabaseMigrationTest {
    private val version1Schema = listOf(
        "CREATE TABLE vault_header (slot INTEGER NOT NULL PRIMARY KEY CHECK (slot = 1), content BLOB NOT NULL)",
        "CREATE TABLE encrypted_record (id BLOB NOT NULL PRIMARY KEY, kind INTEGER NOT NULL, version INTEGER NOT NULL, payload BLOB NOT NULL)",
        "CREATE TABLE seen_record_version (id BLOB NOT NULL PRIMARY KEY, version INTEGER NOT NULL)",
        "CREATE TABLE seen_header_version (slot INTEGER NOT NULL PRIMARY KEY CHECK (slot = 1), password_version INTEGER NOT NULL, recovery_version INTEGER NOT NULL)",
        "CREATE TABLE device_unlock (slot INTEGER NOT NULL PRIMARY KEY CHECK (slot = 1), sealed_vault_key BLOB NOT NULL)",
        "INSERT INTO device_unlock (slot, sealed_vault_key) VALUES (1, X'010203')",
        "PRAGMA user_version = 1",
    )

    @Test
    fun `a version 1 database is migrated and keeps its data`() = runTest {
        val file = Files.createTempDirectory("mnema-migration").resolve("vault.db").toFile()
        DriverManager.getConnection("jdbc:sqlite:${file.absolutePath}").use { connection ->
            connection.createStatement().use { statement -> version1Schema.forEach(statement::execute) }
        }

        val database = createJvmVaultDatabase(file)
        val settings = DatabaseSettingsStore(database, Dispatchers.Unconfined)
        settings.write("auto_lock.idle_millis", "60000")
        assertEquals("60000", settings.read("auto_lock.idle_millis"))
        assertContentEquals(byteArrayOf(1, 2, 3), DatabaseVaultStore(database, Dispatchers.Unconfined).loadDeviceUnlock())
        assertEquals(MnemaDatabase.Schema.version, userVersion(file.absolutePath))
        file.delete()
    }

    private fun userVersion(path: String): Long = DriverManager.getConnection("jdbc:sqlite:$path").use { connection ->
        connection.createStatement().use { it.executeQuery("PRAGMA user_version").use { result -> result.getLong(1) } }
    }
}
