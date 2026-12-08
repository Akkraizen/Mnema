package dev.akkraizen.mnema.core.vault

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class SecretClipboard(
    private val clipboard: Clipboard,
    private val scope: CoroutineScope,
    val clearAfterMillis: Long = DEFAULT_CLEAR_AFTER_MILLIS,
) {
    private val mutex = Mutex()
    private var pendingClear: Job? = null
    private var copied: CharArray? = null
    private var copies = 0L
    private val mutableHeld = MutableStateFlow<Long?>(null)

    val held: StateFlow<Long?> = mutableHeld.asStateFlow()

    suspend fun copy(text: CharArray) = mutex.withLock {
        pendingClear?.cancel()
        copied?.fill('\u0000')
        val held = text.copyOf()
        copied = held
        clipboard.copySensitive(held)
        copies += 1
        mutableHeld.value = copies
        pendingClear = scope.launch {
            delay(clearAfterMillis)
            mutex.withLock { clearHeld() }
        }
    }

    suspend fun clearNow() = mutex.withLock {
        pendingClear?.cancel()
        pendingClear = null
        clearHeld()
    }

    private suspend fun clearHeld() {
        mutableHeld.value = null
        val held = copied ?: return
        copied = null
        try {
            if (clipboard.holds(held) != false) clipboard.clear()
        } finally {
            held.fill('\u0000')
        }
    }

    companion object {
        const val DEFAULT_CLEAR_AFTER_MILLIS = 45_000L
    }
}
