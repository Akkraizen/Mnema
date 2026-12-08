package dev.akkraizen.mnema.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
@SerialName("note")
data class SecureNote(
    override val title: String,
    val text: Secret,
) : ItemPayload {
    override fun secrets(): List<Secret> = listOf(text)

    override fun searchableText(): List<String> = listOf(title)
}
