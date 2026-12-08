package dev.akkraizen.mnema.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
@SerialName("email")
data class EmailAddress(
    override val title: String,
    val address: String,
    val provider: String = "",
    val notes: Secret? = null,
    val urls: List<String> = emptyList(),
    val password: Secret? = null,
    val passwordChangedAtMillis: Long? = null,
    val passwordHistory: List<PasswordHistoryEntry> = emptyList(),
    val lastUsedAtMillis: Long? = null,
    val rotationDays: Int? = null,
) : ItemPayload {
    init {
        PasswordRotation.requireValid(rotationDays)
    }

    override fun secrets(): List<Secret> = listOfNotNull(password, notes) + passwordHistory.map(PasswordHistoryEntry::password)

    override fun searchableText(): List<String> = listOf(title, address, provider) + urls
}
