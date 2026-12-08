package dev.akkraizen.mnema.server.vault.data

import dev.akkraizen.mnema.server.vault.domain.SecondFactor
import dev.akkraizen.mnema.server.vault.domain.SecondFactorRepository
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.less
import org.jetbrains.exposed.v1.jdbc.deleteAll
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update

class ExposedSecondFactorRepository(private val database: VaultDatabase) : SecondFactorRepository {
    override suspend fun find(): SecondFactor? = database.transact {
        SecondFactorTable.selectAll().singleOrNull()?.let {
            SecondFactor(it[SecondFactorTable.secret], it[SecondFactorTable.enabled], it[SecondFactorTable.lastUsedStep])
        }
    }

    override suspend fun savePending(secret: ByteArray): Boolean = database.transact {
        val existing = SecondFactorTable.selectAll().forUpdate().singleOrNull()
        if (existing != null && existing[SecondFactorTable.enabled]) return@transact false
        SecondFactorTable.deleteAll()
        SecondFactorTable.insert {
            it[id] = SINGLE_ROW
            it[SecondFactorTable.secret] = secret
            it[enabled] = false
            it[lastUsedStep] = Long.MIN_VALUE
        }
        true
    }

    override suspend fun enable(step: Long): Boolean = database.transact {
        SecondFactorTable.update({ (SecondFactorTable.id eq SINGLE_ROW) and (SecondFactorTable.enabled eq false) }) {
            it[enabled] = true
            it[lastUsedStep] = step
        } == 1
    }

    override suspend fun claimStep(step: Long): Boolean = database.transact {
        SecondFactorTable.update({ (SecondFactorTable.id eq SINGLE_ROW) and (SecondFactorTable.lastUsedStep less step) }) {
            it[lastUsedStep] = step
        } == 1
    }

    override suspend fun delete() {
        database.transact { SecondFactorTable.deleteAll() }
    }

    private companion object {
        const val SINGLE_ROW: Short = 1
    }
}
