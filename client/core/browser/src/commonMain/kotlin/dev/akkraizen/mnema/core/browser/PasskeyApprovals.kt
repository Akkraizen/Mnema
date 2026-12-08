package dev.akkraizen.mnema.core.browser

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

class PasskeyApprovals(private val timeoutMillis: Long = TIMEOUT_MILLIS) {
    private val mutex = Mutex()
    private val mutablePending = MutableStateFlow<PasskeyApproval?>(null)
    private var answer: CompletableDeferred<Int?>? = null

    val pending: StateFlow<PasskeyApproval?> = mutablePending.asStateFlow()

    suspend fun ask(request: PasskeyApproval): Int? = mutex.withLock {
        val deferred = CompletableDeferred<Int?>()
        answer = deferred
        mutablePending.value = request
        try {
            withTimeoutOrNull(timeoutMillis) { deferred.await() }?.takeIf { it in request.accounts.indices }
        } finally {
            answer = null
            mutablePending.value = null
        }
    }

    fun respond(account: Int?) {
        answer?.complete(account)
    }

    companion object {
        const val TIMEOUT_MILLIS = 60_000L
    }
}
