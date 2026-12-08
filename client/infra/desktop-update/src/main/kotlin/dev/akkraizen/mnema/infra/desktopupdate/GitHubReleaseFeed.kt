package dev.akkraizen.mnema.infra.desktopupdate

import dev.akkraizen.mnema.core.update.ReleaseFeed
import dev.akkraizen.mnema.core.update.UpdateFeedException
import dev.akkraizen.mnema.core.update.UpdateFile
import io.ktor.client.HttpClient
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.contentLength
import io.ktor.http.isSuccess
import io.ktor.utils.io.readAvailable
import kotlinx.coroutines.CancellationException
import java.io.ByteArrayOutputStream

class GitHubReleaseFeed(
    private val client: HttpClient,
    repository: String,
    private val maxInstallerBytes: Long = MAX_INSTALLER_BYTES,
) : ReleaseFeed {
    private val base: String

    init {
        require(REPOSITORY.matches(repository)) { "A repository is written as owner/name" }
        base = "https://github.com/$repository/releases/latest/download/"
    }

    override suspend fun fetch(name: String, maxBytes: Int): ByteArray {
        val buffer = ByteArrayOutputStream()
        stream(name, maxBytes.toLong()) { chunk, length, _, _ -> buffer.write(chunk, 0, length) }
        return buffer.toByteArray()
    }

    override suspend fun download(name: String, target: UpdateFile, onProgress: (received: Long, total: Long?) -> Unit) =
        stream(name, maxInstallerBytes) { chunk, length, received, total ->
            target.append(chunk, length)
            onProgress(received, total)
        }

    private suspend fun stream(name: String, limit: Long, consume: (ByteArray, Int, Long, Long?) -> Unit) {
        require(FILE_NAME.matches(name)) { "Unexpected release file name" }
        try {
            client.prepareGet(base + name).execute { response -> read(response, limit, consume) }
        } catch (error: CancellationException) {
            throw error
        } catch (error: UpdateFeedException) {
            throw error
        } catch (error: Exception) {
            throw UpdateFeedException("Could not download $name", error)
        }
    }

    private suspend fun read(response: HttpResponse, limit: Long, consume: (ByteArray, Int, Long, Long?) -> Unit) {
        if (!response.status.isSuccess()) throw UpdateFeedException("The release server answered ${response.status.value}")
        val total = response.contentLength()
        if (total != null && total > limit) throw UpdateFeedException("The release file is larger than expected")
        val channel = response.bodyAsChannel()
        val buffer = ByteArray(BUFFER_BYTES)
        var received = 0L
        while (true) {
            val read = channel.readAvailable(buffer, 0, buffer.size)
            if (read < 0) break
            if (read == 0) continue
            received += read
            if (received > limit) throw UpdateFeedException("The release file is larger than expected")
            consume(buffer, read, received, total)
        }
        if (total != null && received != total) throw UpdateFeedException("The download ended early")
    }

    override fun toString(): String = "GitHubReleaseFeed"

    companion object {
        private const val BUFFER_BYTES = 64 * 1024
        private const val MAX_INSTALLER_BYTES = 1L shl 30
        private val REPOSITORY = Regex("""[A-Za-z0-9](?:[A-Za-z0-9-]{0,38})/[A-Za-z0-9._-]{1,100}""")
        private val FILE_NAME = Regex("""[A-Za-z0-9][A-Za-z0-9._-]{0,127}""")

        fun isRepository(text: String): Boolean = REPOSITORY.matches(text)
    }
}
