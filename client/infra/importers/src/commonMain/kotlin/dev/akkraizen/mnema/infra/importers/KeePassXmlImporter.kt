package dev.akkraizen.mnema.infra.importers

import dev.akkraizen.mnema.core.vault.ImportResult

internal expect object KeePassXmlImporter {
    fun parse(text: String): ImportResult
}
