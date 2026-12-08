package dev.akkraizen.mnema.infra.importers

import dev.akkraizen.mnema.core.model.Login
import dev.akkraizen.mnema.core.model.Totp
import dev.akkraizen.mnema.core.vault.ImportedItem

internal object TotpEntries {
    fun item(issuer: String?, account: String?, totp: Totp, tags: List<String> = emptyList(), notes: String? = null): ImportedItem {
        val cleanIssuer = issuer?.trim().orEmpty()
        val cleanAccount = account?.trim().orEmpty().let { if (cleanIssuer.isNotEmpty()) it.removePrefix("$cleanIssuer:").trim() else it }
        val login = Login(
            title = cleanIssuer.ifEmpty { cleanAccount }.ifEmpty { ImportFields.UNTITLED },
            username = cleanAccount,
            totp = totp,
            notes = ImportFields.secret(notes?.trim()?.takeIf { it.isNotEmpty() }),
        )
        return ImportedItem(login, tags)
    }
}
