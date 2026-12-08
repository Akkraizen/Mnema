package dev.akkraizen.mnema.infra.browserinstall

import java.nio.file.Path

sealed interface HostCommand {
    data class Executable(val path: Path) : HostCommand

    data class JavaLauncher(val arguments: List<String>, val socket: Path) : HostCommand
}
