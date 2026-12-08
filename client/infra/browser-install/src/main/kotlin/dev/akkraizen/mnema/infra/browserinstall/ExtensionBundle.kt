package dev.akkraizen.mnema.infra.browserinstall

import dev.akkraizen.mnema.core.browser.ExtensionInstallException
import dev.akkraizen.mnema.core.browser.ExtensionInstallFailure
import dev.akkraizen.mnema.core.browser.ExtensionVersion
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.io.IOException
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.util.zip.ZipInputStream

class ExtensionBundle(private val open: () -> InputStream?) {
    private val contents: Contents by lazy { read() }

    val version: String? get() = contents.version

    val signed: Boolean get() = contents.signed

    private class Contents(val version: String?, val signed: Boolean)

    fun copyTo(directory: Path): Path {
        val bundled = version ?: throw ExtensionInstallException(ExtensionInstallFailure.NOT_BUNDLED)
        try {
            Files.createDirectories(directory)
            Files.newDirectoryStream(directory, "$FILE_PREFIX*$FILE_SUFFIX").use { old -> old.forEach(Files::deleteIfExists) }
            val target = directory.resolve("$FILE_PREFIX$bundled$FILE_SUFFIX")
            val source = open() ?: throw ExtensionInstallException(ExtensionInstallFailure.NOT_BUNDLED)
            source.use { Files.copy(it, target, StandardCopyOption.REPLACE_EXISTING) }
            return target
        } catch (error: IOException) {
            throw ExtensionInstallException(ExtensionInstallFailure.WRITE_FAILED, error)
        }
    }

    private fun read(): Contents = try {
        open()?.use { stream ->
            ZipInputStream(stream).use { zip ->
                var version: String? = null
                var signed = false
                generateSequence { zip.nextEntry }.forEach { entry ->
                    when {
                        entry.name == MANIFEST -> version = manifestVersion(zip.readNBytes(MAX_MANIFEST_BYTES).decodeToString())
                        isSignature(entry.name) -> signed = true
                    }
                }
                Contents(version, signed && version != null)
            }
        } ?: Contents(null, false)
    } catch (error: IOException) {
        Contents(null, false)
    }

    private fun isSignature(name: String): Boolean =
        name.startsWith(SIGNATURE_DIRECTORY) && (name.endsWith(".rsa") || name == "${SIGNATURE_DIRECTORY}cose.sig")

    private fun manifestVersion(text: String): String? = try {
        ((Json.parseToJsonElement(text) as? JsonObject)?.get("version") as? JsonPrimitive)?.content?.takeIf(ExtensionVersion::isValid)
    } catch (error: SerializationException) {
        null
    } catch (error: IllegalArgumentException) {
        null
    }

    companion object {
        const val RESOURCE = "/browser-extension/mnema.xpi"
        private const val MANIFEST = "manifest.json"
        private const val SIGNATURE_DIRECTORY = "META-INF/"
        private const val MAX_MANIFEST_BYTES = 64 * 1024
        private const val FILE_PREFIX = "mnema-"
        private const val FILE_SUFFIX = ".xpi"
    }
}
