package dev.akkraizen.mnema.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
@SerialName("license")
data class License(
    override val title: String,
    val product: String = "",
    val licensee: String = "",
    val email: String = "",
    val key: Secret? = null,
    val seller: String = "",
    val expiresAtMillis: Long? = null,
    val notes: Secret? = null,
    val renewalDays: Int? = null,
    val noExpiry: Boolean = false,
    val yearly: YearlyDate? = null,
    val monthly: MonthlyDate? = null,
    val url: String = "",
    val price: Price? = null,
) : ItemPayload {
    init {
        ItemTerm.requireValid(noExpiry, expiresAtMillis, yearly, renewalDays, monthly)
    }

    override fun secrets(): List<Secret> = listOfNotNull(key, notes)

    override fun searchableText(): List<String> = listOf(title, product, licensee, email, seller, url)
}
