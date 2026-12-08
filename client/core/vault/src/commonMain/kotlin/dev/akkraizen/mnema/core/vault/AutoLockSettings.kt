package dev.akkraizen.mnema.core.vault

class AutoLockSettings(private val store: SettingsStore) {
    suspend fun load(): AutoLockPolicy {
        val idle = store.read(IDLE_KEY)?.toLongOrNull()?.takeIf { it > 0 } ?: AutoLockPolicy.DEFAULT.idleTimeoutMillis
        val background = store.read(BACKGROUND_KEY)?.toLongOrNull()?.takeIf { it >= 0 } ?: AutoLockPolicy.DEFAULT.backgroundTimeoutMillis
        return AutoLockPolicy(idle, background)
    }

    suspend fun save(policy: AutoLockPolicy) {
        store.write(IDLE_KEY, policy.idleTimeoutMillis.toString())
        store.write(BACKGROUND_KEY, policy.backgroundTimeoutMillis.toString())
    }

    suspend fun apply(session: VaultSession) {
        session.autoLockPolicy = load()
    }

    companion object {
        const val IDLE_KEY = "auto_lock.idle_millis"
        const val BACKGROUND_KEY = "auto_lock.background_millis"
        val IDLE_CHOICES_MILLIS = listOf(60_000L, 5 * 60_000L, 15 * 60_000L, 30 * 60_000L, 60 * 60_000L)
        val BACKGROUND_CHOICES_MILLIS = listOf(0L, 30_000L, 60_000L, 5 * 60_000L)
    }
}
