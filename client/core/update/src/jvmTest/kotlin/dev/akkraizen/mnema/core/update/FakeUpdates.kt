package dev.akkraizen.mnema.core.update

internal class InMemoryUpdateFile(override val name: String, private val files: MutableMap<String, ByteArray>) : UpdateFile {
    override fun append(bytes: ByteArray, length: Int) {
        files[name] = (files[name] ?: ByteArray(0)) + bytes.copyOf(length)
    }

    override fun read(consumer: (chunk: ByteArray, length: Int) -> Unit) {
        val content = files[name] ?: return
        content.toList().chunked(4).forEach { consumer(it.toByteArray(), it.size) }
    }

    override fun delete() {
        files.remove(name)
    }
}

internal class InMemoryUpdateStaging : UpdateStaging {
    val files = mutableMapOf<String, ByteArray>()

    override fun create(name: String): UpdateFile {
        files[name] = ByteArray(0)
        return InMemoryUpdateFile(name, files)
    }

    override fun existing(name: String): UpdateFile? = if (name in files) InMemoryUpdateFile(name, files) else null

    override fun clear() = files.clear()
}

internal class FakeReleaseFeed(var files: Map<String, ByteArray>) : ReleaseFeed {
    var downloads = 0
    var offline = false

    override suspend fun fetch(name: String, maxBytes: Int): ByteArray {
        if (offline) throw UpdateFeedException("offline")
        return files[name] ?: throw UpdateFeedException("missing $name")
    }

    override suspend fun download(name: String, target: UpdateFile, onProgress: (received: Long, total: Long?) -> Unit) {
        if (offline) throw UpdateFeedException("offline")
        val content = files[name] ?: throw UpdateFeedException("missing $name")
        downloads++
        target.append(content, content.size)
        onProgress(content.size.toLong(), content.size.toLong())
    }
}

internal class RecordingInstaller : UpdateInstaller {
    val started = mutableListOf<Pair<String, Boolean>>()
    var quit = 0

    override fun start(installer: UpdateFile, restartAfterwards: Boolean) {
        started += installer.name to restartAfterwards
    }

    override fun quitApplication() {
        quit++
    }
}
