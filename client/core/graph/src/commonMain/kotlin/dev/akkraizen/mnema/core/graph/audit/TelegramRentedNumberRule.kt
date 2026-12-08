package dev.akkraizen.mnema.core.graph.audit

import dev.akkraizen.mnema.core.model.ItemStatus
import dev.akkraizen.mnema.core.model.NumberKind
import dev.akkraizen.mnema.core.model.NumberStatus
import dev.akkraizen.mnema.core.model.PhoneNumber

object TelegramRentedNumberRule : AuditRule {
    const val WARNING_DAYS = 14L

    override fun check(context: AuditContext): List<AuditFinding> {
        val items = context.items.associateBy { it.id }
        return context.telegram.flatMap { status ->
            val account = items[status.accountId]?.takeIf { it.status == ItemStatus.ACTIVE } ?: return@flatMap emptyList()
            val numberId = status.numberId ?: return@flatMap emptyList()
            val number = items[numberId]?.payload as? PhoneNumber ?: return@flatMap emptyList()
            if (number.kind != NumberKind.RENTED || number.status == NumberStatus.RELEASED) return@flatMap emptyList()
            val ids = listOf(account.id, numberId)
            listOfNotNull(
                AuditFinding(AuditRuleId.TELEGRAM_NO_CLOUD_PASSWORD, ids).takeIf { status.hasCloudPassword == false },
                daysLeft(number, context.nowMillis)?.let { AuditFinding(AuditRuleId.TELEGRAM_RENTAL_ENDING, ids, it) },
            )
        }
    }

    private fun daysLeft(number: PhoneNumber, nowMillis: Long): Int? {
        if (number.noExpiry) return null
        val expiresAt = number.expiresAtMillis ?: return null
        val left = expiresAt - nowMillis
        if (left > WARNING_DAYS * DAY_MILLIS) return null
        return (left.coerceAtLeast(0) / DAY_MILLIS).toInt()
    }
}

private const val DAY_MILLIS = 24L * 60 * 60 * 1000
