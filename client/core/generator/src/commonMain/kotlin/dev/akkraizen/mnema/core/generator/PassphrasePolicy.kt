package dev.akkraizen.mnema.core.generator

data class PassphrasePolicy(
    val wordCount: Int = 6,
    val separator: String = "-",
    val capitalize: Boolean = false,
) {
    init {
        require(wordCount in MIN_WORDS..MAX_WORDS) { "A passphrase has between $MIN_WORDS and $MAX_WORDS words" }
        require(separator.none { it.isLetter() }) { "The separator must not contain letters" }
    }

    companion object {
        const val MIN_WORDS = 3
        const val MAX_WORDS = 20
    }
}
