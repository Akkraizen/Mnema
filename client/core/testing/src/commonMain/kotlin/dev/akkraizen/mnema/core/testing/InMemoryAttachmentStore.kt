package dev.akkraizen.mnema.core.testing

import dev.akkraizen.mnema.core.vault.AttachmentStore

class InMemoryAttachmentStore : AttachmentStore {
    val blobs = mutableMapOf<String, ByteArray>()

    override suspend fun ids(): Set<String> = blobs.keys.toSet()

    override suspend fun read(id: String): ByteArray? = blobs[id]?.copyOf()

    override suspend fun write(id: String, blob: ByteArray) {
        blobs[id] = blob.copyOf()
    }

    override suspend fun delete(id: String) {
        blobs.remove(id)
    }
}
