package dev.akkraizen.mnema.server.vault.domain

fun interface Notifier {
    suspend fun notifyExpiry()
}
