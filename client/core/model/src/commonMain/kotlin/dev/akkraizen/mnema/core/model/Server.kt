package dev.akkraizen.mnema.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
@SerialName("server")
data class Server(
    override val title: String,
    val host: String = "",
    val port: Int? = null,
    val username: String = "",
    val password: Secret? = null,
    val privateKey: Secret? = null,
    val provider: String = "",
    val paidUntilMillis: Long? = null,
    val notes: Secret? = null,
    val renewalDays: Int? = null,
    val noExpiry: Boolean = false,
    val yearly: YearlyDate? = null,
    val monthly: MonthlyDate? = null,
    val passphrase: Secret? = null,
    val providerUrl: String = "",
    val price: Price? = null,
) : ItemPayload {
    init {
        ItemTerm.requireValid(noExpiry, paidUntilMillis, yearly, renewalDays, monthly)
        require(port == null || port in PORT_RANGE) { "A port is between 1 and 65535" }
    }

    override fun secrets(): List<Secret> = listOfNotNull(password, privateKey, passphrase, notes)

    override fun searchableText(): List<String> = listOf(title, host, username, provider, providerUrl)

    companion object {
        val PORT_RANGE = 1..65535
    }
}
