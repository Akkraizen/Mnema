package dev.akkraizen.mnema.app.shell

import dev.akkraizen.mnema.core.rotation.ReminderScheduler
import dev.akkraizen.mnema.core.sync.SyncEngine

class SyncReminderScheduler(private val engine: SyncEngine) : ReminderScheduler {
    override suspend fun list(): Set<String> = engine.reminders()

    override suspend fun put(id: String, dueAtMillis: Long) = engine.putReminder(id, dueAtMillis)

    override suspend fun delete(id: String) = engine.deleteReminder(id)
}
