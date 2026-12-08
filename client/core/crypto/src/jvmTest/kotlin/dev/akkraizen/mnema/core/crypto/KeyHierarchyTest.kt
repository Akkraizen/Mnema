package dev.akkraizen.mnema.core.crypto

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class KeyHierarchyTest {
    private val hierarchy = KeyHierarchy(testCrypto)
    private val parameters = PasswordHashParameters.DEFAULT

    @Test
    fun `master keys are deterministic for the same password and salt`() {
        val salt = ByteArray(16) { 3 }
        val first = hierarchy.deriveMasterKeys(passwordOf("hunter2-generated"), salt, parameters)
        val second = hierarchy.deriveMasterKeys(passwordOf("hunter2-generated"), salt, parameters)
        assertContentEquals(first.wrapKey.bytes(), second.wrapKey.bytes())
        assertContentEquals(first.authKey.bytes(), second.authKey.bytes())
    }

    @Test
    fun `wrap and auth keys differ, and a new salt changes both`() {
        val first = hierarchy.deriveMasterKeys(passwordOf("generated"), ByteArray(16) { 1 }, parameters)
        val second = hierarchy.deriveMasterKeys(passwordOf("generated"), ByteArray(16) { 2 }, parameters)
        assertTrue(!first.wrapKey.bytes().contentEquals(first.authKey.bytes()))
        assertTrue(!first.wrapKey.bytes().contentEquals(second.wrapKey.bytes()))
        assertTrue(!first.authKey.bytes().contentEquals(second.authKey.bytes()))
    }

    @Test
    fun `vault subkeys are distinct and deterministic`() {
        val vaultKey = testCrypto.generateKey()
        val first = hierarchy.deriveVaultKeys(vaultKey)
        val second = hierarchy.deriveVaultKeys(vaultKey)
        val all = listOf(vaultKey.bytes(), first.itemKey.bytes(), first.graphKey.bytes(), first.workflowKey.bytes())
        assertEquals(all.size, all.map { it.toList() }.toSet().size)
        assertContentEquals(first.itemKey.bytes(), second.itemKey.bytes())
        assertContentEquals(first.graphKey.bytes(), first.keyFor(RecordKind.GRAPH).bytes())
        assertFailsWith<IllegalArgumentException> { first.keyFor(RecordKind.HEADER) }
    }

    @Test
    fun `closing key sets wipes every key`() {
        val keys = hierarchy.deriveVaultKeys(testCrypto.generateKey())
        keys.close()
        assertTrue(keys.itemKey.isWiped && keys.graphKey.isWiped && keys.workflowKey.isWiped)
        assertEquals("VaultKeys(***)", keys.toString())
    }
}
