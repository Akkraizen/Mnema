package dev.akkraizen.mnema.core.vault

interface SettingsStore {
    suspend fun read(key: String): String?

    suspend fun write(key: String, value: String?)
}
