package dev.akkraizen.mnema.server.vault.data

import dev.akkraizen.mnema.server.vault.domain.Device
import dev.akkraizen.mnema.server.vault.domain.DeviceRepository
import dev.akkraizen.mnema.server.vault.domain.SessionRepository
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update

class ExposedDeviceRepository(private val database: VaultDatabase) : DeviceRepository, SessionRepository {
    override suspend fun find(id: String): Device? = database.transact {
        DeviceTable.selectAll().where { DeviceTable.id eq id }.singleOrNull()?.toDevice()
    }

    override suspend fun all(): List<Device> = database.transact { DeviceTable.selectAll().map { it.toDevice() } }

    override suspend fun create(device: Device) {
        database.transact {
            DeviceTable.insert {
                it[id] = device.id
                it[name] = device.name
                it[approved] = device.approved
                it[createdAt] = device.createdAtMillis
                it[lastSeenAt] = device.lastSeenAtMillis
            }
        }
    }

    override suspend fun approve(id: String): Boolean = database.transact {
        DeviceTable.update({ DeviceTable.id eq id }) { it[approved] = true } > 0
    }

    override suspend fun delete(id: String): Boolean = database.transact {
        SessionTable.deleteWhere { SessionTable.deviceId eq id }
        DeviceTable.deleteWhere { DeviceTable.id eq id } > 0
    }

    override suspend fun touch(id: String, nowMillis: Long) {
        database.transact { DeviceTable.update({ DeviceTable.id eq id }) { it[lastSeenAt] = nowMillis } }
    }

    override suspend fun create(tokenDigest: String, deviceId: String, nowMillis: Long) {
        database.transact {
            SessionTable.insert {
                it[SessionTable.tokenDigest] = tokenDigest
                it[SessionTable.deviceId] = deviceId
                it[createdAt] = nowMillis
            }
        }
    }

    override suspend fun deviceFor(tokenDigest: String): String? = database.transact {
        SessionTable.selectAll().where { SessionTable.tokenDigest eq tokenDigest }.singleOrNull()?.get(SessionTable.deviceId)
    }

    override suspend fun revoke(tokenDigest: String) {
        database.transact { SessionTable.deleteWhere { SessionTable.tokenDigest eq tokenDigest } }
    }

    private fun ResultRow.toDevice() = Device(
        id = this[DeviceTable.id],
        name = this[DeviceTable.name],
        approved = this[DeviceTable.approved],
        createdAtMillis = this[DeviceTable.createdAt],
        lastSeenAtMillis = this[DeviceTable.lastSeenAt],
    )
}
