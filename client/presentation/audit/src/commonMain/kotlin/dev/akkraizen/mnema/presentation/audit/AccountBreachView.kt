package dev.akkraizen.mnema.presentation.audit

data class AccountBreachView(
    val configured: Boolean = false,
    val status: BreachStatus = BreachStatus.NOT_CHECKED,
    val checkedAddresses: Int = 0,
    val breachedAddresses: Int = 0,
    val savingKey: Boolean = false,
    val keyError: AccountKeyError? = null,
)
