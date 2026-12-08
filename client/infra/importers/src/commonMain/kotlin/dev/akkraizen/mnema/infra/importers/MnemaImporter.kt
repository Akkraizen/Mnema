package dev.akkraizen.mnema.infra.importers

import dev.akkraizen.mnema.core.vault.ImportException
import dev.akkraizen.mnema.core.vault.ImportFormat
import dev.akkraizen.mnema.core.vault.ImportResult
import dev.akkraizen.mnema.core.vault.ItemImporter

class MnemaImporter : ItemImporter {
    override fun parse(format: ImportFormat, content: ByteArray): ImportResult {
        val text = try {
            content.decodeToString(throwOnInvalidSequence = true)
        } catch (error: CharacterCodingException) {
            throw ImportException.Unreadable()
        }
        return when (format) {
            ImportFormat.BITWARDEN_JSON -> BitwardenJsonImporter.parse(text)
            ImportFormat.KEEPASS_XML -> KeePassXmlImporter.parse(text)
            ImportFormat.CSV -> CsvImporter.parse(text)
            ImportFormat.GOOGLE_AUTHENTICATOR -> GoogleAuthenticatorImporter.parse(text)
            ImportFormat.AEGIS_JSON -> AegisJsonImporter.parse(text)
            ImportFormat.TWOFAS_JSON -> TwoFasImporter.parse(text)
        }
    }
}
