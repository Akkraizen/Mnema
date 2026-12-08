package dev.akkraizen.mnema.server.vault.domain

fun interface AlertNotifier {
    suspend fun alert(alert: SecurityAlert)
}
