package dev.akkraizen.mnema.server.vault.data

import dev.akkraizen.mnema.server.vault.domain.AttachmentRepository
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update

class ExposedAttachmentRepository(private val database: VaultDatabase) : AttachmentRepository {
    override suspend fun ids(): List<String> = database.transact { AttachmentTable.select(AttachmentTable.id).map { it[AttachmentTable.id] } }

    override suspend fun read(id: String): ByteArray? = database.transact {
        AttachmentTable.selectAll().where { AttachmentTable.id eq id }.singleOrNull()?.get(AttachmentTable.content)
    }

    override suspend fun put(id: String, content: ByteArray) {
        database.transact {
            val now = System.currentTimeMillis()
            val updated = AttachmentTable.update({ AttachmentTable.id eq id }) {
                it[AttachmentTable.content] = content
                it[size] = content.size
                it[updatedAt] = now
            }
            if (updated == 0) {
                AttachmentTable.insert {
                    it[AttachmentTable.id] = id
                    it[AttachmentTable.content] = content
                    it[size] = content.size
                    it[updatedAt] = now
                }
            }
        }
    }

    override suspend fun delete(id: String): Boolean = database.transact { AttachmentTable.deleteWhere { AttachmentTable.id eq id } > 0 }
}
