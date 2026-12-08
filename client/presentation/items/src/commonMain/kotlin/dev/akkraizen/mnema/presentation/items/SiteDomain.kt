package dev.akkraizen.mnema.presentation.items

import dev.akkraizen.mnema.core.model.ItemPayload
import dev.akkraizen.mnema.core.vault.AutofillFields

object SiteDomain {
    fun of(payload: ItemPayload): String? = AutofillFields.urls(payload).firstNotNullOfOrNull(::host)

    fun host(url: String): String? {
        val withoutScheme = url.trim().substringAfter("://", url.trim())
        if (url.trim().startsWith("androidapp:", ignoreCase = true)) return null
        val host = withoutScheme.substringBefore('/').substringBefore('?').substringBefore('#').substringAfterLast('@').substringBefore(':').lowercase()
        if (host.isEmpty() || host.any { !(it.isLetterOrDigit() || it == '.' || it == '-') }) return null
        return host.removePrefix("www.")
    }
}
