package dev.akkraizen.mnema.server.vault.domain

class Account(val authHash: String, val prelogin: Prelogin, val header: StoredHeader) {
    override fun toString(): String = "Account(headerRevision=${header.revision})"
}
