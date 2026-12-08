package dev.akkraizen.mnema.core.common

object TitleOrder : Comparator<String> {
    override fun compare(a: String, b: String): Int {
        val byScript = scriptRank(a).compareTo(scriptRank(b))
        if (byScript != 0) return byScript
        val byLetters = normalized(a).compareTo(normalized(b))
        return if (byLetters != 0) byLetters else a.compareTo(b)
    }

    private fun scriptRank(text: String): Int {
        val first = text.trim().firstOrNull { it.isLetterOrDigit() } ?: return OTHER
        return when {
            first in 'Ѐ'..'ӿ' -> CYRILLIC
            first.isLetter() -> LATIN
            else -> OTHER
        }
    }

    private fun normalized(text: String): String = text.trim().lowercase().replace('ё', 'е')

    private const val CYRILLIC = 0
    private const val LATIN = 1
    private const val OTHER = 2
}
