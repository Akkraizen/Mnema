package dev.akkraizen.mnema.server.vault.app

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration

internal fun CoroutineScope.repeatEvery(period: Duration, onFailure: (Exception) -> Unit, action: suspend () -> Unit): Job = launch {
    while (true) {
        try {
            action()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            onFailure(error)
        }
        delay(period)
    }
}
