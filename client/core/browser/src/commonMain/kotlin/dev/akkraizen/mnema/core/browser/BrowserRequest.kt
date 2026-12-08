package dev.akkraizen.mnema.core.browser

import dev.akkraizen.mnema.core.common.SecretChars

sealed interface BrowserRequest {
    data class Pair(val name: String) : BrowserRequest

    data class PairStatus(val requestId: String) : BrowserRequest

    data class Status(val token: String?, val version: String? = null) : BrowserRequest {
        override fun toString(): String = "Status(version=$version)"
    }

    data class Logins(val token: String, val url: String) : BrowserRequest

    data class Credentials(val token: String, val url: String, val itemId: String) : BrowserRequest

    data class TotpCode(val token: String, val url: String, val itemId: String) : BrowserRequest

    class Save(val token: String, val url: String, val username: String, val password: SecretChars) : BrowserRequest {
        override fun toString(): String = "Save(url=$url)"
    }

    data class ShowApp(val token: String) : BrowserRequest

    data class Theme(val token: String) : BrowserRequest

    data class PasskeyCreate(
        val token: String,
        val url: String,
        val rpId: String?,
        val userHandle: String,
        val userName: String,
        val challenge: String,
        val algorithms: List<Int>,
        val excludeIds: List<String>,
    ) : BrowserRequest

    data class PasskeyGet(val token: String, val url: String, val rpId: String?, val challenge: String, val allowIds: List<String>) : BrowserRequest
}
