package dev.akkraizen.mnema.core.update

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

interface Updates {
    val currentVersion: String?

    val state: StateFlow<UpdateState>

    suspend fun check()

    suspend fun installNow(): Boolean

    suspend fun installOnExit(): Boolean

    companion object {
        val NONE: Updates = object : Updates {
            override val currentVersion: String? = null
            override val state: StateFlow<UpdateState> = MutableStateFlow(UpdateState.Unavailable).asStateFlow()

            override suspend fun check() = Unit

            override suspend fun installNow(): Boolean = false

            override suspend fun installOnExit(): Boolean = false
        }
    }
}
