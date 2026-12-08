package dev.akkraizen.mnema.infra.breachcheck

import dev.akkraizen.mnema.core.common.attempt
import dev.akkraizen.mnema.core.graph.audit.BreachCheckUnavailable
import dev.akkraizen.mnema.core.graph.audit.PwnedPasswordsRange
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess

class KtorPwnedPasswordsRange(
    private val client: HttpClient,
    private val baseUrl: String = DEFAULT_BASE_URL,
) : PwnedPasswordsRange {
    override suspend fun suffixes(prefix: String): Map<String, Int> {
        require(prefix.length == PREFIX_LENGTH && prefix.all { it in HEX }) { "A range prefix is five uppercase hex characters" }
        val body = attempt { download(prefix) }.getOrElse { error ->
            throw error as? BreachCheckUnavailable ?: BreachCheckUnavailable("the service could not be reached")
        }
        return parseSuffixes(body)
    }

    private suspend fun download(prefix: String): String {
        val response = client.get(baseUrl + prefix) {
            header(PADDING_HEADER, "true")
            header(HttpHeaders.UserAgent, USER_AGENT)
        }
        if (!response.status.isSuccess()) throw BreachCheckUnavailable("the service answered ${response.status.value}")
        return response.bodyAsText()
    }

    private fun parseSuffixes(body: String): Map<String, Int> = body.lineSequence()
        .map { it.trim() }
        .mapNotNull(::parseLine)
        .toMap()

    private fun parseLine(line: String): Pair<String, Int>? {
        val suffix = line.substringBefore(':', "").uppercase()
        val count = line.substringAfter(':', "").toIntOrNull() ?: 0
        return if (suffix.length == SUFFIX_LENGTH && count > 0) suffix to count else null
    }

    companion object {
        const val DEFAULT_BASE_URL = "https://api.pwnedpasswords.com/range/"
        private const val PREFIX_LENGTH = 5
        private const val SUFFIX_LENGTH = 35
        private const val HEX = "0123456789ABCDEF"
        private const val PADDING_HEADER = "Add-Padding"
        private const val USER_AGENT = "Mnema"
    }
}
