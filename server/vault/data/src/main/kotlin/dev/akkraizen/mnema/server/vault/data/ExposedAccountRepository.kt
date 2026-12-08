package dev.akkraizen.mnema.server.vault.data

import dev.akkraizen.mnema.server.vault.domain.Account
import dev.akkraizen.mnema.server.vault.domain.AccountRepository
import dev.akkraizen.mnema.server.vault.domain.Prelogin
import dev.akkraizen.mnema.server.vault.domain.StoredHeader
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update

class ExposedAccountRepository(private val database: VaultDatabase) : AccountRepository {
    override suspend fun find(): Account? = database.transact {
        AccountTable.selectAll().singleOrNull()?.toAccount()
    }

    override suspend fun create(account: Account): Boolean = database.transact {
        if (AccountTable.selectAll().forUpdate().any()) return@transact false
        AccountTable.insert {
            it[id] = SINGLE_ROW
            it[authHash] = account.authHash
            it[salt] = account.prelogin.salt
            it[opsLimit] = account.prelogin.opsLimit
            it[memLimit] = account.prelogin.memLimitBytes
            it[header] = account.header.content
            it[headerRevision] = account.header.revision
            it[revision] = 0
            it[purgedThrough] = 0
        }
        true
    }

    override suspend fun replaceHeader(header: ByteArray, baseRevision: Long, prelogin: Prelogin, authHash: String?): Long? =
        database.transact {
            val row = AccountTable.selectAll().forUpdate().singleOrNull() ?: return@transact null
            if (row[AccountTable.headerRevision] != baseRevision) return@transact null
            val next = baseRevision + 1
            AccountTable.update({ AccountTable.id eq SINGLE_ROW }) {
                it[AccountTable.header] = header
                it[headerRevision] = next
                it[salt] = prelogin.salt
                it[opsLimit] = prelogin.opsLimit
                it[memLimit] = prelogin.memLimitBytes
                if (authHash != null) it[AccountTable.authHash] = authHash
            }
            next
        }

    private fun ResultRow.toAccount() = Account(
        authHash = this[AccountTable.authHash],
        prelogin = Prelogin(this[AccountTable.salt], this[AccountTable.opsLimit], this[AccountTable.memLimit]),
        header = StoredHeader(this[AccountTable.header], this[AccountTable.headerRevision]),
    )

    internal companion object {
        const val SINGLE_ROW: Short = 1
    }
}
