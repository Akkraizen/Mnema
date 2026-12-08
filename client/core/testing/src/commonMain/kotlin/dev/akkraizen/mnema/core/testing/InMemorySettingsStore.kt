package dev.akkraizen.mnema.core.testing

import dev.akkraizen.mnema.core.vault.SettingsStore

class InMemorySettingsStore : SettingsStore {
    val values = mutableMapOf<String, String>()

    override suspend fun read(key: String): String? = values[key]

    override suspend fun write(key: String, value: String?) {
        if (value == null) values.remove(key) else values[key] = value
    }
}
