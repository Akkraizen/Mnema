package dev.akkraizen.mnema.presentation.editor

import dev.akkraizen.mnema.core.generator.CharacterClass
import dev.akkraizen.mnema.core.generator.PassphrasePolicy
import dev.akkraizen.mnema.core.generator.PasswordPolicy

data class GeneratorUiState(
    val mode: GeneratorMode = GeneratorMode.PASSWORD,
    val policy: PasswordPolicy = PasswordPolicy(),
    val passphrasePolicy: PassphrasePolicy = PassphrasePolicy(),
    val password: String = "",
    val entropyBits: Int = 0,
    val copied: Boolean = false,
) {
    val minimumLength: Int
        get() = maxOf(PasswordPolicy.MIN_LENGTH, policy.classes.size)

    val maximumLength: Int
        get() = PasswordPolicy.MAX_LENGTH

    fun includes(characterClass: CharacterClass): Boolean = characterClass in policy.classes

    override fun toString(): String = "GeneratorUiState(mode=$mode, policy=$policy, passphrasePolicy=$passphrasePolicy, entropyBits=$entropyBits)"

    companion object {
        val SEPARATORS = listOf("-", " ", ".", "_")
    }
}
