package dev.akkraizen.mnema.core.generator

import dev.akkraizen.mnema.infra.crypto.sodium.SodiumCrypto
import kotlinx.coroutines.runBlocking
import kotlin.math.log2
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class PasswordGeneratorTest {
    private val crypto = runBlocking { SodiumCrypto.initialize() }
    private val passwords = PasswordGenerator(crypto)
    private val passphrases = PassphraseGenerator(crypto)

    @Test
    fun `passwords have the requested length and contain every chosen class`() {
        repeat(200) {
            val policy = PasswordPolicy(length = 8)
            val text = passwords.generate(policy).secret.read { it.concatToString() }
            assertEquals(8, text.length)
            for (characterClass in CharacterClass.entries) {
                assertTrue(text.any { it in characterClass.characters }, "$characterClass missing in a generated password")
            }
        }
    }

    @Test
    fun `excluding ambiguous characters removes them`() {
        repeat(100) {
            val text = passwords.generate(PasswordPolicy(length = 64, excludeAmbiguous = true)).secret.read { it.concatToString() }
            assertTrue(text.none { it in "Il1O0o" })
        }
    }

    @Test
    fun `only chosen classes are used`() {
        val text = passwords.generate(PasswordPolicy(length = 128, classes = setOf(CharacterClass.DIGITS))).secret.read { it.concatToString() }
        assertTrue(text.all { it.isDigit() })
    }

    @Test
    fun `every character of the alphabet appears over many draws`() {
        val seen = mutableSetOf<Char>()
        repeat(50) {
            seen += passwords.generate(PasswordPolicy(length = 128, classes = setOf(CharacterClass.LOWERCASE))).secret.read { it.toSet() }
        }
        assertEquals(CharacterClass.LOWERCASE.characters.toSet(), seen)
    }

    @Test
    fun `entropy estimate is length times log2 of the alphabet`() {
        val generated = passwords.generate(PasswordPolicy(length = 20, classes = setOf(CharacterClass.LOWERCASE, CharacterClass.DIGITS)))
        assertEquals(20 * log2(36.0), generated.entropyBits, 1e-9)
        assertEquals("GeneratedSecret(entropyBits=${generated.entropyBits})", generated.toString())
    }

    @Test
    fun `invalid policies are refused`() {
        assertFailsWith<IllegalArgumentException> { PasswordPolicy(length = 3) }
        assertFailsWith<IllegalArgumentException> { PasswordPolicy(classes = emptySet()) }
    }

    @Test
    fun `passphrases join words from the list`() {
        val words = WordList(listOf("alpha", "bravo", "charlie", "delta"))
        val generated = passphrases.generate(words, PassphrasePolicy(wordCount = 5, separator = ".", capitalize = true))
        val parts = generated.secret.read { it.concatToString() }.split(".")
        assertEquals(5, parts.size)
        assertTrue(parts.all { part -> part.replaceFirstChar(Char::lowercaseChar) in words.words && part.first().isUpperCase() })
        assertEquals(5 * log2(4.0), generated.entropyBits, 1e-9)
    }

    @Test
    fun `word lists reject duplicates, spaces and outer hyphens`() {
        assertFailsWith<IllegalArgumentException> { WordList(listOf("same", "same")) }
        assertFailsWith<IllegalArgumentException> { WordList(listOf("ok", "-dash")) }
        assertFailsWith<IllegalArgumentException> { WordList(listOf("ok", "dash-")) }
        assertFailsWith<IllegalArgumentException> { WordList(listOf("ok", "two words")) }
        WordList(listOf("ok", "t-shirt"))
    }
}
