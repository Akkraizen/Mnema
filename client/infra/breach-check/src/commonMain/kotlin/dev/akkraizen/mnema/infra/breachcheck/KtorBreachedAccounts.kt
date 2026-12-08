package dev.akkraizen.mnema.infra.breachcheck

import dev.akkraizen.mnema.core.common.SecretChars
import dev.akkraizen.mnema.core.common.attempt
import dev.akkraizen.mnema.core.graph.audit.AccountBreach
import dev.akkraizen.mnema.core.graph.audit.BreachCheckUnavailable
import dev.akkraizen.mnema.core.graph.audit.BreachKeyRejected
import dev.akkraizen.mnema.core.graph.audit.BreachedAccounts
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.encodeURLPathPart
import io.ktor.http.isSuccess
import kotlinx.coroutines.delay
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

class KtorBreachedAccounts(
    private val client: HttpClient,
    private val baseUrl: String = DEFAULT_BASE_URL,
    private val maxRetryDelayMillis: Long = MAX_RETRY_DELAY_MILLIS,
) : BreachedAccounts {
    override suspend fun verify(apiKey: SecretChars) {
        request(apiKey, "subscription/status")
    }

    override suspend fun breaches(apiKey: SecretChars, address: String): List<AccountBreach> {
        val body = request(apiKey, "breachedaccount/" + address.encodeURLPathPart() + "?truncateResponse=false") ?: return emptyList()
        return parse(body)
    }

    private suspend fun request(apiKey: SecretChars, path: String): String? {
        repeat(ATTEMPTS) {
            val response = attempt { send(apiKey, path) }.getOrElse { throw BreachCheckUnavailable("the service could not be reached") }
            when {
                response.status.isSuccess() -> return response.bodyAsText()
                response.status == HttpStatusCode.NotFound -> return null
                response.status == HttpStatusCode.Unauthorized || response.status == HttpStatusCode.Forbidden -> throw BreachKeyRejected()
                response.status == HttpStatusCode.TooManyRequests -> delay(retryDelay(response))
                else -> throw BreachCheckUnavailable("the service answered ${response.status.value}")
            }
        }
        throw BreachCheckUnavailable("the service kept limiting requests")
    }

    private suspend fun send(apiKey: SecretChars, path: String): HttpResponse = client.get(baseUrl + path) {
        header(API_KEY_HEADER, apiKey.read { it.concatToString() })
        header(HttpHeaders.UserAgent, USER_AGENT)
    }

    private fun retryDelay(response: HttpResponse): Long {
        val seconds = response.headers[HttpHeaders.RetryAfter]?.trim()?.toLongOrNull() ?: DEFAULT_RETRY_SECONDS
        return (seconds.coerceAtLeast(1) * 1000).coerceAtMost(maxRetryDelayMillis)
    }

    private fun parse(body: String): List<AccountBreach> {
        val array = attempt { Json.parseToJsonElement(body) as? JsonArray }.getOrNull() ?: throw BreachCheckUnavailable("the service answered with unreadable data")
        return array.mapNotNull { element ->
            val breach = element as? JsonObject ?: return@mapNotNull null
            val name = breach.text("Name") ?: return@mapNotNull null
            AccountBreach(name, breach.text("Title") ?: name, breach.text("BreachDate").orEmpty())
        }
    }

    private fun JsonObject.text(key: String): String? = (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content

    companion object {
        const val DEFAULT_BASE_URL = "https://haveibeenpwned.com/api/v3/"
        private const val API_KEY_HEADER = "hibp-api-key"
        private const val USER_AGENT = "Mnema"
        private const val ATTEMPTS = 4
        private const val DEFAULT_RETRY_SECONDS = 6L
        private const val MAX_RETRY_DELAY_MILLIS = 60_000L
    }
}
