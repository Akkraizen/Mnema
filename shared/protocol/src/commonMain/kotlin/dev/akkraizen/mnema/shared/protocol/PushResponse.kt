package dev.akkraizen.mnema.shared.protocol

import kotlinx.serialization.Serializable

@Serializable
data class PushResponse(val applied: List<AppliedChange>, val conflicts: List<RecordDto>, val revision: Long)
