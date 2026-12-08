package dev.akkraizen.mnema.presentation.editor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.akkraizen.mnema.core.generator.EffLargeWordList
import dev.akkraizen.mnema.core.generator.GeneratedSecret
import dev.akkraizen.mnema.core.generator.PassphraseGenerator
import dev.akkraizen.mnema.core.generator.PassphrasePolicy
import dev.akkraizen.mnema.core.generator.PasswordGenerator
import dev.akkraizen.mnema.core.vault.SecretClipboard
import dev.akkraizen.mnema.core.vault.VaultSession
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

class GeneratorViewModel(
    private val session: VaultSession,
    private val passwords: PasswordGenerator,
    private val passphrases: PassphraseGenerator,
    private val clipboard: SecretClipboard,
) : ViewModel() {
    private val mutableState = MutableStateFlow(generate(GeneratorUiState()))

    val state: StateFlow<GeneratorUiState> = mutableState.asStateFlow()

    fun onIntent(intent: GeneratorIntent) {
        session.recordActivity()
        val current = mutableState.value
        when (intent) {
            is GeneratorIntent.SetMode -> regenerate(current.copy(mode = intent.mode))
            is GeneratorIntent.SetLength -> regenerate(current.copy(policy = current.policy.copy(length = intent.length.coerceIn(current.minimumLength, current.maximumLength))))
            is GeneratorIntent.Toggle -> {
                val classes = if (current.includes(intent.characterClass)) current.policy.classes - intent.characterClass else current.policy.classes + intent.characterClass
                if (classes.isNotEmpty()) regenerate(current.copy(policy = current.policy.copy(classes = classes, length = maxOf(current.policy.length, classes.size))))
            }
            is GeneratorIntent.ExcludeAmbiguous -> regenerate(current.copy(policy = current.policy.copy(excludeAmbiguous = intent.exclude)))
            is GeneratorIntent.SetWordCount -> regenerate(
                current.copy(passphrasePolicy = current.passphrasePolicy.copy(wordCount = intent.count.coerceIn(PassphrasePolicy.MIN_WORDS, PassphrasePolicy.MAX_WORDS))),
            )
            is GeneratorIntent.SetSeparator -> if (intent.separator in GeneratorUiState.SEPARATORS) {
                regenerate(current.copy(passphrasePolicy = current.passphrasePolicy.copy(separator = intent.separator)))
            }
            is GeneratorIntent.Capitalize -> regenerate(current.copy(passphrasePolicy = current.passphrasePolicy.copy(capitalize = intent.capitalize)))
            GeneratorIntent.Regenerate -> regenerate(current)
            GeneratorIntent.Copy -> viewModelScope.launch {
                val chars = current.password.toCharArray()
                try {
                    clipboard.copy(chars)
                } finally {
                    chars.fill('\u0000')
                }
                mutableState.value = mutableState.value.copy(copied = true)
            }
            GeneratorIntent.DismissCopied -> mutableState.value = current.copy(copied = false)
        }
    }

    private fun regenerate(state: GeneratorUiState) {
        mutableState.value = generate(state)
    }

    private fun generate(state: GeneratorUiState): GeneratorUiState {
        val generated: GeneratedSecret = when (state.mode) {
            GeneratorMode.PASSWORD -> passwords.generate(state.policy)
            GeneratorMode.PASSPHRASE -> passphrases.generate(EffLargeWordList.wordList, state.passphrasePolicy)
        }
        val text = generated.secret.read { it.concatToString() }
        generated.secret.wipe()
        return state.copy(password = text, entropyBits = generated.entropyBits.roundToInt(), copied = false)
    }
}
