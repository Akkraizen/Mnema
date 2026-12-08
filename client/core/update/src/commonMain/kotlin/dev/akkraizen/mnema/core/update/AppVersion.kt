package dev.akkraizen.mnema.core.update

class AppVersion private constructor(private val parts: List<Long>, private val text: String) : Comparable<AppVersion> {
    override fun compareTo(other: AppVersion): Int {
        for (index in 0 until MAX_PARTS) {
            val difference = part(index).compareTo(other.part(index))
            if (difference != 0) return difference
        }
        return 0
    }

    override fun equals(other: Any?): Boolean = other is AppVersion && compareTo(other) == 0

    override fun hashCode(): Int = (0 until MAX_PARTS).map(::part).hashCode()

    override fun toString(): String = text

    private fun part(index: Int): Long = parts.getOrElse(index) { 0L }

    companion object {
        private const val MAX_PARTS = 4
        private val PATTERN = Regex("""\d{1,9}(\.\d{1,9}){0,3}""")

        fun parse(text: String): AppVersion? =
            if (PATTERN.matches(text)) AppVersion(text.split('.').map(String::toLong), text) else null
    }
}
