package dev.akkraizen.mnema.core.graph.audit

import dev.akkraizen.mnema.core.graph.AccountGraph
import dev.akkraizen.mnema.core.model.Item
import dev.akkraizen.mnema.core.model.ItemId
import dev.akkraizen.mnema.core.model.Login

class AuditContext(
    val items: List<Item>,
    val graph: AccountGraph,
    val nowMillis: Long,
    val breaches: Map<ItemId, Int> = emptyMap(),
    val directory: TwoFactorDirectory = TwoFactorDirectory.EMPTY,
    val rotationByTag: Map<String, Int> = emptyMap(),
    val telegram: List<TelegramAccountStatus> = emptyList(),
    val accountBreaches: Map<ItemId, List<AccountBreach>> = emptyMap(),
) {
    val logins: List<Pair<Item, Login>>
        get() = items.mapNotNull { item -> (item.payload as? Login)?.let { item to it } }

    val passwords: List<AuditPassword>
        get() = AuditPassword.of(items)
}
