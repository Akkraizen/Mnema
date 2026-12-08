package dev.akkraizen.mnema.core.browser

data class BrowserClient(
    val id: String,
    val name: String,
    val tokenDigest: String,
    val pairedAtMillis: Long,
    val lastSeenAtMillis: Long,
    val extensionVersion: String? = null,
) {
    override fun toString(): String = "BrowserClient(id=$id, name=$name)"
}
