package dev.akkraizen.mnema.core.common

import kotlin.coroutines.cancellation.CancellationException

inline fun <T> attempt(action: () -> T): Result<T> = try {
    Result.success(action())
} catch (cancellation: CancellationException) {
    throw cancellation
} catch (failure: Exception) {
    Result.failure(failure)
}
