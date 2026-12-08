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

internal object AegisJsonImporter {
    private const val TOTP = "totp"

    fun parse(text: String): ImportResult {
        val root = JsonFields.parseObject(text)
        val header = root["header"] as? JsonObject
        val slots = header?.get("slots")
        if (slots != null && slots !is JsonNull) throw ImportException.Encrypted()
        val db = root["db"]
        if (db is JsonPrimitive && db !is JsonNull) throw ImportException.Encrypted()
        val entries = (db as? JsonObject)?.get("entries") as? JsonArray ?: throw ImportException.Unreadable()
        val groups = ((db["groups"] as? JsonArray).orEmpty()).mapNotNull { it as? JsonObject }
            .mapNotNull { group -> JsonFields.text(group, "uuid")?.let { uuid -> uuid to JsonFields.text(group, "name").orEmpty() } }
            .toMap()
        val items = mutableListOf<ImportedItem>()
        var skipped = 0
        for (entry in entries) {
            val item = (entry as? JsonObject)?.let { imported(it, groups) }
            if (item == null) skipped++ else items += item
        }
        return ImportResult(items, skipped)
    }

    private fun imported(entry: JsonObject, groups: Map<String, String>): ImportedItem? {
        if (JsonFields.text(entry, "type")?.lowercase() != TOTP) return null
        val info = entry["info"] as? JsonObject ?: return null
        val secret = JsonFields.text(info, "secret") ?: return null
        val totp = try {
            OtpAuthUri.totp(
                secret,
                OtpAuthUri.algorithmNamed(JsonFields.text(info, "algo")),
                (info["digits"] as? JsonPrimitive)?.intOrNull ?: OtpAuthUri.DEFAULT_DIGITS,
                (info["period"] as? JsonPrimitive)?.intOrNull ?: OtpAuthUri.DEFAULT_PERIOD_SECONDS,
            )
        } catch (error: Exception) {
            return null
        }
        val tags = (entry["groups"] as? JsonArray).orEmpty().mapNotNull { (it as? JsonPrimitive)?.takeIf { value -> value !is JsonNull }?.content }
            .mapNotNull { groups[it]?.takeIf(String::isNotBlank) }
            .ifEmpty { listOfNotNull(JsonFields.text(entry, "group")?.takeIf { it.isNotBlank() }) }
        return TotpEntries.item(JsonFields.text(entry, "issuer"), JsonFields.text(entry, "name"), totp, tags, JsonFields.text(entry, "note"))
    }
}
