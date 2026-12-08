package dev.akkraizen.mnema.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
@SerialName("phone")
data class PhoneNumber(
    override val title: String,
    val number: String,
    val provider: String = "",
    val expiresAtMillis: Long? = null,
    val kind: NumberKind = NumberKind.RENTED,
    val status: NumberStatus = NumberStatus.ACTIVE,
    val notes: Secret? = null,
    val renewalDays: Int? = null,
    val noExpiry: Boolean = false,
    val yearly: YearlyDate? = null,
    val monthly: MonthlyDate? = null,
    val price: Price? = null,
) : ItemPayload {
    init {
        ItemTerm.requireValid(noExpiry, expiresAtMillis, yearly, renewalDays, monthly)
    }

    override fun secrets(): List<Secret> = listOfNotNull(notes)

    override fun searchableText(): List<String> = listOf(title, number, provider)
}
