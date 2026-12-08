package dev.akkraizen.mnema.core.generator

import dev.akkraizen.mnema.infra.crypto.sodium.SodiumCrypto
import kotlinx.coroutines.runBlocking
import kotlin.math.log2
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class EffLargeWordListTest {
    @Test
    fun `the bundled list is the complete eff large list`() {
        val words = EffLargeWordList.wordList.words
        assertEquals(EffLargeWordList.SIZE, words.size)
        assertEquals("abacus", words.first())
        assertEquals("zoom", words.last())
        assertTrue("t-shirt" in words)
    }

    @Test
    fun `six eff words give about 77 bits`() {
        val generator = PassphraseGenerator(runBlocking { SodiumCrypto.initialize() })
        val generated = generator.generate(EffLargeWordList.wordList)
        assertEquals(6 * log2(7776.0), generated.entropyBits, 1e-9)
        assertTrue(generated.entropyBits > 77)
    }
}
