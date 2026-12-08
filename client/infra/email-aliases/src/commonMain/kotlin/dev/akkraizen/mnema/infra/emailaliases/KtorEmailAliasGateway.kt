package dev.akkraizen.mnema.infra.emailaliases

import dev.akkraizen.mnema.core.common.attempt
import dev.akkraizen.mnema.core.common.SecretChars
import dev.akkraizen.mnema.core.rotation.EmailAliasException
import dev.akkraizen.mnema.core.rotation.EmailAliasGateway
import dev.akkraizen.mnema.core.rotation.EmailAliasService
import io.ktor.client.HttpClient
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

class KtorEmailAliasGateway(
    private val client: HttpClient,
    private val simpleLoginUrl: String = SIMPLE_LOGIN_URL,
    private val addyUrl: String = ADDY_URL,
) : EmailAliasGateway {
    override suspend fun verify(service: EmailAliasService, apiKey: SecretChars) {
        val response = send {
            when (service) {
                EmailAliasService.SIMPLE_LOGIN -> client.get("$simpleLoginUrl/api/user_info") { simpleLogin(apiKey) }
                EmailAliasService.ADDY -> client.get("$addyUrl/api/v1/api-token-details") { addy(apiKey) }
            }
        }
        check(response)
    }

    override suspend fun create(service: EmailAliasService, apiKey: SecretChars, domain: String): String {
        val response = send {
            when (service) {
                EmailAliasService.SIMPLE_LOGIN -> client.post("$simpleLoginUrl/api/alias/random/new") {
                    simpleLogin(apiKey)
                    contentType(ContentType.Application.Json)
                    setBody("{}")
                }
                EmailAliasService.ADDY -> client.post("$addyUrl/api/v1/aliases") {
                    addy(apiKey)
                    contentType(ContentType.Application.Json)
                    setBody(JsonObject(mapOf("domain" to kotlinx.serialization.json.JsonPrimitive(domain), "format" to kotlinx.serialization.json.JsonPrimitive("random_characters"))).toString())
                }
            }
        }
        check(response)
        val body = try {
            json.parseToJsonElement(response.bodyAsText()).jsonObject
        } catch (error: Exception) {
            throw EmailAliasException.Refused()
        }
        val email = when (service) {
            EmailAliasService.SIMPLE_LOGIN -> body["email"]
            EmailAliasService.ADDY -> (body["data"] as? JsonObject)?.get("email")
        }
        return runCatching { email?.jsonPrimitive?.content }.getOrNull() ?: throw EmailAliasException.Refused()
    }

    private suspend fun send(request: suspend () -> HttpResponse): HttpResponse =
        attempt { request() }.getOrElse { throw EmailAliasException.Unavailable() }

    private fun check(response: HttpResponse) {
        when {
            response.status.isSuccess() -> Unit
            response.status == HttpStatusCode.Unauthorized -> throw EmailAliasException.InvalidKey()
            response.status.value in 400..499 -> throw EmailAliasException.Refused()
            else -> throw EmailAliasException.Unavailable()
        }
    }

    private fun HttpRequestBuilder.simpleLogin(apiKey: SecretChars) {
        header(SIMPLE_LOGIN_HEADER, apiKey.read { it.concatToString() })
        header(HttpHeaders.Accept, ContentType.Application.Json.toString())
        header(HttpHeaders.UserAgent, USER_AGENT)
    }

    private fun HttpRequestBuilder.addy(apiKey: SecretChars) {
        header(HttpHeaders.Authorization, "Bearer " + apiKey.read { it.concatToString() })
        header(HttpHeaders.Accept, ContentType.Application.Json.toString())
        header(REQUESTED_WITH, "XMLHttpRequest")
        header(HttpHeaders.UserAgent, USER_AGENT)
    }

    companion object {
        const val SIMPLE_LOGIN_URL = "https://app.simplelogin.io"
        const val ADDY_URL = "https://app.addy.io"
        private const val SIMPLE_LOGIN_HEADER = "Authentication"
        private const val REQUESTED_WITH = "X-Requested-With"
        private const val USER_AGENT = "Mnema"
        private val json = Json { ignoreUnknownKeys = true }
    }
}
