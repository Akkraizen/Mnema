package dev.akkraizen.mnema.server.vault.domain

interface AccountRepository {
    suspend fun find(): Account?

    suspend fun create(account: Account): Boolean

    suspend fun replaceHeader(header: ByteArray, baseRevision: Long, prelogin: Prelogin, authHash: String?): Long?
}
