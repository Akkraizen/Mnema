package dev.akkraizen.mnema.presentation.audit

data class AuditUiState(
    val findings: List<FindingView> = emptyList(),
    val breachStatus: BreachStatus = BreachStatus.NOT_CHECKED,
    val breachedCount: Int = 0,
    val checkedPasswords: Int = 0,
    val accounts: AccountBreachView = AccountBreachView(),
)
