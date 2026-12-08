package dev.akkraizen.mnema.core.model

import kotlinx.serialization.Serializable

@Serializable
sealed interface ItemPayload {
    val title: String

    fun secrets(): List<Secret>

    fun searchableText(): List<String>

    fun wipe() = secrets().forEach(Secret::wipe)
}
