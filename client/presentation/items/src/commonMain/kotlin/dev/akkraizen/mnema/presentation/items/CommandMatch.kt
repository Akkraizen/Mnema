package dev.akkraizen.mnema.presentation.items

object CommandMatch {
    private const val PREFIX = 4_000
    private const val WORD = 3_000
    private const val CONTAINS = 2_000
    private const val SUBSEQUENCE = 1_000
    private val separators = setOf(' ', '.', '-', '_', '@', '/', ':')

    fun score(query: String, vararg texts: String): Int? = texts.mapIndexedNotNull { index, text -> scoreOne(query, text)?.minus(index * 100) }.maxOrNull()

    fun <T> rank(query: String, entries: List<T>, texts: (T) -> List<String>): List<T> {
        if (query.isBlank()) return entries
        return entries.mapIndexedNotNull { index, entry ->
            score(query, *texts(entry).toTypedArray())?.let { Triple(entry, it, index) }
        }.sortedWith(compareByDescending<Triple<T, Int, Int>> { it.second }.thenBy { it.third }).map { it.first }
    }

    private fun scoreOne(query: String, text: String): Int? {
        val needle = query.trim().lowercase()
        val haystack = text.lowercase()
        if (needle.isEmpty()) return 0
        if (haystack.isEmpty()) return null
        if (haystack.startsWith(needle)) return PREFIX - haystack.length
        val word = haystack.indices.firstOrNull { index -> index > 0 && haystack[index - 1] in separators && haystack.startsWith(needle, index) }
        if (word != null) return WORD - word
        val inside = haystack.indexOf(needle)
        if (inside >= 0) return CONTAINS - inside
        var position = 0
        var gaps = 0
        for (char in needle) {
            if (char == ' ') continue
            val found = haystack.indexOf(char, position)
            if (found < 0) return null
            gaps += found - position
            position = found + 1
        }
        return SUBSEQUENCE - gaps
    }
}
