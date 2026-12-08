package dev.akkraizen.mnema.core.vault

import dev.akkraizen.mnema.core.common.SecretBytes
import dev.akkraizen.mnema.core.crypto.AttachmentCipher
import dev.akkraizen.mnema.core.crypto.Crypto
import dev.akkraizen.mnema.core.crypto.CryptoException
import dev.akkraizen.mnema.core.crypto.EncryptedRecord
import dev.akkraizen.mnema.core.crypto.KeyHierarchy
import dev.akkraizen.mnema.core.crypto.RecordCipher
import dev.akkraizen.mnema.core.crypto.RecordId
import dev.akkraizen.mnema.core.crypto.RecordKind
import dev.akkraizen.mnema.core.crypto.SymmetricKey
import dev.akkraizen.mnema.core.crypto.VaultHeader
import dev.akkraizen.mnema.core.crypto.VaultKeys
import dev.akkraizen.mnema.core.model.Attachment
import dev.akkraizen.mnema.core.model.Item
import dev.akkraizen.mnema.core.model.ItemCodec
import dev.akkraizen.mnema.core.model.ItemId
import dev.akkraizen.mnema.core.model.MalformedItemException

internal class VaultRecordReader(private val crypto: Crypto) {
    private val hierarchy = KeyHierarchy(crypto)
    private val attachmentCipher = AttachmentCipher(crypto)

    fun openAll(
        cipher: RecordCipher,
        keys: VaultKeys,
        records: List<EncryptedRecord>,
        seen: SeenVersions,
        items: MutableMap<ItemId, OpenItem>,
        documents: MutableMap<RecordId, OpenDocument>,
    ) {
        for (record in records) {
            val highestSeen = seen.records[record.id]
            when (record.kind) {
                RecordKind.ITEM -> {
                    val item = openItem(cipher, keys.itemKey, record, highestSeen)
                    items[item.id] = OpenItem(item, record.version)
                }
                RecordKind.GRAPH, RecordKind.WORKFLOW -> {
                    documents[record.id] = OpenDocument(record.kind, openDocument(cipher, keys, record, highestSeen), record.version)
                }
                RecordKind.HEADER -> {}
            }
        }
    }

    fun verifyImport(header: VaultHeader, vaultKey: SymmetricKey, records: List<EncryptedRecord>, attachments: Map<String, ByteArray>) {
        val cipher = RecordCipher(crypto, header.formatVersion)
        val verifiedAttachments = mutableSetOf<String>()
        hierarchy.deriveVaultKeys(vaultKey).use { keys ->
            records.filter { it.kind != RecordKind.HEADER }.forEach { record ->
                authenticate(cipher, keys, record).use { plaintext ->
                    if (record.kind == RecordKind.ITEM && attachments.isNotEmpty()) {
                        verifiedAttachments += verifyAttachments(record.id, plaintext, attachments)
                    }
                }
            }
        }
        if (!verifiedAttachments.containsAll(attachments.keys)) throw VaultException.Corrupted("the backup holds files no item uses")
    }

    private fun openItem(cipher: RecordCipher, key: SymmetricKey, record: EncryptedRecord, highestSeen: Long?): Item = try {
        cipher.open(key, record, highestSeen).use { plaintext -> decodeItem(record.id, plaintext) }
    } catch (error: CryptoException.AuthenticationFailed) {
        throw VaultException.Corrupted("item ${record.id} failed authentication")
    } catch (error: CryptoException.RollbackDetected) {
        throw VaultException.Corrupted("item ${record.id} was replaced by an older version")
    }

    private fun openDocument(cipher: RecordCipher, keys: VaultKeys, record: EncryptedRecord, highestSeen: Long?): ByteArray = try {
        cipher.open(keys.keyFor(record.kind), record, highestSeen).use { plaintext -> plaintext.read { it.copyOf() } }
    } catch (error: CryptoException.AuthenticationFailed) {
        throw VaultException.Corrupted("document ${record.id} failed authentication")
    } catch (error: CryptoException.RollbackDetected) {
        throw VaultException.Corrupted("document ${record.id} was replaced by an older version")
    }

    private fun authenticate(cipher: RecordCipher, keys: VaultKeys, record: EncryptedRecord): SecretBytes = try {
        cipher.open(keys.keyFor(record.kind), record)
    } catch (error: CryptoException) {
        throw VaultException.Corrupted("record ${record.id} failed authentication")
    }

    private fun verifyAttachments(id: RecordId, plaintext: SecretBytes, blobs: Map<String, ByteArray>): Set<String> {
        val item = decodeItem(id, plaintext)
        try {
            return item.attachments.filter { it.id in blobs }.onEach { verifyAttachment(it, blobs.getValue(it.id)) }.map { it.id }.toSet()
        } finally {
            item.wipe()
        }
    }

    private fun verifyAttachment(attachment: Attachment, blob: ByteArray) {
        try {
            attachment.key.read { AttachmentCipher.decodeKey(it) }.use { key -> attachmentCipher.open(key, attachment.id, blob).wipe() }
        } catch (error: CryptoException) {
            throw VaultException.Corrupted("an attached file failed authentication")
        } catch (error: IllegalArgumentException) {
            throw VaultException.Corrupted("an attached file failed authentication")
        }
    }

    private fun decodeItem(id: RecordId, plaintext: SecretBytes): Item = try {
        plaintext.read { ItemCodec.decode(ItemId.parse(id.toString()), it) }
    } catch (error: MalformedItemException) {
        throw VaultException.Corrupted("item $id could not be decoded")
    }
}
