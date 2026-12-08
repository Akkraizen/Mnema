package dev.akkraizen.mnema.core.update

sealed interface UpdateState {
    data object Unavailable : UpdateState

    data object Idle : UpdateState

    data object Checking : UpdateState

    data class UpToDate(val latest: String) : UpdateState

    data class Downloading(val version: String, val received: Long, val total: Long?) : UpdateState

    data class Ready(val version: String) : UpdateState

    data class Failed(val failure: UpdateFailure) : UpdateState
}
