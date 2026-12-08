package dev.akkraizen.mnema.core.testing

import dev.akkraizen.mnema.core.common.DispatcherProvider
import kotlinx.coroutines.CoroutineDispatcher

class SingleDispatcherProvider(dispatcher: CoroutineDispatcher) : DispatcherProvider {
    override val computation: CoroutineDispatcher = dispatcher
    override val storage: CoroutineDispatcher = dispatcher
}
