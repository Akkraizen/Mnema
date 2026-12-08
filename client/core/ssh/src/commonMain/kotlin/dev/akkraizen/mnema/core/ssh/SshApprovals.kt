package dev.akkraizen.mnema.core.ssh

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

class SshApprovals(private val timeoutMillis: Long = TIMEOUT_MILLIS) {
    private val mutex = Mutex()
    private val mutablePending = MutableStateFlow<SshSignApproval?>(null)
    private var answer: CompletableDeferred<Boolean>? = null

    val pending: StateFlow<SshSignApproval?> = mutablePending.asStateFlow()

    suspend fun ask(request: SshSignApproval): Boolean = mutex.withLock {
        val deferred = CompletableDeferred<Boolean>()
        answer = deferred
        mutablePending.value = request
        try {
            withTimeoutOrNull(timeoutMillis) { deferred.await() } ?: false
        } finally {
            answer = null
            mutablePending.value = null
        }
    }

    fun respond(approved: Boolean) {
        answer?.complete(approved)
    }

    companion object {
        const val TIMEOUT_MILLIS = 60_000L
    }
}
