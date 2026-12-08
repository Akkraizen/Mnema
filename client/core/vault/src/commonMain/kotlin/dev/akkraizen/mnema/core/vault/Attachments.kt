package dev.akkraizen.mnema.core.vault

import dev.akkraizen.mnema.core.common.MnemaException
import dev.akkraizen.mnema.core.common.SecretBytes
import dev.akkraizen.mnema.core.crypto.AttachmentCipher
import dev.akkraizen.mnema.core.crypto.Crypto
import dev.akkraizen.mnema.core.crypto.CryptoException
import dev.akkraizen.mnema.core.model.Attachment
import dev.akkraizen.mnema.core.model.Item
import dev.akkraizen.mnema.core.model.ItemId
import dev.akkraizen.mnema.core.model.Secret
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class Attachments(
    private val session: VaultSession,
    private val store: AttachmentStore,
    private val settings: SettingsStore,
    crypto: Crypto,
    private val remote: AttachmentRemote = AttachmentRemote.NONE,
) {
    private val cipher = AttachmentCipher(crypto)
    private val mutex = Mutex()

    suspend fun add(itemId: ItemId, name: String, content: SecretBytes): Attachment = content.use { plaintext ->
        mutex.withLock {
            if (plaintext.size > Attachment.MAX_SIZE_BYTES) throw AttachmentException.TooLarge()
            val item = current(itemId)
            if (item.attachments.size >= Attachment.MAX_PER_ITEM) throw AttachmentException.TooMany()
            val id = cipher.newId()
            cipher.newKey().use { key ->
                store.write(id, cipher.seal(key, id, plaintext))
                val attachment = Attachment(id, Attachment.cleanName(name), plaintext.size.toLong(), Secret.takeOwnership(AttachmentCipher.encodeKey(key)))
                try {
                    session.setAttachments(itemId, item.attachments + attachment)
                } catch (failure: Exception) {
                    store.delete(id)
                    throw failure
                }
                attachment
            }
        }
    }

    suspend fun read(attachment: Attachment): SecretBytes = mutex.withLock {
        val blob = store.read(attachment.id) ?: download(attachment.id)
        try {
            attachment.key.read { AttachmentCipher.decodeKey(it) }.use { key -> cipher.open(key, attachment.id, blob) }
        } catch (failure: CryptoException) {
            throw AttachmentException.Damaged()
        } catch (failure: IllegalArgumentException) {
            throw AttachmentException.Damaged()
        }
    }

    suspend fun remove(itemId: ItemId, attachmentId: String) = mutex.withLock {
        val item = current(itemId)
        val kept = item.attachments.filterNot { it.id == attachmentId }
        if (kept.size == item.attachments.size) return@withLock
        session.setAttachments(itemId, kept)
        forget(setOf(attachmentId))
    }

    suspend fun evict(ids: Collection<String>) = mutex.withLock {
        ids.forEach { store.delete(it) }
    }

    suspend fun cleanUp() = mutex.withLock {
        val referenced = referenced() ?: return@withLock
        forget(store.ids() - referenced)
    }

    suspend fun reconcile() = mutex.withLock {
        val referenced = referenced() ?: return@withLock
        forget(store.ids() - referenced)
        val remoteIds = remote.list() ?: return@withLock
        for (id in store.ids().intersect(referenced) - remoteIds) {
            store.read(id)?.let { remote.upload(id, it) }
        }
        val deleted = pendingDeletions()
        deleted.filter { it in remoteIds && it !in referenced }.forEach { remote.delete(it) }
        if (deleted.isNotEmpty()) settings.write(DELETED_KEY, null)
    }

    private fun referenced(): Set<String>? {
        val state = session.state.value as? VaultState.Unlocked ?: return null
        return (state.items + state.trash).flatMap { item -> item.attachments.map { it.id } }.toSet()
    }

    private suspend fun forget(ids: Set<String>) {
        if (ids.isEmpty()) return
        ids.forEach { store.delete(it) }
        settings.write(DELETED_KEY, (pendingDeletions() + ids).sorted().joinToString(","))
    }

    private suspend fun pendingDeletions(): Set<String> =
        settings.read(DELETED_KEY).orEmpty().split(',').filter { it.isNotEmpty() }.toSet()

    private suspend fun download(id: String): ByteArray {
        val blob = try {
            remote.download(id)
        } catch (failure: MnemaException) {
            null
        } ?: throw AttachmentException.Missing()
        store.write(id, blob)
        return blob
    }

    private fun current(itemId: ItemId): Item {
        val state = session.state.value as? VaultState.Unlocked ?: throw VaultException.NotUnlocked()
        return state.items.firstOrNull { it.id == itemId } ?: throw VaultException.ItemNotFound(itemId.value)
    }

    companion object {
        const val DELETED_KEY = "attachments.deleted"
    }
}
