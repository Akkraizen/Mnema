package dev.akkraizen.mnema.core.testing

import dev.akkraizen.mnema.core.vault.AttachmentRemote

class InMemoryAttachmentRemote : AttachmentRemote {
    val blobs = mutableMapOf<String, ByteArray>()
    var connected = true

    override suspend fun list(): Set<String>? = if (connected) blobs.keys.toSet() else null

    override suspend fun upload(id: String, blob: ByteArray) {
        blobs[id] = blob.copyOf()
    }

    override suspend fun download(id: String): ByteArray? = if (connected) blobs[id]?.copyOf() else null

    override suspend fun delete(id: String) {
        blobs.remove(id)
    }
}
