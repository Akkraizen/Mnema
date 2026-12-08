package dev.akkraizen.mnema.presentation.audit

import dev.akkraizen.mnema.core.common.SecretChars

sealed interface AuditIntent {
    data object CheckBreaches : AuditIntent

    data object CheckAccounts : AuditIntent

    class SaveBreachKey(val apiKey: SecretChars) : AuditIntent

    data object RemoveBreachKey : AuditIntent
}
