package dev.akkraizen.mnema.server.vault.data

import java.util.UUID

object TestDatabase {
    fun create(): VaultDatabase =
        VaultDatabase.connect("jdbc:h2:mem:${UUID.randomUUID()};MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1", "sa", "")
}
