package dev.akkraizen.mnema.server.vault.api

import dev.akkraizen.mnema.server.vault.domain.AppError
import dev.akkraizen.mnema.server.vault.domain.Device
import dev.akkraizen.mnema.server.vault.domain.Prelogin
import dev.akkraizen.mnema.server.vault.domain.RecordWrite
import dev.akkraizen.mnema.server.vault.domain.StoredRecord
import dev.akkraizen.mnema.shared.protocol.DeviceDto
import dev.akkraizen.mnema.shared.protocol.PreloginResponse
import dev.akkraizen.mnema.shared.protocol.RecordChange
import dev.akkraizen.mnema.shared.protocol.RecordDto
import dev.akkraizen.mnema.shared.protocol.WireBytes

internal fun bytes(text: String): ByteArray = try {
    WireBytes.decode(text)
} catch (error: IllegalArgumentException) {
    throw AppError.Invalid()
}

internal fun Prelogin.toDto() = PreloginResponse(WireBytes.encode(salt), opsLimit, memLimitBytes)

internal fun PreloginResponse.toDomain() = Prelogin(bytes(salt), opsLimit, memLimitBytes)

internal fun Device.toDto(currentDeviceId: String) = DeviceDto(id, name, approved, createdAtMillis, lastSeenAtMillis, id == currentDeviceId)

internal fun StoredRecord.toDto() = RecordDto(id, kind, version, revision, deleted, payload?.let(WireBytes::encode))

internal fun RecordChange.toDomain() = RecordWrite(id, kind, version, baseRevision, deleted, payload?.let(::bytes))
