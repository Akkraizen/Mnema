package dev.akkraizen.mnema.server.vault.domain

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ReminderServiceTest {
    private class Memory : ReminderRepository {
        val due = linkedMapOf<String, Long>()
        val sent = mutableSetOf<String>()

        override suspend fun ids(): List<String> = due.keys.toList()

        override suspend fun put(id: String, dueAtMillis: Long) {
            due[id] = dueAtMillis
            sent -= id
        }

        override suspend fun delete(id: String): Boolean = due.remove(id) != null

        override suspend fun due(nowMillis: Long): List<String> = due.filter { it.value <= nowMillis && it.key !in sent }.keys.toList()

        override suspend fun markSent(id: String) {
            sent += id
        }

        override suspend fun purgeSent(beforeMillis: Long): Int = 0
    }

    @Test
    fun `due reminders are delivered once`() = runTest {
        var now = 1_000L
        var notifications = 0
        val repository = Memory()
        val service = ReminderService(repository, { notifications++ }, { now })
        val id = "0".repeat(31) + "1"
        assertFailsWith<AppError.Invalid> { service.put("not-hex", 2_000) }
        assertFailsWith<AppError.Invalid> { service.put(id, 500) }
        service.put(id, 2_000)
        assertEquals(0, service.deliverDue())
        now = 3_000
        assertEquals(1, service.deliverDue())
        assertEquals(0, service.deliverDue())
        assertEquals(1, notifications)
        service.delete(id)
        assertFailsWith<AppError.NotFound> { service.delete(id) }
    }

    @Test
    fun `without a notifier nothing is sent`() = runTest {
        val repository = Memory()
        val service = ReminderService(repository, null, { 5_000L })
        repository.put("a".repeat(32), 1)
        assertEquals(0, service.deliverDue())
    }
}
