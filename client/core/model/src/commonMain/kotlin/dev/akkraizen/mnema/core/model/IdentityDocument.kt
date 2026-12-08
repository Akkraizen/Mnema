package dev.akkraizen.mnema.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
@SerialName("document")
data class IdentityDocument(
    override val title: String,
    val kind: DocumentKind = DocumentKind.OTHER,
    val number: Secret? = null,
    val holder: String = "",
    val issuer: String = "",
    val issuedAtMillis: Long? = null,
    val expiresAtMillis: Long? = null,
    val noExpiry: Boolean = false,
    val notes: Secret? = null,
) : ItemPayload {
    init {
        require(!noExpiry || expiresAtMillis == null) { "A document without expiry has no expiry date" }
        require(issuedAtMillis == null || expiresAtMillis == null || issuedAtMillis <= expiresAtMillis) { "A document expires after it is issued" }
    }

    override fun secrets(): List<Secret> = listOfNotNull(number, notes)

    override fun searchableText(): List<String> = listOf(title, holder, issuer)
}
