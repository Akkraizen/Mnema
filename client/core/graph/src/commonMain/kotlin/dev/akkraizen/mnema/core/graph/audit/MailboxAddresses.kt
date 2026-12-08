package dev.akkraizen.mnema.core.graph.audit

import dev.akkraizen.mnema.core.model.EmailAddress
import dev.akkraizen.mnema.core.model.Item
import dev.akkraizen.mnema.core.model.ItemId

object MailboxAddresses {
    private val ADDRESS = Regex("""[^@\s]+@[^@\s]+\.[^@\s]+""")

    fun of(items: List<Item>): Map<String, List<ItemId>> = items
        .filter { !it.inTrash }
        .mapNotNull { item -> (item.payload as? EmailAddress)?.address?.trim()?.lowercase()?.takeIf(ADDRESS::matches)?.let { it to item.id } }
        .groupBy({ it.first }, { it.second })
        .toList()
        .sortedBy { it.first }
        .toMap()
}
