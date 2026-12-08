package dev.akkraizen.mnema.core.browser

import dev.akkraizen.mnema.core.vault.SettingsStore

class SettingsBrowserClientStore(private val settings: SettingsStore) : BrowserClientStore {
    override suspend fun load(): List<BrowserClient> = settings.read(KEY).orEmpty().lines().mapNotNull(::decode)

    override suspend fun save(clients: List<BrowserClient>) {
        settings.write(KEY, clients.joinToString("\n", transform = ::encode).ifEmpty { null })
    }

    private fun encode(client: BrowserClient): String =
        listOf(
            client.id,
            client.tokenDigest,
            client.pairedAtMillis.toString(),
            client.lastSeenAtMillis.toString(),
            client.extensionVersion.orEmpty(),
            client.name,
        ).joinToString(SEPARATOR)

    private fun decode(line: String): BrowserClient? {
        val parts = line.split(SEPARATOR, limit = FIELDS_WITH_VERSION)
        val version = if (parts.size == FIELDS_WITH_VERSION) parts[4].takeIf(ExtensionVersion::isValid) else null
        val name = when (parts.size) {
            FIELDS_WITH_VERSION -> parts[5]
            FIELDS_WITHOUT_VERSION -> parts[4]
            else -> return null
        }
        return BrowserClient(parts[0], name, parts[1], parts[2].toLongOrNull() ?: return null, parts[3].toLongOrNull() ?: return null, version)
    }

    private companion object {
        const val KEY = "browser.clients"
        const val SEPARATOR = "|"
        const val FIELDS_WITHOUT_VERSION = 5
        const val FIELDS_WITH_VERSION = 6
    }
}
