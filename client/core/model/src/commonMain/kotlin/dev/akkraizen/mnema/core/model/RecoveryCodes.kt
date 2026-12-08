package dev.akkraizen.mnema.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
@SerialName("recovery")
data class RecoveryCodes(
    override val title: String,
    val codes: List<Secret> = emptyList(),
    val notes: Secret? = null,
) : ItemPayload {
    override fun secrets(): List<Secret> = codes + listOfNotNull(notes)

    override fun searchableText(): List<String> = listOf(title)
}
