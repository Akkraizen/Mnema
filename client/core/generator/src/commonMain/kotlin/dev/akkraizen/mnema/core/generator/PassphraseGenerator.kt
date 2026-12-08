package dev.akkraizen.mnema.core.generator

import dev.akkraizen.mnema.core.crypto.Crypto
import dev.akkraizen.mnema.core.model.Secret
import kotlin.math.log2

class PassphraseGenerator(private val crypto: Crypto) {
    fun generate(wordList: WordList, policy: PassphrasePolicy = PassphrasePolicy()): GeneratedSecret {
        val words = List(policy.wordCount) { wordList.words[crypto.randomUniform(wordList.size)] }
            .map { if (policy.capitalize) it.replaceFirstChar(Char::uppercaseChar) else it }
        val length = words.sumOf { it.length } + policy.separator.length * (words.size - 1)
        val output = CharArray(length)
        var position = 0
        words.forEachIndexed { index, word ->
            if (index > 0) position = append(policy.separator, output, position)
            position = append(word, output, position)
        }
        return GeneratedSecret(Secret.takeOwnership(output), policy.wordCount * log2(wordList.size.toDouble()))
    }

    private fun append(text: String, output: CharArray, start: Int): Int {
        text.forEachIndexed { offset, char -> output[start + offset] = char }
        return start + text.length
    }
}
