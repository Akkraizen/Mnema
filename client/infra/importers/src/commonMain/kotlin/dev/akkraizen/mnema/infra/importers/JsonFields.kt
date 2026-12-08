package dev.akkraizen.mnema.infra.importers

import dev.akkraizen.mnema.core.vault.ImportException
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

internal object JsonFields {
    fun parseObject(text: String): JsonObject = try {
        Json.parseToJsonElement(text) as? JsonObject
    } catch (error: SerializationException) {
        null
    } ?: throw ImportException.Unreadable()

    fun text(source: JsonObject, key: String): String? = (source[key] as? JsonPrimitive)?.takeIf { it !is JsonNull }?.content
}
