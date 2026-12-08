package dev.akkraizen.mnema.server.vault.domain

interface RecordRepository {
    suspend fun pull(since: Long, limit: Int): PullResult

    suspend fun push(writes: List<RecordWrite>, nowMillis: Long): PushResult

    suspend fun purgeTombstones(olderThanMillis: Long): Int
}
