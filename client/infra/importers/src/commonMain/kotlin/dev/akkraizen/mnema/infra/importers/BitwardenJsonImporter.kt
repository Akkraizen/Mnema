package dev.akkraizen.mnema.infra.importers

import dev.akkraizen.mnema.core.model.Card
import dev.akkraizen.mnema.core.model.EmailAddress
import dev.akkraizen.mnema.core.model.Identity
import dev.akkraizen.mnema.core.model.ItemPayload
import dev.akkraizen.mnema.core.model.Server
import dev.akkraizen.mnema.core.vault.ImportException
import dev.akkraizen.mnema.core.vault.ImportResult
import dev.akkraizen.mnema.core.vault.ImportedItem
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull

internal object BitwardenJsonImporter {
    private const val LOGIN = 1
    private const val NOTE = 2
    private const val CARD = 3
    private const val IDENTITY = 4
    private const val SERVER = "server"
    private const val EMAIL = "email"

    fun parse(text: String): ImportResult {
        val root = try {
            Json.parseToJsonElement(text) as? JsonObject
        } catch (error: SerializationException) {
            null
        } ?: throw ImportException.Unreadable()
        if ((root["encrypted"] as? JsonPrimitive)?.booleanOrNull == true) throw ImportException.Encrypted()
        val entries = root["items"] as? JsonArray ?: throw ImportException.Unreadable()
        val items = mutableListOf<ImportedItem>()
        var skipped = 0
        for (entry in entries) {
            val imported = (entry as? JsonObject)?.let(::imported)
            if (imported == null) skipped++ else items += imported
        }
        return ImportResult(items, skipped)
    }

    private fun imported(item: JsonObject): ImportedItem? {
        val tags = (item["tags"] as? JsonArray).orEmpty().mapNotNull { (it as? JsonPrimitive)?.takeIf { tag -> tag !is JsonNull }?.content }
        val markers = NoteMarkers.extract(item.text("notes"), tags, item.text("status"))
        val payload = convert(item, markers.notes) ?: return null
        return ImportFields.imported(payload, markers)
    }

    private fun convert(item: JsonObject, notes: String?): ItemPayload? {
        val name = item.text("name").orEmpty()
        if (item.text("type") == SERVER) return server(name, item.obj(SERVER), notes)
        if (item.text("type") == EMAIL) return email(name, item.obj(EMAIL), notes)
        return when ((item["type"] as? JsonPrimitive)?.intOrNull) {
            LOGIN -> {
                val login = item.obj("login")
                val uris = (login?.get("uris") as? JsonArray).orEmpty().mapNotNull { (it as? JsonObject)?.text("uri") }
                ImportFields.login(name, login?.text("username"), login?.text("password"), ImportFields.urls(*uris.toTypedArray()), notes, login?.text("totp"), login?.text("email"), login?.text("phone"))
            }
            NOTE -> ImportFields.note(name, notes)
            CARD -> {
                val card = item.obj("card")
                Card(
                    title = name.ifBlank { ImportFields.UNTITLED },
                    cardholder = card?.text("cardholderName").orEmpty(),
                    number = ImportFields.secret(card?.text("number")?.filter { it.isDigit() }),
                    expiryMonth = card?.text("expMonth")?.toIntOrNull()?.takeIf { it in 1..12 },
                    expiryYear = card?.text("expYear")?.toIntOrNull()?.let { if (it < 100) 2000 + it else it },
                    securityCode = ImportFields.secret(card?.text("code")),
                    notes = ImportFields.secret(notes),
                )
            }
            IDENTITY -> {
                val identity = item.obj("identity")
                fun part(key: String) = identity?.text(key)?.trim().orEmpty()
                Identity(
                    title = name.ifBlank { ImportFields.UNTITLED },
                    fullName = listOf("firstName", "middleName", "lastName").map(::part).filter(String::isNotEmpty).joinToString(" "),
                    email = part("email"),
                    phone = part("phone"),
                    address = listOf("address1", "address2", "address3", "city", "state", "postalCode", "country").map(::part).filter(String::isNotEmpty).joinToString(", "),
                    notes = ImportFields.secret(notes),
                )
            }
            else -> null
        }
    }

    private fun server(name: String, server: JsonObject?, notes: String?): Server {
        fun part(key: String) = server?.text(key)?.trim().orEmpty()
        val host = part("host")
        return Server(
            title = name.ifBlank { host }.ifBlank { ImportFields.UNTITLED },
            host = host,
            port = part("port").toIntOrNull()?.takeIf { it in Server.PORT_RANGE },
            username = part("username"),
            password = ImportFields.secret(server?.text("password")),
            privateKey = ImportFields.secret(server?.text("privateKey")),
            passphrase = ImportFields.secret(server?.text("passphrase")),
            provider = part("provider"),
            providerUrl = part("providerUrl"),
            notes = ImportFields.secret(notes),
        )
    }

    private fun email(name: String, email: JsonObject?, notes: String?): EmailAddress? {
        val address = email?.text("address")?.trim().orEmpty()
        if (address.isEmpty()) return null
        val urls = (email?.get("urls") as? JsonArray).orEmpty().mapNotNull { (it as? JsonPrimitive)?.takeIf { url -> url !is JsonNull }?.content }
        return EmailAddress(
            title = name.ifBlank { address },
            address = address,
            provider = email?.text("provider")?.trim().orEmpty(),
            notes = ImportFields.secret(notes),
            urls = ImportFields.urls(*urls.toTypedArray()),
            password = ImportFields.secret(email?.text("password")),
        )
    }

    private fun JsonObject.obj(key: String): JsonObject? = this[key] as? JsonObject

    private fun JsonObject.text(key: String): String? = (this[key] as? JsonPrimitive)?.takeIf { it !is JsonNull }?.content

    private fun JsonArray?.orEmpty(): List<JsonElement> = this ?: emptyList()
}
