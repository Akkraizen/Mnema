package dev.akkraizen.mnema.server.vault.data

import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SecondFactorAdapterTest {
    private val database = TestDatabase.create()
    private val factors = ExposedSecondFactorRepository(database)
    private val rfcSeed = "12345678901234567890123456789012".encodeToByteArray()

    @AfterTest
    fun tearDown() = database.close()

    @Test
    fun `codes match the rfc 6238 sha256 vectors`() = runTest {
        val codes = SodiumSecrets.initialize(opsLimit = 1UL, memLimitBytes = 8 * 1024 * 1024)
        assertEquals("119246", codes.code(rfcSeed, 59L / 30))
        assertEquals("084774", codes.code(rfcSeed, 1_111_111_109L / 30))
        assertEquals("698825", codes.code(rfcSeed, 2_000_000_000L / 30))
        assertEquals(32, codes.newSecret().size)
    }

    @Test
    fun `pending, enabled and used steps`() = runTest {
        assertNull(factors.find())
        assertTrue(factors.savePending(rfcSeed))
        assertFalse(factors.find()!!.enabled)
        assertTrue(factors.savePending(ByteArray(32) { 2 }))
        assertTrue(factors.enable(10))
        assertFalse(factors.enable(11))
        assertFalse(factors.savePending(rfcSeed))
        assertFalse(factors.claimStep(10))
        assertTrue(factors.claimStep(11))
        assertEquals(11, factors.find()!!.lastUsedStep)
        assertTrue(factors.find()!!.enabled)
        factors.delete()
        assertNull(factors.find())
    }
}
