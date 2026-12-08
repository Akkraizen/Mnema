package dev.akkraizen.mnema.core.generator

import dev.akkraizen.mnema.core.crypto.Crypto
import dev.akkraizen.mnema.core.model.Secret
import kotlin.math.log2

class PasswordGenerator(private val crypto: Crypto) {
    fun generate(policy: PasswordPolicy = PasswordPolicy()): GeneratedSecret {
        val alphabets = policy.classes.sortedBy { it.ordinal }.map { it.alphabet(policy.excludeAmbiguous) }
        val union = alphabets.joinToString("")
        val output = CharArray(policy.length)
        alphabets.forEachIndexed { index, alphabet -> output[index] = pick(alphabet) }
        for (index in alphabets.size until output.size) {
            output[index] = pick(union)
        }
        shuffle(output)
        return GeneratedSecret(Secret.takeOwnership(output), entropyBits(policy.length, union.length))
    }

    private fun pick(alphabet: String): Char = alphabet[crypto.randomUniform(alphabet.length)]

    private fun shuffle(chars: CharArray) {
        for (index in chars.lastIndex downTo 1) {
            val other = crypto.randomUniform(index + 1)
            val held = chars[index]
            chars[index] = chars[other]
            chars[other] = held
        }
    }

    private fun entropyBits(length: Int, alphabetSize: Int): Double = length * log2(alphabetSize.toDouble())
}
