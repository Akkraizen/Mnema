package dev.akkraizen.mnema.core.browser

class PasskeyOrigin private constructor(val origin: String, val host: String) {
    fun allows(rpId: String): Boolean {
        if (rpId.isEmpty() || rpId.length > MAX_HOST_LENGTH || !isHostName(rpId)) return false
        if (rpId != LOCALHOST && '.' !in rpId.trim('.')) return false
        return host == rpId || host.endsWith(".$rpId")
    }

    override fun toString(): String = "PasskeyOrigin($origin)"

    companion object {
        private const val HTTPS = "https://"
        private const val HTTP = "http://"
        private const val LOCALHOST = "localhost"
        private const val MAX_HOST_LENGTH = 253
        private const val MAX_PORT = 65_535
        private const val DEFAULT_HTTPS_PORT = 443
        private const val DEFAULT_HTTP_PORT = 80

        fun parse(url: String): PasskeyOrigin? {
            val trimmed = url.trim()
            val secure = trimmed.startsWith(HTTPS, ignoreCase = true)
            if (!secure && !trimmed.startsWith(HTTP, ignoreCase = true)) return null
            val authority = trimmed.substring(if (secure) HTTPS.length else HTTP.length).takeWhile { it != '/' && it != '?' && it != '#' }
            if ('@' in authority) return null
            val host = authority.substringBefore(':').lowercase()
            val portText = authority.substringAfter(':', "")
            if (host.isEmpty() || host.length > MAX_HOST_LENGTH || !isHostName(host)) return null
            if (!secure && host != LOCALHOST && !host.endsWith(".$LOCALHOST")) return null
            val port = if (portText.isEmpty()) null else portText.takeIf { it.length <= 5 && it.all(Char::isDigit) }?.toInt()?.takeIf { it in 1..MAX_PORT } ?: return null
            val defaultPort = if (secure) DEFAULT_HTTPS_PORT else DEFAULT_HTTP_PORT
            val suffix = if (port == null || port == defaultPort) "" else ":$port"
            return PasskeyOrigin((if (secure) HTTPS else HTTP) + host + suffix, host)
        }

        private fun isHostName(value: String): Boolean =
            value.all { it in 'a'..'z' || it in '0'..'9' || it == '.' || it == '-' } && !value.startsWith('.') && !value.endsWith('.') && ".." !in value
    }
}
