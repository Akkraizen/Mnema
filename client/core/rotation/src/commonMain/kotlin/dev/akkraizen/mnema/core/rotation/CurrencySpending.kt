package dev.akkraizen.mnema.core.rotation

data class CurrencySpending(
    val currency: String,
    val monthly: Long,
    val yearly: Long,
    val upcoming: Long,
)
