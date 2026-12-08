package dev.akkraizen.mnema.server.vault.domain

class ReminderService(
    private val reminders: ReminderRepository,
    private val notifier: Notifier?,
    private val clock: Clock,
) {
    suspend fun ids(): List<String> = reminders.ids()

    suspend fun put(id: String, dueAtMillis: Long) {
        val now = clock.nowMillis()
        if (!ID.matches(id) || dueAtMillis <= now || dueAtMillis > now + MAX_AHEAD_MILLIS) throw AppError.Invalid()
        if (id !in reminders.ids() && reminders.ids().size >= MAX_REMINDERS) throw AppError.Invalid()
        reminders.put(id, dueAtMillis)
    }

    suspend fun delete(id: String) {
        if (!reminders.delete(id)) throw AppError.NotFound()
    }

    suspend fun deliverDue(): Int {
        val target = notifier ?: return 0
        val now = clock.nowMillis()
        var delivered = 0
        for (id in reminders.due(now)) {
            target.notifyExpiry()
            reminders.markSent(id)
            delivered++
        }
        reminders.purgeSent(now - SENT_RETENTION_MILLIS)
        return delivered
    }

    companion object {
        const val MAX_REMINDERS = 1000
        const val MAX_AHEAD_MILLIS = 3L * 366 * 24 * 60 * 60 * 1000
        const val SENT_RETENTION_MILLIS = 30L * 24 * 60 * 60 * 1000
        private val ID = Regex("[0-9a-f]{32}")
    }
}
