package dev.akkraizen.mnema.infra.database

import dev.akkraizen.mnema.core.vault.SettingsStore
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

class DatabaseSettingsStore(database: MnemaDatabase, private val dispatcher: CoroutineDispatcher) : SettingsStore {
    private val settings = database.appSettingQueries

    override suspend fun read(key: String): String? = withContext(dispatcher) {
        settings.selectSetting(key).executeAsOneOrNull()
    }

    override suspend fun write(key: String, value: String?) {
        withContext(dispatcher) {
            if (value == null) settings.deleteSetting(key) else settings.replaceSetting(key, value)
        }
    }
}
