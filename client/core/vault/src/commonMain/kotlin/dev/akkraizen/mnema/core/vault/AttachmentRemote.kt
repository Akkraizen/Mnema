package dev.akkraizen.mnema.core.vault

interface AttachmentRemote {
    suspend fun list(): Set<String>?

    suspend fun upload(id: String, blob: ByteArray)

    suspend fun download(id: String): ByteArray?

    suspend fun delete(id: String)

    companion object {
        val NONE: AttachmentRemote = object : AttachmentRemote {
            override suspend fun list(): Set<String>? = null

            override suspend fun upload(id: String, blob: ByteArray) = Unit

            override suspend fun download(id: String): ByteArray? = null

            override suspend fun delete(id: String) = Unit
        }
    }
}
