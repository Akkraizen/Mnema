package dev.akkraizen.mnema.core.rotation

interface ReminderScheduler {
    suspend fun list(): Set<String>

    suspend fun put(id: String, dueAtMillis: Long)

    suspend fun delete(id: String)
}
