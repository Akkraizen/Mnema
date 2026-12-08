package dev.akkraizen.mnema.server.vault.domain

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

class SecurityAlerts(
    private val notifier: AlertNotifier,
    private val clock: Clock,
    private val scope: CoroutineScope,
    private val onFailure: (Exception) -> Unit = {},
) {
    private val lastSent = ConcurrentHashMap<SecurityAlert, Long>()

    fun raise(alert: SecurityAlert) {
        val now = clock.nowMillis()
        val previous = lastSent[alert]
        if (previous != null && now - previous in 0 until QUIET_MILLIS) return
        if (previous == null) {
            if (lastSent.putIfAbsent(alert, now) != null) return
        } else if (!lastSent.replace(alert, previous, now)) {
            return
        }
        scope.launch {
            try {
                notifier.alert(alert)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                onFailure(error)
            }
        }
    }

    companion object {
        const val QUIET_MILLIS = 10L * 60 * 1000
    }
}
