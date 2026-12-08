package dev.akkraizen.mnema.core.crypto

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

class VaultFormatCompatibilityTest {
    private val keyring = VaultKeyring(testCrypto)

    @Test
    fun `every supported format version has a fixture`() {
        assertEquals(VaultFormat.SUPPORTED_VERSIONS, fixtures.map { it.formatVersion }.toSet())
    }

    @Test
    fun `fixtures of every past format version open with the master password`() {
        for (fixture in fixtures) {
            val header = VaultHeader.decode(Hex.decode(fixture.headerHex))
            assertEquals(fixture.formatVersion, header.formatVersion)
            val unlocked = keyring.unlockWithPassword(header, passwordOf(fixture.password))
            assertEquals(fixture.itemText, openItem(fixture, unlocked.vaultKey))
        }
    }

    @Test
    fun `fixtures of every past format version open with the recovery key`() {
        for (fixture in fixtures) {
            val header = VaultHeader.decode(Hex.decode(fixture.headerHex))
            val vaultKey = keyring.unlockWithRecoveryKey(header, RecoveryKey.parse(fixture.recoveryKey.toCharArray()))
            assertEquals(fixture.itemText, openItem(fixture, vaultKey))
        }
    }

    @Test
    fun `fixture headers re-encode byte for byte`() {
        for (fixture in fixtures) {
            val bytes = Hex.decode(fixture.headerHex)
            assertContentEquals(bytes, VaultHeader.decode(bytes).encode())
        }
    }

    private fun openItem(fixture: Fixture, vaultKey: SymmetricKey): String {
        val keys = KeyHierarchy(testCrypto).deriveVaultKeys(vaultKey)
        val record = EncryptedRecord(RecordKind.ITEM, RecordId.parse(fixture.recordId), fixture.recordVersion, Hex.decode(fixture.recordPayloadHex))
        return RecordCipher(testCrypto, fixture.formatVersion).open(keys.itemKey, record).text()
    }

    private class Fixture(
        val formatVersion: Int,
        val password: String,
        val recoveryKey: String,
        val headerHex: String,
        val recordId: String,
        val recordVersion: Long,
        val recordPayloadHex: String,
        val itemText: String,
    )

    private val fixtures = listOf(
        Fixture(
            formatVersion = 1,
            password = "fixture master password v1",
            recoveryKey = "TAFJ-IRML-ARHX-Z6HQ-BWRX-MAWY-EB2P-6PT5-7ZDS-XEO4-3YRE-ZD5C-HO6A",
            headerHex = "4d4e564800011b5e3d401a2c48b389de1a88844553f1000000000000000100000000000000010200000000000000030000000004000000" +
                "c5811b3cbbdc8a9c8195f8a6245e731926c9ac5b7d991f7d02ed9dc2aa3c7eaf40cae07a185bcb25b5603c9d0b41a5deec9b5abd869e49c1" +
                "87d412e16a4e6661f7c7739fa9b9174153a08fe0bfbeb6a74f751f9d2d93c41d79028725ff20c9f5872e3ecbd1e315b2f8b12aeecbfdc237" +
                "34225ffd381f722f261596d39a1519bfcb3424a3119338e67df1512416b72500bfb4ae028ecc3139fe39c765bd9bb70d",
            recordId = "f8fc50ff-4552-4662-9705-b2352fdcee27",
            recordVersion = 7,
            recordPayloadHex = "e2b9c2363f8ed94a05bf54bd4ff69aaf7c0cde9de9227d45f3fdf78f8344a747e9f4cb17c083a0e3d3ffefc7a8011e167c25652b429215a1" +
                "f349d2fa529e0c",
            itemText = "fixture item payload v1",
        ),
    )
}
