package dev.akkraizen.mnema.core.graph.audit

import dev.akkraizen.mnema.core.model.TwoFactorMethod

class TwoFactorDirectory(private val sites: Map<String, Set<TwoFactorMethod>>) {
    val size: Int
        get() = sites.size

    fun methodsFor(url: String): Set<TwoFactorMethod> {
        var domain = hostOf(url) ?: return emptySet()
        while (true) {
            sites[domain]?.let { return it }
            val dot = domain.indexOf('.')
            if (dot < 0 || domain.indexOf('.', dot + 1) < 0) return emptySet()
            domain = domain.substring(dot + 1)
        }
    }

    companion object {
        val EMPTY = TwoFactorDirectory(emptyMap())

        val bundled: TwoFactorDirectory by lazy { parse(TwoFactorDirectorySnapshot.entries) }

        private val CODES = mapOf(
            't' to TwoFactorMethod.AUTHENTICATOR,
            'u' to TwoFactorMethod.SECURITY_KEY,
            'h' to TwoFactorMethod.SECURITY_KEY,
            's' to TwoFactorMethod.SMS,
            'c' to TwoFactorMethod.PHONE_CALL,
            'e' to TwoFactorMethod.EMAIL_CODE,
            'a' to TwoFactorMethod.APP_PROMPT,
        )

        fun parse(entries: Sequence<String>): TwoFactorDirectory = TwoFactorDirectory(
            entries.mapNotNull { entry ->
                val separator = entry.indexOf('=')
                if (separator <= 0) return@mapNotNull null
                val methods = entry.substring(separator + 1).mapNotNull(CODES::get).toSet()
                if (methods.isEmpty()) null else entry.substring(0, separator).lowercase() to methods
            }.toMap(),
        )

        fun hostOf(url: String): String? {
            val withoutScheme = url.trim().substringAfter("://")
            val host = withoutScheme.substringBefore('/').substringBefore('?').substringBefore('#')
                .substringAfterLast('@').substringBefore(':').lowercase().removePrefix("www.").trimEnd('.')
            return host.takeIf { it.contains('.') && it.none(Char::isWhitespace) }
        }
    }
}
