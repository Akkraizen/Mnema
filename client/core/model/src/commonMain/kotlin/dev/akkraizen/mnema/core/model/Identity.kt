package dev.akkraizen.mnema.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
@SerialName("identity")
data class Identity(
    override val title: String,
    val fullName: String = "",
    val email: String = "",
    val phone: String = "",
    val address: String = "",
    val notes: Secret? = null,
) : ItemPayload {
    override fun secrets(): List<Secret> = listOfNotNull(notes)

    override fun searchableText(): List<String> = listOf(title, fullName, email, phone)
}
