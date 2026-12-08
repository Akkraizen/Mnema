package dev.akkraizen.mnema.presentation.editor

internal data class ServerAddress(val host: String, val port: Int?, val user: String?) {
    val composite: Boolean
        get() = port != null || user != null

    companion object {
        private val SCHEME = Regex("^[a-zA-Z][a-zA-Z0-9+.-]*://")
        private val BRACKETED = Regex("^\\[([0-9a-fA-F:.]+)](?::(\\d{1,5}))?$")
        private val HOST_PORT = Regex("^([^:\\s]+)(?::(\\d{1,5}))?$")
        private const val MAX_PORT = 65535

        fun parse(text: String): ServerAddress? {
            var rest = text.trim().replace(SCHEME, "").substringBefore('/').substringBefore('?').substringBefore('#')
            val user = if ('@' in rest) rest.substringBeforeLast('@').substringBefore(':').ifBlank { null } else null
            rest = rest.substringAfterLast('@')
            val bracketed = BRACKETED.matchEntire(rest)
            val hostAndPort = when {
                bracketed != null -> bracketed.groupValues[1] to bracketed.groupValues[2]
                rest.count { it == ':' } > 1 -> rest to ""
                else -> HOST_PORT.matchEntire(rest)?.let { it.groupValues[1] to it.groupValues[2] }
            } ?: return null
            val (host, portText) = hostAndPort
            if (host.isBlank()) return null
            val port = portText.takeIf { it.isNotEmpty() }?.toIntOrNull()?.takeIf { it in 1..MAX_PORT }
            if (portText.isNotEmpty() && port == null) return null
            return ServerAddress(host, port, user)
        }
    }
}
