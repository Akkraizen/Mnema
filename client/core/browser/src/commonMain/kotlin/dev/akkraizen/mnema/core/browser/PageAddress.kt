package dev.akkraizen.mnema.core.browser

internal object PageAddress {
    private val schemes = listOf("https://", "http://")

    fun host(url: String): String? {
        val trimmed = url.trim()
        val scheme = schemes.firstOrNull { trimmed.startsWith(it, ignoreCase = true) } ?: return null
        val host = trimmed.substring(scheme.length).substringBefore('/').substringBefore('?').substringBefore('#').substringAfterLast('@').substringBefore(':').lowercase()
        if (host.isEmpty() || host.any { !(it.isLetterOrDigit() || it == '.' || it == '-') }) return null
        return host
    }

    fun origin(url: String): String? {
        val host = host(url) ?: return null
        val scheme = schemes.first { url.trim().startsWith(it, ignoreCase = true) }
        return scheme + host
    }
}
