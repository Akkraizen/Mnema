package dev.akkraizen.mnema.core.update

interface ReleaseFeed {
    suspend fun fetch(name: String, maxBytes: Int): ByteArray

    suspend fun download(name: String, target: UpdateFile, onProgress: (received: Long, total: Long?) -> Unit)
}
