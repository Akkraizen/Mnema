package dev.akkraizen.mnema.core.vault

import dev.akkraizen.mnema.core.crypto.EncryptedRecord
import dev.akkraizen.mnema.core.crypto.RecordId
import dev.akkraizen.mnema.core.crypto.RecordKind
import dev.akkraizen.mnema.core.crypto.VaultHeader
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.cbor.Cbor

@OptIn(ExperimentalSerializationApi::class)
object VaultBackup {
    const val MAGIC = "mnema-backup"
    const val VERSION = 2
    const val RECORDS_ONLY_VERSION = 1
    const val FILE_EXTENSION = "mnemabackup"

    private val ATTACHMENT_ID = Regex("[0-9a-f]{32}")

    private val cbor = Cbor { alwaysUseByteString = true }

    fun encode(header: VaultHeader, records: List<EncryptedRecord>, attachments: Map<String, ByteArray> = emptyMap()): ByteArray = cbor.encodeToByteArray(
        Document.serializer(),
        Document(
            magic = MAGIC,
            version = if (attachments.isEmpty()) RECORDS_ONLY_VERSION else VERSION,
            header = header.encode(),
            records = records.filter { it.kind != RecordKind.HEADER }.sortedBy { it.id.toString() }
                .map { Entry(it.kind.code, it.id.toByteArray(), it.version, it.payload) },
            attachments = attachments.entries.sortedBy { it.key }.map { Blob(it.key, it.value) },
        ),
    )

    fun decode(bytes: ByteArray): Contents {
        val document = try {
            cbor.decodeFromByteArray(Document.serializer(), bytes)
        } catch (error: SerializationException) {
            throw VaultException.Corrupted("the backup is not readable")
        } catch (error: IllegalArgumentException) {
            throw VaultException.Corrupted("the backup is not readable")
        } catch (error: IndexOutOfBoundsException) {
            throw VaultException.Corrupted("the backup is not readable")
        } catch (error: IllegalStateException) {
            throw VaultException.Corrupted("the backup is not readable")
        }
        if (document.magic != MAGIC || document.version !in RECORDS_ONLY_VERSION..VERSION) throw VaultException.Corrupted("the backup has an unsupported format")
        if (document.version == RECORDS_ONLY_VERSION && document.attachments.isNotEmpty()) throw VaultException.Corrupted("the backup has an unsupported format")
        val ids = document.attachments.map { it.id }
        if (ids.any { !ATTACHMENT_ID.matches(it) } || ids.toSet().size != ids.size) throw VaultException.Corrupted("the backup holds invalid attachments")
        return try {
            Contents(
                VaultHeader.decode(document.header),
                document.records.map { EncryptedRecord(RecordKind.fromCode(it.kind), RecordId.fromBytes(it.id), it.version, it.payload) },
                document.attachments.associate { it.id to it.blob },
            )
        } catch (error: Exception) {
            throw VaultException.Corrupted("the backup holds invalid records")
        }
    }

    class Contents(val header: VaultHeader, val records: List<EncryptedRecord>, val attachments: Map<String, ByteArray>)

    @Serializable
    private class Document(
        val magic: String,
        val version: Int,
        val header: ByteArray,
        val records: List<Entry>,
        val attachments: List<Blob> = emptyList(),
    )

    @Serializable
    private class Entry(
        @SerialName("k") val kind: Int,
        @SerialName("i") val id: ByteArray,
        @SerialName("v") val version: Long,
        @SerialName("p") val payload: ByteArray,
    )

    @Serializable
    private class Blob(
        @SerialName("i") val id: String,
        @SerialName("b") val blob: ByteArray,
    )
}
