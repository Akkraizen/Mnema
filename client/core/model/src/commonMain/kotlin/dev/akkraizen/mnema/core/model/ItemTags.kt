package dev.akkraizen.mnema.core.model

object ItemTags {
    const val MAX_TAGS = 20
    const val MAX_LENGTH = 40

    fun normalize(tags: List<String>): List<String> = tags
        .map { tag -> tag.trim().split(WHITESPACE).filter(String::isNotEmpty).joinToString(" ").take(MAX_LENGTH).trim() }
        .filter(String::isNotEmpty)
        .distinctBy(String::lowercase)
        .take(MAX_TAGS)
        .sortedBy(String::lowercase)

    fun parse(text: String): List<String> = normalize(text.split(',', ';', '\n'))

    fun format(tags: List<String>): String = tags.joinToString(", ")

    private val WHITESPACE = Regex("\\s+")
}
