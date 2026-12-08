package dev.akkraizen.mnema.infra.browser

import dev.akkraizen.mnema.core.browser.BrowserError
import dev.akkraizen.mnema.core.browser.BrowserRequest
import dev.akkraizen.mnema.core.browser.BrowserResponse
import dev.akkraizen.mnema.core.browser.ThemeRole
import dev.akkraizen.mnema.core.common.SecretChars
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

object BrowserMessageCodec {
    class Decoded(val id: String, val request: BrowserRequest?) {
        override fun toString(): String = "Decoded(id=$id)"
    }

    fun decode(bytes: ByteArray): Decoded {
        val root = try {
            Json.parseToJsonElement(bytes.decodeToString()) as? JsonObject
        } catch (error: SerializationException) {
            null
        } catch (error: IllegalArgumentException) {
            null
        } ?: return Decoded("", null)
        val id = root.text("id").orEmpty().take(MAX_ID_LENGTH)
        val request = when (root.text("type")) {
            "pair" -> root.text("name")?.let { BrowserRequest.Pair(it) }
            "pairStatus" -> root.text("requestId")?.let { BrowserRequest.PairStatus(it) }
            "status" -> BrowserRequest.Status(root.text("token"), root.text("version"))
            "logins" -> both(root.text("token"), root.text("url")) { token, url -> BrowserRequest.Logins(token, url) }
            "credentials" -> both(root.text("token"), root.text("url")) { token, url -> root.text("itemId")?.let { BrowserRequest.Credentials(token, url, it) } }
            "totp" -> both(root.text("token"), root.text("url")) { token, url -> root.text("itemId")?.let { BrowserRequest.TotpCode(token, url, it) } }
            "save" -> both(root.text("token"), root.text("url")) { token, url ->
                root.text("password")?.let { BrowserRequest.Save(token, url, root.text("username").orEmpty(), SecretChars.takeOwnership(it.toCharArray())) }
            }
            "showApp" -> root.text("token")?.let { BrowserRequest.ShowApp(it) }
            "theme" -> root.text("token")?.let { BrowserRequest.Theme(it) }
            "passkeyCreate" -> both(root.text("token"), root.text("url")) { token, url -> passkeyCreate(root, token, url) }
            "passkeyGet" -> both(root.text("token"), root.text("url")) { token, url ->
                root.text("challenge")?.let { BrowserRequest.PasskeyGet(token, url, root.text("rpId"), it, root.texts("allowIds")) }
            }
            else -> null
        }
        return Decoded(id, request)
    }

    fun encode(id: String, response: BrowserResponse): ByteArray {
        val json = buildJsonObject {
            put("id", id)
            when (response) {
                is BrowserResponse.PairPending -> {
                    put("type", "pairPending")
                    put("requestId", response.requestId)
                    put("code", response.code)
                }
                is BrowserResponse.PairApproved -> {
                    put("type", "pairApproved")
                    put("clientId", response.clientId)
                    put("token", response.token)
                }
                BrowserResponse.PairDenied -> put("type", "pairDenied")
                is BrowserResponse.Status -> {
                    put("type", "status")
                    put("paired", response.paired)
                    put("locked", response.locked)
                }
                is BrowserResponse.Logins -> {
                    put("type", "logins")
                    put("logins", buildJsonArray {
                        response.logins.forEach { login ->
                            add(buildJsonObject {
                                put("id", login.id)
                                put("title", login.title)
                                put("username", login.username)
                                put("hasTotp", login.hasTotp)
                            })
                        }
                    })
                    response.lookalike?.let { put("lookalike", it) }
                }
                is BrowserResponse.Credentials -> {
                    put("type", "credentials")
                    put("username", response.username)
                    put("password", response.password?.use { secret -> secret.read { it.concatToString() } })
                }
                is BrowserResponse.Totp -> {
                    put("type", "totp")
                    put("code", response.code)
                    put("secondsRemaining", response.secondsRemaining)
                }
                is BrowserResponse.Saved -> {
                    put("type", "saved")
                    put("created", response.created)
                    put("updated", response.updated)
                }
                is BrowserResponse.Theme -> {
                    put("type", "theme")
                    put("mode", response.theme.mode.name.lowercase())
                    put("light", palette(response.theme.light))
                    put("dark", palette(response.theme.dark))
                }
                is BrowserResponse.PasskeyCreated -> {
                    put("type", "passkeyCreated")
                    put("credentialId", response.credentialId)
                    put("clientDataJSON", response.clientDataJson)
                    put("attestationObject", response.attestationObject)
                    put("authenticatorData", response.authenticatorData)
                    put("publicKey", response.publicKey)
                    put("algorithm", response.algorithm)
                }
                is BrowserResponse.PasskeyAssertion -> {
                    put("type", "passkeyAssertion")
                    put("credentialId", response.credentialId)
                    put("clientDataJSON", response.clientDataJson)
                    put("authenticatorData", response.authenticatorData)
                    put("signature", response.signature)
                    put("userHandle", response.userHandle)
                }
                BrowserResponse.Done -> put("type", "done")
                is BrowserResponse.Failure -> {
                    put("type", "error")
                    put("error", response.error.name)
                }
            }
        }
        return json.toString().encodeToByteArray()
    }

    private fun palette(colors: Map<ThemeRole, Int>) = buildJsonObject {
        colors.forEach { (role, argb) -> put(role.key, "#" + (argb and RGB_MASK).toString(HEX).padStart(RGB_DIGITS, '0')) }
    }

    fun invalid(id: String): ByteArray = encode(id, BrowserResponse.Failure(BrowserError.INVALID))

    private fun passkeyCreate(root: JsonObject, token: String, url: String): BrowserRequest.PasskeyCreate? {
        val userHandle = root.text("userHandle") ?: return null
        val challenge = root.text("challenge") ?: return null
        val algorithms = (root["algorithms"] as? JsonArray).orEmpty().take(MAX_LIST_SIZE).mapNotNull { (it as? JsonPrimitive)?.takeIf { value -> !value.isString }?.intOrNull }
        return BrowserRequest.PasskeyCreate(token, url, root.text("rpId"), userHandle, root.text("userName").orEmpty(), challenge, algorithms, root.texts("excludeIds"))
    }

    private fun JsonObject.texts(key: String): List<String> =
        (this[key] as? JsonArray).orEmpty().take(MAX_LIST_SIZE).mapNotNull { (it as? JsonPrimitive)?.takeIf { value -> value.isString }?.content }

    private fun JsonObject.text(key: String): String? = (this[key] as? JsonPrimitive)?.takeIf { it !is JsonNull && it.isString }?.content

    private inline fun <T> both(first: String?, second: String?, block: (String, String) -> T?): T? =
        if (first != null && second != null) block(first, second) else null

    private const val MAX_ID_LENGTH = 64
    private const val MAX_LIST_SIZE = 64
    private const val RGB_MASK = 0xFFFFFF
    private const val HEX = 16
    private const val RGB_DIGITS = 6
}
