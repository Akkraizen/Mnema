package dev.akkraizen.mnema.presentation.editor

import dev.akkraizen.mnema.core.generator.CharacterClass

sealed interface GeneratorIntent {
    data class SetMode(val mode: GeneratorMode) : GeneratorIntent

    data class SetLength(val length: Int) : GeneratorIntent

    data class Toggle(val characterClass: CharacterClass) : GeneratorIntent

    data class ExcludeAmbiguous(val exclude: Boolean) : GeneratorIntent

    data class SetWordCount(val count: Int) : GeneratorIntent

    data class SetSeparator(val separator: String) : GeneratorIntent

    data class Capitalize(val capitalize: Boolean) : GeneratorIntent

    data object Regenerate : GeneratorIntent

    data object Copy : GeneratorIntent

    data object DismissCopied : GeneratorIntent
}
