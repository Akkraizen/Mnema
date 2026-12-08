package dev.akkraizen.mnema.core.model

object PasswordHistory {
    const val LIMIT = 10

    fun after(
        history: List<PasswordHistoryEntry>,
        previous: Secret?,
        next: Secret?,
        nowMillis: Long,
    ): List<PasswordHistoryEntry> {
        val kept = history.map { PasswordHistoryEntry(it.password.copy(), it.replacedAtMillis) }
        if (previous == null || previous.isWiped || previous.isEmpty || previous == next) return kept
        val added = listOf(PasswordHistoryEntry(previous.copy(), nowMillis)) + kept.filter { it.password != previous }
        added.drop(LIMIT).forEach { it.password.wipe() }
        return added.take(LIMIT)
    }
}
