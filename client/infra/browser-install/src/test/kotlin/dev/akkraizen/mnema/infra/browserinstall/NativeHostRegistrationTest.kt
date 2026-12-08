package dev.akkraizen.mnema.infra.browserinstall

import dev.akkraizen.mnema.core.browser.HostRegistration
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class NativeHostRegistrationTest {
    private val directory = createTempDirectory("mnema-host")
    private val registry = FakeRegistry()

    @Test
    fun `registering writes a manifest that points Firefox at the Mnema executable`() {
        val executable = Path.of("C:\\Program Files\\Mnema\\Mnema.exe")
        val registration = NativeHostRegistration(registry, directory, HostCommand.Executable(executable))
        assertEquals(HostRegistration.MISSING, registration.status())

        registration.register()

        assertEquals(HostRegistration.CURRENT, registration.status())
        assertEquals(registration.manifestPath.toString(), registry.readString(RegistryHive.CURRENT_USER, NativeHostRegistration.REGISTRY_KEY))
        val manifest = Json.parseToJsonElement(Files.readString(registration.manifestPath)).jsonObject
        assertEquals("dev.akkraizen.mnema", manifest["name"]!!.jsonPrimitive.content)
        assertEquals(executable.toString(), manifest["path"]!!.jsonPrimitive.content)
        assertEquals("stdio", manifest["type"]!!.jsonPrimitive.content)
        assertEquals(listOf("mnema@akkraizen.dev"), manifest["allowed_extensions"]!!.jsonArray.map { it.jsonPrimitive.content })
        assertFalse(Files.exists(registration.launcherPath))
    }

    @Test
    fun `a development build registers a batch launcher that quotes every argument`() {
        val socket = Path.of("C:\\Users\\owner\\AppData\\Roaming\\Mnema\\browser.sock")
        val command = HostCommand.JavaLauncher(listOf("C:\\jdk 25\\bin\\java.exe", "-cp", "C:\\build\\100%\\classes", "Main"), socket)
        val registration = NativeHostRegistration(registry, directory, command)

        registration.register()

        val launcher = Files.readString(registration.launcherPath)
        assertEquals(
            "@echo off\r\n\"C:\\jdk 25\\bin\\java.exe\" \"-cp\" \"C:\\build\\100%%\\classes\" \"Main\" \"$socket\" %*\r\n",
            launcher,
        )
        val manifest = Json.parseToJsonElement(Files.readString(registration.manifestPath)).jsonObject
        assertEquals(registration.launcherPath.toString(), manifest["path"]!!.jsonPrimitive.content)
        assertEquals(HostRegistration.CURRENT, registration.status())
    }

    @Test
    fun `a registration made by another build or edited by hand is outdated`() {
        val first = NativeHostRegistration(registry, directory, HostCommand.Executable(Path.of("C:\\old\\Mnema.exe")))
        first.register()
        val moved = NativeHostRegistration(registry, directory, HostCommand.Executable(Path.of("C:\\new\\Mnema.exe")))
        assertEquals(HostRegistration.OUTDATED, moved.status())
        moved.register()
        assertEquals(HostRegistration.CURRENT, moved.status())

        registry.writeDefault(RegistryHive.CURRENT_USER, NativeHostRegistration.REGISTRY_KEY, "C:\\elsewhere\\host.json")
        assertEquals(HostRegistration.OUTDATED, moved.status())
    }

    @Test
    fun `removing deletes the registry key and the files`() {
        val registration = NativeHostRegistration(registry, directory, HostCommand.JavaLauncher(listOf("java"), Path.of("browser.sock")))
        registration.register()

        registration.remove()

        assertNull(registry.readString(RegistryHive.CURRENT_USER, NativeHostRegistration.REGISTRY_KEY))
        assertFalse(Files.exists(registration.manifestPath))
        assertFalse(Files.exists(registration.launcherPath))
        assertEquals(HostRegistration.MISSING, registration.status())
        assertTrue(Files.isDirectory(directory))
    }
}
