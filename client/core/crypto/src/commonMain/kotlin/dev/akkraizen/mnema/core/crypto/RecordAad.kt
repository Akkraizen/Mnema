package dev.akkraizen.mnema.core.crypto

internal object RecordAad {
    private val PREFIX = "mnema".encodeToByteArray()
    const val SIZE = 5 + 2 + 1 + RecordId.SIZE + 8

    fun build(formatVersion: Int, kind: RecordKind, id: RecordId, version: Long): ByteArray =
        ByteWriter(SIZE).apply {
            bytes(PREFIX)
            u16(formatVersion)
            u8(kind.code)
            bytes(id.toByteArray())
            u64(version)
        }.toByteArray()
}
