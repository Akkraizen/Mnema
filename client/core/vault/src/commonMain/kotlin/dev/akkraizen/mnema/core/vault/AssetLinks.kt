package dev.akkraizen.mnema.core.vault

import dev.akkraizen.mnema.core.model.Item
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

object AssetLinks {
    const val LOGIN_RELATION = "delegate_permission/common.get_login_creds"
    const val PATH = "/.well-known/assetlinks.json"
    private const val ANDROID_APP = "android_app"
    private const val ANDROID_APP_URL = "androidapp://"
    private const val MIN_LABEL_LENGTH = 3

    fun allows(statements: String, packageName: String, fingerprints: Set<String>): Boolean {
        val wanted = fingerprints.map(::normalize).toSet()
        if (wanted.isEmpty()) return false
        val root = try {
            Json.parseToJsonElement(statements)
        } catch (error: SerializationException) {
            return false
        } catch (error: IllegalArgumentException) {
            return false
        }
        val list = root as? JsonArray ?: return false
        return list.any { statement ->
            val entry = statement as? JsonObject ?: return@any false
            val relations = (entry["relation"] as? JsonArray).strings()
            val target = entry["target"] as? JsonObject ?: return@any false
            LOGIN_RELATION in relations &&
                target.string("namespace") == ANDROID_APP &&
                target.string("package_name") == packageName &&
                (target["sha256_cert_fingerprints"] as? JsonArray).strings().any { normalize(it) in wanted }
        }
    }

    fun candidateHosts(items: List<Item>, packageName: String): Map<String, List<Item>> {
        val segments = packageName.lowercase().split('.').filter { it.length >= MIN_LABEL_LENGTH }.toSet()
        if (segments.isEmpty()) return emptyMap()
        val byHost = linkedMapOf<String, MutableList<Item>>()
        for (item in items) {
            for (url in AutofillFields.urls(item.payload)) {
                if (url.startsWith(ANDROID_APP_URL, ignoreCase = true)) continue
                val host = LoginMatcher.hostOf(url)
                if (!isPlainHost(host)) continue
                val labels = host.split('.').dropLast(1)
                if (labels.none { it in segments }) continue
                byHost.getOrPut(host) { mutableListOf() }.let { if (item !in it) it += item }
            }
        }
        return byHost
    }

    fun normalize(fingerprint: String): String = fingerprint.filter { it.isLetterOrDigit() }.uppercase()

    fun format(digest: ByteArray): String = digest.joinToString(":") { byte -> (byte.toInt() and 0xFF).toString(16).padStart(2, '0').uppercase() }

    private fun isPlainHost(host: String): Boolean =
        '.' in host && host.all { it.isLetterOrDigit() || it == '.' || it == '-' } && host.any { it.isLetter() }

    private fun JsonArray?.strings(): List<String> = this?.mapNotNull { (it as? JsonPrimitive)?.takeIf { value -> value.isString }?.content }.orEmpty()

    private fun JsonObject.string(key: String): String? = (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content
}
