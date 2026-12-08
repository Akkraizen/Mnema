package dev.akkraizen.mnema.app.desktop

import dev.akkraizen.mnema.infra.browserinstall.HostCommand
import dev.akkraizen.mnema.infra.browserinstall.NativeHostRegistration
import java.io.File
import java.nio.file.Path
import dev.akkraizen.mnema.app.browserhost.main as runBrowserHost

internal object BrowserHostLaunch {
    private const val PACKAGED_LAUNCHER_PROPERTY = "jpackage.app-path"
    private const val HOST_MAIN_CLASS = "dev.akkraizen.mnema.app.browserhost.BrowserHostKt"
    private const val CHROMIUM_ORIGIN_PREFIX = "chrome-extension://"

    fun isRequested(args: Array<String>): Boolean =
        NativeHostRegistration.EXTENSION_ID in args || args.firstOrNull()?.startsWith(CHROMIUM_ORIGIN_PREFIX) == true

    fun run(socket: File) = runBrowserHost(arrayOf(socket.path))

    fun command(socket: File): HostCommand {
        System.getProperty(PACKAGED_LAUNCHER_PROPERTY)?.takeIf { it.isNotBlank() }?.let { return HostCommand.Executable(Path.of(it)) }
        val java = Path.of(System.getProperty("java.home"), "bin", if (HostOs.isWindows) "java.exe" else "java")
        val classpath = listOf(Class.forName(HOST_MAIN_CLASS), Unit::class.java)
            .map { Path.of(it.protectionDomain.codeSource.location.toURI()).toString() }
            .distinct()
            .joinToString(File.pathSeparator)
        return HostCommand.JavaLauncher(
            listOf(java.toString(), "--enable-native-access=ALL-UNNAMED", "-cp", classpath, HOST_MAIN_CLASS),
            socket.toPath(),
        )
    }
}
