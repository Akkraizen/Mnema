package dev.akkraizen.mnema.infra.browserinstall

import dev.akkraizen.mnema.core.browser.ExtensionInstallException
import dev.akkraizen.mnema.core.browser.ExtensionInstallFailure
import dev.akkraizen.mnema.core.browser.HostRegistration
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path

class NativeHostRegistration(
    private val registry: WindowsRegistry,
    private val directory: Path,
    private val command: HostCommand,
) {
    val manifestPath: Path = directory.resolve("$HOST_NAME.json")
    val launcherPath: Path = directory.resolve(LAUNCHER_NAME)

    fun status(): HostRegistration {
        val registered = registry.readString(RegistryHive.CURRENT_USER, REGISTRY_KEY) ?: return HostRegistration.MISSING
        val current = registered == manifestPath.toString() &&
            readText(manifestPath) == manifest() &&
            (launcher() == null || readText(launcherPath) == launcher())
        return if (current) HostRegistration.CURRENT else HostRegistration.OUTDATED
    }

    fun register() {
        try {
            Files.createDirectories(directory)
            val launcher = launcher()
            if (launcher != null) Files.writeString(launcherPath, launcher) else Files.deleteIfExists(launcherPath)
            Files.writeString(manifestPath, manifest())
            registry.writeDefault(RegistryHive.CURRENT_USER, REGISTRY_KEY, manifestPath.toString())
        } catch (error: IOException) {
            throw ExtensionInstallException(ExtensionInstallFailure.WRITE_FAILED, error)
        } catch (error: RuntimeException) {
            throw ExtensionInstallException(ExtensionInstallFailure.WRITE_FAILED, error)
        }
    }

    fun remove() {
        try {
            registry.deleteKey(RegistryHive.CURRENT_USER, REGISTRY_KEY)
            Files.deleteIfExists(manifestPath)
            Files.deleteIfExists(launcherPath)
        } catch (error: IOException) {
            throw ExtensionInstallException(ExtensionInstallFailure.WRITE_FAILED, error)
        } catch (error: RuntimeException) {
            throw ExtensionInstallException(ExtensionInstallFailure.WRITE_FAILED, error)
        }
    }

    internal fun manifest(): String {
        val path = when (command) {
            is HostCommand.Executable -> command.path.toString()
            is HostCommand.JavaLauncher -> launcherPath.toString()
        }
        val document: JsonObject = buildJsonObject {
            put("name", HOST_NAME)
            put("description", DESCRIPTION)
            put("path", path)
            put("type", "stdio")
            put("allowed_extensions", buildJsonArray { add(JsonPrimitive(EXTENSION_ID)) })
        }
        return PRETTY_JSON.encodeToString(JsonObject.serializer(), document) + "\n"
    }

    internal fun launcher(): String? = when (command) {
        is HostCommand.Executable -> null
        is HostCommand.JavaLauncher -> {
            val line = (command.arguments + command.socket.toString()).joinToString(" ", transform = ::quoteForBatch)
            "@echo off\r\n$line %*\r\n"
        }
    }

    private fun readText(path: Path): String? = try {
        if (Files.isRegularFile(path)) Files.readString(path) else null
    } catch (error: IOException) {
        null
    }

    private fun quoteForBatch(argument: String): String = "\"" + argument.replace("%", "%%") + "\""

    companion object {
        const val HOST_NAME = "dev.akkraizen.mnema"
        const val EXTENSION_ID = "mnema@akkraizen.dev"
        const val REGISTRY_KEY = "Software\\Mozilla\\NativeMessagingHosts\\$HOST_NAME"
        private const val LAUNCHER_NAME = "mnema-browser-host.bat"
        private const val DESCRIPTION = "Mnema password manager"
        private val PRETTY_JSON = Json { prettyPrint = true }
    }
}
