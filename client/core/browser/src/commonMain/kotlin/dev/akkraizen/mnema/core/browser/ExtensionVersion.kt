package dev.akkraizen.mnema.core.browser

object ExtensionVersion {
    private const val MAX_LENGTH = 32
    private const val MAX_PARTS = 4
    private val PATTERN = Regex("""\d{1,9}(\.\d{1,9}){0,3}""")

    fun isValid(version: String): Boolean = version.length <= MAX_LENGTH && PATTERN.matches(version)

    fun isOlder(installed: String, bundled: String): Boolean {
        if (!isValid(installed) || !isValid(bundled)) return false
        val left = parts(installed)
        val right = parts(bundled)
        for (index in 0 until MAX_PARTS) {
            if (left[index] != right[index]) return left[index] < right[index]
        }
        return false
    }

    private fun parts(version: String): List<Long> {
        val numbers = version.split('.').map(String::toLong)
        return numbers + List(MAX_PARTS - numbers.size) { 0L }
    }
}
