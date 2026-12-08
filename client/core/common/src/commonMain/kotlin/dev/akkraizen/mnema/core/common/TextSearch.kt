package dev.akkraizen.mnema.core.common

object TextSearch {
    fun matches(query: String, texts: Iterable<String?>): Boolean {
        val terms = terms(query)
        if (terms.isEmpty()) return true
        val haystack = texts.filterNotNull().joinToString("\n").lowercase()
        return terms.all { it in haystack }
    }

    fun matches(query: String, vararg texts: String?): Boolean = matches(query, texts.asIterable())

    private fun terms(query: String): List<String> = query.trim().lowercase().split(WHITESPACE).filter { it.isNotEmpty() }

    private val WHITESPACE = Regex("\\s+")
}
