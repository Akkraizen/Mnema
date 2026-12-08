package dev.akkraizen.mnema.presentation.editor

internal object TitleSuggestion {
    private val SCHEME = Regex("^[a-zA-Z][a-zA-Z0-9+.-]*://")
    private val TRIVIAL_PREFIXES = listOf("www.", "m.", "login.", "account.", "accounts.", "auth.", "id.")

    fun fromUrls(text: String): String? {
        val first = text.lineSequence().map(String::trim).firstOrNull { it.isNotEmpty() } ?: return null
        return hostOf(first)?.let(::shorten)
    }

    fun fromHost(text: String): String? = ServerAddress.parse(text)?.host?.takeIf { it.isNotBlank() }

    private fun hostOf(url: String): String? {
        val host = url.replace(SCHEME, "").substringBefore('/').substringBefore('?').substringBefore('#').substringAfterLast('@').substringBefore(':')
        return host.lowercase().takeIf { it.isNotBlank() && '.' in it }
    }

    private fun shorten(host: String): String {
        var result = host
        while (true) {
            val prefix = TRIVIAL_PREFIXES.firstOrNull { result.startsWith(it) && result.removePrefix(it).contains('.') } ?: return result
            result = result.removePrefix(prefix)
        }
    }
}
