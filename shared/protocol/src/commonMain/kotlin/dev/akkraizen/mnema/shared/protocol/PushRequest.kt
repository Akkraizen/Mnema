package dev.akkraizen.mnema.shared.protocol

import kotlinx.serialization.Serializable

@Serializable
data class PushRequest(val changes: List<RecordChange>)
