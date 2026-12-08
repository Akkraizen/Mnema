package dev.akkraizen.mnema.app.shell

import dev.akkraizen.mnema.core.sync.SyncEngine
import dev.akkraizen.mnema.core.vault.AttachmentRemote

class SyncAttachmentRemote(private val engine: SyncEngine) : AttachmentRemote {
    override suspend fun list(): Set<String>? = if (engine.isConnected()) engine.attachments() else null

    override suspend fun upload(id: String, blob: ByteArray) = engine.putAttachment(id, blob)

    override suspend fun download(id: String): ByteArray? = if (engine.isConnected()) engine.attachment(id) else null

    override suspend fun delete(id: String) = engine.deleteAttachment(id)
}
