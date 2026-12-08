package dev.akkraizen.mnema.server.vault.domain

interface DeviceRepository {
    suspend fun find(id: String): Device?

    suspend fun all(): List<Device>

    suspend fun create(device: Device)

    suspend fun approve(id: String): Boolean

    suspend fun delete(id: String): Boolean

    suspend fun touch(id: String, nowMillis: Long)
}
