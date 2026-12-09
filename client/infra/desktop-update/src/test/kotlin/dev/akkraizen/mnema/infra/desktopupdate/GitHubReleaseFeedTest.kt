package dev.akkraizen.mnema.infra.desktopupdate

import dev.akkraizen.mnema.core.update.UpdateFeedException
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.respondError
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlin.io.path.createTempDirectory
import kotlin.io.path.readBytes
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class GitHubReleaseFeedTest {
    private val requested = mutableListOf<String>()
    private val installer = ByteArray(200_000) { (it % 251).toByte() }

    private val engine = MockEngine { request ->
        requested += request.url.toString()
        when (request.url.encodedPath.substringAfterLast('/')) {
            "SHA256SUMS" -> respond("sums", HttpStatusCode.OK)
            "Mnema-windows-0.2.0.exe" -> respond(installer, HttpStatusCode.OK, headersOf(HttpHeaders.ContentLength, installer.size.toString()))
            else -> respondError(HttpStatusCode.NotFound)
        }
    }
    private val feed = GitHubReleaseFeed(HttpClient(engine), "owner/mnema", maxInstallerBytes = 1_000_000)

    @Test
    fun `small files come from the latest release download URL`() = runTest {
        assertContentEquals("sums".encodeToByteArray(), feed.fetch("SHA256SUMS", 1024))
        assertEquals(listOf("https://github.com/owner/mnema/releases/latest/download/SHA256SUMS"), requested)
    }

    @Test
    fun `the installer streams into the file and reports progress`() = runTest {
        val directory = createTempDirectory("mnema-feed")
        val file = FileUpdateStaging(directory).create("Mnema-windows-0.2.0.exe")
        val progress = mutableListOf<Pair<Long, Long?>>()
        feed.download(file.name, file) { received, total -> progress += received to total }
        assertContentEquals(installer, directory.resolve(file.name).readBytes())
        assertEquals(installer.size.toLong() to installer.size.toLong(), progress.last())
    }

    @Test
    fun `missing files, oversized files and bad names fail`() = runTest {
        assertFailsWith<UpdateFeedException> { feed.fetch("SHA256SUMS.sig", 1024) }
        assertFailsWith<UpdateFeedException> { feed.fetch("SHA256SUMS", 2) }
        val small = GitHubReleaseFeed(HttpClient(engine), "owner/mnema", maxInstallerBytes = 1000)
        val file = FileUpdateStaging(createTempDirectory("mnema-feed")).create("Mnema-windows-0.2.0.exe")
        assertFailsWith<UpdateFeedException> { small.download(file.name, file) { _, _ -> } }
        assertFailsWith<IllegalArgumentException> { feed.fetch("../secret", 10) }
        assertFailsWith<IllegalArgumentException> { GitHubReleaseFeed(HttpClient(engine), "https://evil.example/owner") }
    }
}
