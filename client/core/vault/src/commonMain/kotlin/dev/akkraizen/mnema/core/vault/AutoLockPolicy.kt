package dev.akkraizen.mnema.core.vault

data class AutoLockPolicy(
    val idleTimeoutMillis: Long,
    val backgroundTimeoutMillis: Long,
) {
    init {
        require(idleTimeoutMillis > 0) { "The idle timeout must be positive" }
        require(backgroundTimeoutMillis >= 0) { "The background timeout must not be negative" }
    }

    companion object {
        val DEFAULT = AutoLockPolicy(idleTimeoutMillis = 5 * 60 * 1000L, backgroundTimeoutMillis = 30 * 1000L)
    }
}
