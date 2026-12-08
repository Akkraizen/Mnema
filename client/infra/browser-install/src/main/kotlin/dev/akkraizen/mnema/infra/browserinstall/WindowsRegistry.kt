package dev.akkraizen.mnema.infra.browserinstall

interface WindowsRegistry {
    fun readString(hive: RegistryHive, path: String, name: String = DEFAULT_VALUE): String?

    fun subkeys(hive: RegistryHive, path: String): List<String>

    fun writeDefault(hive: RegistryHive, path: String, value: String)

    fun deleteKey(hive: RegistryHive, path: String)

    companion object {
        const val DEFAULT_VALUE = ""
    }
}
