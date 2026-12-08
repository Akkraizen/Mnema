package dev.akkraizen.mnema.shared.protocol

import kotlinx.serialization.Serializable

@Serializable
data class ReminderRequest(val dueAtMillis: Long)
