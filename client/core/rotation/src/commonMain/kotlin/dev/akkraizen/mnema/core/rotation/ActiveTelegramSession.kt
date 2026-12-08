package dev.akkraizen.mnema.core.rotation

class ActiveTelegramSession(
    val id: Long,
    val current: Boolean,
    val passwordPending: Boolean,
    val application: String,
    val device: String,
    val platform: String,
    val location: String,
    val ipAddress: String,
    val loggedInAtMillis: Long,
    val lastActiveAtMillis: Long,
) {
    override fun equals(other: Any?): Boolean = other is ActiveTelegramSession && other.id == id && other.lastActiveAtMillis == lastActiveAtMillis

    override fun hashCode(): Int = id.hashCode()

    override fun toString(): String = "ActiveTelegramSession(***)"
}
