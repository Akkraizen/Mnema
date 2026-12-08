package dev.akkraizen.mnema.server.vault.domain

interface ReminderRepository {
    suspend fun ids(): List<String>

    suspend fun put(id: String, dueAtMillis: Long)

    suspend fun delete(id: String): Boolean

    suspend fun due(nowMillis: Long): List<String>

    suspend fun markSent(id: String)

    suspend fun purgeSent(beforeMillis: Long): Int
}
