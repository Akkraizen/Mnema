package dev.akkraizen.mnema.core.graph.audit

import dev.akkraizen.mnema.core.model.EmailAddress
import dev.akkraizen.mnema.core.model.Item
import dev.akkraizen.mnema.core.model.Login
import dev.akkraizen.mnema.core.model.Secret

class AuditPassword(val item: Item, val password: Secret, val changedAtMillis: Long) {
    override fun toString(): String = "AuditPassword(item=${item.id})"

    companion object {
        fun of(items: List<Item>): List<AuditPassword> = items.mapNotNull(::of)

        private fun of(item: Item): AuditPassword? {
            val (password, changedAt) = when (val payload = item.payload) {
                is Login -> payload.password to payload.passwordChangedAtMillis
                is EmailAddress -> payload.password to payload.passwordChangedAtMillis
                else -> return null
            }
            val usable = password?.takeIf { !it.isWiped && !it.isEmpty } ?: return null
            return AuditPassword(item, usable, changedAt ?: item.createdAtMillis)
        }
    }
}
