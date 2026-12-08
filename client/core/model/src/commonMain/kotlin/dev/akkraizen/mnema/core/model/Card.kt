package dev.akkraizen.mnema.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
@SerialName("card")
data class Card(
    override val title: String,
    val cardholder: String = "",
    val number: Secret? = null,
    val expiryMonth: Int? = null,
    val expiryYear: Int? = null,
    val securityCode: Secret? = null,
    val notes: Secret? = null,
) : ItemPayload {
    init {
        require(expiryMonth == null || expiryMonth in 1..12) { "An expiry month is between 1 and 12" }
    }

    override fun secrets(): List<Secret> = listOfNotNull(number, securityCode, notes)

    override fun searchableText(): List<String> = listOf(title, cardholder)
}
