package dev.akkraizen.mnema.core.generator

class WordList(words: List<String>) {
    val words: List<String> = words.toList()

    val size: Int
        get() = words.size

    init {
        require(words.size >= MIN_SIZE) { "A word list needs at least $MIN_SIZE words" }
        require(words.toSet().size == words.size) { "A word list must not contain duplicates" }
        require(words.all(::isWord)) { "Words consist of letters, with hyphens only between letters" }
    }

    private fun isWord(word: String): Boolean =
        word.isNotEmpty() && word.first().isLetter() && word.last().isLetter() && word.all { it.isLetter() || it == '-' }

    private companion object {
        const val MIN_SIZE = 2
    }
}
