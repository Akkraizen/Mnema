package dev.akkraizen.mnema.core.sync

object ServerAddress {
    private const val SECURE = "https://"
    private const val PLAIN = "http://"
    private val localHosts = setOf("localhost", "127.0.0.1", "10.0.2.2")

    fun normalize(input: String): String? {
        val trimmed = input.trim().trimEnd('/')
        val scheme = when {
            trimmed.startsWith(SECURE) -> SECURE
            trimmed.startsWith(PLAIN) -> PLAIN
            else -> return null
        }
        val rest = trimmed.removePrefix(scheme)
        val host = rest.substringBefore('/').substringBefore(':')
        if (host.isEmpty() || rest.any { it.isWhitespace() || it == '?' || it == '#' || it == '@' }) return null
        if (scheme == PLAIN && host !in localHosts) return null
        return trimmed
    }
}
