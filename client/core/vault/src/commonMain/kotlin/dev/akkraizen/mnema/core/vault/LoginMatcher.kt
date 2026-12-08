package dev.akkraizen.mnema.core.vault

import dev.akkraizen.mnema.core.model.Item

object LoginMatcher {
    private const val ANDROID_APP = "androidapp://"

    fun matching(items: List<Item>, webDomain: String?, packageName: String?): List<Item> {
        val domain = webDomain?.let(::hostOf)?.takeIf { it.isNotEmpty() }
        return items.filter { item ->
            AutofillFields.urls(item.payload).any { url -> matchesApp(url, packageName) || (domain != null && matchesDomain(url, domain)) }
        }.sortedBy { it.payload.title.lowercase() }
    }

    fun matchesDomain(url: String, domain: String): Boolean {
        if (url.startsWith(ANDROID_APP, ignoreCase = true)) return false
        val host = hostOf(url)
        if (host.isEmpty()) return false
        val target = domain.lowercase().removePrefix("www.")
        return host == target || target.endsWith(".$host") || host.endsWith(".$target")
    }

    private fun matchesApp(url: String, packageName: String?): Boolean =
        packageName != null && url.startsWith(ANDROID_APP, ignoreCase = true) && url.substring(ANDROID_APP.length).trimEnd('/') == packageName

    internal fun hostOf(text: String): String {
        val withoutScheme = text.trim().substringAfter("://", text.trim())
        return withoutScheme.substringBefore('/').substringBefore('?').substringBefore('#').substringAfter('@').substringBefore(':')
            .lowercase().removePrefix("www.")
    }
}
