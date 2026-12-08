package dev.akkraizen.mnema.core.common

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

interface DispatcherProvider {
    val computation: CoroutineDispatcher
    val storage: CoroutineDispatcher

    companion object {
        fun withStorage(storage: CoroutineDispatcher): DispatcherProvider = object : DispatcherProvider {
            override val computation: CoroutineDispatcher = Dispatchers.Default
            override val storage: CoroutineDispatcher = storage
        }
    }
}
