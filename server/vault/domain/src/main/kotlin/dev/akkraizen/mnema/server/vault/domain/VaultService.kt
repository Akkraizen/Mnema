package dev.akkraizen.mnema.server.vault.domain

class VaultService(
    private val accounts: AccountRepository,
    private val records: RecordRepository,
    private val hasher: SecretHasher,
    private val clock: Clock,
) {
    suspend fun prelogin(): Prelogin = (accounts.find() ?: throw AppError.NotSetUp()).prelogin

    suspend fun header(): StoredHeader = (accounts.find() ?: throw AppError.NotSetUp()).header

    suspend fun replaceHeader(
        header: ByteArray,
        baseRevision: Long,
        prelogin: Prelogin,
        currentAuthKey: ByteArray?,
        newAuthKey: ByteArray?,
    ): Long {
        val account = accounts.find() ?: throw AppError.NotSetUp()
        val authHash = newAuthKey?.let { key ->
            AuthService.requireValidKey(key)
            if (currentAuthKey == null || !hasher.verify(account.authHash, currentAuthKey)) throw AppError.Unauthorized()
            hasher.hash(key)
        }
        return accounts.replaceHeader(header, baseRevision, prelogin, authHash) ?: throw AppError.StaleHeader()
    }

    suspend fun pull(since: Long, limit: Int): PullResult {
        if (since < 0) throw AppError.Invalid()
        return records.pull(since, limit)
    }

    suspend fun push(writes: List<RecordWrite>, maxChanges: Int): PushResult {
        if (writes.size > maxChanges || writes.any { !it.isValid() }) throw AppError.Invalid()
        if (writes.map { it.id }.toSet().size != writes.size) throw AppError.Invalid()
        return records.push(writes, clock.nowMillis())
    }

    suspend fun purgeTombstones(): Int = records.purgeTombstones(clock.nowMillis() - TOMBSTONE_RETENTION_MILLIS)

    companion object {
        const val TOMBSTONE_RETENTION_MILLIS = 90L * 24 * 60 * 60 * 1000
    }
}
