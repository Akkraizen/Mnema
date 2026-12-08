package dev.akkraizen.mnema.shared.protocol

import kotlinx.serialization.Serializable

@Serializable
data class PullResponse(val records: List<RecordDto>, val revision: Long, val complete: Boolean)
