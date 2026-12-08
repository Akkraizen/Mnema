package dev.akkraizen.mnema.infra.importers

import dev.akkraizen.mnema.core.generator.OtpAuthUri
import dev.akkraizen.mnema.core.vault.ImportException
import dev.akkraizen.mnema.core.vault.ImportResult
import dev.akkraizen.mnema.core.vault.ImportedItem
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull

internal object TwoFasImporter {
    private const val TOTP = "TOTP"

    fun parse(text: String): ImportResult {
        val root = JsonFields.parseObject(text)
        val encrypted = root["servicesEncrypted"]
        if (encrypted != null && encrypted !is JsonNull) throw ImportException.Encrypted()
        val services = root["services"] as? JsonArray ?: throw ImportException.Unreadable()
        val groups = (root["groups"] as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }
            .mapNotNull { group -> JsonFields.text(group, "id")?.let { id -> id to JsonFields.text(group, "name").orEmpty() } }
            .toMap()
        val items = mutableListOf<ImportedItem>()
        var skipped = 0
        for (service in services) {
            val item = (service as? JsonObject)?.let { imported(it, groups) }
            if (item == null) skipped++ else items += item
        }
        return ImportResult(items, skipped)
    }

    private fun imported(service: JsonObject, groups: Map<String, String>): ImportedItem? {
        val otp = service["otp"] as? JsonObject
        val type = otp?.let { JsonFields.text(it, "tokenType") } ?: TOTP
        if (!type.equals(TOTP, ignoreCase = true)) return null
        val secret = JsonFields.text(service, "secret") ?: return null
        val totp = try {
            OtpAuthUri.totp(
                secret,
                OtpAuthUri.algorithmNamed(otp?.let { JsonFields.text(it, "algorithm") }),
                (otp?.get("digits") as? JsonPrimitive)?.intOrNull ?: OtpAuthUri.DEFAULT_DIGITS,
                (otp?.get("period") as? JsonPrimitive)?.intOrNull ?: OtpAuthUri.DEFAULT_PERIOD_SECONDS,
            )
        } catch (error: Exception) {
            return null
        }
        val issuer = otp?.let { JsonFields.text(it, "issuer") }?.takeIf { it.isNotBlank() } ?: JsonFields.text(service, "name")
        val account = otp?.let { JsonFields.text(it, "account") ?: JsonFields.text(it, "label") }
        val tags = listOfNotNull(JsonFields.text(service, "groupId")?.let(groups::get)?.takeIf { it.isNotBlank() })
        return TotpEntries.item(issuer, account, totp, tags)
    }
}
